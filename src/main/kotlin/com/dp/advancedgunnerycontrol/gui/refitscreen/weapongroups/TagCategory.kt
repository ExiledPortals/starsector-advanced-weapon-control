package com.dp.advancedgunnerycontrol.gui.refitscreen.weapongroups

import com.dp.advancedgunnerycontrol.typesandvalues.thresholdTagOf


enum class TagCategory(val label: String, private val tagNames: Set<String>) {
    TARGET(
        "Target",
        setOf("PD", "NoPD", "Fighter", "NoFighters", "NoMissiles", "BigShips", "SmallShips", "PrioritisePD", "ShipTarget", "Overloaded")
    ),
    SHIELDS(
        "Shields",
        setOf("AvoidShields", "TargetShields", "TgtShields+", "AvdShields+", "TgtShieldsFT", "AvdShieldsFT", "ShieldsOff")
    ),
    FIRE(
        "Fire",
        setOf("ConserveAmmo", "CnsrvPDAmmo", "Opportunist", "AvoidDebris", "ForceAF", "DoNotShoot", "Merge")
    ),
    PHASE("Phase", setOf("AvoidPhased", "TargetPhase")),
    PRIORITY("Priority", setOf("PrioFighter", "PrioMissile", "PrioShips", "PrioWounded", "PrioHealthy", "PrioDense")),
    LIMITS("Limits", emptySet()),
    OTHER("Other", emptySet());

    fun contains(tag: String): Boolean = tag in tagNames
}

fun categoryOf(tag: String): TagCategory {
    if (thresholdTagOf(tag) != null) return TagCategory.LIMITS
    return TagCategory.values().firstOrNull { it.contains(tag) } ?: TagCategory.OTHER
}

fun groupTagsByCategory(tags: List<String>): Map<TagCategory, List<String>> {
    return tags.groupBy { categoryOf(it) }.toSortedMap(compareBy { it.ordinal })
}
