package com.dp.advancedgunnerycontrol.weaponais.tags

import com.fs.starfarer.api.combat.CombatEntityAPI
import com.fs.starfarer.api.combat.WeaponAPI

class ForceAutofireTag(weapon: WeaponAPI) : WeaponAITagBase(weapon) {
    override fun isValidTarget(entity: CombatEntityAPI): Boolean = true

    override fun isBaseAiOverridable(): Boolean = false

    override fun keepsAutofireOn(): Boolean = true

    override fun advance() {
        forceAutofire(weapon)
    }

    override val advanceWhenTurnedOff = true
}