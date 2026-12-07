package com.dp.advancedgunnerycontrol.weaponais.tags

import com.dp.advancedgunnerycontrol.weaponais.FiringSolution
import com.dp.advancedgunnerycontrol.weaponais.bigness
import com.dp.advancedgunnerycontrol.weaponais.isSmallHull
import com.dp.advancedgunnerycontrol.weaponais.isSmall
import com.fs.starfarer.api.combat.CombatEntityAPI
import com.fs.starfarer.api.combat.ShipAPI
import com.fs.starfarer.api.combat.WeaponAPI

class SmallShipTag(weapon: WeaponAPI) : WeaponAITagBase(weapon) {
    override fun isValidTarget(entity: CombatEntityAPI): Boolean {
        return (entity as? ShipAPI)?.let { isSmall(it) } ?: false
    }

    override fun isBaseAiValid(entity: CombatEntityAPI): Boolean {
        // the vanilla AI's pick is kept only if it is the kind of ship this tag is after (the same size line as the
        // strict setting), otherwise AGC picks a target itself and prefers the right size
        return entity is ShipAPI && isSmallHull(entity)
    }

    override fun computeTargetPriorityModifier(solution: FiringSolution): Float {
        val tgtShip = (solution.target as? ShipAPI) ?: return 10000f
        if (!isSmall(tgtShip)) return 10000f
        return bigness(tgtShip)
    }

    override fun shouldFire(solution: FiringSolution): Boolean {
        val tgtShip = (solution.target as? ShipAPI) ?: return false
        return isSmall(tgtShip)
    }

    override fun isBaseAiOverridable(): Boolean = true

    override fun avoidDebris(): Boolean = false
}