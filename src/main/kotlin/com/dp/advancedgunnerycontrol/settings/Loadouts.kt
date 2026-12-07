package com.dp.advancedgunnerycontrol.settings

/**
 * Loadout numbering, which wraps around: after the last loadout comes the first.
 *
 * Two places remember a selected loadout: Values.storageIndex for combat and the Gunnery panel, and
 * AGCGUI.storageIndex for the classic campaign dialog, which starts at the first loadout each time it opens.
 */
object Loadouts {
    fun next(index: Int): Int = if (index < Settings.maxLoadouts() - 1) index + 1 else 0
    fun previous(index: Int): Int = if (index == 0) Settings.maxLoadouts() - 1 else index - 1
}
