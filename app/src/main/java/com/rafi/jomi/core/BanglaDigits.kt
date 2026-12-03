package com.rafi.jomi.core

/**
 * Utilities for converting between Bangla and ASCII digits and normalising numeric input.
 */
object BanglaDigits {

    private const val BANGLA_ZERO = '\u09E6'
    private const val BANGLA_NINE = '\u09EF'
    private const val ASCII_ZERO = '0'
    private const val ASCII_NINE = '9'

    /**
     * Converts all ASCII digits ('0'..'9') in [text] to Bangla digits ('০'..'৯').
     */
    fun toBangla(text: String): String {
        if (text.isEmpty()) return text
        val sb = StringBuilder(text.length)
        for (ch in text) {
            if (ch in ASCII_ZERO..ASCII_NINE) {
                sb.append((BANGLA_ZERO.code + (ch - ASCII_ZERO)).toChar())
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    /**
     * Converts all Bangla digits ('০'..'৯') in [text] to ASCII digits ('0'..'9').
     */
    fun toAscii(text: String): String {
        if (text.isEmpty()) return text
        val sb = StringBuilder(text.length)
        for (ch in text) {
            if (ch in BANGLA_ZERO..BANGLA_NINE) {
                sb.append((ASCII_ZERO.code + (ch - BANGLA_ZERO)).toChar())
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    /**
     * Normalises user numeric input to ASCII digits and at most one '.' decimal separator.
     * Strips whitespace, commas, and invalid characters (including Bangla dari '।').
     */
    fun normaliseInput(input: String): String {
        if (input.isEmpty()) return ""
        val ascii = toAscii(input)
        val sb = StringBuilder(ascii.length)
        var seenDot = false
        for (ch in ascii) {
            when {
                ch in ASCII_ZERO..ASCII_NINE -> sb.append(ch)
                ch == '.' && !seenDot -> {
                    seenDot = true
                    sb.append(ch)
                }
            }
        }
        return sb.toString()
    }

    /**
     * Parses [input] into a finite [Double] after converting Bangla digits to ASCII and
     * stripping whitespace/commas. Only '.' is accepted as a decimal separator.
     * Returns null for empty, invalid, or non-finite values.
     */
    fun parseDoubleOrNull(input: String): Double? {
        val cleaned = toAscii(input)
            .trim()
            .replace(",", "")
            .replace(" ", "")
        if (cleaned.isEmpty()) return null
        val parsed = cleaned.toDoubleOrNull() ?: return null
        return if (parsed.isFinite()) parsed else null
    }
}
