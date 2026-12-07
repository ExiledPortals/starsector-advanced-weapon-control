package com.dp.advancedgunnerycontrol.weaponais.tags

import com.dp.advancedgunnerycontrol.weaponais.isPD
import com.fs.starfarer.api.combat.CombatEntityAPI
import com.fs.starfarer.api.combat.MissileAPI
import com.fs.starfarer.api.combat.WeaponAPI

class NoMissilesTag(weapon: WeaponAPI) : WeaponAITagBase(weapon) {
    override fun isValidTarget(entity: CombatEntityAPI): Boolean {
        return super.isValidTarget(entity) && entity !is MissileAPI
    }

    override fun isBaseAiOverridable(): Boolean = true

    override fun isValid(): Boolean {
        return super.isValid() && isPD(weapon)
    }
}