package com.dp.advancedgunnerycontrol.weaponais.tags

import com.dp.advancedgunnerycontrol.weaponais.FiringSolution
import com.fs.starfarer.api.combat.CombatEntityAPI
import com.fs.starfarer.api.combat.WeaponAPI
import org.lazywizard.lazylib.ext.minus

class RangeTag(weapon: WeaponAPI, private val threshold: Float) : WeaponAITagBase(weapon) {
    override fun computeTargetPriorityModifier(solution: FiringSolution): Float {
        return if (isInRange(solution.target)) 1.0f else 100f
    }

    override fun shouldFire(solution: FiringSolution): Boolean {
        return isInRange(solution.target)
    }

    override fun isBaseAiOverridable(): Boolean = true

    override fun isBaseAiValid(entity: CombatEntityAPI): Boolean {
        return isInRange(entity)
    }

    private fun isInRange(entity: CombatEntityAPI): Boolean {
        return (weapon.location - entity.location).length() - entity.collisionRadius <= threshold * weapon.range
    }
}