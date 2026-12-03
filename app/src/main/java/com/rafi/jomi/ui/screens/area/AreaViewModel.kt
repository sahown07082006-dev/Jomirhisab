package com.rafi.jomi.ui.screens.area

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
import com.rafi.jomi.math.AreaError
import com.rafi.jomi.math.AreaMath
import com.rafi.jomi.math.AreaResult
import com.rafi.jomi.math.AreaShape
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.stateIn

data class AreaUnitResult(
    val unit: UnitDef,
    val formattedValue: String
)

data class AreaFields(
    val f1: String = "",
    val f2: String = "",
    val f3: String = "",
    val f4: String = "",
    val f5: String = ""
)

data class AreaFieldErrors(
    val f1: Boolean = false,
    val f2: Boolean = false,
    val f3: Boolean = false,
    val f4: Boolean = false,
    val f5: Boolean = false
)

data class AreaUiState(
    val shape: AreaShape = AreaShape.RECTANGLE,
    val lengthUnitId: String = "ft",
    val hasDiagonal: Boolean = true,
    val fields: AreaFields = AreaFields(),
    val fieldErrors: AreaFieldErrors = AreaFieldErrors(),
    val activeProfile: UnitProfile = DefaultProfiles.DEFAULT,
    val banglaDigits: Boolean = true,
    val areaSqft: Double? = null,
    val formattedSqft: String = NumberFormat.EM_DASH,
    val isApproximate: Boolean = false,
    val isInvalidTriangle: Boolean = false,
    val sketchSpec: SketchSpec? = null,
    val unitResults: List<AreaUnitResult> = emptyList()
)

