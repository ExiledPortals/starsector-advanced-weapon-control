package com.dp.advancedgunnerycontrol.gui.actions

import com.dp.advancedgunnerycontrol.gui.GUIAttributes
import com.dp.advancedgunnerycontrol.i18n.Translation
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
        return Translation.lines(
            Translation.text("action.reset.tooltip"),
            modifiersBoilerplateText,
            Translation.text("action.reset.globalStorage")
        )
    }

    override fun getName(): String = Translation.text("action.reset.name") + nameSuffix()

    override fun getShortcut(): Int = Keyboard.KEY_DELETE
}