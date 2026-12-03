package com.rafi.jomi.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.rafi.jomi.data.units.DefaultProfiles
import com.rafi.jomi.data.units.UnitProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

enum class DigitMode {
    BANGLA,
    ENGLISH
}

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "jomi_settings"
)

/**
 * DataStore-backed repository for app settings and custom regional unit profiles.
 */
class SettingsRepository(private val context: Context) {

    private object Keys {
        val ACTIVE_PROFILE_ID = stringPreferencesKey("active_profile_id")
        val CUSTOM_PROFILES_JSON = stringPreferencesKey("custom_profiles_json")
        val DIGIT_MODE = stringPreferencesKey("digit_mode")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DEFAULT_AREA_UNIT = stringPreferencesKey("default_area_unit")
    }

    private val prefsFlow: Flow<Preferences> = context.settingsDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }

    val activeProfileId: Flow<String> = prefsFlow.map { prefs ->
        prefs[Keys.ACTIVE_PROFILE_ID] ?: DefaultProfiles.DEFAULT.id
    }

    val customProfiles: Flow<List<UnitProfile>> = prefsFlow.map { prefs ->
        parseProfilesJson(prefs[Keys.CUSTOM_PROFILES_JSON])
    }

    val allProfiles: Flow<List<UnitProfile>> = customProfiles.map { custom ->
        DefaultProfiles.ALL + custom
    }

    val activeProfile: Flow<UnitProfile> = combine(activeProfileId, allProfiles) { id, profiles ->
        profiles.find { it.id == id } ?: DefaultProfiles.DEFAULT
    }

    val digitMode: Flow<DigitMode> = prefsFlow.map { prefs ->
        val raw = prefs[Keys.DIGIT_MODE]
        DigitMode.entries.find { it.name == raw } ?: DigitMode.BANGLA
    }

    val themeMode: Flow<ThemeMode> = prefsFlow.map { prefs ->
        val raw = prefs[Keys.THEME_MODE]
        ThemeMode.entries.find { it.name == raw } ?: ThemeMode.SYSTEM
    }

    val defaultAreaUnit: Flow<String> = prefsFlow.map { prefs ->
        prefs[Keys.DEFAULT_AREA_UNIT] ?: DEFAULT_AREA_UNIT_ID
    }

    suspend fun setActiveProfileId(id: String) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_PROFILE_ID] = id
        }
    }

    suspend fun saveCustomProfile(profile: UnitProfile) {
        val sanitized = profile.copy(isBuiltIn = false)
        context.settingsDataStore.edit { prefs ->
            val current = parseProfilesJson(prefs[Keys.CUSTOM_PROFILES_JSON]).toMutableList()
            val index = current.indexOfFirst { it.id == sanitized.id }
            if (index >= 0) {
                current[index] = sanitized
            } else {
                current += sanitized
            }
            prefs[Keys.CUSTOM_PROFILES_JSON] = encodeProfilesJson(current)
        }
    }

    suspend fun deleteCustomProfile(id: String) {
        context.settingsDataStore.edit { prefs ->
            val current = parseProfilesJson(prefs[Keys.CUSTOM_PROFILES_JSON])
                .filterNot { it.id == id }
            prefs[Keys.CUSTOM_PROFILES_JSON] = encodeProfilesJson(current)
            if (prefs[Keys.ACTIVE_PROFILE_ID] == id) {
                prefs[Keys.ACTIVE_PROFILE_ID] = DefaultProfiles.DEFAULT.id
            }
        }
    }

    suspend fun setDigitMode(mode: DigitMode) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.DIGIT_MODE] = mode.name
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun setDefaultAreaUnit(unitId: String) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.DEFAULT_AREA_UNIT] = unitId
        }
    }

    private fun parseProfilesJson(json: String?): List<UnitProfile> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(json)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "").takeIf { it.isNotBlank() } ?: continue
                    val nameBn = obj.optString("nameBn", "").takeIf { it.isNotBlank() } ?: continue
                    add(
                        UnitProfile(
                            id = id,
                            nameBn = nameBn,
                            isBuiltIn = false,
                            shotokSqft = obj.optDouble("shotokSqft", DefaultProfiles.DEFAULT.shotokSqft),
                            kathaSqft = obj.optDouble("kathaSqft", DefaultProfiles.DEFAULT.kathaSqft),
                            bighaSqft = obj.optDouble("bighaSqft", DefaultProfiles.DEFAULT.bighaSqft),
                            koraSqft = obj.optDouble("koraSqft", DefaultProfiles.DEFAULT.koraSqft),
                            gondaSqft = obj.optDouble("gondaSqft", DefaultProfiles.DEFAULT.gondaSqft),
                            kaniSqft = obj.optDouble("kaniSqft", DefaultProfiles.DEFAULT.kaniSqft)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun encodeProfilesJson(profiles: List<UnitProfile>): String {
        val array = JSONArray()
        for (profile in profiles) {
            val obj = JSONObject().apply {
                put("id", profile.id)
                put("nameBn", profile.nameBn)
                put("shotokSqft", profile.shotokSqft)
                put("kathaSqft", profile.kathaSqft)
                put("bighaSqft", profile.bighaSqft)
                put("koraSqft", profile.koraSqft)
                put("gondaSqft", profile.gondaSqft)
                put("kaniSqft", profile.kaniSqft)
            }
            array.put(obj)
        }
        return array.toString()
    }

    companion object {
        const val DEFAULT_AREA_UNIT_ID = "shotok"
    }
}
