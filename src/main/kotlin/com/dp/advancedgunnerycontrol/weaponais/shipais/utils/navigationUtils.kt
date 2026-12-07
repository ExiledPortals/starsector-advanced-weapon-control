package com.dp.advancedgunnerycontrol.weaponais.shipais.utils

import com.dp.advancedgunnerycontrol.weaponais.isEnemyOf
import com.dp.advancedgunnerycontrol.weaponais.shipais.ShipCommandWrapper
import com.dp.advancedgunnerycontrol.weaponais.deploymentPoints
import com.dp.advancedgunnerycontrol.weaponais.sizeAsFloat
import com.fs.starfarer.api.combat.ShipAPI
import com.fs.starfarer.api.combat.ShipCommand
import com.fs.starfarer.api.util.Misc
import org.lazywizard.lazylib.MathUtils
import org.lazywizard.lazylib.combat.CombatUtils
import org.lazywizard.lazylib.ext.minus
import org.lazywizard.lazylib.ext.plus
import org.lwjgl.util.vector.Vector2f
import kotlin.math.abs

const val SP_SCAN_RANGE = 10000f
const val NUMBER_OF_EXPLORATION_RAYS = 36
const val NUMBER_OF_EXPLORATION_POINTS_PER_RAY = 8
const val EXPLORATION_RAY_LENGTH = 5000f
const val EXPLORATION_RAY_SEGMENT_LENGTH = EXPLORATION_RAY_LENGTH / NUMBER_OF_EXPLORATION_POINTS_PER_RAY.toFloat()
const val POINT_SAFETY_EVAL_RANGE_MARGIN = 1000f

fun findSafePoint(ship: ShipAPI): Vector2f?{
    val enemies = dangerSourcesOf(CombatUtils.getShipsWithinRange(ship.location, SP_SCAN_RANGE).filter { isEnemyOf(ship, it) })
    // create a list with star pattern of trajectories (lists of points) around current location
    val possibleTrajectories = (0 until NUMBER_OF_EXPLORATION_RAYS).map { i ->
        val direction = Misc.getUnitVectorAtDegreeAngle(i.toFloat() / NUMBER_OF_EXPLORATION_RAYS.toFloat() * 360f)
        (0..NUMBER_OF_EXPLORATION_POINTS_PER_RAY).map { n ->
            val l = n.toFloat() * EXPLORATION_RAY_SEGMENT_LENGTH
            ship.location + Vector2f(l * direction.x, l * direction.y)
        }
    }
    return possibleTrajectories.minByOrNull { t ->
        t.map { evaluateDangerAtPoint(it, enemies) }.sum()
    }?.last()
}

/** What [evaluateDangerAtPoint] needs to know about an enemy, worked out once rather than for every point it rates. */
class DangerSource(val location: Vector2f, val averageRange: Float, val deploymentPoints: Float)

fun dangerSourcesOf(enemies: List<ShipAPI>): List<DangerSource> = enemies.map { enemy ->
    val averageRange = (enemy.allWeapons?.map { (it?.range ?: 1f) * (it?.sizeAsFloat() ?: 1f) }?.sum() ?: 1f) /
            (enemy.allWeapons?.map { it?.sizeAsFloat() ?: 1f }?.sum() ?: 1f)
    DangerSource(enemy.location, averageRange, enemy.deploymentPoints())
}

/**
 * returns a value roughly equal to the sum of the ordinance points of enemies, adjusted by distance to that point
 * the danger value for an individual ship is roughly 0~2 times its DP
 */
fun evaluateDangerAtPoint(point: Vector2f, enemies: List<DangerSource>, rangeSafetyMargin: Float = POINT_SAFETY_EVAL_RANGE_MARGIN): Float {
    return enemies.filter { enemy ->
        (enemy.location - point).length() < rangeSafetyMargin + enemy.averageRange
    }.map { enemy ->
        val avgRange = enemy.averageRange
        val distance = (enemy.location - point).length()
        (enemy.deploymentPoints + 0.5f) * (1000f / (distance + 1000f) + (avgRange + 1000f) / (avgRange + distance + 1000f))
    }.sum()
}

