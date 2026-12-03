package com.rafi.jomi.math

import com.rafi.jomi.core.NumberFormat
import com.rafi.jomi.data.units.UnitProfile
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.floor
import kotlin.math.max

enum class ShareMode {
    EQUAL,
    RATIO,
    FRACTION
}

data class FractionPart(
    val numerator: Double,
    val denominator: Double
)

enum class ShareError {
    INVALID_TOTAL,
    INVALID_COUNT,
    INVALID_RATIO,
    INVALID_FRACTION,
    FRACTION_SUM_EXCEEDS_ONE
}

sealed interface ShareResult {
    data class Success(
        val sharesSqft: List<Double>,
        val totalAllocatedSqft: Double,
        val remainingSqft: Double,
        val totalFraction: Double = 1.0
    ) : ShareResult

    data class Error(val error: ShareError) : ShareResult
}

/**
 * Pure Kotlin land-division calculations and mixed-unit decomposition.
 */
object ShareMath {

    private const val EPS = 1e-9

    fun equal(totalSqft: Double, count: Int): ShareResult {
        if (!totalSqft.isFinite() || totalSqft <= 0.0) {
            return ShareResult.Error(ShareError.INVALID_TOTAL)
        }
        if (count < 1) {
            return ShareResult.Error(ShareError.INVALID_COUNT)
        }
        val each = totalSqft / count.toDouble()
        return ShareResult.Success(
            sharesSqft = List(count) { each },
            totalAllocatedSqft = totalSqft,
            remainingSqft = 0.0,
            totalFraction = 1.0
        )
    }

    fun ratio(totalSqft: Double, parts: List<Double>): ShareResult {
        if (!totalSqft.isFinite() || totalSqft <= 0.0) {
            return ShareResult.Error(ShareError.INVALID_TOTAL)
        }
        if (parts.isEmpty() || parts.any { !it.isFinite() || it < 0.0 }) {
            return ShareResult.Error(ShareError.INVALID_RATIO)
        }
        val sum = parts.sum()
        if (sum <= 0.0 || !sum.isFinite()) {
            return ShareResult.Error(ShareError.INVALID_RATIO)
        }
        val shares = parts.map { totalSqft * (it / sum) }
        return ShareResult.Success(
            sharesSqft = shares,
            totalAllocatedSqft = totalSqft,
            remainingSqft = 0.0,
            totalFraction = 1.0
        )
    }

    fun fraction(totalSqft: Double, parts: List<FractionPart>): ShareResult {
        if (!totalSqft.isFinite() || totalSqft <= 0.0) {
            return ShareResult.Error(ShareError.INVALID_TOTAL)
        }
        if (parts.isEmpty()) {
            return ShareResult.Error(ShareError.INVALID_FRACTION)
        }
        for (part in parts) {
            if (!part.numerator.isFinite() || !part.denominator.isFinite() ||
                part.numerator < 0.0 || part.denominator <= 0.0
            ) {
                return ShareResult.Error(ShareError.INVALID_FRACTION)
            }
        }
        val fractions = parts.map { it.numerator / it.denominator }
        val sum = fractions.sum()
        if (sum > 1.0 + EPS) {
            return ShareResult.Error(ShareError.FRACTION_SUM_EXCEEDS_ONE)
        }
        val shares = fractions.map { totalSqft * it }
        val allocated = totalSqft * sum
        val remaining = max(0.0, totalSqft - allocated)
        return ShareResult.Success(
            sharesSqft = shares,
            totalAllocatedSqft = allocated,
            remainingSqft = remaining,
            totalFraction = sum
        )
    }

