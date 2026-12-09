package com.dp.advancedgunnerycontrol.weaponais.tags

import com.dp.advancedgunnerycontrol.weaponais.FiringSolution
import com.fs.starfarer.api.Global
import com.fs.starfarer.api.combat.CombatEntityAPI
import com.fs.starfarer.api.combat.WeaponAPI

class ReduceRoFTag(weapon: WeaponAPI, factor: Float) : WeaponAITagBase(weapon) {

    private val extraDelay = weapon.cooldown * (factor - 1f)
    private var lastFiredAt = Float.NEGATIVE_INFINITY

    private val now: Float
        get() = Global.getCombatEngine()?.getTotalElapsedTime(false) ?: 0f

    override fun advance() {
        if (weapon.isFiring) lastFiredAt = now
    }

    override fun isBaseAiValid(entity: CombatEntityAPI): Boolean = false

    override fun shouldFire(solution: FiringSolution): Boolean = !isWaiting()

    override fun holdsFireWithoutTarget(): Boolean = isWaiting()

    override fun isBaseAiOverridable(): Boolean = true

    private fun isWaiting(): Boolean {
        if (weapon.isFiring) lastFiredAt = now
        return now - lastFiredAt <= extraDelay
    }
}
