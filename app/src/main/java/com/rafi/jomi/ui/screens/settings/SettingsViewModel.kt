package com.rafi.jomi.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.rafi.jomi.AppContainer
import com.rafi.jomi.core.BanglaDigits
import com.rafi.jomi.data.db.HistoryRepository
import com.rafi.jomi.data.settings.DigitMode
import com.rafi.jomi.data.settings.SettingsRepository
import com.rafi.jomi.data.settings.ThemeMode
import com.rafi.jomi.data.units.DefaultProfiles
import com.rafi.jomi.data.units.UnitProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs

data class ProfileEditorState(
    val profileId: String,
    val isNew: Boolean,
    val name: String,
    val shotokText: String,
    val kathaText: String,
    val bighaText: String,
    val koraText: String,
    val gondaText: String,
    val kaniText: String,
    val nameError: Boolean = false,
    val shotokError: Boolean = false,
    val kathaError: Boolean = false,
    val bighaError: Boolean = false,
    val koraError: Boolean = false,
    val gondaError: Boolean = false,
    val kaniError: Boolean = false
) {
    val showBighaHint: Boolean
        get() {
            val katha = BanglaDigits.parseDoubleOrNull(kathaText) ?: return false
            val bigha = BanglaDigits.parseDoubleOrNull(bighaText) ?: return false
            if (katha <= 0.0 || bigha <= 0.0) return false
            return abs(bigha - 20.0 * katha) > 1e-2
        }
}

data class SettingsUiState(
    val profiles: List<UnitProfile> = DefaultProfiles.ALL,
    val activeProfileId: String = DefaultProfiles.DEFAULT.id,
    val digitMode: DigitMode = DigitMode.BANGLA,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val defaultAreaUnit: String = SettingsRepository.DEFAULT_AREA_UNIT_ID,
    val editorState: ProfileEditorState? = null
)

/**
 * ViewModel for the Settings screen: manages regional profiles, display preferences, and history clearing.
 */
