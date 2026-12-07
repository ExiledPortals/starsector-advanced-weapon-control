package agcchecks;

import com.dp.advancedgunnerycontrol.typesandvalues.ShipModesKt;
import com.dp.advancedgunnerycontrol.typesandvalues.WeaponAITagsKt;
import com.dp.advancedgunnerycontrol.weaponais.AGCUtilsKt;
import com.dp.advancedgunnerycontrol.weaponais.FiringSolution;
import com.dp.advancedgunnerycontrol.weaponais.shipais.CustomShipAI;
import com.dp.advancedgunnerycontrol.weaponais.tags.BigShipTag;
import com.dp.advancedgunnerycontrol.weaponais.tags.PrioritizeDense;
import com.dp.advancedgunnerycontrol.weaponais.tags.ReduceRoFTag;
import com.dp.advancedgunnerycontrol.weaponais.tags.SmallShipTag;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import org.lazywizard.lazylib.VectorUtils;
import org.lwjgl.util.vector.Vector2f;

import java.util.ArrayList;
import java.util.List;

import static agcchecks.Checks.TARGET_HULL;
import static agcchecks.Checks.TEST_HULL;
import static agcchecks.Checks.f;
import static agcchecks.Checks.firstWeapon;

/** Checks for the second batch of combat fixes. */
final class Checks2 {

    static List<Check> all() {
        return List.of(new ConeBehind(), new ShieldAngle(), new BigSmallDestroyers(), new LowRofTimer(), new FarAwayRuns(),
                new PrioDense(), new Incompatibility());
    }

    // 3490634: nothing behind the weapon is in its cone
    static final class ConeBehind extends Check {
        ConeBehind() { super("cone-behind-weapon", 5f); }

        @Override Result tick(float t, float dt) {
            Vector2f weapon = new Vector2f(0f, 0f);
            Vector2f aim = new Vector2f(100f, 0f);
            float front = AGCUtilsKt.computeWeaponConeExposureRad(weapon, aim, 30f, new Vector2f(500f, 0f), 50f);
            float behind = AGCUtilsKt.computeWeaponConeExposureRad(weapon, aim, 30f, new Vector2f(-500f, 0f), 50f);
            float surrounding = AGCUtilsKt.computeWeaponConeExposureRad(weapon, aim, 30f, new Vector2f(-20f, 0f), 50f);
            String detail = "ship 500 in front fills " + front + ", 500 behind fills " + behind + " (needs 0), one surrounding the weapon fills " + surrounding;
            return front > 0f && behind == 0f && surrounding > 0f ? Result.pass(detail) : Result.fail(detail);
        }
    }

    // f8fa272: shield cover is judged from the direction to the target, not where the weapon points
    static final class ShieldAngle extends Check {
        ShipAPI ship, target;
        WeaponAPI weapon;
        float facingFactor;

        ShieldAngle() { super("shield-angle", 10f); }

        @Override Result tick(float t, float dt) {
            if (ship == null) {
                ship = spawn(TEST_HULL, 0, site(-3500f, 0f), 90f);
                target = spawn(TEST_HULL, 1, site(-3500f, 900f), 270f);
                ship.setShipAI(new IdleAI());
                target.setShipAI(new IdleAI());
                return null;
            }
            float towardShip = VectorUtils.getAngle(target.getLocation(), ship.getLocation());
            if (stage == 0 && t >= 1f) {
                stop(ship);
                stop(target);
                weapon = firstWeapon(ship);
                if (target.getShield() == null) return Result.skip("the target has no shield");
                target.getShield().toggleOn();
                stage = 1;
            }
            if (stage >= 1) {
                // the weapon points well away from the target the whole time
                weapon.setCurrAngle(VectorUtils.getAngle(ship.getLocation(), target.getLocation()) + 90f);
            }
            if (stage == 1) {
                target.getShield().forceFacing(towardShip);
                if (t < 3f) return null;
                facingFactor = AGCUtilsKt.computeShieldFacingFactor(target, weapon, 1f);
                stage = 2;
                return null;
            }
            if (stage == 2) {
                target.getShield().forceFacing(towardShip + 180f);
                if (t < 4f) return null;
                float awayFactor = AGCUtilsKt.computeShieldFacingFactor(target, weapon, 1f);
                String detail = "weapon pointing 90 deg off the target; shield facing the weapon rated " + f(facingFactor * 100f)
                        + "% covered (needs high), shield facing away rated " + f(awayFactor * 100f) + "% (needs low); shield arc "
                        + f(target.getShield().getArc());
                return facingFactor > 0.9f && awayFactor < 0.1f ? Result.pass(detail) : Result.fail(detail);
            }
            return null;
        }
    }

    // BigShips keeps only vanilla's cruiser/capital picks, SmallShips only frigates (README: custom AI on destroyers)
    static final class BigSmallDestroyers extends Check {
        ShipAPI ship, frigate, destroyer, cruiser;

        BigSmallDestroyers() { super("bigships-smallships", 10f); }

