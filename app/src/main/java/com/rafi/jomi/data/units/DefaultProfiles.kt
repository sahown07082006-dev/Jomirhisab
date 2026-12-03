package com.rafi.jomi.data.units

/**
 * Built-in regional land unit profiles (values in square feet).
 */
object DefaultProfiles {

    val PROFILE_A = UnitProfile(
        id = "profile_a",
        nameBn = "প্রচলিত",
        isBuiltIn = true,
        shotokSqft = 435.6,
        kathaSqft = 720.0,
        bighaSqft = 14400.0,
        koraSqft = 216.0,
        gondaSqft = 864.0,
        kaniSqft = 17280.0
    )

    val PROFILE_B = UnitProfile(
        id = "profile_b",
        nameBn = "শতক-ভিত্তিক",
        isBuiltIn = true,
        shotokSqft = 435.6,
        kathaSqft = 718.74,
        bighaSqft = 14374.8,
        koraSqft = 217.8,
        gondaSqft = 871.2,
        kaniSqft = 17424.0
    )

    val PROFILE_C = UnitProfile(
        id = "profile_c",
        nameBn = "চট্টগ্রাম (শাহী কানি)",
        isBuiltIn = true,
        shotokSqft = 435.6,
        kathaSqft = 720.0,
        bighaSqft = 14400.0,
        koraSqft = 653.4,
        gondaSqft = 2613.6,
        kaniSqft = 52272.0
    )

    val ALL: List<UnitProfile> = listOf(PROFILE_A, PROFILE_B, PROFILE_C)

    val DEFAULT: UnitProfile = PROFILE_A
}
