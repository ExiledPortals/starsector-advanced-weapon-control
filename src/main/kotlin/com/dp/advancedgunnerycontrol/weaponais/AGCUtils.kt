@file:Suppress("FunctionName")

package com.dp.advancedgunnerycontrol.weaponais

import com.dp.advancedgunnerycontrol.settings.Settings
import com.fs.starfarer.api.Global
import com.fs.starfarer.api.combat.*
import com.fs.starfarer.api.impl.campaign.ids.HullMods
import org.lazywizard.lazylib.CollisionUtils
import org.lazywizard.lazylib.MathUtils
import org.lazywizard.lazylib.VectorUtils
import org.lazywizard.lazylib.ext.minus
import org.lazywizard.lazylib.ext.plus
import org.lwjgl.util.vector.Vector2f
import java.util.*
import kotlin.math.*

// Math.toRadians only works on doubles, which is annoying....
const val degToRad: Float = PI.toFloat() / 180f

data class FiringSolution(
    val target: CombatEntityAPI,

    // Point at which the weapon should aim to hit
    // the target dead center, under the assumption
    // that target velocity is constant.
    val aimPoint: Vector2f
)

fun ShipAPI.hasPhaseCloak(): Boolean{
    return hullSpec.isPhase && phaseCloak != null
}

fun WeaponAPI.getMaxSpreadForNextBurst(): Float{
    spec ?: return currSpread
    if(spec.burstSize <= 1) return currSpread
    val mrm = ship.mutableStats?.maxRecoilMult?.mult ?: 1f
    val rbm = ship.mutableStats?.recoilPerShotMult?.mult ?: 1f
    return min(spec.maxSpread * mrm, currSpread + (spec.burstSize - 1).toFloat() * spec.spreadBuildup * rbm)
}

fun Vector2f.normaliseNoThrow(): Vector2f{
    if (x == 0f && y == 0f) {
        x = 1f
        return this
    }
    normalise()
    return this
}

/**
 * compute angular width of given entity that lies within given cone
 * @return an approximated angular width in rad
 */
fun computeWeaponConeExposureRad(weaponLoc: Vector2f, aimPoint: Vector2f, spreadDeg: Float, targetLoc: Vector2f, collRadius: Float): Float{
    return PolarEntityInWeaponCone(weaponLoc, aimPoint, spreadDeg, targetLoc, collRadius).getUnobstructedLength()
}
data class PositionWithRadius(val location: Vector2f, val radius: Float)

fun computeWeaponConeExposureForAllies(weaponLoc: Vector2f, aimPoint: Vector2f, spreadDeg: Float,
                                     alliedObjects: List<PositionWithRadius>, otherObjects: List<PositionWithRadius>) : Float{
    val allies = alliedObjects.map { PolarEntityInWeaponCone(weaponLoc, aimPoint, spreadDeg, it.location, it.radius) }.filter { it.isValid() }
    val others = otherObjects.map { PolarEntityInWeaponCone(weaponLoc, aimPoint, spreadDeg, it.location, it.radius)  }.filter { it.isValid() }
    allies.forEach { ally ->
        others.forEach{ other ->
            ally.obstructWith(other)
        }
    }
    return allies.map { it.getUnobstructedLength() }.sum()
}

operator fun Vector2f.times(other: Vector2f): Float{
    return x * other.x + y * other.y
}

typealias FPair = Pair<Float, Float>

data class Segment(var distance: Float, var extent: FPair)

/**
 * representation of an entity (or entities) in polar coordinates, relative to given line
 * this is used to represent entities in a weapon cone
 * a coordinate of 0 means perfectly aligned with weapon facing
 *
 */
