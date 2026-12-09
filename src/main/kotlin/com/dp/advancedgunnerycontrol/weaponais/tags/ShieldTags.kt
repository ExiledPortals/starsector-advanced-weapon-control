package com.dp.advancedgunnerycontrol.weaponais.tags

import com.dp.advancedgunnerycontrol.settings.Settings
import com.dp.advancedgunnerycontrol.weaponais.FiringSolution
import com.dp.advancedgunnerycontrol.weaponais.computeShieldFactor
import com.dp.advancedgunnerycontrol.weaponais.computeTimeToTravel
import com.fs.starfarer.api.combat.CombatEntityAPI
import com.fs.starfarer.api.combat.ShipAPI
import com.fs.starfarer.api.combat.WeaponAPI

abstract class ShieldTagBase(
    weapon: WeaponAPI,
    private val avoidShields: Boolean,
    private val shieldThreshold: Float,
    private val fluxThreshold: Float? = null
) : WeaponAITagBase(weapon) {

    private fun anyTargetAllowed(): Boolean = fluxThreshold != null && weapon.ship.fluxLevel <= fluxThreshold

    private fun isWanted(shieldFactor: Float): Boolean =
        if (avoidShields) shieldFactor < shieldThreshold else shieldFactor > shieldThreshold

    private fun ignoresShieldsOf(entity: CombatEntityAPI): Boolean =
        Settings.ignoreFighterShields() && (entity as? ShipAPI)?.isFighter == true

    override fun isBaseAiValid(entity: CombatEntityAPI): Boolean =
        anyTargetAllowed() || ignoresShieldsOf(entity) || isWanted(computeShieldFactor(entity, weapon))

    override fun computeTargetPriorityModifier(solution: FiringSolution): Float {
        if (ignoresShieldsOf(solution.target)) return 1f
        if (avoidShields) return computeShieldFactor(solution.target, weapon) + 0.1f
        val ship = solution.target as? ShipAPI ?: return 1f
        return 1f / (computeShieldFactor(ship, weapon) + 0.5f)
    }

    override fun shouldFire(solution: FiringSolution): Boolean {
        if (anyTargetAllowed()) return true
        val ship = solution.target as? ShipAPI ?: return avoidShields
        if (ignoresShieldsOf(ship)) return true
        val timeToTravel = computeTimeToTravel(weapon, solution.aimPoint)
        return isWanted(computeShieldFactor(ship, weapon, timeToTravel))
    }

    override fun isBaseAiOverridable(): Boolean = true
}

class AvoidShieldsTag(weapon: WeaponAPI, threshold: Float = Settings.avoidShieldsThreshold()) :
    ShieldTagBase(weapon, avoidShields = true, shieldThreshold = threshold)

class TargetShieldsTag(weapon: WeaponAPI, threshold: Float = Settings.targetShieldsThreshold()) :
    ShieldTagBase(weapon, avoidShields = false, shieldThreshold = threshold)

// Allows targeting of anything when flux < fluxThreshold, otherwise avoids shields. Always prioritises by target shield factor
class AvoidShieldsAtFTTag(
    weapon: WeaponAPI,
    shieldThreshold: Float = Settings.avoidShieldsThreshold(),
    fluxThreshold: Float = Settings.avoidShieldsAtFT()
) : ShieldTagBase(weapon, avoidShields = true, shieldThreshold = shieldThreshold, fluxThreshold = fluxThreshold)

// Allows targeting of anything when flux < fluxThreshold, otherwise target shields. Always prioritises by target shield factor
class TargetShieldsAtFTTag(
    weapon: WeaponAPI,
    shieldThreshold: Float = Settings.targetShieldsThreshold(),
    fluxThreshold: Float = Settings.targetShieldsAtFT()
) : ShieldTagBase(weapon, avoidShields = false, shieldThreshold = shieldThreshold, fluxThreshold = fluxThreshold)