    /**
     * Formats [sqft] into a mixed-unit Bangla string based on [chosenUnitId] and [profile]:
     * - `kani`, `gonda`, `kora` -> কানি -> গন্ডা -> কড়া
     * - `acre`, `shotok` -> একর -> শতক
     * - otherwise -> বিঘা -> কাঠা -> ছটাক
     */
    fun formatMixed(
        sqft: Double,
        chosenUnitId: String,
        profile: UnitProfile,
        banglaDigits: Boolean
    ): String {
        if (!sqft.isFinite() || sqft < 0.0) return NumberFormat.EM_DASH
        if (sqft == 0.0) {
            val zero = NumberFormat.formatNumber(0.0, maxDecimals = 0, banglaDigits = banglaDigits)
            val unitLabel = when (chosenUnitId) {
                "kani", "gonda", "kora" -> "কড়া"
                "acre", "shotok" -> "শতক"
                else -> "ছটাক"
            }
            return "$zero $unitLabel"
        }

        return when (chosenUnitId) {
            "kani", "gonda", "kora" -> decomposeThree(
                sqft = sqft,
                u1Sqft = profile.kaniSqft,
                u1Label = "কানি",
                u2Sqft = profile.gondaSqft,
                u2Label = "গন্ডা",
                u3Sqft = profile.koraSqft,
                u3Label = "কড়া",
                banglaDigits = banglaDigits
            )
            "acre", "shotok" -> decomposeTwo(
                sqft = sqft,
                u1Sqft = 43560.0,
                u1Label = "একর",
                u2Sqft = profile.shotokSqft,
                u2Label = "শতক",
                banglaDigits = banglaDigits
            )
            else -> decomposeThree(
                sqft = sqft,
                u1Sqft = profile.bighaSqft,
                u1Label = "বিঘা",
                u2Sqft = profile.kathaSqft,
                u2Label = "কাঠা",
                u3Sqft = profile.kathaSqft / 16.0,
                u3Label = "ছটাক",
                banglaDigits = banglaDigits
            )
        }
    }

    private fun decomposeTwo(
        sqft: Double,
        u1Sqft: Double,
        u1Label: String,
        u2Sqft: Double,
        u2Label: String,
        banglaDigits: Boolean
    ): String {
        var u1 = floor(sqft / u1Sqft + EPS).toLong()
        val rem1 = max(0.0, sqft - u1 * u1Sqft)
        var u2 = roundToTwoDecimals(rem1 / u2Sqft)
        val ratio12 = u1Sqft / u2Sqft
        if (u2 >= ratio12 - EPS) {
            u2 = 0.0
            u1 += 1L
        }

        val parts = mutableListOf<String>()
        if (u1 > 0L) {
            parts.add("${formatInt(u1, banglaDigits)} $u1Label")
        }
        if (u2 > 0.0 || parts.isEmpty()) {
            parts.add("${formatDecimal2(u2, banglaDigits)} $u2Label")
        }
        return parts.joinToString(" ")
    }

    private fun decomposeThree(
        sqft: Double,
        u1Sqft: Double,
        u1Label: String,
        u2Sqft: Double,
        u2Label: String,
        u3Sqft: Double,
        u3Label: String,
        banglaDigits: Boolean
    ): String {
        var u1 = floor(sqft / u1Sqft + EPS).toLong()
        val rem1 = max(0.0, sqft - u1 * u1Sqft)
        var u2 = floor(rem1 / u2Sqft + EPS).toLong()
        val rem2 = max(0.0, rem1 - u2 * u2Sqft)
        var u3 = roundToTwoDecimals(rem2 / u3Sqft)

        val ratio23 = u2Sqft / u3Sqft
        if (u3 >= ratio23 - EPS) {
            u3 = 0.0
            u2 += 1L
        }
        val ratio12 = u1Sqft / u2Sqft
        if (u2 >= ratio12 - EPS) {
            u2 = 0L
            u1 += 1L
        }

        val parts = mutableListOf<String>()
        if (u1 > 0L) {
            parts.add("${formatInt(u1, banglaDigits)} $u1Label")
        }
        if (u2 > 0L) {
            parts.add("${formatInt(u2, banglaDigits)} $u2Label")
        }
        if (u3 > 0.0 || parts.isEmpty()) {
            parts.add("${formatDecimal2(u3, banglaDigits)} $u3Label")
        }
        return parts.joinToString(" ")
    }

    private fun roundToTwoDecimals(value: Double): Double {
        if (!value.isFinite()) return 0.0
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).toDouble()
    }

    private fun formatInt(value: Long, banglaDigits: Boolean): String {
        return NumberFormat.formatNumber(
            value = value.toDouble(),
            maxDecimals = 0,
            useGrouping = value >= 1000L,
            banglaDigits = banglaDigits,
            applySmallValueRule = false
        )
    }

    private fun formatDecimal2(value: Double, banglaDigits: Boolean): String {
        return NumberFormat.formatNumber(
            value = value,
            maxDecimals = 2,
            useGrouping = false,
            banglaDigits = banglaDigits,
            applySmallValueRule = false
        )
    }
}
