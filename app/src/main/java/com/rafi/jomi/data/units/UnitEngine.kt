package com.rafi.jomi.data.units

/**
 * Pure Kotlin conversion engine for Bangladeshi land units (base: sq ft) and length units (base: ft).
 */
object UnitEngine {

    val landUnits: List<UnitDef> = listOf(
        UnitDef("shotok", "শতক (শতাংশ)", Kind.LAND),
        UnitDef("katha", "কাঠা", Kind.LAND),
        UnitDef("bigha", "বিঘা", Kind.LAND),
        UnitDef("kani", "কানি", Kind.LAND),
        UnitDef("gonda", "গন্ডা", Kind.LAND),
        UnitDef("kora", "কড়া", Kind.LAND),
        UnitDef("chhotak", "ছটাক", Kind.LAND),
        UnitDef("sqft", "বর্গফুট", Kind.LAND),
        UnitDef("sqyd", "বর্গগজ", Kind.LAND),
        UnitDef("sqm", "বর্গমিটার", Kind.LAND),
        UnitDef("sqhat", "বর্গহাত", Kind.LAND),
        UnitDef("acre", "একর", Kind.LAND),
        UnitDef("hectare", "হেক্টর", Kind.LAND)
    )

    val lengthUnits: List<UnitDef> = listOf(
        UnitDef("ft", "ফুট", Kind.LENGTH),
        UnitDef("in", "ইঞ্চি", Kind.LENGTH),
        UnitDef("hat", "হাত", Kind.LENGTH),
        UnitDef("yd", "গজ", Kind.LENGTH),
        UnitDef("m", "মিটার", Kind.LENGTH),
        UnitDef("cm", "সেন্টিমিটার", Kind.LENGTH),
        UnitDef("link", "লিংক", Kind.LENGTH),
        UnitDef("chain", "চেইন", Kind.LENGTH)
    )

    private val unitMap: Map<String, UnitDef> = (landUnits + lengthUnits).associateBy { it.id }

    private val fixedLandFactors: Map<String, Double> = mapOf(
        "sqft" to 1.0,
        "sqyd" to 9.0,
        "sqm" to 10.7639104,
        "sqhat" to 2.25,
        "acre" to 43560.0,
        "hectare" to 107639.104
    )

    private val lengthFactors: Map<String, Double> = mapOf(
        "ft" to 1.0,
        "in" to 1.0 / 12.0,
        "hat" to 1.5,
        "yd" to 3.0,
        "m" to 3.28083990,
        "cm" to 0.0328083990,
        "link" to 0.66,
        "chain" to 66.0
    )

    /**
     * Returns the [UnitDef] for [unitId], or null if not found.
     */
    fun findUnit(unitId: String): UnitDef? = unitMap[unitId]

    /**
     * Converts [value] from [unitId] to base unit (sq ft for LAND, ft for LENGTH).
     */
    fun toBase(value: Double, unitId: String, profile: UnitProfile): Double {
        val factor = factorToBase(unitId, profile)
        if (factor <= 0.0) return Double.NaN
        return value * factor
    }

    /**
     * Converts [base] (sq ft for LAND, ft for LENGTH) to [unitId].
     */
    fun fromBase(base: Double, unitId: String, profile: UnitProfile): Double {
        val factor = factorToBase(unitId, profile)
        if (factor <= 0.0) return Double.NaN
        return base / factor
    }

    /**
     * Converts [value] from unit [from] to unit [to] under [profile].
     */
    fun convert(value: Double, from: String, to: String, profile: UnitProfile): Double {
        val fromDef = unitMap[from] ?: throw IllegalArgumentException("Unknown unit: $from")
        val toDef = unitMap[to] ?: throw IllegalArgumentException("Unknown unit: $to")
        require(fromDef.kind == toDef.kind) {
            "Cannot convert between ${fromDef.kind} ($from) and ${toDef.kind} ($to)"
        }
        if (from == to) return value
        val base = toBase(value, from, profile)
        return fromBase(base, to, profile)
    }

    /**
     * Converts [value] from [from] to all units of the same [Kind] in display order.
     */
    fun convertAll(value: Double, from: String, profile: UnitProfile): Map<String, Double> {
        val fromDef = unitMap[from] ?: throw IllegalArgumentException("Unknown unit: $from")
        val targets = if (fromDef.kind == Kind.LAND) landUnits else lengthUnits
        val base = toBase(value, from, profile)
        return buildMap(targets.size) {
            for (unit in targets) {
                put(unit.id, if (unit.id == from) value else fromBase(base, unit.id, profile))
            }
        }
    }

    private fun factorToBase(unitId: String, profile: UnitProfile): Double {
        return when (unitId) {
            "shotok" -> profile.shotokSqft
            "katha" -> profile.kathaSqft
            "bigha" -> profile.bighaSqft
            "kani" -> profile.kaniSqft
            "gonda" -> profile.gondaSqft
            "kora" -> profile.koraSqft
            "chhotak" -> profile.kathaSqft / 16.0
            else -> fixedLandFactors[unitId]
                ?: lengthFactors[unitId]
                ?: throw IllegalArgumentException("Unknown unit: $unitId")
        }
    }
}
