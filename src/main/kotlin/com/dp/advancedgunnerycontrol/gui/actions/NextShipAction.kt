package com.dp.advancedgunnerycontrol.gui.actions

import com.dp.advancedgunnerycontrol.gui.GUIAttributes
import com.dp.advancedgunnerycontrol.i18n.Translation
import com.fs.starfarer.api.Global
import org.lwjgl.input.Keyboard

class NextShipAction(attributes: GUIAttributes) : GUIAction(attributes) {
    override fun execute() {
        val shipList = Global.getSector().playerFleet.membersWithFightersCopy.filterNot { m -> m.isFighterWing }
        val index = shipList.indexOf(attributes.ship)
        if (isWholeFleetKeyHeld()) {
            attributes.ship = if (index == 0) {
                shipList.last()
            } else {
                shipList[index - 1]
            }
        } else {
            attributes.ship = if (index >= shipList.size - 1) {
                shipList.first()
            } else {
                shipList[index + 1]
            }
        }

    }

    override fun getTooltip(): String {
        return Translation.text("action.nextShip.tooltip", "key" to wholeFleetKey)
    }

    override fun getName(): String = Translation.text(if (isWholeFleetKeyHeld()) "action.previousShip.name" else "action.nextShip.name")

    override fun getShortcut(): Int = Keyboard.KEY_TAB
}