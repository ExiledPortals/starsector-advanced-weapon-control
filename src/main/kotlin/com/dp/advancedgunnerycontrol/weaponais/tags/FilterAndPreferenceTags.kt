package com.dp.advancedgunnerycontrol.weaponais.tags

import com.dp.advancedgunnerycontrol.weaponais.FiringSolution
import com.dp.advancedgunnerycontrol.weaponais.hasPhaseCloak
import com.dp.advancedgunnerycontrol.weaponais.isPD
import com.fs.starfarer.api.combat.CombatEntityAPI
import com.fs.starfarer.api.combat.MissileAPI
import com.fs.starfarer.api.combat.ShipAPI
import com.fs.starfarer.api.combat.WeaponAPI

/** A tag that only narrows which targets are allowed: those the base rules allow and [keeps] accepts. */
abstract class FilterTag(weapon: WeaponAPI, private val keeps: (CombatEntityAPI) -> Boolean) : WeaponAITagBase(weapon) {
    override fun isValidTarget(entity: CombatEntityAPI): Boolean = super.isValidTarget(entity) && keeps(entity)
    override fun isBaseAiOverridable(): Boolean = true
}

/**
 * A tag that prefers targets [prefers] accepts, by dividing their priority by [multiplier], without forbidding the
 * rest. When only the vanilla AI's target can be used, it must be one of the preferred kind.
 */
abstract class PreferenceTag(
    weapon: WeaponAPI,
    private val multiplier: Float,
    private val prefers: (CombatEntityAPI) -> Boolean
) : WeaponAITagBase(weapon) {
    override fun computeTargetPriorityModifier(solution: FiringSolution): Float =
        if (prefers(solution.target)) 1f / multiplier else 1f

    override fun isBaseAiValid(entity: CombatEntityAPI): Boolean = prefers(entity)
    override fun isBaseAiOverridable(): Boolean = true
}

private fun isFighter(entity: CombatEntityAPI) = (entity as? ShipAPI)?.isFighter == true
private fun isNonFighterShip(entity: CombatEntityAPI) = (entity as? ShipAPI)?.isFighter == false

class FighterTag(weapon: WeaponAPI) : FilterTag(weapon, ::isFighter)

class NoFightersTag(weapon: WeaponAPI) : FilterTag(weapon, { !isFighter(it) })

class NoMissilesTag(weapon: WeaponAPI) : FilterTag(weapon, { it !is MissileAPI }) {
    override fun isValid(): Boolean = super.isValid() && isPD(weapon)
}

/** Overloaded: only ships that are overloaded or venting. */
class OverloadTag(weapon: WeaponAPI) : FilterTag(weapon, { entity ->
    val flux = (entity as? ShipAPI)?.fluxTracker
    flux?.isOverloaded == true || flux?.isVenting == true
})

/** Only targets without a shield or with their shield off. */
class ShieldsOff(weapon: WeaponAPI) : FilterTag(weapon, { (it as? ShipAPI)?.shield?.isOff != false })

class PrioritizeFightersTag(weapon: WeaponAPI, multiplier: Float) : PreferenceTag(weapon, multiplier, ::isFighter)

class PrioritizeMissilesTag(weapon: WeaponAPI, multiplier: Float) : PreferenceTag(weapon, multiplier, { it is MissileAPI })

class PrioritizeShipsTag(weapon: WeaponAPI, multiplier: Float) : PreferenceTag(weapon, multiplier, ::isNonFighterShip)

class TargetPhaseTag(weapon: WeaponAPI) : PreferenceTag(weapon, 50f, { (it as? ShipAPI)?.hasPhaseCloak() == true })