class PolarEntityInWeaponCone(weaponLoc: Vector2f, aimPoint: Vector2f, spreadDeg: Float, targetLoc: Vector2f, radius: Float){
    companion object{

        enum class OverlapType{COMPLETE_BLOCK, NO_OVERLAP, PARTIAL_LEFT, PARTIAL_RIGHT, CENTER, ERROR}

        fun obstructionType(entity: FPair, obstruction: FPair): OverlapType{
            return when{
                obstruction.first > obstruction.second || entity.first > entity.second -> OverlapType.ERROR
                // obstruction completely blocks
                // e      |-------|
                // o   |-------------|
                obstruction.first <= entity.first && obstruction.second >= entity.second -> OverlapType.COMPLETE_BLOCK
                // no overlap
                // e |-------|
                // o           |--------|
                obstruction.first >= entity.second -> OverlapType.NO_OVERLAP
                // no overlap
                // e            |-------|
                // o |--------|
                obstruction.second <= entity.first -> OverlapType.NO_OVERLAP
                // partial overlap
                // e |-------|
                // o      |--------|
                entity.first <= obstruction.first && entity.second >= obstruction.first && obstruction.second >= entity.second -> OverlapType.PARTIAL_RIGHT
                // partial overlap
                // e     |-------|
                // o |--------|
                obstruction.first <= entity.first && obstruction.second >= entity.first && entity.second >= obstruction.second -> OverlapType.PARTIAL_LEFT
                // obstruction in middle
                // e |----------------|
                // o    |--------|
                else -> OverlapType.CENTER
            }
        }
        fun computeExtendInCone(weaponLoc: Vector2f, aimPoint: Vector2f, spreadDeg: Float, targetLoc: Vector2f, radius: Float): Segment{
            val dist = (weaponLoc - targetLoc).length() + 0.01f
            val targetFacing = (targetLoc - weaponLoc).times_(1f / dist)
            val weaponFacing = (aimPoint - weaponLoc).normaliseNoThrow()
            if (targetFacing * weaponFacing < 0f && dist > radius) return Segment(dist, Pair(0f, 0f))
            val width = radius / dist
            val xDir = Vector2f(weaponFacing.y, -weaponFacing.x) // arbitrary direction orthogonal to weapon facing
            val offset = targetFacing * xDir
            val halfSpread = spreadDeg * degToRad / 2f
            val left = (offset - width/2f).coerceIn(-halfSpread, halfSpread)
            val right = (offset + width/2f).coerceIn(-halfSpread, halfSpread)
            return Segment(dist, Pair(left, right))
        }

        fun obstruct(entity: Segment, obstruction: Segment): List<Segment>{
            if(obstruction.distance > entity.distance) return listOf(entity)
            return when(obstructionType(entity.extent, obstruction.extent)){
                OverlapType.COMPLETE_BLOCK-> emptyList()
                OverlapType.NO_OVERLAP -> listOf(entity)
                OverlapType.PARTIAL_RIGHT -> listOf(Segment(entity.distance, FPair(entity.extent.first, obstruction.extent.first)))
                OverlapType.PARTIAL_LEFT -> listOf(Segment(entity.distance, FPair(obstruction.extent.second, entity.extent.second))) // listOf(FPair(obstruction.second, entity.second))
                OverlapType.CENTER -> listOf(
                    Segment(entity.distance, FPair(entity.extent.first, obstruction.extent.first)),
                    Segment(entity.distance, FPair(obstruction.extent.second, entity.extent.second))
                )
                OverlapType.ERROR -> {
                    // Global.getLogger(this::class.java).error("Invalid Overlap type")
                    // throw IllegalStateException("Polar Entity with invalid edges")
                    emptyList()
                }
            }
        }
    }

    fun isValid(): Boolean{
        return originalSegment.extent.second - originalSegment.extent.first > 0f
    }

    // starting and ending point in polar coordinates that is within cone

    private val originalSegment = computeExtendInCone(weaponLoc, aimPoint, spreadDeg, targetLoc, radius)
    private var segments = listOf(originalSegment)

    fun obstructWith(obstruction: PolarEntityInWeaponCone){
        val newExtent = mutableListOf<Segment>()
        segments.forEach {
            newExtent.addAll(obstruct(it, obstruction.originalSegment))
        }
        segments = newExtent
    }

    fun getUnobstructedLength(): Float{
        val toReturn = segments.map { it.extent.second - it.extent.first }.sum()
        return toReturn
    }

}

fun isPD(weapon: WeaponAPI): Boolean {
    if (weapon.hasAIHint(WeaponAPI.AIHints.PD) || weapon.hasAIHint(WeaponAPI.AIHints.PD_ONLY)
    ) return true
    return ((weapon.ship?.variant?.hasHullMod("pointdefenseai") == true)
            && (weapon.size == WeaponAPI.WeaponSize.SMALL) && (weapon.type != WeaponAPI.WeaponType.MISSILE))
}

fun isAimable(weapon: WeaponAPI): Boolean {
    return weapon.spec?.trackingStr?.lowercase(Locale.getDefault()) in setOf(null, "", "none") &&
            !(weapon.hasAIHint(WeaponAPI.AIHints.DO_NOT_AIM))
}