class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val historyRepository: HistoryRepository
) : ViewModel() {

    private val editorFlow = MutableStateFlow<ProfileEditorState?>(null)

    private val settingsTupleFlow = combine(
        settingsRepository.allProfiles,
        settingsRepository.activeProfileId,
        settingsRepository.digitMode,
        settingsRepository.themeMode,
        settingsRepository.defaultAreaUnit
    ) { profiles, activeId, digitMode, themeMode, defaultUnit ->
        SettingsSnapshot(
            profiles = profiles,
            activeProfileId = activeId,
            digitMode = digitMode,
            themeMode = themeMode,
            defaultAreaUnit = defaultUnit
        )
    }

    val uiState: StateFlow<SettingsUiState> = combine(
        settingsTupleFlow,
        editorFlow
    ) { snapshot, editor ->
        SettingsUiState(
            profiles = snapshot.profiles,
            activeProfileId = snapshot.activeProfileId,
            digitMode = snapshot.digitMode,
            themeMode = snapshot.themeMode,
            defaultAreaUnit = snapshot.defaultAreaUnit,
            editorState = editor
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SettingsUiState()
    )

    fun selectProfile(id: String) {
        viewModelScope.launch {
            settingsRepository.setActiveProfileId(id)
        }
    }

    fun openNewProfileEditor() {
        val state = uiState.value
        val active = state.profiles.find { it.id == state.activeProfileId } ?: DefaultProfiles.DEFAULT
        val bangla = state.digitMode == DigitMode.BANGLA
        editorFlow.value = ProfileEditorState(
            profileId = "custom_${System.currentTimeMillis()}",
            isNew = true,
            name = "",
            shotokText = formatEditable(active.shotokSqft, bangla),
            kathaText = formatEditable(active.kathaSqft, bangla),
            bighaText = formatEditable(active.bighaSqft, bangla),
            koraText = formatEditable(active.koraSqft, bangla),
            gondaText = formatEditable(active.gondaSqft, bangla),
            kaniText = formatEditable(active.kaniSqft, bangla)
        )
    }

    fun openEditProfileEditor(profile: UnitProfile) {
        if (profile.isBuiltIn) return
        val bangla = uiState.value.digitMode == DigitMode.BANGLA
        editorFlow.value = ProfileEditorState(
            profileId = profile.id,
            isNew = false,
            name = profile.nameBn,
            shotokText = formatEditable(profile.shotokSqft, bangla),
            kathaText = formatEditable(profile.kathaSqft, bangla),
            bighaText = formatEditable(profile.bighaSqft, bangla),
            koraText = formatEditable(profile.koraSqft, bangla),
            gondaText = formatEditable(profile.gondaSqft, bangla),
            kaniText = formatEditable(profile.kaniSqft, bangla)
        )
    }

    fun closeProfileEditor() {
        editorFlow.value = null
    }

    fun updateEditorName(value: String) {
        editorFlow.value = editorFlow.value?.copy(name = value, nameError = false)
    }

    fun updateEditorShotok(value: String) {
        editorFlow.value = editorFlow.value?.copy(shotokText = value, shotokError = false)
    }

    fun updateEditorKatha(value: String) {
        editorFlow.value = editorFlow.value?.copy(kathaText = value, kathaError = false)
    }

    fun updateEditorBigha(value: String) {
        editorFlow.value = editorFlow.value?.copy(bighaText = value, bighaError = false)
    }

    fun updateEditorKora(value: String) {
        editorFlow.value = editorFlow.value?.copy(koraText = value, koraError = false)
    }

    fun updateEditorGonda(value: String) {
        editorFlow.value = editorFlow.value?.copy(gondaText = value, gondaError = false)
    }

    fun updateEditorKani(value: String) {
        editorFlow.value = editorFlow.value?.copy(kaniText = value, kaniError = false)
    }

    fun saveProfileEditor() {
        val current = editorFlow.value ?: return
        val trimmedName = current.name.trim()
        val shotok = parsePositive(current.shotokText)
        val katha = parsePositive(current.kathaText)
        val bigha = parsePositive(current.bighaText)
        val kora = parsePositive(current.koraText)
        val gonda = parsePositive(current.gondaText)
        val kani = parsePositive(current.kaniText)

        val hasError = trimmedName.isEmpty() ||
            shotok == null || katha == null || bigha == null ||
            kora == null || gonda == null || kani == null

        if (hasError) {
            editorFlow.value = current.copy(
                nameError = trimmedName.isEmpty(),
                shotokError = shotok == null,
                kathaError = katha == null,
                bighaError = bigha == null,
                koraError = kora == null,
                gondaError = gonda == null,
                kaniError = kani == null
            )
            return
        }

        val profile = UnitProfile(
            id = current.profileId,
            nameBn = trimmedName,
            isBuiltIn = false,
            shotokSqft = shotok!!,
            kathaSqft = katha!!,
            bighaSqft = bigha!!,
            koraSqft = kora!!,
            gondaSqft = gonda!!,
            kaniSqft = kani!!
        )
        editorFlow.value = null
        viewModelScope.launch {
            settingsRepository.saveCustomProfile(profile)
            settingsRepository.setActiveProfileId(profile.id)
        }
    }

    fun deleteCustomProfile(id: String) {
        viewModelScope.launch {
            settingsRepository.deleteCustomProfile(id)
        }
    }

    fun setDigitMode(mode: DigitMode) {
        viewModelScope.launch {
            settingsRepository.setDigitMode(mode)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            settingsRepository.setThemeMode(mode)
        }
    }

    fun setDefaultAreaUnit(unitId: String) {
        viewModelScope.launch {
            settingsRepository.setDefaultAreaUnit(unitId)
        }
    }

    fun clearHistory(onCleared: () -> Unit) {
        viewModelScope.launch {
            historyRepository.clearAll()
            onCleared()
        }
    }

    private fun parsePositive(raw: String): Double? {
        val parsed = BanglaDigits.parseDoubleOrNull(raw) ?: return null
        return if (parsed > 0.0) parsed else null
    }

    private fun formatEditable(value: Double, banglaDigits: Boolean): String {
        val raw = String.format(Locale.US, "%.4f", value)
        val trimmed = if (raw.contains('.')) raw.trimEnd('0').trimEnd('.') else raw
        return if (banglaDigits) BanglaDigits.toBangla(trimmed) else trimmed
    }

    private data class SettingsSnapshot(
        val profiles: List<UnitProfile>,
        val activeProfileId: String,
        val digitMode: DigitMode,
        val themeMode: ThemeMode,
        val defaultAreaUnit: String
    )

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                SettingsViewModel(
                    settingsRepository = AppContainer.settingsRepository,
                    historyRepository = AppContainer.historyRepository
                )
            }
        }
    }
}
