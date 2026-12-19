package com.dp.advancedgunnerycontrol.gui.actions

import com.dp.advancedgunnerycontrol.gui.GUIAttributes
import com.dp.advancedgunnerycontrol.i18n.Translation
import com.dp.advancedgunnerycontrol.settings.Settings
import com.dp.advancedgunnerycontrol.utils.ShipModeStorage
import com.dp.advancedgunnerycontrol.utils.loadPersistentTags
import com.dp.advancedgunnerycontrol.utils.loadTags
import com.dp.advancedgunnerycontrol.utils.persistTags
import com.fs.starfarer.api.Global
import com.fs.starfarer.api.fleet.FleetMemberAPI

class CopyToSameVariantAction(attributes: GUIAttributes) : GUIAction(attributes) {
    override fun execute() {
        attributes.ship?.let { ship ->
            affectedLoadouts().forEach { index ->
                applyModesToSameVariantShips(ship, index)
            }
        }
    }

    override fun getTooltip(): String {
        return Translation.lines(
            Translation.text("action.copyToVariant.tooltip"),
            loadoutBoilerplateText,
            Translation.text("action.copyToVariant.holdForHull", "key" to wholeFleetKey),
            Translation.text("action.copyToVariant.globalStorage")
        )
    }

    override fun getName(): String {
        val hullSuffix = if (isWholeFleetKeyHeld()) Translation.text("action.copyToVariant.sameHullSuffix") else ""
        return Translation.text("action.copyToVariant.name") + nameSuffix(wholeFleet = false) + hullSuffix
    }

    private fun applyModesToSameVariantShips(ship: FleetMemberAPI, storageIndex: Int) {
        Global.getSector().playerFleet.membersWithFightersCopy.filter { !it.isFighterWing && it != ship }
            .filterNotNull().forEach {
                val shipVariant = variantOf(ship) ?: return@forEach
                val shouldCopy =
                    (it.variant.hullVariantId + it.variant.displayName == shipVariant.hullVariantId + shipVariant.displayName)
                            || (isWholeFleetKeyHeld() && (it.hullId == ship.hullId))
                if (shouldCopy) {
                    copyModesToShip(ship, it, storageIndex)
                }
            }
    }

    private fun copyModesToShip(from: FleetMemberAPI, to: FleetMemberAPI, storageIndex: Int) {
        val modes = ShipModeStorage[storageIndex].modesByShip[idOf(from)]
        if (modes != null) {
            ShipModeStorage[storageIndex].modesByShip[to.id] = modes.toMutableMap()
        } else {
            ShipModeStorage[storageIndex].modesByShip.remove(to.id)
        }
        for(i in 0 until groupCountOf(from)){
            val originalTags = loadPersistentTags(idOf(from), from, i, storageIndex, variantOf(from))
            persistTags(to.id, to, i, storageIndex, originalTags)
        }
    }
}