fun isInvalid(aiPlugin: AutofireAIPlugin): Boolean {
    (aiPlugin as? SpecificAIPluginBase)?.let {
        if (it.weapon.id in Settings.weaponBlacklist) return true
        return !it.isValid()
    }
    // if it's note one of my plugins it's safe to assume that it's valid (at least it's not my job)
    return false
}

fun ammoLevel(weapon: WeaponAPI): Float {
    if (!weapon.usesAmmo()) return 1.0f
    return weapon.ammo.toFloat() / weapon.maxAmmo.toFloat()
}

const val bignessFrigate = 0.5f
const val bignessDestroyer = 2f
const val bignessCruiser = 5f
const val bignessCapital = 20f
const val bignessFighter = 0.1f
fun isBig(ship: ShipAPI): Boolean {
    if (!Settings.strictBigSmall()) return true
    return bigness(ship) > bignessFrigate + 0.1f
}

fun isSmall(ship: ShipAPI): Boolean {
    if (!Settings.strictBigSmall()) return true
    return bigness(ship) < bignessCruiser - 0.1f
}

fun bigness(ship: ShipAPI): Float {
    return when (ship.hullSize) {
        ShipAPI.HullSize.FRIGATE -> bignessFrigate
        ShipAPI.HullSize.DESTROYER -> bignessDestroyer
        ShipAPI.HullSize.CRUISER -> bignessCruiser
        ShipAPI.HullSize.CAPITAL_SHIP -> bignessCapital
        else -> bignessFighter
    }
}

const val NEUTRAL_OWNER = 100

fun isEnemyOf(self: CombatEntityAPI, other: CombatEntityAPI): Boolean =
    other.owner != self.owner && other.owner != NEUTRAL_OWNER && self.owner != NEUTRAL_OWNER

fun isHostile(entity: CombatEntityAPI, shooter: ShipAPI): Boolean {
    if((entity as? ShipAPI)?.variant?.hasHullMod(HullMods.VASTBULK) == true) return false
    return isEnemyOf(shooter, entity)
}

fun getNeutralPosition(weapon: WeaponAPI): Vector2f {
    return weapon.location + (vectorFromAngleDeg(weapon.ship.facing) times_ 100f)
}

fun isOpportuneTarget(solution: FiringSolution?, weapon: WeaponAPI): Boolean {
    val target = solution?.target as? ShipAPI ?: return false
    val p = solution.aimPoint
    if (!isOpportuneType(target, weapon)) return false
    var trackingFactor = when (weapon.spec?.trackingStr?.lowercase(Locale.getDefault())) {
        "none" -> 1.0f
        "very poor" -> 1.25f
        "poor" -> 1.5f
        "medium" -> 2.0f
        "special" -> 2.0f
        "good" -> 2.5f
        "excellent" -> 3.0f
        else -> 1.0f
    } * 0.2f * Settings.opportunistModifier()
    if (weapon.id?.contains("sabot") == true) trackingFactor *= 3
    if (target.maxSpeed > weapon.projectileSpeed * trackingFactor) return false
    val ttt = (weapon.location - p).length() / weapon.projectileSpeed
    val ammoLessModifier = if (!weapon.usesAmmo()) 1.0f else if (weapon.ammoTracker.reloadSize > 0f) 0.5f else 0.1f
    return ((p - weapon.location).length() - effectiveCollRadius(target) * ammoLessModifier + ttt * target.maxSpeed * 0.1f / ammoLessModifier) <= weapon.range * 0.95f * Settings.opportunistModifier()
}

private fun isOpportuneType(target: ShipAPI, weapon: WeaponAPI): Boolean {
    if (weapon.spec?.primaryRoleStr?.lowercase(Locale.getDefault()) == "finisher") {
        return isDefenseless(target, weapon)
    }
    if (weapon.damageType == DamageType.HIGH_EXPLOSIVE || weapon.damageType == DamageType.FRAGMENTATION) {
        return computeShieldFactor(target, weapon) < Settings.opportunistHEThreshold()
    }
    if (weapon.damageType == DamageType.KINETIC) {
        return computeShieldFactor(target, weapon) > Settings.opportunistKineticThreshold()
    }
    return true
}

/**
 * @return [0.01...~1.0] a small value if target is unshielded, has shields off or is at high flux
 */
