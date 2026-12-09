package com.dp.advancedgunnerycontrol.weaponais.tags

import com.dp.advancedgunnerycontrol.weaponais.FiringSolution
import com.fs.starfarer.api.combat.WeaponAPI

class DoNotShootTag(weapon: WeaponAPI): WeaponAITagBase(weapon) {
    override fun shouldFire(solution: FiringSolution): Boolean = false
    override fun holdsFireWithoutTarget(): Boolean = true
    override fun isBaseAiOverridable(): Boolean = false
}