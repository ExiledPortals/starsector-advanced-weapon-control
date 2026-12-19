package com.dp.advancedgunnerycontrol.gui.refitscreen.weapongroups

import com.dp.advancedgunnerycontrol.i18n.Translation
import com.dp.advancedgunnerycontrol.typesandvalues.categoryOf

enum class TagCategory(private val key: String) {
    TARGET("target"),
    SHIELDS("shields"),
    FIRE("fire"),
    PHASE("phase"),
    PRIORITY("priority"),
    LIMITS("limits"),
    OTHER("other");

    val label: String get() = Translation.plainText("tagCategory.$key")
}

fun groupTagsByCategory(tags: List<String>): Map<TagCategory, List<String>> {
    return tags.groupBy { categoryOf(it) }.toSortedMap(compareBy { it.ordinal })
}
