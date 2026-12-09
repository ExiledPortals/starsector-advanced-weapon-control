package com.dp.advancedgunnerycontrol.gui.actions

import com.dp.advancedgunnerycontrol.gui.GUIAttributes
import com.dp.advancedgunnerycontrol.settings.Settings
import com.dp.advancedgunnerycontrol.utils.ShipModeStorage
import com.dp.advancedgunnerycontrol.utils.persistTags
import org.lwjgl.input.Keyboard

class ResetAction(attributes: GUIAttributes) : GUIAction(attributes) {
    override fun execute() {
        affectedLoadouts().forEach { index ->
            affectedShips().forEach { ship ->
                ShipModeStorage[index].modesByShip[idOf(ship)]?.clear()
                for(i in 0 until groupCountOf(ship)){
                    persistTags(idOf(ship), ship, i, index, emptyList(), variantOf(ship))
                }
            }
        }
    }

    override fun getTooltip(): String {
        return "Resets all fire modes, fire modes and suffixes.\n$modifiersBoilerplateText " +
                "\nIf storage mode is WeaponCompositionGlobal, this action might affect other ships, too!"
    }

    override fun getName(): String = "Reset" + nameSuffix()

    override fun getShortcut(): Int = Keyboard.KEY_DELETE
}