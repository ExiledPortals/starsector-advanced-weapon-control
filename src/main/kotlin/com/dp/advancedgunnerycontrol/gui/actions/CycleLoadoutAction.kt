package com.dp.advancedgunnerycontrol.gui.actions

import com.dp.advancedgunnerycontrol.settings.Loadouts
import com.dp.advancedgunnerycontrol.gui.AGCGUI.Companion.storageIndex
import com.dp.advancedgunnerycontrol.gui.GUIAttributes
import com.dp.advancedgunnerycontrol.i18n.Translation
import com.dp.advancedgunnerycontrol.settings.Settings

class CycleLoadoutAction(attributes: GUIAttributes) : GUIAction(attributes) {
    override fun execute() {
        storageIndex = Loadouts.next(storageIndex)
    }

    override fun getTooltip(): String {
        return Translation.text("action.cycleLoadout.tooltip")
    }

    override fun getName(): String = Translation.text(
        "action.cycleLoadout.name",
        "current" to storageIndex + 1,
        "count" to Settings.maxLoadouts(),
        "name" to (Settings.loadoutNames().getOrNull(storageIndex) ?: Translation.text("loadout.unnamed"))
    )
}