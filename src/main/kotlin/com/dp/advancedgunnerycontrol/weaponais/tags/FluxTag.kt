package com.dp.advancedgunnerycontrol.weaponais.tags

import com.dp.advancedgunnerycontrol.weaponais.FiringSolution
import com.fs.starfarer.api.combat.CombatEntityAPI
import com.fs.starfarer.api.combat.WeaponAPI

class FluxTag(weapon: WeaponAPI, private val threshold: Float) : WeaponAITagBase(weapon) {
    override fun isValidTarget(entity: CombatEntityAPI): Boolean = true

    override fun isBaseAiValid(entity: CombatEntityAPI): Boolean = isFluxAllowed()

    override fun shouldFire(solution: FiringSolution): Boolean = isFluxAllowed()

    override fun holdsFireWithoutTarget(): Boolean = !isFluxAllowed()

    override fun isBaseAiOverridable(): Boolean = false

    private fun isFluxAllowed(): Boolean = (weapon.ship?.fluxLevel ?: 0f) <= threshold
}