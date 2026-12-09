package com.dp.advancedgunnerycontrol.weaponais.shipais

import com.dp.advancedgunnerycontrol.weaponais.isEnemyOf
import com.dp.advancedgunnerycontrol.utils.hasAgcTag
import com.dp.advancedgunnerycontrol.utils.hasAnyAgcTag
import com.dp.advancedgunnerycontrol.weaponais.determineUniversalShipTarget
import com.dp.advancedgunnerycontrol.weaponais.isPD
import com.fs.starfarer.api.combat.ShipAPI
import com.fs.starfarer.api.combat.ShipCommand
import com.fs.starfarer.api.combat.WeaponAPI
import com.fs.starfarer.api.util.Misc
import org.lazywizard.lazylib.ext.minus

class ChargeShipAI(ship: ShipAPI) : ShipCommandGenerator(ship) {

    private var relevantWeapons: List<WeaponAPI> = emptyList()
        get() { return field.ifEmpty {
            kotlin.run {
                field = ship.allWeapons.filter {
                    it.type != WeaponAPI.WeaponType.DECORATIVE
                }.filter {
                    !isPD(it) || it.hasAnyAgcTag("NoPD", "NoMissiles", "PrioShips")
                }
                field
            }
        }
        }
    override fun generateCommands(): List<ShipCommandWrapper> {
        if (shouldCloseIn()) {
            return listOf(ShipCommandWrapper(ShipCommand.ACCELERATE))
        }
        return emptyList()
    }

    override fun blockCommands(): List<ShipCommand> {
        if (shouldCloseIn()) {
            return listOf(ShipCommand.ACCELERATE_BACKWARDS)
        }
        return emptyList()
    }

    private fun shouldCloseIn(): Boolean {
        val target = ship.determineUniversalShipTarget() ?: return false
        if (!isEnemyOf(ship, target) || !isFacing(target)) return false
        return relevantWeapons.any {
            it.range < (it.location - target.location).length() - target.collisionRadius
        }
    }

    private fun isFacing(target: ShipAPI): Boolean =
        Misc.getAngleDiff(ship.facing, Misc.getAngleInDegrees(ship.location, target.location)) <= FACING_TOLERANCE_DEGREES

    companion object {
        private const val FACING_TOLERANCE_DEGREES = 45f
    }
}