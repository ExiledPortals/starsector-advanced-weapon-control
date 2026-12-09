package com.dp.advancedgunnerycontrol.weaponais.shipais

import com.dp.advancedgunnerycontrol.settings.Settings
import com.fs.starfarer.api.Global
import com.fs.starfarer.api.combat.CombatAssignmentType
import com.fs.starfarer.api.combat.ShipAPI

class RetreatShipAI(ship: ShipAPI, private val hullThreshold: Float) : ShipCommandGenerator(ship) {

    override fun generateCommands(): List<ShipCommandWrapper> {
        if (ship.hullLevel > hullThreshold) return emptyList()
        if (ship.owner != 0 && ship.owner != 1) return emptyList()
        val fleetManager = Global.getCombatEngine()?.getFleetManager(ship.owner) ?: return emptyList()
        val taskManager = fleetManager.getTaskManager(ship.isAlly) ?: return emptyList()
        if (taskManager.getAssignmentFor(ship)?.type == CombatAssignmentType.RETREAT) return emptyList()
        val member = fleetManager.getDeployedFleetMember(ship) ?: return emptyList()
        val useCommandPoint = ship.owner == 0 && !ship.isAlly
        taskManager.orderRetreat(member, useCommandPoint, Settings.directRetreat())
        return emptyList()
    }
}
