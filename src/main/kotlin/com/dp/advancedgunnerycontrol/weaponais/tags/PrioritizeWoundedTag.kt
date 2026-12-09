package com.dp.advancedgunnerycontrol.weaponais.tags

import com.dp.advancedgunnerycontrol.weaponais.FiringSolution
import com.fs.starfarer.api.combat.WeaponAPI

class PrioritizeWoundedTag(weapon: WeaponAPI) : RankingTag(weapon) {
    override fun computeTargetPriorityModifier(solution: FiringSolution): Float {
        return solution.target.hullLevel * solution.target.hullLevel
    }
}