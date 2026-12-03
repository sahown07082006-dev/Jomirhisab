package com.rafi.jomi.math

import com.rafi.jomi.data.units.UnitDef
import com.rafi.jomi.data.units.Kind

enum class ScaleInputMode {
    RATIO,
    INCH_TO_FEET
}

enum class ScaleDirection {
    MAP_TO_REAL,
    REAL_TO_MAP
}

data class ScaleUnit(
    val id: String,
    val labelBn: String,
    val factorToBase: Double
) {
    fun toUnitDef(): UnitDef = UnitDef(id = id, labelBn = labelBn, kind = Kind.LENGTH)
}

data class ScaleLengthOutput(
    val unit: ScaleUnit,
    val value: Double
)

/**
 * Pure Kotlin map-scale math for linear and area conversions.
 */
object ScaleMath {

    private const val CM_TO_FT = 0.0328083990
    private const val MM_TO_FT = 0.00328083990
    private const val INCH_TO_FT = 1.0 / 12.0

    val mapLengthUnits: List<ScaleUnit> = listOf(
        ScaleUnit("in", "ইঞ্চি", INCH_TO_FT),
        ScaleUnit("cm", "সেমি", CM_TO_FT),
        ScaleUnit("mm", "মিমি", MM_TO_FT)
    )

    val realLengthUnits: List<ScaleUnit> = listOf(
        ScaleUnit("ft", "ফুট", 1.0),
        ScaleUnit("yd", "গজ", 3.0),
        ScaleUnit("m", "মিটার", 3.28083990)
    )

    val mapAreaUnits: List<ScaleUnit> = listOf(
        ScaleUnit("sqin", "বর্গইঞ্চি", INCH_TO_FT * INCH_TO_FT),
        ScaleUnit("sqcm", "বর্গসেমি", CM_TO_FT * CM_TO_FT),
        ScaleUnit("sqmm", "বর্গমিমি", MM_TO_FT * MM_TO_FT)
    )

    /**
     * Resolves the linear scale denominator N (1 : N) from the selected [mode] and [inputValue].
     * For [ScaleInputMode.INCH_TO_FEET], "1 inch = X feet" corresponds to N = X * 12.
     */
    fun resolveScaleN(mode: ScaleInputMode, inputValue: Double): Double? {
        if (!inputValue.isFinite() || inputValue <= 0.0) return null
        return when (mode) {
            ScaleInputMode.RATIO -> inputValue
            ScaleInputMode.INCH_TO_FEET -> inputValue * 12.0
        }
    }

    /**
     * Converts a map length in [mapUnitId] to real lengths (ft, yd, m):
     * real_ft = (mapValue * feetPerMapUnit) * N
     */
    fun mapToRealLength(
        mapValue: Double,
        mapUnitId: String,
        scaleN: Double
    ): List<ScaleLengthOutput>? {
        if (!isValidPositive(mapValue) || !isValidPositive(scaleN)) return null
        val unit = mapLengthUnits.firstOrNull { it.id == mapUnitId } ?: return null
        val realFt = mapValue * unit.factorToBase * scaleN
        return realLengthUnits.map { target ->
            ScaleLengthOutput(unit = target, value = realFt / target.factorToBase)
        }
    }

    /**
     * Converts a real length in [realUnitId] to map lengths (in, cm, mm):
     * map_ft = (realValue * feetPerRealUnit) / N
     */
    fun realToMapLength(
        realValue: Double,
        realUnitId: String,
        scaleN: Double
    ): List<ScaleLengthOutput>? {
        if (!isValidPositive(realValue) || !isValidPositive(scaleN)) return null
        val unit = realLengthUnits.firstOrNull { it.id == realUnitId } ?: return null
        val mapFt = (realValue * unit.factorToBase) / scaleN
        return mapLengthUnits.map { target ->
            ScaleLengthOutput(unit = target, value = mapFt / target.factorToBase)
        }
    }

    /**
     * Converts a map area in [mapAreaUnitId] to real area in square feet.
     * Formula: area scales by the SQUARE of the linear scale factor:
     * real_sqft = (mapAreaValue * sqftPerMapAreaUnit) * N^2
     */
    fun mapAreaToRealSqft(
        mapAreaValue: Double,
        mapAreaUnitId: String,
        scaleN: Double
    ): Double? {
        if (!isValidPositive(mapAreaValue) || !isValidPositive(scaleN)) return null
        val unit = mapAreaUnits.firstOrNull { it.id == mapAreaUnitId } ?: return null
        val mapSqft = mapAreaValue * unit.factorToBase
        return mapSqft * scaleN * scaleN
    }

    private fun isValidPositive(value: Double): Boolean {
        return value.isFinite() && value > 0.0
    }
}
