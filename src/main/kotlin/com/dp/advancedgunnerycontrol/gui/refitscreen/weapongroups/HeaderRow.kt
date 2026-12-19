package com.dp.advancedgunnerycontrol.gui.refitscreen.weapongroups

import com.dp.advancedgunnerycontrol.i18n.Translation
import com.dp.advancedgunnerycontrol.settings.Settings
import com.dp.advancedgunnerycontrol.typesandvalues.Values

private const val LOADOUT_LABEL_WIDTH = 70f
private const val LOADOUT_TAB_WIDTH = 130f

fun GunneryCanvas.addHeaderRow(context: GunneryContext, x: Float, y: Float, width: Float): Float {
    val tabsBottom = addLoadoutTabs(context, x, y, width)
    return addActionRow(context, x, tabsBottom + ROW_GAP, width) + ROW_GAP
}

private fun GunneryCanvas.addLoadoutTabs(context: GunneryContext, x: Float, y: Float, width: Float): Float {
    addLabel(Translation.plainText("refit.loadout"), x, y, LOADOUT_LABEL_WIDTH)
    val grid = ChipGrid(x + LOADOUT_LABEL_WIDTH, y, width - LOADOUT_LABEL_WIDTH, LOADOUT_TAB_WIDTH)
    val loadoutCount = Settings.maxLoadouts()
    (0 until loadoutCount).forEach { index ->
        val tab = ChipSpec({ ChipState(loadoutTabText(index), index == context.loadoutIndex) }) {
            Values.storageIndex = index
        }
        addChip(tab, grid.xOf(index), grid.yOf(index), LOADOUT_TAB_WIDTH)
    }
    return grid.bottom(loadoutCount)
}

private fun loadoutTabText(index: Int): String {
    val name = Settings.loadoutNames().getOrNull(index) ?: return "${index + 1}"
    return Translation.plainText("refit.loadoutTab", "number" to index + 1, "name" to name)
}
