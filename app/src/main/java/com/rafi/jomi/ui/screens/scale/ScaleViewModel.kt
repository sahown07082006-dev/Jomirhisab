package com.rafi.jomi.ui.screens.scale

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
import com.rafi.jomi.math.ScaleDirection
import com.rafi.jomi.math.ScaleInputMode
import com.rafi.jomi.math.ScaleMath
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.stateIn

data class ScaleLengthResultItem(
    val id: String,
    val labelBn: String,
    val formattedValue: String
)

data class ScaleAreaResultItem(
    val unit: UnitDef,
    val formattedValue: String
)

data class ScaleUiState(
    val scaleMode: ScaleInputMode = ScaleInputMode.INCH_TO_FEET,
    val scaleValueText: String = "",
    val scaleValueError: Boolean = false,
    val resolvedScaleN: Double? = null,
    val direction: ScaleDirection = ScaleDirection.MAP_TO_REAL,
    val lengthText: String = "",
    val lengthError: Boolean = false,
    val mapLengthUnitId: String = "in",
    val realLengthUnitId: String = "ft",
    val lengthResults: List<ScaleLengthResultItem> = emptyList(),
    val mapAreaText: String = "",
    val mapAreaError: Boolean = false,
    val mapAreaUnitId: String = "sqin",
    val realAreaSqft: Double? = null,
    val formattedRealSqft: String = NumberFormat.EM_DASH,
    val areaResults: List<ScaleAreaResultItem> = emptyList(),
    val activeProfile: UnitProfile = DefaultProfiles.DEFAULT,
    val banglaDigits: Boolean = true,
    val canSave: Boolean = false
)

