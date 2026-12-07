package com.dp.advancedgunnerycontrol.weaponais.tags

import com.dp.advancedgunnerycontrol.weaponais.FiringSolution
import com.fs.starfarer.api.Global
import com.fs.starfarer.api.combat.CombatEntityAPI
import com.fs.starfarer.api.combat.WeaponAPI

class ReduceRoFTag(weapon: WeaponAPI, factor: Float) : WeaponAITagBase(weapon) {

    private val totalCooldown = weapon.cooldown * factor
    private var lastFiredAt = Float.NEGATIVE_INFINITY

    private val now: Float
        get() = Global.getCombatEngine()?.getTotalElapsedTime(false) ?: 0f

    // Called every frame the weapon's AI runs, with or without a target, so the time since the last shot keeps counting
    // while nothing is in range or another tag holds fire.
    override fun advance() {
        if (weapon.isFiring) lastFiredAt = now
    }

    // Only the timing of shots changes, so whatever the vanilla AI targets is fine.
    override fun isBaseAiValid(entity: CombatEntityAPI): Boolean = true

    override fun computeTargetPriorityModifier(solution: FiringSolution): Float = 1f

    override fun shouldFire(solution: FiringSolution): Boolean {
        if (weapon.isFiring) lastFiredAt = now
        return now - lastFiredAt > totalCooldown
    }

    override fun isBaseAiOverridable(): Boolean = false

    override fun avoidDebris(): Boolean = false
}