@OptIn(FlowPreview::class)
class AreaViewModel(
    private val savedStateHandle: SavedStateHandle,
    settingsRepository: SettingsRepository
) : ViewModel() {

    private val shapeFlow = MutableStateFlow(
        savedStateHandle.get<String>(KEY_SHAPE)?.let { runCatching { AreaShape.valueOf(it) }.getOrNull() }
            ?: AreaShape.RECTANGLE
    )
    private val lengthUnitFlow = MutableStateFlow(savedStateHandle.get<String>(KEY_UNIT) ?: DEFAULT_UNIT)
    private val hasDiagonalFlow = MutableStateFlow(savedStateHandle.get<Boolean>(KEY_DIAGONAL) ?: true)
    private val fieldsFlow = MutableStateFlow(
        AreaFields(
            f1 = savedStateHandle.get<String>(KEY_F1) ?: "",
            f2 = savedStateHandle.get<String>(KEY_F2) ?: "",
            f3 = savedStateHandle.get<String>(KEY_F3) ?: "",
            f4 = savedStateHandle.get<String>(KEY_F4) ?: "",
            f5 = savedStateHandle.get<String>(KEY_F5) ?: ""
        )
    )

    private val debouncedFieldsFlow = fieldsFlow.debounce(150L)

    private val inputsFlow = combine(
        shapeFlow,
        lengthUnitFlow,
        hasDiagonalFlow,
        fieldsFlow,
        debouncedFieldsFlow
    ) { shape, unitId, hasDiagonal, rawFields, debouncedFields ->
        InputSnapshot(shape, unitId, hasDiagonal, rawFields, debouncedFields)
    }

    val uiState: StateFlow<AreaUiState> = combine(
        inputsFlow,
        settingsRepository.activeProfile,
        settingsRepository.digitMode
    ) { snapshot, activeProfile, digitMode ->
        val banglaDigits = digitMode == DigitMode.BANGLA
        val shape = snapshot.shape
        val unitId = snapshot.lengthUnitId
        val hasDiagonal = snapshot.hasDiagonal
        val debounced = snapshot.debouncedFields

        val p1 = parsePositiveOrNull(debounced.f1)
        val p2 = parsePositiveOrNull(debounced.f2)
        val p3 = parsePositiveOrNull(debounced.f3)
        val p4 = parsePositiveOrNull(debounced.f4)
        val p5 = parsePositiveOrNull(debounced.f5)

        val fieldErrors = AreaFieldErrors(
            f1 = debounced.f1.isNotBlank() && p1 == null,
            f2 = debounced.f2.isNotBlank() && p2 == null,
            f3 = debounced.f3.isNotBlank() && p3 == null,
            f4 = debounced.f4.isNotBlank() && p4 == null,
            f5 = debounced.f5.isNotBlank() && p5 == null
        )

        val areaResult = computeArea(
            shape = shape,
            unitId = unitId,
            hasDiagonal = hasDiagonal,
            p1 = p1,
            p2 = p2,
            p3 = p3,
            p4 = p4,
            p5 = p5
        )

        val success = areaResult as? AreaResult.Success
        val sqft = success?.sqft
        val isInvalidTriangle = (areaResult as? AreaResult.Error)?.error == AreaError.INVALID_TRIANGLE
        val isApproximate = success?.isApproximate == true

        val formattedSqft = sqft?.let {
            NumberFormat.formatResult(value = it, banglaDigits = banglaDigits)
        } ?: NumberFormat.EM_DASH

        val convertedMap = if (sqft != null) {
            UnitEngine.convertAll(sqft, "sqft", activeProfile)
        } else {
            emptyMap()
        }

        val unitResults = UnitEngine.landUnits.map { unit ->
            val formatted = convertedMap[unit.id]?.let { value ->
                NumberFormat.formatResult(value = value, banglaDigits = banglaDigits)
            } ?: NumberFormat.EM_DASH
            AreaUnitResult(unit = unit, formattedValue = formatted)
        }

        val unitLabel = UnitEngine.findUnit(unitId)?.labelBn.orEmpty()
        val sketchSpec = if (success != null) {
            buildSketchSpec(
                shape = shape,
                hasDiagonal = hasDiagonal,
                unitLabel = unitLabel,
                p1 = p1,
                p2 = p2,
                p3 = p3,
                p4 = p4,
                p5 = p5
            )
        } else {
            null
        }

        AreaUiState(
            shape = shape,
            lengthUnitId = unitId,
            hasDiagonal = hasDiagonal,
            fields = snapshot.rawFields,
            fieldErrors = fieldErrors,
            activeProfile = activeProfile,
            banglaDigits = banglaDigits,
            areaSqft = sqft,
            formattedSqft = formattedSqft,
            isApproximate = isApproximate,
            isInvalidTriangle = isInvalidTriangle,
            sketchSpec = sketchSpec,
            unitResults = unitResults
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = AreaUiState()
    )

    fun selectShape(shape: AreaShape) {
        savedStateHandle[KEY_SHAPE] = shape.name
        shapeFlow.value = shape
    }

    fun selectLengthUnit(unitId: String) {
        savedStateHandle[KEY_UNIT] = unitId
        lengthUnitFlow.value = unitId
    }

    fun setHasDiagonal(enabled: Boolean) {
        savedStateHandle[KEY_DIAGONAL] = enabled
        hasDiagonalFlow.value = enabled
    }

    fun onFieldChange(index: Int, value: String) {
        val current = fieldsFlow.value
        val updated = when (index) {
            1 -> {
                savedStateHandle[KEY_F1] = value
                current.copy(f1 = value)
            }
            2 -> {
                savedStateHandle[KEY_F2] = value
                current.copy(f2 = value)
            }
            3 -> {
                savedStateHandle[KEY_F3] = value
                current.copy(f3 = value)
            }
            4 -> {
                savedStateHandle[KEY_F4] = value
                current.copy(f4 = value)
            }
            5 -> {
                savedStateHandle[KEY_F5] = value
                current.copy(f5 = value)
            }
            else -> current
        }
        fieldsFlow.value = updated
    }

    private fun parsePositiveOrNull(text: String): Double? {
        if (text.isBlank()) return null
        val parsed = BanglaDigits.parseDoubleOrNull(text) ?: return null
        return if (parsed > 0.0) parsed else null
    }

    private fun toFeet(value: Double, unitId: String): Double {
        return UnitEngine.toBase(value, unitId, DefaultProfiles.DEFAULT)
    }

    private fun buildSketchSpec(
        shape: AreaShape,
        hasDiagonal: Boolean,
        unitLabel: String,
        p1: Double?,
        p2: Double?,
        p3: Double?,
        p4: Double?,
        p5: Double?
    ): SketchSpec? {
        return when (shape) {
            AreaShape.TRIANGLE_3_SIDES -> {
                if (p1 != null && p2 != null && p3 != null) {
                    SketchSpec.Triangle(a = p1, b = p2, c = p3, unitLabel = unitLabel)
                } else {
                    null
                }
            }
            AreaShape.QUADRILATERAL -> {
                if (hasDiagonal && p1 != null && p2 != null && p3 != null && p4 != null && p5 != null) {
                    SketchSpec.Quadrilateral(
                        a = p1,
                        b = p2,
                        c = p3,
                        d = p4,
                        p = p5,
                        unitLabel = unitLabel
                    )
                } else {
                    null
                }
            }
            else -> null
        }
    }

    private fun computeArea(
        shape: AreaShape,
        unitId: String,
        hasDiagonal: Boolean,
        p1: Double?,
        p2: Double?,
        p3: Double?,
        p4: Double?,
        p5: Double?
    ): AreaResult? {
        return when (shape) {
            AreaShape.RECTANGLE -> {
                if (p1 == null || p2 == null) return null
                AreaMath.rectangle(toFeet(p1, unitId), toFeet(p2, unitId))
            }
            AreaShape.TRIANGLE_BH -> {
                if (p1 == null || p2 == null) return null
                AreaMath.triangleBaseHeight(toFeet(p1, unitId), toFeet(p2, unitId))
            }
            AreaShape.TRIANGLE_3_SIDES -> {
                if (p1 == null || p2 == null || p3 == null) return null
                AreaMath.triangleThreeSides(
                    toFeet(p1, unitId),
                    toFeet(p2, unitId),
                    toFeet(p3, unitId)
                )
            }
            AreaShape.TRAPEZOID -> {
                if (p1 == null || p2 == null || p3 == null) return null
                AreaMath.trapezoid(
                    toFeet(p1, unitId),
                    toFeet(p2, unitId),
                    toFeet(p3, unitId)
                )
            }
            AreaShape.QUADRILATERAL -> {
                if (p1 == null || p2 == null || p3 == null || p4 == null) return null
                if (hasDiagonal) {
                    if (p5 == null) return null
                    AreaMath.quadrilateralWithDiagonal(
                        toFeet(p1, unitId),
                        toFeet(p2, unitId),
                        toFeet(p3, unitId),
                        toFeet(p4, unitId),
                        toFeet(p5, unitId)
                    )
                } else {
                    AreaMath.quadrilateralApprox(
                        toFeet(p1, unitId),
                        toFeet(p2, unitId),
                        toFeet(p3, unitId),
                        toFeet(p4, unitId)
                    )
                }
            }
            AreaShape.CIRCLE -> {
                if (p1 == null) return null
                AreaMath.circle(toFeet(p1, unitId))
            }
        }
    }

    private data class InputSnapshot(
        val shape: AreaShape,
        val lengthUnitId: String,
        val hasDiagonal: Boolean,
        val rawFields: AreaFields,
        val debouncedFields: AreaFields
    )

    companion object {
        private const val KEY_SHAPE = "area_shape"
        private const val KEY_UNIT = "area_length_unit"
        private const val KEY_DIAGONAL = "area_has_diagonal"
        private const val KEY_F1 = "area_f1"
        private const val KEY_F2 = "area_f2"
        private const val KEY_F3 = "area_f3"
        private const val KEY_F4 = "area_f4"
        private const val KEY_F5 = "area_f5"
        private const val DEFAULT_UNIT = "ft"

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                AreaViewModel(
                    savedStateHandle = createSavedStateHandle(),
                    settingsRepository = AppContainer.settingsRepository
                )
            }
        }
    }
}
