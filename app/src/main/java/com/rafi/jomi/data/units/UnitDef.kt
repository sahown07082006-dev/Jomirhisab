package com.rafi.jomi.data.units

/**
 * Category of measurement unit.
 */
enum class Kind {
    LAND,
    LENGTH
}

/**
 * Metadata for a single land or length unit.
 */
data class UnitDef(
    val id: String,
    val labelBn: String,
    val kind: Kind
)
