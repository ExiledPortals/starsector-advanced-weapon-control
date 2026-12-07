package com.dp.advancedgunnerycontrol.weaponais.tags

import com.fs.starfarer.api.combat.CombatEntityAPI
import com.fs.starfarer.api.combat.ShipAPI
import com.fs.starfarer.api.combat.WeaponAPI

class OverloadTag(weapon: WeaponAPI) : WeaponAITagBase(weapon) {

    override fun isValidTarget(entity: CombatEntityAPI): Boolean {
        return ((entity as? ShipAPI)?.fluxTracker?.isOverloaded ?: false ||
                (entity as? ShipAPI)?.fluxTracker?.isVenting ?: false) &&
                super.isValidTarget(entity)
    }

    override fun isBaseAiOverridable(): Boolean = true

}