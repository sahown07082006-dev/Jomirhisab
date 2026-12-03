package com.rafi.jomi.core

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs

/**
 * Number and currency formatting utilities using Bangladeshi (lakh/crore) grouping.
 */
object NumberFormat {

    const val EM_DASH = "—"
    const val CURRENCY_SYMBOL = "৳"
    private const val SMALL_THRESHOLD = 0.0001
    private const val SMALL_LABEL_BN = "০.০০০১ এর কম"
    private const val SMALL_LABEL_EN = "0.0001 এর কম"

    /**
     * Formats [value] with up to [maxDecimals] decimal places (trailing zeros trimmed),
     * optional Bangladeshi grouping, and optional Bangla digit conversion.
     *
     * Returns "—" for NaN or Infinity.
     * For values strictly between 0 and 0.0001 (when [applySmallValueRule] is true),
     * returns "০.০০০১ এর কম" (or English digits when [banglaDigits] is false).
     */
    fun formatNumber(
        value: Double,
        maxDecimals: Int = 4,
        useGrouping: Boolean = false,
        banglaDigits: Boolean = true,
        applySmallValueRule: Boolean = true
    ): String {
        if (!value.isFinite()) return EM_DASH
        if (applySmallValueRule && value > 0.0 && value < SMALL_THRESHOLD) {
            return if (banglaDigits) SMALL_LABEL_BN else SMALL_LABEL_EN
        }

        val scale = maxDecimals.coerceAtLeast(0)
        val rounded = BigDecimal.valueOf(value).setScale(scale, RoundingMode.HALF_UP)
        val plain = if (rounded.compareTo(BigDecimal.ZERO) == 0) {
            "0"
        } else {
            rounded.stripTrailingZeros().toPlainString()
        }

        val formatted = if (useGrouping) applyBdGroupingToDecimal(plain) else plain
        return if (banglaDigits) BanglaDigits.toBangla(formatted) else formatted
    }

    /**
     * Convenience formatter for land/length conversion results: max 4 decimals,
     * Bangladeshi grouping when |value| >= 1000, and small-value rule enabled.
     */
    fun formatResult(
        value: Double,
        maxDecimals: Int = 4,
        banglaDigits: Boolean = true
    ): String {
        if (!value.isFinite()) return EM_DASH
        val shouldGroup = abs(value) >= 1000.0
        return formatNumber(
            value = value,
            maxDecimals = maxDecimals,
            useGrouping = shouldGroup,
            banglaDigits = banglaDigits,
            applySmallValueRule = true
        )
    }

    /**
     * Formats a monetary amount with Bangladeshi grouping and up to 2 decimal places.
     * Prefixes with "৳" when [includeCurrency] is true.
     */
    fun formatMoney(
        value: Double,
        banglaDigits: Boolean = true,
        includeCurrency: Boolean = true
    ): String {
        if (!value.isFinite()) return EM_DASH
        val numberText = formatNumber(
            value = value,
            maxDecimals = 2,
            useGrouping = true,
            banglaDigits = banglaDigits,
            applySmallValueRule = false
        )
        return if (includeCurrency) "$CURRENCY_SYMBOL$numberText" else numberText
    }

    /**
     * Formats a plain decimal string's integer part using Bangladeshi grouping
     * (last 3 digits, then groups of 2, e.g. "1234567.5" -> "12,34,567.5").
     */
    fun applyBdGroupingToDecimal(plainDecimal: String): String {
        if (plainDecimal.isEmpty()) return plainDecimal
        val isNegative = plainDecimal.startsWith("-")
        val unsigned = if (isNegative) plainDecimal.substring(1) else plainDecimal

        val dotIndex = unsigned.indexOf('.')
        val intPart = if (dotIndex >= 0) unsigned.substring(0, dotIndex) else unsigned
        val fracPart = if (dotIndex >= 0) unsigned.substring(dotIndex) else ""

        val groupedInt = groupBangladeshiInteger(intPart)
        return buildString {
            if (isNegative) append('-')
            append(groupedInt)
            append(fracPart)
        }
    }

    private fun groupBangladeshiInteger(digits: String): String {
        if (digits.length <= 3) return digits
        val lastThreeStart = digits.length - 3
        val prefix = digits.substring(0, lastThreeStart)
        val lastThree = digits.substring(lastThreeStart)

        val sb = StringBuilder(digits.length + digits.length / 2)
        val firstChunkLen = prefix.length % 2
        var index = 0
        if (firstChunkLen > 0) {
            sb.append(prefix, 0, firstChunkLen)
            index = firstChunkLen
            if (index < prefix.length) sb.append(',')
        }
        while (index < prefix.length) {
            sb.append(prefix, index, index + 2)
            index += 2
            if (index < prefix.length) sb.append(',')
        }
        sb.append(',').append(lastThree)
        return sb.toString()
    }
}
