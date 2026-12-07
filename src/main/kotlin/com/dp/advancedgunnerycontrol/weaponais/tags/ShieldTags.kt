package com.dp.advancedgunnerycontrol.weaponais.tags

import com.dp.advancedgunnerycontrol.settings.Settings
import com.dp.advancedgunnerycontrol.weaponais.FiringSolution
import com.dp.advancedgunnerycontrol.weaponais.computeShieldFactor
import com.dp.advancedgunnerycontrol.weaponais.computeTimeToTravel
import com.fs.starfarer.api.combat.CombatEntityAPI
import com.fs.starfarer.api.combat.ShipAPI
import com.fs.starfarer.api.combat.WeaponAPI

/**
 * The shared logic of the AvoidShields and TargetShields tags and their variants.
 *
 * The shield factor estimates how much of a shot would hit shields. Avoiding tags want it below [shieldThreshold],
 * targeting tags above it. With a [fluxThreshold] (the FT variants), any target is fine while the ship's flux is at or
 * below it. Only ships are judged: avoiding tags fire freely at missiles, targeting tags hold fire at them. Fighters
 * pass when the ignore-fighter-shields setting is on.
 */
abstract class ShieldTagBase(
    weapon: WeaponAPI,
    private val avoidShields: Boolean,
    private val shieldThreshold: Float,
    private val fluxThreshold: Float? = null
) : WeaponAITagBase(weapon) {

    private fun anyTargetAllowed(): Boolean = fluxThreshold != null && weapon.ship.fluxLevel <= fluxThreshold

    private fun isWanted(shieldFactor: Float): Boolean =
        if (avoidShields) shieldFactor < shieldThreshold else shieldFactor > shieldThreshold

    override fun isBaseAiValid(entity: CombatEntityAPI): Boolean =
        anyTargetAllowed() || isWanted(computeShieldFactor(entity, weapon))

    override fun computeTargetPriorityModifier(solution: FiringSolution): Float {
        if (avoidShields) return computeShieldFactor(solution.target, weapon) + 0.1f
        val ship = solution.target as? ShipAPI ?: return 1f
        return 1f / (computeShieldFactor(ship, weapon) + 0.5f)
    }

    override fun shouldFire(solution: FiringSolution): Boolean {
        if (anyTargetAllowed()) return true
        val ship = solution.target as? ShipAPI ?: return avoidShields
        if (Settings.ignoreFighterShields() && ship.isFighter) return true
        val timeToTravel = computeTimeToTravel(weapon, solution.aimPoint)
        return isWanted(computeShieldFactor(ship, weapon, timeToTravel))
    }

    override fun isBaseAiOverridable(): Boolean = true
}

/** AvoidShields, and AvdShields+ with a lower threshold. */
class AvoidShieldsTag(weapon: WeaponAPI, threshold: Float = Settings.avoidShieldsThreshold()) :
    ShieldTagBase(weapon, avoidShields = true, shieldThreshold = threshold)

/** TargetShields, and TgtShields+ with a lower threshold. */
class TargetShieldsTag(weapon: WeaponAPI, threshold: Float = Settings.targetShieldsThreshold()) :
    ShieldTagBase(weapon, avoidShields = false, shieldThreshold = threshold)

/** AvdShieldsFT: any target while flux is low, otherwise as AvoidShields. */
class AvoidShieldsAtFTTag(
    weapon: WeaponAPI,
    shieldThreshold: Float = Settings.avoidShieldsThreshold(),
    fluxThreshold: Float = Settings.avoidShieldsAtFT()
) : ShieldTagBase(weapon, avoidShields = true, shieldThreshold = shieldThreshold, fluxThreshold = fluxThreshold)

/** TgtShieldsFT: any target while flux is low, otherwise as TargetShields. */
class TargetShieldsAtFTTag(
    weapon: WeaponAPI,
    shieldThreshold: Float = Settings.targetShieldsThreshold(),
    fluxThreshold: Float = Settings.targetShieldsAtFT()
) : ShieldTagBase(weapon, avoidShields = false, shieldThreshold = shieldThreshold, fluxThreshold = fluxThreshold)
