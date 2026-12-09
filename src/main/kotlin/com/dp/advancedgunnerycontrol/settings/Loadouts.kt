package com.dp.advancedgunnerycontrol.settings

object Loadouts {
    fun next(index: Int): Int = if (index < Settings.maxLoadouts() - 1) index + 1 else 0
    fun previous(index: Int): Int = if (index == 0) Settings.maxLoadouts() - 1 else index - 1
}
