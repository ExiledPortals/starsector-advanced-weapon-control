package com.dp.advancedgunnerycontrol.weaponais.shipais

import com.fs.starfarer.api.combat.ShipAPI
import com.fs.starfarer.api.combat.ShipCommand

class AutofireShipAI(ship: ShipAPI) : ShipCommandGenerator(ship) {

    override fun blockCommands(): List<ShipCommand> = listOf(ShipCommand.TOGGLE_AUTOFIRE)

    override fun afterBaseAIAdvance() {
        ship.weaponGroupsCopy.filterNot { it.isAutofiring }.forEach { it.toggleOn() }
    }
}