package com.rafi.jomi.data.units

import kotlin.math.abs

/**
 * Self-checks for the unit conversion engine against section 3.3 golden values.
 * Returns a list of failed check descriptions; an empty list means all checks pass.
 */
fun runGoldenChecks(): List<String> {
    val failures = mutableListOf<String>()
    val tolerance = 1e-4
    val profileA = DefaultProfiles.PROFILE_A

    fun check(name: String, actual: Double, expected: Double) {
        if (actual.isNaN() || abs(actual - expected) > tolerance) {
            failures += "$name: expected $expected, got $actual"
        }
    }

    // 1 কাঠা = 720 sq ft = 1.6529 শতক = 66.8902 m²
    check("1 katha -> sqft (A)", UnitEngine.convert(1.0, "katha", "sqft", profileA), 720.0)
    check("1 katha -> shotok (A)", UnitEngine.convert(1.0, "katha", "shotok", profileA), 1.6529)
    check("1 katha -> sqm (A)", UnitEngine.convert(1.0, "katha", "sqm", profileA), 66.8902)

    // 1 বিঘা = 20 কাঠা = 14,400 sq ft
    check("1 bigha -> katha (A)", UnitEngine.convert(1.0, "bigha", "katha", profileA), 20.0)
    check("1 bigha -> sqft (A)", UnitEngine.convert(1.0, "bigha", "sqft", profileA), 14400.0)

    // 1 একর = 100 শতক = 60.5 কাঠা = 3.025 বিঘা
    check("1 acre -> shotok (A)", UnitEngine.convert(1.0, "acre", "shotok", profileA), 100.0)
    check("1 acre -> katha (A)", UnitEngine.convert(1.0, "acre", "katha", profileA), 60.5)
    check("1 acre -> bigha (A)", UnitEngine.convert(1.0, "acre", "bigha", profileA), 3.025)

    // 1 হেক্টর = 107,639.104 sq ft = 149.4988 কাঠা = 7.4749 বিঘা
    check("1 hectare -> sqft (A)", UnitEngine.convert(1.0, "hectare", "sqft", profileA), 107639.104)
    check("1 hectare -> katha (A)", UnitEngine.convert(1.0, "hectare", "katha", profileA), 149.4988)
    check("1 hectare -> bigha (A)", UnitEngine.convert(1.0, "hectare", "bigha", profileA), 7.4749)

    // 1 কাঠা = 16 ছটাক
    check("1 katha -> chhotak (A)", UnitEngine.convert(1.0, "katha", "chhotak", profileA), 16.0)

    // 1 কানি = 20 গন্ডা = 80 কড়া (Profile A, B, and C)
    for (profile in DefaultProfiles.ALL) {
        check("1 kani -> gonda (${profile.id})", UnitEngine.convert(1.0, "kani", "gonda", profile), 20.0)
        check("1 kani -> kora (${profile.id})", UnitEngine.convert(1.0, "kani", "kora", profile), 80.0)
    }

    return failures
}
