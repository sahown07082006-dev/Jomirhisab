package com.rafi.jomi.math

import kotlin.math.PI
import kotlin.math.max
import kotlin.math.sqrt

enum class AreaShape {
    RECTANGLE,
    TRIANGLE_BH,
    TRIANGLE_3_SIDES,
    TRAPEZOID,
    QUADRILATERAL,
    CIRCLE
}

enum class AreaError {
    INVALID_INPUT,
    INVALID_TRIANGLE
}

sealed interface AreaResult {
    data class Success(val sqft: Double, val isApproximate: Boolean = false) : AreaResult
    data class Error(val error: AreaError) : AreaResult
}

/**
 * Pure Kotlin area calculations. All dimensions are expected in feet and results in square feet.
 */
object AreaMath {

    fun rectangle(lengthFt: Double, widthFt: Double): AreaResult {
        if (!allPositive(lengthFt, widthFt)) return AreaResult.Error(AreaError.INVALID_INPUT)
        return AreaResult.Success(sqft = lengthFt * widthFt)
    }

    fun triangleBaseHeight(baseFt: Double, heightFt: Double): AreaResult {
        if (!allPositive(baseFt, heightFt)) return AreaResult.Error(AreaError.INVALID_INPUT)
        return AreaResult.Success(sqft = 0.5 * baseFt * heightFt)
    }

    fun triangleThreeSides(aFt: Double, bFt: Double, cFt: Double): AreaResult {
        if (!allPositive(aFt, bFt, cFt)) return AreaResult.Error(AreaError.INVALID_INPUT)
        val area = heronArea(aFt, bFt, cFt)
            ?: return AreaResult.Error(AreaError.INVALID_TRIANGLE)
        return AreaResult.Success(sqft = area)
    }

    fun trapezoid(aFt: Double, bFt: Double, heightFt: Double): AreaResult {
        if (!allPositive(aFt, bFt, heightFt)) return AreaResult.Error(AreaError.INVALID_INPUT)
        return AreaResult.Success(sqft = 0.5 * (aFt + bFt) * heightFt)
    }

    fun quadrilateralWithDiagonal(
        aFt: Double,
        bFt: Double,
        cFt: Double,
        dFt: Double,
        pFt: Double
    ): AreaResult {
        if (!allPositive(aFt, bFt, cFt, dFt, pFt)) {
            return AreaResult.Error(AreaError.INVALID_INPUT)
        }
        val first = heronArea(aFt, bFt, pFt)
            ?: return AreaResult.Error(AreaError.INVALID_TRIANGLE)
        val second = heronArea(cFt, dFt, pFt)
            ?: return AreaResult.Error(AreaError.INVALID_TRIANGLE)
        return AreaResult.Success(sqft = first + second, isApproximate = false)
    }

    fun quadrilateralApprox(
        aFt: Double,
        bFt: Double,
        cFt: Double,
        dFt: Double
    ): AreaResult {
        if (!allPositive(aFt, bFt, cFt, dFt)) {
            return AreaResult.Error(AreaError.INVALID_INPUT)
        }
        val area = ((aFt + cFt) / 2.0) * ((bFt + dFt) / 2.0)
        return AreaResult.Success(sqft = area, isApproximate = true)
    }

    fun circle(radiusFt: Double): AreaResult {
        if (!allPositive(radiusFt)) return AreaResult.Error(AreaError.INVALID_INPUT)
        return AreaResult.Success(sqft = PI * radiusFt * radiusFt)
    }

    /**
     * Computes Heron's formula area for sides [a], [b], [c], or null if triangle inequality fails.
     */
    fun heronArea(a: Double, b: Double, c: Double): Double? {
        if (!allPositive(a, b, c)) return null
        if (a + b <= c || a + c <= b || b + c <= a) return null
        val s = (a + b + c) / 2.0
        val radicand = max(0.0, s * (s - a) * (s - b) * (s - c))
        return sqrt(radicand)
    }

    private fun allPositive(vararg values: Double): Boolean {
        return values.all { it.isFinite() && it > 0.0 }
    }
}
