package com.rafi.jomi.data.units

/**
 * Regional unit profile defining square-foot equivalents for profile-dependent land units.
 */
data class UnitProfile(
    val id: String,
    val nameBn: String,
    val isBuiltIn: Boolean = false,
    val shotokSqft: Double = 435.6,
    val kathaSqft: Double = 720.0,
    val bighaSqft: Double = 14400.0,
    val koraSqft: Double = 216.0,
    val gondaSqft: Double = 864.0,
    val kaniSqft: Double = 17280.0
)
