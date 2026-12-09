package com.dp.advancedgunnerycontrol.weaponais.tags

import com.dp.advancedgunnerycontrol.weaponais.isPD
import com.fs.starfarer.api.combat.CombatEntityAPI
import com.fs.starfarer.api.combat.MissileAPI
import com.fs.starfarer.api.combat.ShipAPI
import com.fs.starfarer.api.combat.WeaponAPI

class PDAtFluxThresholdTag(weapon: WeaponAPI, private val threshold: Float) : WeaponAITagBase(weapon) {
    override fun isValidTarget(entity: CombatEntityAPI): Boolean {
        if (!isAboveThreshold()) return super.isValidTarget(entity)
        return (entity as? MissileAPI) != null || (entity as? ShipAPI)?.isFighter == true
    }

    override fun isBaseAiOverridable(): Boolean = isAboveThreshold()

    private fun isAboveThreshold(): Boolean = weapon.ship.fluxLevel > threshold

    override fun isValid(): Boolean {
        return isPD(weapon) && super.isValid()
    }
}