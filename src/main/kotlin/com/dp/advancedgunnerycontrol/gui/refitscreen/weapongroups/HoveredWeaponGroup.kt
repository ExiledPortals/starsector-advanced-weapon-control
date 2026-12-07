package com.dp.advancedgunnerycontrol.gui.refitscreen.weapongroups

import com.dp.advancedgunnerycontrol.gui.containsPoint
import com.dp.advancedgunnerycontrol.gui.interfaceMouseX
import com.dp.advancedgunnerycontrol.gui.interfaceMouseY
import com.dp.advancedgunnerycontrol.utils.invokeMethodByName
import com.fs.starfarer.api.loading.WeaponSlotAPI
import com.fs.starfarer.api.ui.UIComponentAPI
import com.fs.starfarer.coreui.refit.wgd2.WeaponGroupDialogV2

class HoveredWeaponGroup(private val dialog: WeaponGroupDialogV2, private val table: UIComponentAPI) {
    fun slotIds(): List<String> {
        val mouseX = interfaceMouseX()
        val mouseY = interfaceMouseY()
        if (!table.position.containsPoint(mouseX, mouseY)) return emptyList()
        val rows: List<*> = dialog.table.rows
        val hoveredRow = rows.firstOrNull { (it as UIComponentAPI).position.containsPoint(mouseX, mouseY) } ?: return emptyList()
        val slotId = (invokeMethodByName("getSlot", hoveredRow) as? WeaponSlotAPI)?.id ?: return emptyList()
        return dialog.variant.weaponGroups.firstOrNull { slotId in it.slots }?.slots ?: listOf(slotId)
    }
}
