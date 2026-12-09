package com.dp.advancedgunnerycontrol.weaponais.tags

import com.dp.advancedgunnerycontrol.weaponais.FiringSolution
import com.dp.advancedgunnerycontrol.weaponais.NEUTRAL_OWNER
import com.dp.advancedgunnerycontrol.weaponais.determineIfShotWillHit
import com.dp.advancedgunnerycontrol.weaponais.isAimable
import com.dp.advancedgunnerycontrol.weaponais.linearDistanceFromWeapon
import com.fs.starfarer.api.combat.CombatEntityAPI
import com.fs.starfarer.api.combat.WeaponAPI
import org.lazywizard.lazylib.combat.CombatUtils
import org.lwjgl.util.vector.Vector2f

class AvoidDebrisTag(weapon: WeaponAPI) : WeaponAITagBase(weapon) {

    override fun shouldFire(solution: FiringSolution): Boolean = !isBlockedByDebris(solution.aimPoint)

    override fun isBaseAiOverridable(): Boolean = false

    override fun avoidDebris(): Boolean = true

    private fun isBlockedByDebris(aimPoint: Vector2f): Boolean {
        if (!isAimable(weapon)) return false
        val targetDistance = linearDistanceFromWeapon(aimPoint, weapon)
        return debrisWithin(targetDistance).any { debris ->
            linearDistanceFromWeapon(debris.location, weapon) < targetDistance &&
                    determineIfShotWillHit(debris.location, debris.collisionRadius, weapon, aimPoint)
        }
    }

    private fun debrisWithin(range: Float): List<CombatEntityAPI> =
        CombatUtils.getShipsWithinRange(weapon.location, range).filter { it.owner == NEUTRAL_OWNER } +
                CombatUtils.getAsteroidsWithinRange(weapon.location, range)
}