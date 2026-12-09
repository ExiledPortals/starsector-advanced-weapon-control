package com.dp.advancedgunnerycontrol.weaponais.tags

import com.fs.starfarer.api.combat.WeaponAPI

class MergeTag(weapon: WeaponAPI) : WeaponAITagBase(weapon) {

    override fun isBaseAiOverridable(): Boolean = false

    override fun avoidDebris(): Boolean = true
}