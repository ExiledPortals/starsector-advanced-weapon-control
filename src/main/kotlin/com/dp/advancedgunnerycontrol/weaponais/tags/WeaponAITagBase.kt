package com.dp.advancedgunnerycontrol.weaponais.tags

import com.dp.advancedgunnerycontrol.settings.Settings
import com.dp.advancedgunnerycontrol.weaponais.FiringSolution
import com.dp.advancedgunnerycontrol.weaponais.isPD
import com.fs.starfarer.api.combat.*

abstract class WeaponAITagBase(protected val weapon: WeaponAPI) {
    open fun isValidTarget(entity: CombatEntityAPI): Boolean {
        if (entity is MissileAPI) {
            return isPD(weapon)
        }
        return true
    }

    /**
     * targets to consider even if they are out of range
     */
    open fun addFarAwayTargets(): List<CombatEntityAPI> = emptyList()

    open fun computeTargetPriorityModifier(solution: FiringSolution): Float = 1f

    /**
     * weapon will fire if ALL tags return true. So, by default, tags should return true
     */
    open fun shouldFire(solution: FiringSolution): Boolean = true

    /**
     * if ANY tag returns true, custom AI can be used. If all tags return false, only the base AI will run and the only
     * thing that tags can do is to prevent the weapon from firing.
     * So, tags should return true if they want to interfere with target selection/targeting in any way.
     * Tags should return false, if they only do auxiliary stuff or only affect the shouldFire-decision.
     */
    abstract fun isBaseAiOverridable(): Boolean

    /**
     * if any tag returns true here, the weapon will hold fire if debris is blocking the shot
     */
    open fun avoidDebris(): Boolean = false

    open fun isBaseAiValid(entity: CombatEntityAPI): Boolean {
        return !rejectsEveryBaseAiPick() && isValidTarget(entity)
    }

    open fun rejectsEveryBaseAiPick(): Boolean = false

    open fun isValid(): Boolean {
        return !Settings.weaponBlacklist.contains(weapon.id)
    }

    open fun forceFire(solution: FiringSolution?, baseDecision: Boolean): Boolean = false
    open fun advance() {}

    // Note: if true, advance will be called every frame, even if the weapon group is not set to autofire!
    open val advanceWhenTurnedOff: Boolean = false

    open fun keepsAutofireOn(): Boolean = false

    open fun holdsFireWithoutTarget(): Boolean = false

    companion object {
        fun forceAutofire(weapon: WeaponAPI) {
            val ship = weapon.ship ?: return
            if (ship.shipAI == null || ship.isHulk) return
            val group = ship.getWeaponGroupFor(weapon) ?: return
            if (!group.isAutofiring) group.toggleOn()
        }
    }
}