        @Override Result tick(float t, float dt) {
            if (ship == null) {
                ship = spawn(TEST_HULL, 0, site(-3500f, 0f), 90f);
                frigate = spawn(TARGET_HULL, 1, site(-4500f, 1500f), 270f);
                destroyer = spawn("enforcer_Assault", 1, site(-3500f, 1500f), 270f);
                cruiser = spawn("dominator_Assault", 1, site(-2000f, 1500f), 270f);
                for (ShipAPI s : List.of(ship, frigate, destroyer, cruiser)) s.setShipAI(new IdleAI());
                return null;
            }
            if (t < 1f) return null;
            WeaponAPI weapon = firstWeapon(ship);
            BigShipTag big = new BigShipTag(weapon);
            SmallShipTag small = new SmallShipTag(weapon);
            String detail = "BigShips keeps vanilla's pick of frigate " + big.isBaseAiValid(frigate) + ", destroyer " + big.isBaseAiValid(destroyer)
                    + ", cruiser " + big.isBaseAiValid(cruiser) + "; SmallShips: frigate " + small.isBaseAiValid(frigate) + ", destroyer "
                    + small.isBaseAiValid(destroyer) + ", cruiser " + small.isBaseAiValid(cruiser);
            boolean ok = !big.isBaseAiValid(frigate) && !big.isBaseAiValid(destroyer) && big.isBaseAiValid(cruiser)
                    && small.isBaseAiValid(frigate) && !small.isBaseAiValid(destroyer) && !small.isBaseAiValid(cruiser);
            return ok ? Result.pass(detail) : Result.fail(detail);
        }
    }

    // 1b9fda1: the LowRoF delay runs while the fire check isn't called
    static final class LowRofTimer extends Check {
        ShipAPI ship;
        WeaponAPI weapon;
        ReduceRoFTag tag;
        boolean sawFiring;
        float stoppedAt = -1f;
        boolean blockedRightAfter;
        float delay;

        LowRofTimer() { super("lowrof-timer", 20f); }

        @Override Result tick(float t, float dt) {
            if (ship == null) {
                ship = spawn(TEST_HULL, 0, site(-3500f, 0f), 90f);
                ship.setShipAI(new IdleAI());
                return null;
            }
            if (t < 1f) return null;
            if (tag == null) {
                for (WeaponAPI w : ship.getAllWeapons()) {
                    if (!Check.isDecorative(w) && w.getCooldown() >= 0.4f && (!w.usesAmmo() || w.getAmmo() > 0)) {
                        weapon = w;
                        break;
                    }
                }
                if (weapon == null) return Result.skip("no weapon with a cooldown of 0.4 s or more");
                tag = new ReduceRoFTag(weapon, 2f);
                delay = weapon.getCooldown() * 2f;
            }
            FiringSolution solution = new FiringSolution(ship, new Vector2f(ship.getLocation()));
            tag.advance();
            if (!sawFiring) {
                weapon.setForceFireOneFrame(true);
                if (weapon.isFiring()) sawFiring = true;
                return t > 8f ? Result.skip(weapon.getId() + " never fired when forced") : null;
            }
            if (stoppedAt < 0f) {
                if (weapon.isFiring()) return null;
                stoppedAt = t;
                blockedRightAfter = !tag.shouldFire(solution);
                return null;
            }
            if (t < stoppedAt + delay + 0.3f) return null;
            boolean allowedLater = tag.shouldFire(solution);
            String detail = weapon.getId() + " (cooldown " + f(weapon.getCooldown()) + " s, LowRoF(200%) delay " + f(delay)
                    + " s); right after firing held " + blockedRightAfter + " (needs true); " + f(delay + 0.3f)
                    + " s later with no fire checks in between allowed " + allowedLater + " (needs true)";
            return blockedRightAfter && allowedLater ? Result.pass(detail) : Result.fail(detail);
        }
    }

    // cd71966: FarAway runs (the fallback for ships without a fleet member can't be reached with spawned ships)
    static final class FarAwayRuns extends Check {
        ShipAPI ship;
        final List<ShipAPI> enemies = new ArrayList<>();
        float startDistance;

        FarAwayRuns() { super("faraway-runs", 15f); }

        @Override Result tick(float t, float dt) {
            if (ship == null) {
                ship = spawn(TEST_HULL, 0, site(0f, -500f), 90f);
                for (int i = -1; i <= 1; i++) {
                    ShipAPI enemy = spawn("enforcer_Assault", 1, site(i * 600f, 900f), 270f);
                    enemy.setShipAI(new IdleAI());
                    enemies.add(enemy);
                }
                return null;
            }
            if (t < Checks.SETTLE) return null;
            if (stage == 0) {
                ShipModesKt.assignShipModes(List.of("FarAway"), ship, false);
                startDistance = Vector2f.sub(ship.getLocation(), enemies.get(1).getLocation(), null).length();
                stage = 1;
                return null;
            }
            for (ShipAPI enemy : enemies) stop(enemy);
            if (t < Checks.SETTLE + 6f) return null;
            boolean installed = inner(ship) instanceof CustomShipAI;
            float endDistance = Vector2f.sub(ship.getLocation(), enemies.get(1).getLocation(), null).length();
            String detail = "FarAway installed and ran 6 s " + installed + "; distance to the enemies " + f(startDistance) + " -> " + f(endDistance)
                    + "; deployment points " + f(AGCUtilsKt.deploymentPoints(ship)) + " (fleet member " + f(ship.getFleetMember().getDeploymentPointsCost())
                    + ", hull " + f(ship.getHullSpec().getSuppliesToRecover()) + ")";
            return installed ? Result.pass(detail) : Result.fail(detail);
        }
    }

