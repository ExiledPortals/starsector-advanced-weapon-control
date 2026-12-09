package com.dp.advancedgunnerycontrol.weaponais.tags

import com.dp.advancedgunnerycontrol.weaponais.FiringSolution
import com.dp.advancedgunnerycontrol.weaponais.computeTimeToTravel
import com.dp.advancedgunnerycontrol.weaponais.hasPhaseCloak
import com.fs.starfarer.api.combat.CombatEntityAPI
import com.fs.starfarer.api.combat.ShipAPI
import com.fs.starfarer.api.combat.ShipSystemAPI
import com.fs.starfarer.api.combat.WeaponAPI

class AvoidPhaseTag(weapon: WeaponAPI) : WeaponAITagBase(weapon) {

    override fun isBaseAiValid(entity: CombatEntityAPI): Boolean {
        if (entity !is ShipAPI) return true
        return !entity.hasPhaseCloak()
    }

    override fun computeTargetPriorityModifier(solution: FiringSolution): Float =
        if (mayBePhasedWhenShotConnects(solution)) 1000f else 1f


    override fun shouldFire(solution: FiringSolution): Boolean = !mayBePhasedWhenShotConnects(solution)

    override fun isBaseAiOverridable(): Boolean = true

    private fun mayBePhasedWhenShotConnects(solution: FiringSolution): Boolean {
        if (solution.target !is ShipAPI) return false
        if (!solution.target.hasPhaseCloak()) return false
        val phase = solution.target.phaseCloak ?: return false
        val flux = solution.target.fluxTracker ?: return false
        val ttt = computeTimeToTravel(weapon, solution.aimPoint)
        if (phase.isChargedown) return isPhasedAgainOrStill(phase, ttt)
        return if (phase.isActive) {
            val canMaintainPhase = ((flux.currFlux + ttt * phase.fluxPerSecond) < flux.maxFlux)
            val canRePhase = phase.cooldown < ttt
            // may be phased if it can maintain phase or leave phase and re-phase until shot connects
            canMaintainPhase || canRePhase
        } else {
            val canPhase = phase.cooldownRemaining < ttt
            val isOverloadedOrVenting = flux.overloadTimeRemaining > ttt || (flux.isVenting && flux.timeToVent > ttt)
            canPhase && !isOverloadedOrVenting
        }
    }

    private fun isPhasedAgainOrStill(phase: ShipSystemAPI, ttt: Float): Boolean {
        val chargedownLeft = phase.effectLevel * phase.chargeDownDur
        val phasedTimeLeft = chargedownLeft - PHASED_ABOVE_EFFECT_LEVEL * phase.chargeDownDur
        return ttt < phasedTimeLeft || ttt > chargedownLeft + phase.cooldown
    }

    companion object {
        private const val PHASED_ABOVE_EFFECT_LEVEL = 0.5f
    }
}