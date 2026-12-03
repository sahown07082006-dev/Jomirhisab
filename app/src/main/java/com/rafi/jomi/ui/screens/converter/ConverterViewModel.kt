package com.rafi.jomi.ui.screens.converter

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.rafi.jomi.AppContainer
import com.rafi.jomi.core.BanglaDigits
import com.rafi.jomi.core.NumberFormat
import com.rafi.jomi.data.settings.DigitMode
import com.rafi.jomi.data.settings.SettingsRepository
import com.rafi.jomi.data.units.DefaultProfiles
import com.rafi.jomi.data.units.UnitDef
import com.rafi.jomi.data.units.UnitEngine
import com.rafi.jomi.data.units.UnitProfile
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ConverterResultItem(
    val unit: UnitDef,
    val formattedValue: String
)

data class ConverterUiState(
    val inputText: String = "",
    val selectedUnitId: String = "katha",
    val activeProfile: UnitProfile = DefaultProfiles.DEFAULT,
    val allProfiles: List<UnitProfile> = DefaultProfiles.ALL,
    val banglaDigits: Boolean = true,
    val isInputError: Boolean = false,
    val results: List<ConverterResultItem> = emptyList()
)

@OptIn(FlowPreview::class)
class ConverterViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val inputTextFlow = MutableStateFlow(savedStateHandle.get<String>(KEY_INPUT) ?: "")
    private val selectedUnitFlow = MutableStateFlow(savedStateHandle.get<String>(KEY_UNIT) ?: DEFAULT_UNIT)

    private val debouncedInputFlow = inputTextFlow.debounce(150L)

    val uiState: StateFlow<ConverterUiState> = combine(
        inputTextFlow,
        debouncedInputFlow,
        selectedUnitFlow,
        settingsRepository.activeProfile,
        settingsRepository.allProfiles,
        settingsRepository.digitMode
    ) { values ->
        val rawInput = values[0] as String
        val debouncedInput = values[1] as String
        val selectedUnitId = values[2] as String
        val activeProfile = values[3] as UnitProfile
        @Suppress("UNCHECKED_CAST")
        val allProfiles = values[4] as List<UnitProfile>
        val digitMode = values[5] as DigitMode
        val banglaDigits = digitMode == DigitMode.BANGLA

        val parsed = if (debouncedInput.isBlank()) {
            null
        } else {
            BanglaDigits.parseDoubleOrNull(debouncedInput)
        }
        val isError = debouncedInput.isNotBlank() && (parsed == null || parsed < 0.0)

        val convertedMap = if (parsed != null && parsed >= 0.0) {
            UnitEngine.convertAll(parsed, selectedUnitId, activeProfile)
        } else {
            emptyMap()
        }

        val resultItems = UnitEngine.landUnits
            .filter { it.id != selectedUnitId }
            .map { unit ->
                val formatted = convertedMap[unit.id]?.let { value ->
                    NumberFormat.formatResult(value = value, banglaDigits = banglaDigits)
                } ?: NumberFormat.EM_DASH
                ConverterResultItem(unit = unit, formattedValue = formatted)
            }

        ConverterUiState(
            inputText = rawInput,
            selectedUnitId = selectedUnitId,
            activeProfile = activeProfile,
            allProfiles = allProfiles,
            banglaDigits = banglaDigits,
            isInputError = isError,
            results = resultItems
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = ConverterUiState()
    )

    fun onInputChange(newText: String) {
        savedStateHandle[KEY_INPUT] = newText
        inputTextFlow.value = newText
    }

    fun selectUnit(unitId: String) {
        savedStateHandle[KEY_UNIT] = unitId
        selectedUnitFlow.value = unitId
    }

    fun selectProfile(profileId: String) {
        viewModelScope.launch {
            settingsRepository.setActiveProfileId(profileId)
        }
    }

    companion object {
        private const val KEY_INPUT = "converter_input"
        private const val KEY_UNIT = "converter_unit"
        private const val DEFAULT_UNIT = "katha"

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                ConverterViewModel(
                    savedStateHandle = createSavedStateHandle(),
                    settingsRepository = AppContainer.settingsRepository
                )
            }
        }
    }
}
