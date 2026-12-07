package agcchecks;

import com.dp.advancedgunnerycontrol.weaponais.shipais.ShipAIContainerKt;
import com.fs.starfarer.api.combat.CombatAssignmentType;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.CombatFleetManagerAPI;
import com.fs.starfarer.api.combat.CombatTaskManagerAPI;
import com.fs.starfarer.api.combat.ShipAIPlugin;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.util.Misc;
import org.lazywizard.lazylib.MathUtils;
import org.lwjgl.util.vector.Vector2f;

import java.util.ArrayList;
import java.util.List;

abstract class Check {

    record Result(String verdict, String detail) {
        static Result pass(String detail) { return new Result("PASS", detail); }
        static Result fail(String detail) { return new Result("FAIL", detail); }
        static Result skip(String detail) { return new Result("SKIP", detail); }
    }

    final String name;
    final float timeout;
    protected CombatEngineAPI engine;
    protected String progress = "";
    protected final List<CombatEntityAPI> spawned = new ArrayList<>();
    protected int stage;

    Check(String name, float timeout) {
        this.name = name;
        this.timeout = timeout;
    }

    /** Returns null while running. t is seconds since the check started. */
    abstract Result tick(float t, float dt);

    void cleanup() {
        for (CombatEntityAPI entity : spawned) {
            if (engine.isEntityInPlay(entity)) engine.removeEntity(entity);
        }
    }

    protected Vector2f site(float dx, float dy) {
        ShipAPI player = engine.getPlayerShip();
        Vector2f centre = player == null ? new Vector2f(0f, -1500f) : player.getLocation();
        float halfWidth = engine.getMapWidth() / 2f - 1500f;
        float halfHeight = engine.getMapHeight() / 2f - 1500f;
        return new Vector2f(clamp(centre.x + dx, -halfWidth, halfWidth), clamp(centre.y + dy, -halfHeight, halfHeight));
    }

    protected ShipAPI spawn(String variant, int owner, Vector2f location, float facing) {
        CombatFleetManagerAPI fleet = engine.getFleetManager(owner);
        fleet.setSuppressDeploymentMessages(true);
        ShipAPI ship = fleet.spawnShipOrWing(variant, location, facing);
        if (ship == null) throw new IllegalStateException("the game spawned nothing for " + variant);
        spawned.add(ship);
        return ship;
    }

    protected ShipAPI spawnMember(FleetMemberAPI member, int owner, Vector2f location, float facing) {
        CombatFleetManagerAPI fleet = engine.getFleetManager(owner);
        fleet.setSuppressDeploymentMessages(true);
        ShipAPI ship = fleet.spawnFleetMember(member, location, facing, 0f);
        if (ship == null) throw new IllegalStateException("the game spawned nothing for " + member.getVariant().getHullVariantId());
        spawned.add(ship);
        return ship;
    }

    static ShipAIPlugin inner(ShipAPI ship) {
        ShipAIPlugin ai = ship.getShipAI();
        return ai == null ? null : ShipAIContainerKt.innerShipAI(ai);
    }

    static String className(Object object) {
        return object == null ? "null" : object.getClass().getName();
    }

    static void stop(ShipAPI ship) {
        ship.getVelocity().set(0f, 0f);
        ship.setAngularVelocity(0f);
    }

    static float forwardSpeed(ShipAPI ship) {
        Vector2f unit = Misc.getUnitVectorAtDegreeAngle(ship.getFacing());
        return Vector2f.dot(ship.getVelocity(), unit);
    }

    static Vector2f offset(Vector2f from, float angle, float distance) {
        Vector2f unit = Misc.getUnitVectorAtDegreeAngle(angle);
        return new Vector2f(from.x + unit.x * distance, from.y + unit.y * distance);
    }

    static float rotation(float from, float to) {
        return MathUtils.getShortestRotation(from, to);
    }

    static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    static boolean isDecorative(WeaponAPI weapon) {
        return weapon.getType() == WeaponAPI.WeaponType.DECORATIVE;
    }

    protected String retreatState(ShipAPI ship) {
        CombatTaskManagerAPI tasks = engine.getFleetManager(ship.getOwner()).getTaskManager(ship.isAlly());
        CombatFleetManagerAPI.AssignmentInfo assignment = tasks == null ? null : tasks.getAssignmentFor(ship);
        String type = assignment == null ? "none" : String.valueOf(assignment.getType());
        return "assignment " + type + ", retreating " + ship.isRetreating() + ", direct retreat " + ship.isDirectRetreat();
    }

    protected boolean isRetreating(ShipAPI ship) {
        CombatTaskManagerAPI tasks = engine.getFleetManager(ship.getOwner()).getTaskManager(ship.isAlly());
        CombatFleetManagerAPI.AssignmentInfo assignment = tasks == null ? null : tasks.getAssignmentFor(ship);
        return (assignment != null && assignment.getType() == CombatAssignmentType.RETREAT) || ship.isRetreating() || ship.isDirectRetreat();
    }
}
