package com.rafi.jomi.ui.screens.length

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
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.stateIn

data class LengthResultItem(
    val unit: UnitDef,
    val formattedValue: String
)

data class LengthUiState(
    val inputText: String = "",
    val selectedUnitId: String = "ft",
    val banglaDigits: Boolean = true,
    val isInputError: Boolean = false,
    val results: List<LengthResultItem> = emptyList()
)

@OptIn(FlowPreview::class)
class LengthViewModel(
    private val savedStateHandle: SavedStateHandle,
    settingsRepository: SettingsRepository
) : ViewModel() {

    private val inputTextFlow = MutableStateFlow(savedStateHandle.get<String>(KEY_INPUT) ?: "")
    private val selectedUnitFlow = MutableStateFlow(savedStateHandle.get<String>(KEY_UNIT) ?: DEFAULT_UNIT)

    private val debouncedInputFlow = inputTextFlow.debounce(150L)

    val uiState: StateFlow<LengthUiState> = combine(
        inputTextFlow,
        debouncedInputFlow,
        selectedUnitFlow,
        settingsRepository.digitMode
    ) { rawInput, debouncedInput, selectedUnitId, digitMode ->
        val banglaDigits = digitMode == DigitMode.BANGLA

        val parsed = if (debouncedInput.isBlank()) {
            null
        } else {
            BanglaDigits.parseDoubleOrNull(debouncedInput)
        }
        val isError = debouncedInput.isNotBlank() && (parsed == null || parsed < 0.0)

        val convertedMap = if (parsed != null && parsed >= 0.0) {
            UnitEngine.convertAll(parsed, selectedUnitId, DefaultProfiles.DEFAULT)
        } else {
            emptyMap()
        }

        val resultItems = UnitEngine.lengthUnits
            .filter { it.id != selectedUnitId }
            .map { unit ->
                val formatted = convertedMap[unit.id]?.let { value ->
                    NumberFormat.formatResult(value = value, banglaDigits = banglaDigits)
                } ?: NumberFormat.EM_DASH
                LengthResultItem(unit = unit, formattedValue = formatted)
            }

        LengthUiState(
            inputText = rawInput,
            selectedUnitId = selectedUnitId,
            banglaDigits = banglaDigits,
            isInputError = isError,
            results = resultItems
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = LengthUiState()
    )

    fun onInputChange(newText: String) {
        savedStateHandle[KEY_INPUT] = newText
        inputTextFlow.value = newText
    }

    fun selectUnit(unitId: String) {
        savedStateHandle[KEY_UNIT] = unitId
        selectedUnitFlow.value = unitId
    }

    companion object {
        private const val KEY_INPUT = "length_input"
        private const val KEY_UNIT = "length_unit"
        private const val DEFAULT_UNIT = "ft"

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                LengthViewModel(
                    savedStateHandle = createSavedStateHandle(),
                    settingsRepository = AppContainer.settingsRepository
                )
            }
        }
    }
}
