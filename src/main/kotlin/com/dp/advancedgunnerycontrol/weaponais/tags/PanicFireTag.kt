package com.dp.advancedgunnerycontrol.weaponais.tags

import com.dp.advancedgunnerycontrol.weaponais.FiringSolution
import com.fs.starfarer.api.combat.WeaponAPI

class PanicFireTag(weapon: WeaponAPI, private val threshold: Float) : WeaponAITagBase(weapon) {
    override fun isBaseAiOverridable(): Boolean = true

    override fun forceFire(solution: FiringSolution?, baseDecision: Boolean): Boolean {
        return keepsAutofireOn() && solution != null
    }

    override fun keepsAutofireOn(): Boolean = weapon.ship.hullLevel < threshold

    override val advanceWhenTurnedOff: Boolean = true

    override fun advance() {
        if (keepsAutofireOn()) forceAutofire(weapon)
    }
}