fun getInvertedCommands(command: ShipCommand): List<ShipCommand>{
    return when(command){
        ShipCommand.ACCELERATE -> listOf(ShipCommand.DECELERATE, ShipCommand.ACCELERATE_BACKWARDS)
        ShipCommand.DECELERATE -> listOf(ShipCommand.ACCELERATE, ShipCommand.ACCELERATE_BACKWARDS)
        ShipCommand.TURN_LEFT -> listOf(ShipCommand.TURN_RIGHT)
        ShipCommand.TURN_RIGHT -> listOf(ShipCommand.TURN_LEFT)
        ShipCommand.ACCELERATE_BACKWARDS -> listOf(ShipCommand.ACCELERATE, ShipCommand.DECELERATE)
        ShipCommand.STRAFE_LEFT -> listOf(ShipCommand.STRAFE_RIGHT)
        ShipCommand.STRAFE_RIGHT -> listOf(ShipCommand.STRAFE_LEFT)
        else -> listOf()
    }
}

class PointNavigator(private val ship: ShipAPI){
    companion object{
        const val DEFAULT_APPROACH_DISTANCE = 50f
        const val FACING_TOLERANCE = 4f
        const val ANGULAR_VEL_TOLERANCE = 1f
        const val DELTA_FACING_THRESHOLD = 45f // should start accelerating if deltaFacing is below threshold
        private fun commandFromDirection(isPositiveDirection: Boolean): ShipCommand{
            return if(isPositiveDirection) ShipCommand.TURN_LEFT else ShipCommand.TURN_RIGHT
        }
    }

    private val timeToComeToStop
        get() = ship.velocity.length() / ship.deceleration
    private val distToComeToStop
        get() = 0.5f * ship.velocity.length() * timeToComeToStop

    fun generateCommandsToMoveToPoint(point: Vector2f): List<ShipCommandWrapper>{
        return generateCommandsImpl(point, ShipCommand.ACCELERATE, 0f)
    }

    fun generateCommandsToMoveToPointBackwards(point: Vector2f): List<ShipCommandWrapper>{
        return generateCommandsImpl(point, ShipCommand.ACCELERATE_BACKWARDS, 180f)
    }

    private fun generateCommandsImpl(point: Vector2f, accelCommand: ShipCommand, angleOffset: Float): List<ShipCommandWrapper>{
        val distance = (ship.location - point).length()
        val toReturn = mutableListOf<ShipCommandWrapper>()
        if(distance < DEFAULT_APPROACH_DISTANCE) return emptyList()
        val facingToTarget = Misc.normalizeAngle(Misc.getAngleInDegrees(ship.location, point) + angleOffset)
        // signed shortest turn, positive is counterclockwise (TURN_LEFT)
        val rotation = MathUtils.getShortestRotation(ship.facing, facingToTarget)
        val deltaFacingAbs = abs(rotation)
        val shouldTurnInPositiveDirection = rotation > 0f

        // At most one turn command: the game applies both turns if given both, and the caller blocks the inverse of
        // every command, which would then drop all turning for the frame.
        determineTurningCommand(deltaFacingAbs, shouldTurnInPositiveDirection)?.let {
            toReturn.add(ShipCommandWrapper(it))
        }

        if(deltaFacingAbs < DELTA_FACING_THRESHOLD){
            val command = if(distance < distToComeToStop) ShipCommand.DECELERATE else accelCommand
            toReturn.add(ShipCommandWrapper(command))
        }

        return toReturn
    }

    /**
     * Turns toward the target, or against the current rotation to brake once the ship would otherwise overshoot.
     * Braking is a counter-turn, which the game applies at the full turn acceleration the projection below assumes.
     */
    private fun determineTurningCommand(deltaFacingAbs: Float, isPositiveDirection: Boolean): ShipCommand?{
        val deltaFacing = if(isPositiveDirection) deltaFacingAbs else -deltaFacingAbs
        if(deltaFacingAbs < FACING_TOLERANCE && abs(ship.angularVelocity) < ANGULAR_VEL_TOLERANCE) return null
        val isTurningInCorrectDirection = deltaFacing * ship.angularVelocity > 0
        if(!isTurningInCorrectDirection) return commandFromDirection(isPositiveDirection)
        val timeToNeutralAngularVel = abs(ship.angularVelocity) / ship.turnAcceleration
        val projectedDeltaFacing = 0.5f * ship.angularVelocity * timeToNeutralAngularVel
        return if(abs(projectedDeltaFacing) < deltaFacingAbs){
            commandFromDirection(isPositiveDirection)
        }else{
            commandFromDirection(!isPositiveDirection)
        }
    }
}