fun computeShieldFactor(tgtShip: CombatEntityAPI, weapon: WeaponAPI, ttt: Float = 1f): Float {
    if (tgtShip.shield == null || (tgtShip.shield.type != ShieldAPI.ShieldType.FRONT && tgtShip.shield.type != ShieldAPI.ShieldType.OMNI)) {
        return 0.01f
    }
    if (isDefenseless(tgtShip, weapon)) return 0.01f
    return computeFluxBasedShieldFactor(tgtShip) * computeShieldFacingFactor(tgtShip, weapon, ttt)
}

fun computeFluxBasedShieldFactor(tgtShip: CombatEntityAPI): Float {
    return (1.0f - ((tgtShip as? ShipAPI)?.fluxLevel ?: 1f)) * (if (tgtShip.shield?.isOn == true) 1.0f else 0.75f)
}

/**
 * @return a factor between 0.01f (shot will bypass shields) and 1f (shot will hit shields). A value in between if it's unclear
 */
fun computeShieldFacingFactor(tgtShip: CombatEntityAPI, weapon: WeaponAPI, ttt: Float): Float {
    // Note: Angles in Starsector are always 0..360, 0 means east/right
    val shield = tgtShip.shield ?: return 0.01f
    if (shield.type == ShieldAPI.ShieldType.OMNI && shield.isOff) {
        return 0.9f // Turned off omni shields means we don't know shit
    }
    val sCov = 0.5f * min(shield.arc, shield.activeArc + (ttt / shield.unfoldTime) * shield.arc)
    val shotAngle = VectorUtils.getAngle(weapon.location, shield.location)
    val flankingAngle = abs(180f - abs(shotAngle - shield.facing)) - computeShieldTurnDuring(tgtShip, shield, ttt)
    return 1.0f - min(
        1.0f,
        max(0.01f, (flankingAngle - sCov) / 15.0f)
    ) // missing the shields by 15° or more means bypassing shot
}

private const val OMNI_SHIELD_TURN_SCALE = 100.0

private fun computeShieldTurnDuring(tgtShip: CombatEntityAPI, shield: ShieldAPI, ttt: Float): Float {
    if (shield.type != ShieldAPI.ShieldType.OMNI) return 0f
    val turnRateMult = (tgtShip as? ShipAPI)?.mutableStats?.shieldTurnRateMult?.modifiedValue ?: 1f
    val degreesPerSecond = Math.toDegrees(OMNI_SHIELD_TURN_SCALE * turnRateMult / max(shield.radius, 1f)).toFloat()
    return degreesPerSecond * ttt
}

fun computeTimeToTravel(weapon: WeaponAPI, tgt: Vector2f, leadingFactor: Float = 1f): Float {
    return ((weapon.location - tgt).length() / (weapon.projectileSpeed * leadingFactor)) + computeRemainingChargeUpTime(
        weapon
    )
}

fun computeRemainingChargeUpTime(weapon: WeaponAPI): Float {
    return max(weapon.spec.chargeTime, weapon.spec.beamChargeupTime) * (1f - weapon.chargeLevel)
}

fun getTotalArmor(armor: ArmorGridAPI): Float {
    val horizontalCells = armor.leftOf + armor.rightOf
    val verticalCells = armor.above + armor.below
    var sum = 0f
    for (i in 0 until horizontalCells) {
        for (j in 0 until verticalCells) {
            sum += armor.getArmorFraction(i, j)
        }
    }
    return sum * armor.maxArmorInCell
}

private val beamHitStrengthMult: Float by lazy { Global.getSettings().getFloat("dpsToHitStrengthMult") }
private val minArmorDamageFraction: Float by lazy { 1f - Global.getSettings().getFloat("maxArmorDamageReduction") }

fun computeWeaponEffectivenessVsArmor(weapon: WeaponAPI, armor: Float): Float {
    var effectiveDmg = if (weapon.isBeam) weapon.damage.damage * beamHitStrengthMult else weapon.damage.damage
    effectiveDmg *= when (weapon.damageType) {
        DamageType.FRAGMENTATION -> 0.25f
        DamageType.KINETIC -> 0.5f
        DamageType.HIGH_EXPLOSIVE -> 2.0f
        else -> 1.0f
    }
    return max(effectiveDmg / (effectiveDmg + armor), minArmorDamageFraction)
}

fun getMaxTotalArmor(armor: ArmorGridAPI): Float {
    val horizontalCells = armor.leftOf + armor.rightOf
    val verticalCells = armor.above + armor.below
    return horizontalCells * verticalCells * armor.maxArmorInCell
}

