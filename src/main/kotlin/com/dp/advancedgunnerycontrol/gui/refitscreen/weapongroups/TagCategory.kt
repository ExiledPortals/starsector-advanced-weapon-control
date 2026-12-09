package com.dp.advancedgunnerycontrol.gui.refitscreen.weapongroups

import com.dp.advancedgunnerycontrol.typesandvalues.categoryOf

enum class TagCategory(val label: String) {
    TARGET("Target"),
    SHIELDS("Shields"),
    FIRE("Fire"),
    PHASE("Phase"),
    PRIORITY("Priority"),
    LIMITS("Limits"),
    OTHER("Other");
}

fun groupTagsByCategory(tags: List<String>): Map<TagCategory, List<String>> {
    return tags.groupBy { categoryOf(it) }.toSortedMap(compareBy { it.ordinal })
}
