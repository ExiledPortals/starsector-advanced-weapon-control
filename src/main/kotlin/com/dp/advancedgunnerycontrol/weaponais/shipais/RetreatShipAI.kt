package com.dp.advancedgunnerycontrol.weaponais.shipais

import com.dp.advancedgunnerycontrol.settings.Settings
import com.fs.starfarer.api.Global
import com.fs.starfarer.api.combat.CombatAssignmentType
import com.fs.starfarer.api.combat.ShipAPI

class RetreatShipAI(ship: ShipAPI, private val hullThreshold: Float) : ShipCommandGenerator(ship) {

    override fun generateCommands(): List<ShipCommandWrapper> {
        if (ship.hullLevel > hullThreshold) return emptyList()
        // 0 is the player's side and 1 the enemy's; other owners (100 for hulks) have no fleet to give the order
        if (ship.owner != 0 && ship.owner != 1) return emptyList()
        // looked up every time, because a ship can change sides
        val fleetManager = Global.getCombatEngine()?.getFleetManager(ship.owner) ?: return emptyList()
        // allies on the player's side take orders through their own queue, which rejects the player's ships and vice versa
        val taskManager = fleetManager.getTaskManager(ship.isAlly) ?: return emptyList()
        if (taskManager.getAssignmentFor(ship)?.type == CombatAssignmentType.RETREAT) return emptyList()
        val member = fleetManager.getDeployedFleetMember(ship) ?: return emptyList()
        // The player's own ships pay a command point as before (the game refuses the order without one). Allies and
        // enemies retreat for free, so the mod doesn't spend command points of fleets the player doesn't command.
        val useCommandPoint = ship.owner == 0 && !ship.isAlly
        taskManager.orderRetreat(member, useCommandPoint, Settings.directRetreat())
        return emptyList()
    }
}
