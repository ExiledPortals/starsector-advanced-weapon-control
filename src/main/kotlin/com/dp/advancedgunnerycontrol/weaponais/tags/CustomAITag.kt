package com.dp.advancedgunnerycontrol.weaponais.tags

import com.fs.starfarer.api.combat.CombatEntityAPI
import com.fs.starfarer.api.combat.WeaponAPI

class CustomAITag(weapon: WeaponAPI) : WeaponAITagBase(weapon) {

    override fun isBaseAiOverridable(): Boolean = true

    override fun isBaseAiValid(entity: CombatEntityAPI): Boolean = false
}