/**
 * returns the location where the shot is predicted to impact, transformed to be relative to the current
 * target position, under the assumption that the target is approximately circular
 * @param predictedLocation: location where the target will be at the time the shot is estimated to connect
 */
fun predictImpactLocationInTgtCoordinates(target: CombatEntityAPI, firingWeapon: WeaponAPI, predictedLocation: Vector2f? = null): Vector2f{
    val locationAtImpactTime = predictedLocation ?: target.location
    val positionDelta = locationAtImpactTime - target.location
    val vecToTarget = locationAtImpactTime - firingWeapon.location
    // vec from weapon to target bound
    vecToTarget.scale(1f - (target.collisionRadius / vecToTarget.length()))
    val predictedPointOnCollisionCircle = firingWeapon.location + vecToTarget - positionDelta
    return CollisionUtils.getCollisionPoint(predictedPointOnCollisionCircle, target.location, target) ?: predictedPointOnCollisionCircle
}

fun predictEffectiveArmorAtImpact(target: CombatEntityAPI, firingWeapon: WeaponAPI, predictedLocation: Vector2f? = null) : Float{
    val armor = (target as? ShipAPI)?.armorGrid ?: return 0f
    val impactLocation = predictImpactLocationInTgtCoordinates(target, firingWeapon, predictedLocation)
    val (x, y) = armor.getCellAtLocation(impactLocation) ?: return armor.armorRating
    return max(computeEffectiveArmorAroundIndex(armor, x, y), armor.armorRating * 0.05f)
}

fun computeEffectiveArmorAroundIndex(armor: ArmorGridAPI, x: Int, y: Int) : Float{
    fun getWeighted(x2: Int, y2: Int): Float{
        val a = armor.getArmorValue(x2, y2)
        val distance = (abs(x - x2) * abs(x - x2)) + (abs(y - y2) * abs(y - y2))
        return when{
            distance <= 2 -> a
            distance <= 5 -> 0.5f * a
            else -> 0f
        }
    }
    var toReturn = 0f
    for(x2 in x - 2 until x + 3){
        for(y2 in y - 2 until y + 3){
            toReturn += getWeighted(x2, y2)
        }
    }
    return toReturn
}
private fun isDefenseless(target: CombatEntityAPI, weapon: WeaponAPI): Boolean {
    if (target !is ShipAPI) return true
    if (target.shield == null && target.phaseCloak == null) return true
    target.fluxTracker?.let {
        if (it.isOverloadedOrVenting) {
            return max(it.overloadTimeRemaining, it.timeToVent) >=
                    ((target.location - weapon.location).length() / weapon.projectileSpeed)
        }
    }
    return false
}

fun isValidPDTargetForWeapon(target: CombatEntityAPI?, weapon: WeaponAPI): Boolean {
    if (weapon.hasAIHint(WeaponAPI.AIHints.IGNORES_FLARES) && (target as? MissileAPI)?.isFlare == true) {
        return false
    }
    return (target is MissileAPI || ((target as? ShipAPI)?.isFighter == true))
}

fun vectorFromAngleDeg(angle: Float): Vector2f {
    return Vector2f(cos(angle * degToRad), sin(angle * degToRad))
}

fun degFromVector(vec: Vector2f): Float {
    return atan2(vec.y, vec.x) / degToRad
}

fun mapBooleanToSpecificString(boolValue: Boolean, trueString: String, falseString: String): String {
    return if (boolValue) {
        trueString
    } else {
        falseString
    }
}

// Why doesn't Vector2f support this naturally? Note: infix and _ rather than operator in case this ever gets added
internal infix fun Vector2f.times_(d: Float): Vector2f {
    return Vector2f(d * x, d * y)
}

fun ShipAPI.deploymentPoints(): Float = fleetMember?.deploymentPointsCost ?: hullSpec?.suppliesToRecover ?: 0f

fun ShipAPI.determineUniversalShipTarget(): ShipAPI?{
    shipTarget?.let { return it }
    if(this.isStationModule){
        return this.parentStation?.determineUniversalShipTarget()
    }
    (aiFlags?.getCustom(ShipwideAIFlags.AIFlags.MANEUVER_TARGET) as? ShipAPI)?.let { return it }
    return null
}

fun WeaponAPI.sizeAsFloat(): Float{
    return when(size){
        WeaponAPI.WeaponSize.SMALL -> 1f
        WeaponAPI.WeaponSize.MEDIUM -> 2f
        WeaponAPI.WeaponSize.LARGE -> 4f
        null -> 0f
    }
}


