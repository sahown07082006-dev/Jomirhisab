package com.rafi.jomi.ui.screens.price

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
import com.rafi.jomi.data.units.UnitEngine
import com.rafi.jomi.data.units.UnitProfile
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.stateIn

enum class PriceMode {
    TOTAL_PRICE,
    UNIT_PRICE
}

data class PriceUiState(
    val mode: PriceMode = PriceMode.TOTAL_PRICE,
    val areaText: String = "",
    val areaUnitId: String = "shotok",
    val amountText: String = "",
    val priceUnitId: String = "shotok",
    val areaError: Boolean = false,
    val amountError: Boolean = false,
    val activeProfile: UnitProfile = DefaultProfiles.DEFAULT,
    val banglaDigits: Boolean = true,
    val resultAmount: Double? = null,
    val formattedResult: String = NumberFormat.EM_DASH
)

@OptIn(FlowPreview::class)
class PriceViewModel(
    private val savedStateHandle: SavedStateHandle,
    settingsRepository: SettingsRepository
) : ViewModel() {

    private val modeFlow = MutableStateFlow(
        savedStateHandle.get<String>(KEY_MODE)?.let { runCatching { PriceMode.valueOf(it) }.getOrNull() }
            ?: PriceMode.TOTAL_PRICE
    )
    private val areaTextFlow = MutableStateFlow(savedStateHandle.get<String>(KEY_AREA) ?: "")
    private val areaUnitFlow = MutableStateFlow(savedStateHandle.get<String>(KEY_AREA_UNIT) ?: DEFAULT_UNIT)
    private val amountTextFlow = MutableStateFlow(savedStateHandle.get<String>(KEY_AMOUNT) ?: "")
    private val priceUnitFlow = MutableStateFlow(savedStateHandle.get<String>(KEY_PRICE_UNIT) ?: DEFAULT_UNIT)

    private val debouncedInputsFlow = combine(
        areaTextFlow,
        amountTextFlow
    ) { area, amount -> area to amount }.debounce(150L)

    private val inputsFlow = combine(
        modeFlow,
        areaTextFlow,
        areaUnitFlow,
        amountTextFlow,
        priceUnitFlow
    ) { mode, rawArea, areaUnit, rawAmount, priceUnit ->
        RawInputs(mode, rawArea, areaUnit, rawAmount, priceUnit)
    }

    val uiState: StateFlow<PriceUiState> = combine(
        inputsFlow,
        debouncedInputsFlow,
        settingsRepository.activeProfile,
        settingsRepository.digitMode
    ) { raw, (debArea, debAmount), activeProfile, digitMode ->
        val banglaDigits = digitMode == DigitMode.BANGLA

        val areaVal = parsePositiveOrNull(debArea)
        val amountVal = parseNonNegativeOrNull(debAmount)

        val areaError = debArea.isNotBlank() && areaVal == null
        val amountError = debAmount.isNotBlank() && amountVal == null

        val resultAmount = if (areaVal != null && amountVal != null) {
            val areaInPriceUnit = UnitEngine.convert(
                value = areaVal,
                from = raw.areaUnitId,
                to = raw.priceUnitId,
                profile = activeProfile
            )
            when (raw.mode) {
                PriceMode.TOTAL_PRICE -> areaInPriceUnit * amountVal
                PriceMode.UNIT_PRICE -> {
                    if (areaInPriceUnit > 0.0) amountVal / areaInPriceUnit else null
                }
            }
        } else {
            null
        }

        val formattedResult = resultAmount?.let {
            NumberFormat.formatMoney(value = it, banglaDigits = banglaDigits, includeCurrency = true)
        } ?: NumberFormat.EM_DASH

        PriceUiState(
            mode = raw.mode,
            areaText = raw.rawArea,
            areaUnitId = raw.areaUnitId,
            amountText = raw.rawAmount,
            priceUnitId = raw.priceUnitId,
            areaError = areaError,
            amountError = amountError,
            activeProfile = activeProfile,
            banglaDigits = banglaDigits,
            resultAmount = resultAmount,
            formattedResult = formattedResult
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = PriceUiState()
    )

    fun selectMode(mode: PriceMode) {
        savedStateHandle[KEY_MODE] = mode.name
        modeFlow.value = mode
    }

    fun onAreaChange(value: String) {
        savedStateHandle[KEY_AREA] = value
        areaTextFlow.value = value
    }

    fun selectAreaUnit(unitId: String) {
        savedStateHandle[KEY_AREA_UNIT] = unitId
        areaUnitFlow.value = unitId
    }

    fun onAmountChange(value: String) {
        savedStateHandle[KEY_AMOUNT] = value
        amountTextFlow.value = value
    }

    fun selectPriceUnit(unitId: String) {
        savedStateHandle[KEY_PRICE_UNIT] = unitId
        priceUnitFlow.value = unitId
    }

    private fun parsePositiveOrNull(text: String): Double? {
        if (text.isBlank()) return null
        val parsed = BanglaDigits.parseDoubleOrNull(text) ?: return null
        return if (parsed > 0.0) parsed else null
    }

    private fun parseNonNegativeOrNull(text: String): Double? {
        if (text.isBlank()) return null
        val parsed = BanglaDigits.parseDoubleOrNull(text) ?: return null
        return if (parsed >= 0.0) parsed else null
    }

    private data class RawInputs(
        val mode: PriceMode,
        val rawArea: String,
        val areaUnitId: String,
        val rawAmount: String,
        val priceUnitId: String
    )

    companion object {
        private const val KEY_MODE = "price_mode"
        private const val KEY_AREA = "price_area"
        private const val KEY_AREA_UNIT = "price_area_unit"
        private const val KEY_AMOUNT = "price_amount"
        private const val KEY_PRICE_UNIT = "price_unit"
        private const val DEFAULT_UNIT = "shotok"

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                PriceViewModel(
                    savedStateHandle = createSavedStateHandle(),
                    settingsRepository = AppContainer.settingsRepository
                )
            }
        }
    }
}
