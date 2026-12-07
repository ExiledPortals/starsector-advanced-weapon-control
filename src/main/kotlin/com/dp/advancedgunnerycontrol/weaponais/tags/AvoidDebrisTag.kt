package com.dp.advancedgunnerycontrol.weaponais.tags

import com.fs.starfarer.api.combat.WeaponAPI

class AvoidDebrisTag(weapon: WeaponAPI) : WeaponAITagBase(weapon) {

    override fun isBaseAiOverridable(): Boolean = true

    override fun avoidDebris(): Boolean = true
}