@OptIn(FlowPreview::class)
class ScaleViewModel(
    private val savedStateHandle: SavedStateHandle,
    settingsRepository: SettingsRepository
) : ViewModel() {

    private val scaleModeFlow = MutableStateFlow(
        savedStateHandle.get<String>(KEY_SCALE_MODE)
            ?.let { runCatching { ScaleInputMode.valueOf(it) }.getOrNull() }
            ?: ScaleInputMode.INCH_TO_FEET
    )
    private val scaleValueFlow = MutableStateFlow(savedStateHandle.get<String>(KEY_SCALE_VALUE) ?: "")
    private val directionFlow = MutableStateFlow(
        savedStateHandle.get<String>(KEY_DIRECTION)
            ?.let { runCatching { ScaleDirection.valueOf(it) }.getOrNull() }
            ?: ScaleDirection.MAP_TO_REAL
    )
    private val lengthTextFlow = MutableStateFlow(savedStateHandle.get<String>(KEY_LENGTH) ?: "")
    private val mapLengthUnitFlow = MutableStateFlow(savedStateHandle.get<String>(KEY_MAP_LEN_UNIT) ?: "in")
    private val realLengthUnitFlow = MutableStateFlow(savedStateHandle.get<String>(KEY_REAL_LEN_UNIT) ?: "ft")
    private val mapAreaTextFlow = MutableStateFlow(savedStateHandle.get<String>(KEY_MAP_AREA) ?: "")
    private val mapAreaUnitFlow = MutableStateFlow(savedStateHandle.get<String>(KEY_MAP_AREA_UNIT) ?: "sqin")

    private val debouncedTextFlow = combine(
        scaleValueFlow,
        lengthTextFlow,
        mapAreaTextFlow
    ) { scale, len, area -> Triple(scale, len, area) }.debounce(150L)

    private val rawOptionsFlow = combine(
        scaleModeFlow,
        directionFlow,
        mapLengthUnitFlow,
        realLengthUnitFlow,
        mapAreaUnitFlow
    ) { mode, dir, mapUnit, realUnit, areaUnit ->
        OptionsSnapshot(mode, dir, mapUnit, realUnit, areaUnit)
    }

    private val rawTextFlow = combine(
        scaleValueFlow,
        lengthTextFlow,
        mapAreaTextFlow
    ) { scale, len, area -> Triple(scale, len, area) }

    val uiState: StateFlow<ScaleUiState> = combine(
        rawOptionsFlow,
        rawTextFlow,
        debouncedTextFlow,
        settingsRepository.activeProfile,
        settingsRepository.digitMode
    ) { options, rawTexts, debTexts, activeProfile, digitMode ->
        val banglaDigits = digitMode == DigitMode.BANGLA
        val (rawScale, rawLen, rawArea) = rawTexts
        val (debScale, debLen, debArea) = debTexts

        val scaleInputVal = parsePositiveOrNull(debScale)
        val scaleValueError = debScale.isNotBlank() && scaleInputVal == null
        val scaleN = scaleInputVal?.let { ScaleMath.resolveScaleN(options.scaleMode, it) }

        val lengthVal = parsePositiveOrNull(debLen)
        val lengthError = debLen.isNotBlank() && lengthVal == null

        val lengthOutputs = if (scaleN != null && lengthVal != null) {
            when (options.direction) {
                ScaleDirection.MAP_TO_REAL -> ScaleMath.mapToRealLength(
                    mapValue = lengthVal,
                    mapUnitId = options.mapLengthUnitId,
                    scaleN = scaleN
                )
                ScaleDirection.REAL_TO_MAP -> ScaleMath.realToMapLength(
                    realValue = lengthVal,
                    realUnitId = options.realLengthUnitId,
                    scaleN = scaleN
                )
            }
        } else {
            null
        }

        val targetLengthUnits = when (options.direction) {
            ScaleDirection.MAP_TO_REAL -> ScaleMath.realLengthUnits
            ScaleDirection.REAL_TO_MAP -> ScaleMath.mapLengthUnits
        }

        val lengthResults = targetLengthUnits.map { target ->
            val match = lengthOutputs?.firstOrNull { it.unit.id == target.id }
            val formatted = match?.let {
                NumberFormat.formatResult(value = it.value, banglaDigits = banglaDigits)
            } ?: NumberFormat.EM_DASH
            ScaleLengthResultItem(
                id = target.id,
                labelBn = target.labelBn,
                formattedValue = formatted
            )
        }

        val mapAreaVal = parsePositiveOrNull(debArea)
        val mapAreaError = debArea.isNotBlank() && mapAreaVal == null
        val realAreaSqft = if (scaleN != null && mapAreaVal != null) {
            ScaleMath.mapAreaToRealSqft(
                mapAreaValue = mapAreaVal,
                mapAreaUnitId = options.mapAreaUnitId,
                scaleN = scaleN
            )
        } else {
            null
        }

        val formattedRealSqft = realAreaSqft?.let {
            NumberFormat.formatResult(value = it, banglaDigits = banglaDigits)
        } ?: NumberFormat.EM_DASH

        val convertedAreaMap = if (realAreaSqft != null) {
            UnitEngine.convertAll(realAreaSqft, "sqft", activeProfile)
        } else {
            emptyMap()
        }

        val areaResults = UnitEngine.landUnits.map { unit ->
            val formatted = convertedAreaMap[unit.id]?.let { value ->
                NumberFormat.formatResult(value = value, banglaDigits = banglaDigits)
            } ?: NumberFormat.EM_DASH
            ScaleAreaResultItem(unit = unit, formattedValue = formatted)
        }

        ScaleUiState(
            scaleMode = options.scaleMode,
            scaleValueText = rawScale,
            scaleValueError = scaleValueError,
            resolvedScaleN = scaleN,
            direction = options.direction,
            lengthText = rawLen,
            lengthError = lengthError,
            mapLengthUnitId = options.mapLengthUnitId,
            realLengthUnitId = options.realLengthUnitId,
            lengthResults = lengthResults,
            mapAreaText = rawArea,
            mapAreaError = mapAreaError,
            mapAreaUnitId = options.mapAreaUnitId,
            realAreaSqft = realAreaSqft,
            formattedRealSqft = formattedRealSqft,
            areaResults = areaResults,
            activeProfile = activeProfile,
            banglaDigits = banglaDigits,
            canSave = scaleN != null && (lengthVal != null || realAreaSqft != null)
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = ScaleUiState()
    )

    fun selectScaleMode(mode: ScaleInputMode) {
        savedStateHandle[KEY_SCALE_MODE] = mode.name
        scaleModeFlow.value = mode
    }

    fun onScaleValueChange(value: String) {
        savedStateHandle[KEY_SCALE_VALUE] = value
        scaleValueFlow.value = value
    }

    fun selectDirection(direction: ScaleDirection) {
        savedStateHandle[KEY_DIRECTION] = direction.name
        directionFlow.value = direction
    }

    fun onLengthChange(value: String) {
        savedStateHandle[KEY_LENGTH] = value
        lengthTextFlow.value = value
    }

    fun selectLengthUnit(unitId: String) {
        when (directionFlow.value) {
            ScaleDirection.MAP_TO_REAL -> {
                savedStateHandle[KEY_MAP_LEN_UNIT] = unitId
                mapLengthUnitFlow.value = unitId
            }
            ScaleDirection.REAL_TO_MAP -> {
                savedStateHandle[KEY_REAL_LEN_UNIT] = unitId
                realLengthUnitFlow.value = unitId
            }
        }
    }

    fun onMapAreaChange(value: String) {
        savedStateHandle[KEY_MAP_AREA] = value
        mapAreaTextFlow.value = value
    }

    fun selectMapAreaUnit(unitId: String) {
        savedStateHandle[KEY_MAP_AREA_UNIT] = unitId
        mapAreaUnitFlow.value = unitId
    }

    private fun parsePositiveOrNull(text: String): Double? {
        if (text.isBlank()) return null
        val parsed = BanglaDigits.parseDoubleOrNull(text) ?: return null
        return if (parsed > 0.0) parsed else null
    }

    private data class OptionsSnapshot(
        val scaleMode: ScaleInputMode,
        val direction: ScaleDirection,
        val mapLengthUnitId: String,
        val realLengthUnitId: String,
        val mapAreaUnitId: String
    )

    companion object {
        private const val KEY_SCALE_MODE = "scale_mode"
        private const val KEY_SCALE_VALUE = "scale_value"
        private const val KEY_DIRECTION = "scale_direction"
        private const val KEY_LENGTH = "scale_length"
        private const val KEY_MAP_LEN_UNIT = "scale_map_len_unit"
        private const val KEY_REAL_LEN_UNIT = "scale_real_len_unit"
        private const val KEY_MAP_AREA = "scale_map_area"
        private const val KEY_MAP_AREA_UNIT = "scale_map_area_unit"

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                ScaleViewModel(
                    savedStateHandle = createSavedStateHandle(),
                    settingsRepository = AppContainer.settingsRepository
                )
            }
        }
    }
}
