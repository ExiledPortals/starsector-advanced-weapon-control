package com.dp.advancedgunnerycontrol.gui.gunnerywindow

import com.fs.starfarer.api.Global
import com.fs.starfarer.api.fleet.FleetMemberAPI
import com.fs.starfarer.campaign.fleet.FleetMember
import com.fs.starfarer.combat.entities.Ship

private const val SETTLE_SECONDS = 1.0E-4f
private const val PREVIEW_FACING = 90f

/** A ship to draw in the preview, or null if this game version or ship doesn't allow one. */
fun createPreviewShip(member: FleetMemberAPI): Ship? {
    val fleetMember = member as? FleetMember ?: return null
    if (!RefitAdvanceFlag.isSupported) return null // logged at startup by GameCompatibilityCheck
    return try {
        val ship = fleetMember.instantiateForCombat(null, 0, null)
        ship.setFleetMember(fleetMember)
        ship.init()
        // the flag is game-global, so it must be cleared even if advancing throws
        RefitAdvanceFlag.set(true)
        try {
            ship.advance(SETTLE_SECONDS)
        } finally {
            RefitAdvanceFlag.set(false)
        }
        ship.setFacing(PREVIEW_FACING)
        ship.setRefitMode(true)
        ship
    } catch (exception: RuntimeException) {
        Global.getLogger(FleetMember::class.java).warn("Could not create a preview of ${member.shipName}", exception)
        null
    }
}
