package com.dp.advancedgunnerycontrol.weaponais.tags

import com.dp.advancedgunnerycontrol.weaponais.isEnemyOf
import com.dp.advancedgunnerycontrol.weaponais.FiringSolution
import com.dp.advancedgunnerycontrol.weaponais.computeWeaponConeExposureRad
import com.dp.advancedgunnerycontrol.weaponais.getMaxSpreadForNextBurst
import com.fs.starfarer.api.Global
import com.fs.starfarer.api.combat.CollisionGridAPI
import com.fs.starfarer.api.combat.CombatEntityAPI
import com.fs.starfarer.api.combat.MissileAPI
import com.fs.starfarer.api.combat.ShipAPI
import com.fs.starfarer.api.combat.WeaponAPI
import org.lazywizard.lazylib.MathUtils
import org.lwjgl.util.vector.Vector2f
import kotlin.math.max

private const val DENSITY_RADIUS = 500f

class PrioritizeDense(weapon: WeaponAPI) : WeaponAITagBase(weapon) {
    override fun computeTargetPriorityModifier(solution: FiringSolution): Float {
        val entities = targetsNear(solution.aimPoint).filter { isEnemyOf(weapon.ship, it) }
        val density = entities.map { entity ->
            computeWeaponConeExposureRad(weapon.location, solution.aimPoint, max(10f, weapon.getMaxSpreadForNextBurst()), entity.location, entity.collisionRadius + 100f)
        }.sum() + 0.1f
        return 1f / (density * density)
    }

    private fun targetsNear(point: Vector2f): Collection<CombatEntityAPI> {
        val engine = Global.getCombatEngine() ?: return emptyList()
        val found = LinkedHashSet<CombatEntityAPI>()
        fun collect(grid: CollisionGridAPI?, accept: (Any?) -> Boolean) {
            val iterator = grid?.getCheckIterator(point, DENSITY_RADIUS * 2f, DENSITY_RADIUS * 2f) ?: return
            while (iterator.hasNext()) {
                val entity = iterator.next()
                if (accept(entity) && MathUtils.isWithinRange(entity as CombatEntityAPI, point, DENSITY_RADIUS)) found.add(entity)
            }
        }
        collect(engine.shipGrid) { it is ShipAPI }
        collect(engine.missileGrid) { it is MissileAPI }
        return found
    }

    override fun isBaseAiOverridable(): Boolean = true
}