/**
 * @return approximate angular distance of target from current weapon facing in rad
 * note: approximation works well for small values and is off by a factor of PI/2 for 180°
 * @param entity: Relative coordinates (velocity-compensated)
 */
fun angularDistanceFromWeapon(entity: Vector2f, weapon: WeaponAPI): Float {
    val weaponDirection = vectorFromAngleDeg(weapon.currAngle)
    return angularDistanceFromLine(entity, weapon.location, weaponDirection)
}

/**
 * @return approximate angular distance of target from given line in rad
 * note: approximation works well for small values and is off by a factor of PI/2 for 180°
 * @param lineDirection: normalized direction vector (use vectorFromAngleDeg)
 */
fun angularDistanceFromLine(entity: Vector2f, lineOrigin: Vector2f, lineDirection: Vector2f): Float{
    val entityDirection = (entity - lineOrigin).normaliseNoThrow()
    return (entityDirection - lineDirection).length()
}

fun linearDistanceFromWeapon(entity: Vector2f, weapon: WeaponAPI): Float {
    return (weapon.location - entity).length()
}

/**
 * @param predictedEntityPosition In time-adjusted relative coordinates (i.e. where the ship will be when the shot arrives,
 *               adjusted for both the firing ships and target velocity, taking into consideration travel time)
 * @param collRadius Include any tolerances in here
 * @param aimPoint Point the weapon is aiming at, deduced from current weapon facing if not provided
 *
 * The calculation is done by finding the minimum point of function f(x)=distSquared(aimPoint * x, entity).
 * f(x) describes the distance between the target and the projectile along the projectile path.
 * We know f(x) is a positive quadratic function, so it has one minimum.
 * Then we simply check if the minimum distance is inside the entity collision radius.
 *
 */
fun determineIfShotWillHit(
    predictedEntityPosition: Vector2f,
    collRadius: Float,
    weapon: WeaponAPI,
    aimPoint: Vector2f? = null
): Boolean {
    val p = aimPoint?.minus(weapon.location) ?: vectorFromAngleDeg(weapon.currAngle)
    val e = predictedEntityPosition - weapon.location
    // Note: While this formula has been obtained by solving the equation mentioned in the description,
    // it can also be interpreted as the vector product (p_transposed * e), divided by the square of the length of p
    val minimum = (e.x * p.x + e.y * p.y) / (p.x * p.x + p.y * p.y)
    return minimum > 0 && MathUtils.getDistanceSquared(p.times_(minimum), e) < collRadius * collRadius
}

/**
 * this function is very similar to the other overload of determineIfShotWillHit, but uses exact bounds rather
 * than a collision radius
 * Will fall back to previously mentioned overload if target has no bounds
 */
fun determineIfShotWillHit(
    entity: CombatEntityAPI,
    predictedEntityPosition: Vector2f,
    fallbackCollRadius: Float,
    weapon: WeaponAPI,
    aimPoint: Vector2f? = null
): Boolean {
    val p = aimPoint?.minus(weapon.location) ?: vectorFromAngleDeg(weapon.currAngle).times_(5000f)

    val bounds = entity.exactBounds ?:
        return determineIfShotWillHit(predictedEntityPosition, fallbackCollRadius, weapon, aimPoint)

    bounds.update(predictedEntityPosition, entity.facing)
    val p1 = weapon.location
    val p2 = weapon.location + p
    return bounds.segments?.any { segment ->
        val e1 = segment.p1
        val e2 = segment.p2
        CollisionUtils.getCollisionPoint(p1, p2, e1, e2) != null
    } ?: false
}

fun determineIfShotWillHitBySetting(
    entity: CombatEntityAPI,
    predictedEntityPosition: Vector2f,
    collRadius: Float,
    weapon: WeaponAPI,
    aimPoint: Vector2f? = null,
    useBounds: Boolean = Settings.useExactBoundsForFiringDecision()
) : Boolean {
    return if(useBounds){
        determineIfShotWillHit(entity, predictedEntityPosition, collRadius, weapon, aimPoint)
    } else {
        determineIfShotWillHit(predictedEntityPosition, collRadius, weapon, aimPoint)
    }
}
fun effectiveCollRadius(entity: CombatEntityAPI): Float {
    return entity.collisionRadius * Settings.collisionRadiusMultiplier()
}