    // 90390be: PrioDense prefers clusters and ignores bullets
    static final class PrioDense extends Check {
        ShipAPI ship, lone;
        final List<ShipAPI> cluster = new ArrayList<>();
        Vector2f clusterPoint, lonePoint;

        PrioDense() { super("prio-dense", 10f); }

        @Override Result tick(float t, float dt) {
            if (ship == null) {
                ship = spawn(TEST_HULL, 0, site(-3500f, 0f), 90f);
                ship.setShipAI(new IdleAI());
                clusterPoint = offset(ship.getLocation(), 120f, 900f);
                lonePoint = offset(ship.getLocation(), 60f, 900f);
                // PrioDense counts what is inside the firing cone, so the cluster lines up along the line of fire
                for (float distance : new float[]{900f, 700f, 1100f}) {
                    ShipAPI kite = spawn(TARGET_HULL, 1, offset(ship.getLocation(), 120f, distance), 270f);
                    kite.setShipAI(new IdleAI());
                    cluster.add(kite);
                }
                lone = spawn(TARGET_HULL, 1, lonePoint, 270f);
                lone.setShipAI(new IdleAI());
                // the targets' own autofire would put missiles in flight that count as targets too
                for (ShipAPI s : cluster) for (WeaponAPI w : s.getAllWeapons()) w.disable(true);
                for (WeaponAPI w : lone.getAllWeapons()) w.disable(true);
                return null;
            }
            if (t < 1f) return null;
            for (ShipAPI s : cluster) stop(s);
            stop(lone);
            PrioritizeDense tag = new PrioritizeDense(firstWeapon(ship));
            float clusterModifier = tag.computeTargetPriorityModifier(new FiringSolution(cluster.get(0), new Vector2f(cluster.get(0).getLocation())));
            float loneModifier = tag.computeTargetPriorityModifier(new FiringSolution(lone, new Vector2f(lone.getLocation())));
            for (int i = 0; i < 12; i++) {
                Vector2f where = offset(lone.getLocation(), i * 30f, 150f);
                spawned.add(engine.spawnProjectile(lone, null, "lightmg", where, i * 30f, new Vector2f()));
            }
            float loneUnderFire = tag.computeTargetPriorityModifier(new FiringSolution(lone, new Vector2f(lone.getLocation())));
            AgcHarnessChecks.LOG.info(AgcHarnessChecks.PREFIX + "prio-dense spread " + firstWeapon(ship).getId() + " " + com.dp.advancedgunnerycontrol.weaponais.AGCUtilsKt.getMaxSpreadForNextBurst(firstWeapon(ship))
                    + "; near cluster: " + describeNear(cluster.get(0).getLocation()) + "; near lone: " + describeNear(lone.getLocation()));
            String detail = "priority modifier (lower is preferred): cluster of 3 " + clusterModifier + ", lone ship " + loneModifier
                    + ", lone ship among 12 enemy bullets " + loneUnderFire;
            boolean ok = clusterModifier < loneModifier && Math.abs(loneUnderFire - loneModifier) <= 0.001f * loneModifier;
            return ok ? Result.pass(detail) : Result.fail(detail);
        }
    }

    static String describeNear(Vector2f point) {
        StringBuilder text = new StringBuilder();
        for (com.fs.starfarer.api.combat.CombatEntityAPI e : org.lazywizard.lazylib.combat.CombatUtils.getEntitiesWithinRange(point, 500f)) {
            text.append(e.getClass().getSimpleName()).append(e instanceof ShipAPI s ? "(" + s.getHullSpec().getHullId() + ")" : "")
                    .append(" owner ").append(e.getOwner()).append(" at ").append(f(Vector2f.sub(e.getLocation(), point, null).length()))
                    .append(" r ").append(f(e.getCollisionRadius())).append("; ");
        }
        return text.toString();
    }

    // 0f3b727: CnsrvPDAmmo and Opportunist refuse each other in both orders
    static final class Incompatibility extends Check {
        Incompatibility() { super("cnsrvpdammo-opportunist", 5f); }

        @Override Result tick(float t, float dt) {
            boolean first = WeaponAITagsKt.isIncompatibleWithExistingTags("CnsrvPDAmmo", List.of("Opportunist")).isIncompatible();
            boolean second = WeaponAITagsKt.isIncompatibleWithExistingTags("Opportunist", List.of("CnsrvPDAmmo")).isIncompatible();
            String detail = "adding CnsrvPDAmmo after Opportunist refused " + first + ", the other order refused " + second;
            return first && second ? Result.pass(detail) : Result.fail(detail);
        }
    }
}
