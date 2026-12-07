package agcchecks;

import com.dp.advancedgunnerycontrol.settings.Settings;
import com.dp.advancedgunnerycontrol.typesandvalues.ShipModesKt;
import com.dp.advancedgunnerycontrol.typesandvalues.Values;
import com.dp.advancedgunnerycontrol.weaponais.AGCUtilsKt;
import com.dp.advancedgunnerycontrol.weaponais.FiringSolution;
import com.dp.advancedgunnerycontrol.weaponais.SpecificAIPluginBase;
import com.dp.advancedgunnerycontrol.weaponais.TagBasedAI;
import com.dp.advancedgunnerycontrol.weaponais.shipais.ChargeShipAI;
import com.dp.advancedgunnerycontrol.weaponais.shipais.CustomShipAI;
import com.dp.advancedgunnerycontrol.weaponais.shipais.NeverVentAI;
import com.dp.advancedgunnerycontrol.weaponais.shipais.ShipAIContainerKt;
import com.dp.advancedgunnerycontrol.weaponais.shipais.ShipCommandGenerator;
import com.dp.advancedgunnerycontrol.weaponais.shipais.ShipCommandWrapper;
import com.dp.advancedgunnerycontrol.weaponais.shipais.utils.NavigationUtilsKt;
import com.dp.advancedgunnerycontrol.weaponais.shipais.utils.PointNavigator;
import com.dp.advancedgunnerycontrol.weaponais.tags.AvoidPhaseTag;
import com.dp.advancedgunnerycontrol.weaponais.tags.AvoidShieldsAtFTTag;
import com.dp.advancedgunnerycontrol.weaponais.tags.WeaponAITagBase;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.ArmorGridAPI;
import com.fs.starfarer.api.combat.AutofireAIPlugin;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.CombatAssignmentType;
import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.CombatFleetManagerAPI;
import com.fs.starfarer.api.combat.CombatTaskManagerAPI;
import com.fs.starfarer.api.combat.ShipAIPlugin;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipCommand;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.WeaponGroupAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.fleet.FleetMemberType;
import data.scripts.coopcombat.CoOpShipAI;
import org.lazywizard.lazylib.VectorUtils;
import org.lwjgl.util.vector.Vector2f;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class Checks {

    static final String TEST_HULL = "hammerhead_Balanced";
    static final String TARGET_HULL = "kite_Standard";
    static final float SETTLE = 1.5f;

    static List<Check> all(CombatEngineAPI engine) {
        List<Check> checks = List.of(
                new ModesAssign(), new CoopRespected(), new ModesConflict(), new NeverVentWins(), new NavigationTurns(),
                new RetreatEnemyFromOtherMod(), new RetreatAlly(), new RetreatPlayer(),
                new ArcTargeting(), new ChargeDecorative(), new AvoidPhase(), new AvoidShieldsAtFluxThreshold(), new ArmorEstimate());
        checks = new ArrayList<>(checks);
        checks.addAll(Checks2.all());
        checks.addAll(Checks3.all());
        for (Check check : checks) check.engine = engine;
        return checks;
    }

    static String f(float value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }

    /** Gives one command and blocks others, like a ship mode. */
    static final class FixedGenerator extends ShipCommandGenerator {
        private final ShipCommand command;
        private final List<ShipCommand> blocks;

        FixedGenerator(ShipAPI ship, ShipCommand command, ShipCommand... blocks) {
            super(ship);
            this.command = command;
            this.blocks = List.of(blocks);
        }

        @Override public List<ShipCommandWrapper> generateCommands() { return List.of(new ShipCommandWrapper(command, null, 0)); }
        @Override public List<ShipCommand> blockCommands() { return blocks; }
    }

    /** Steers to a point the way the FarAway mode does: navigator commands, inverse commands blocked. */
    static final class NavigatorGenerator extends ShipCommandGenerator {
        private final PointNavigator navigator;
        private final Vector2f target;
        private List<ShipCommand> blocks = List.of();

        NavigatorGenerator(ShipAPI ship, Vector2f target) {
            super(ship);
            navigator = new PointNavigator(ship);
            this.target = target;
        }

        @Override public List<ShipCommandWrapper> generateCommands() {
            List<ShipCommandWrapper> commands = navigator.generateCommandsToMoveToPoint(target);
            List<ShipCommand> inverted = new ArrayList<>();
            for (ShipCommandWrapper wrapper : commands) {
                for (ShipCommand command : NavigationUtilsKt.getInvertedCommands(wrapper.getCommand())) {
                    if (!inverted.contains(command)) inverted.add(command);
                }
            }
            blocks = inverted;
            return commands;
        }

        @Override public List<ShipCommand> blockCommands() { return blocks; }
    }

    /** Rejects every target of the vanilla weapon AI, so AGC's own target selection runs. */
    static final class UseCustomAITag extends WeaponAITagBase {
        UseCustomAITag(WeaponAPI weapon) { super(weapon); }
        @Override public float computeTargetPriorityModifier(FiringSolution solution) { return 1f; }
        @Override public boolean shouldFire(FiringSolution solution) { return true; }
        @Override public boolean isBaseAiOverridable() { return true; }
        @Override public boolean avoidDebris() { return false; }
        @Override public boolean isBaseAiValid(CombatEntityAPI entity) { return false; }
        @Override public boolean isValidTarget(CombatEntityAPI entity) { return true; }
    }

    // 6b149f9 (and its in-game correction): modes replace each other, DEFAULT turns them off
    static final class ModesAssign extends Check {
        ShipAPI ship;
        String detail;

        ModesAssign() { super("modes-assign", 20f); }

        @Override Result tick(float t, float dt) {
            if (ship == null) {
                ship = spawn(TEST_HULL, 0, site(-3500f, 0f), 90f);
                return null;
            }
            if (t < SETTLE) return null;
            if (stage == 0) {
                String container = className(ship.getShipAI());
                ShipModesKt.assignShipModes(List.of("Charge"), ship, false);
                ShipAIPlugin first = inner(ship);
                boolean installed = first instanceof CustomShipAI;
                ShipModesKt.assignShipModes(List.of("StayAway"), ship, false);
                ShipAIPlugin second = inner(ship);
                boolean replaced = second instanceof CustomShipAI custom && second != first
                        && !(ShipAIContainerKt.innerShipAI(custom.getBaseAI()) instanceof CustomShipAI);
                String baseUnderSecond = second instanceof CustomShipAI custom ? className(ShipAIContainerKt.innerShipAI(custom.getBaseAI())) : "-";
                ShipModesKt.assignShipModes(List.of("DEFAULT"), ship, false);
                ShipAIPlugin afterDefault = inner(ship);
                boolean turnedOff = !(afterDefault instanceof CustomShipAI);
                ShipModesKt.assignShipModes(List.of("Charge", "StayAway", "NoSystem"), ship, false);
                boolean reinstalled = inner(ship) instanceof CustomShipAI;
                detail = "container " + container + "; Charge installed " + installed + "; StayAway replaced it " + replaced
                        + " (AI under it " + baseUnderSecond + "); DEFAULT removed it " + turnedOff + " (now " + className(afterDefault)
                        + "); three modes installed " + reinstalled;
                if (!(installed && replaced && turnedOff && reinstalled)) return Result.fail(detail);
                stage = 1;
                return null;
            }
            if (t < SETTLE + 4f) return null;
            boolean still = inner(ship) instanceof CustomShipAI;
            String end = "; after 4 s of combat with three modes still installed " + still;
            return still ? Result.pass(detail + end) : Result.fail(detail + end);
        }
    }

    // 9ee3e36: the Co-op mod's AI is recognised through the game's container
    static final class CoopRespected extends Check {
        ShipAPI ship;

        CoopRespected() { super("coop-ai-respected", 10f); }

        @Override Result tick(float t, float dt) {
            if (ship == null) {
                ship = spawn(TEST_HULL, 0, site(-3500f, 1500f), 90f);
                return null;
            }
            if (t < SETTLE) return null;
            ship.setShipAI(new CoOpShipAI());
            String container = className(ship.getShipAI());
            ShipModesKt.assignShipModes(List.of("Charge"), ship, false);
            String running = className(inner(ship));
            String detail = "container " + container + ", running after assigning Charge: " + running;
            return Values.COOP_MOD_SHIP_AI_NAME.equals(running) ? Result.pass(detail) : Result.fail(detail);
        }
    }

    // b8ce82f: one mode's block no longer deletes another mode's command
    static final class ModesConflict extends Check {
        ShipAPI forward, backward;
        float start;

        ModesConflict() { super("modes-conflict", 15f); }

        @Override Result tick(float t, float dt) {
            if (forward == null) {
                forward = spawn(TEST_HULL, 0, site(3500f, 0f), 90f);
                backward = spawn(TEST_HULL, 0, site(3500f, 1500f), 90f);
                return null;
            }
            if (t < SETTLE) return null;
            if (stage == 0) {
                stop(forward);
                stop(backward);
                List<ShipCommandGenerator> forwardFirst = List.of(
                        new FixedGenerator(forward, ShipCommand.ACCELERATE, ShipCommand.ACCELERATE_BACKWARDS, ShipCommand.DECELERATE),
                        new FixedGenerator(forward, ShipCommand.ACCELERATE_BACKWARDS, ShipCommand.ACCELERATE, ShipCommand.DECELERATE));
                List<ShipCommandGenerator> backwardFirst = List.of(
                        new FixedGenerator(backward, ShipCommand.ACCELERATE_BACKWARDS, ShipCommand.ACCELERATE, ShipCommand.DECELERATE),
                        new FixedGenerator(backward, ShipCommand.ACCELERATE, ShipCommand.ACCELERATE_BACKWARDS, ShipCommand.DECELERATE));
                forward.setShipAI(new CustomShipAI(new IdleAI(), forward, forwardFirst));
                backward.setShipAI(new CustomShipAI(new IdleAI(), backward, backwardFirst));
                start = t;
                stage = 1;
                return null;
            }
            if (t < start + 3f) return null;
            float forwardSpeed = forwardSpeed(forward);
            float backwardSpeed = forwardSpeed(backward);
            String detail = "two modes that block each other's thrust; forward-first ship speed along facing " + f(forwardSpeed)
                    + ", backward-first ship " + f(backwardSpeed) + " (old code: both about 0)";
            return forwardSpeed > 20f && backwardSpeed < -20f ? Result.pass(detail) : Result.fail(detail);
        }
    }

    // NeverVent wins over a vent command from a mode listed before it (blocks other than movement are not reordered)
    static final class NeverVentWins extends Check {
        ShipAPI ship;
        float start;

        NeverVentWins() { super("never-vent-wins", 10f); }

        @Override Result tick(float t, float dt) {
            if (ship == null) {
                ship = spawn(TEST_HULL, 0, site(3500f, -1500f), 90f);
                return null;
            }
            if (t < SETTLE) return null;
            if (stage == 0) {
                ship.getFluxTracker().setCurrFlux(ship.getMaxFlux() * 0.5f);
                ship.setShipAI(new CustomShipAI(new IdleAI(), ship,
                        List.of(new FixedGenerator(ship, ShipCommand.VENT_FLUX), new NeverVentAI(ship))));
                start = t;
                stage = 1;
                return null;
            }
            if (ship.getFluxTracker().isVenting()) return Result.fail("the ship vented although NeverVent was assigned");
            if (t < start + 2f) return null;
            return Result.pass("Vent listed before NeverVent: no venting in 2 s at flux " + f(ship.getFluxLevel()));
        }
    }

    // 2430ced and 5400f78: turns the short way across 0 degrees and settles on the heading
    static final class NavigationTurns extends Check {
        final ShipAPI[] ships = new ShipAPI[2];
        final float[] startFacing = {10f, 350f};
        final float[] targetAngle = {330f, 30f};
        final Vector2f[] targets = new Vector2f[2];
        final float[] earlyTurn = new float[2];
        final float[] worstError = new float[2];
        final float[] worstSpin = new float[2];
        float start;

        NavigationTurns() { super("navigation-turns", 20f); }

        @Override Result tick(float t, float dt) {
            if (ships[0] == null) {
                ships[0] = spawn(TEST_HULL, 0, site(-3500f, -500f), startFacing[0]);
                ships[1] = spawn(TEST_HULL, 0, site(3500f, -500f), startFacing[1]);
                return null;
            }
            if (t < SETTLE) return null;
            if (stage == 0) {
                for (int i = 0; i < 2; i++) {
                    stop(ships[i]);
                    ships[i].setFacing(startFacing[i]);
                    targets[i] = offset(ships[i].getLocation(), targetAngle[i], 5000f);
                    ships[i].setShipAI(new CustomShipAI(new IdleAI(), ships[i], List.of(new NavigatorGenerator(ships[i], targets[i]))));
                }
                start = t;
                stage = 1;
                return null;
            }
            float elapsed = t - start;
            if (stage == 1 && elapsed >= 0.8f) {
                for (int i = 0; i < 2; i++) earlyTurn[i] = rotation(startFacing[i], ships[i].getFacing());
                stage = 2;
            }
            if (elapsed >= 6f) {
                for (int i = 0; i < 2; i++) {
                    float error = Math.abs(rotation(ships[i].getFacing(), VectorUtils.getAngle(ships[i].getLocation(), targets[i])));
                    worstError[i] = Math.max(worstError[i], error);
                    worstSpin[i] = Math.max(worstSpin[i], Math.abs(ships[i].getAngularVelocity()));
                }
            }
            if (elapsed < 10f) return null;
            boolean shortWay = earlyTurn[0] < -1f && earlyTurn[1] > 1f;
            boolean settled = worstError[0] < 8f && worstError[1] < 8f && worstSpin[0] < 6f && worstSpin[1] < 6f;
            String detail = "10->330 deg turned " + f(earlyTurn[0]) + " in 0.8 s (needs negative), 350->30 deg turned " + f(earlyTurn[1])
                    + " (needs positive); seconds 6-10: worst heading error " + f(worstError[0]) + " / " + f(worstError[1])
                    + " deg, worst spin " + f(worstSpin[0]) + " / " + f(worstSpin[1]) + " deg/s";
            return shortWay && settled ? Result.pass(detail) : Result.fail(detail);
        }
    }

    // ebc49c4: enemy ships given the retreat mode by another mod retreat
    static final class RetreatEnemyFromOtherMod extends Check {
        ShipAPI moded, control;
        float start;

        RetreatEnemyFromOtherMod() { super("retreat-enemy-other-mod", 20f); }

        @Override Result tick(float t, float dt) {
            if (moded == null) {
                moded = spawn(TEST_HULL, 1, site(-1500f, 5000f), 270f);
                control = spawn(TEST_HULL, 1, site(1500f, 5000f), 270f);
                return null;
            }
            if (t < SETTLE) return null;
            if (stage == 0) {
                moded.setHitpoints(moded.getMaxHitpoints() * 0.3f);
                control.setHitpoints(control.getMaxHitpoints() * 0.3f);
                moded.setCustomData(Values.CUSTOM_SHIP_DATA_SHIP_MODES_TO_APPLY_KEY, new ArrayList<>(List.of("Run(HP<50%)")));
                start = t;
                stage = 1;
                return null;
            }
            progress = "mode applied " + (inner(moded) instanceof CustomShipAI) + "; " + retreatState(moded) + "; control: " + retreatState(control);
            if (isRetreating(moded)) {
                String detail = "after " + f(t - start) + " s at 30% hull: " + progress;
                return isRetreating(control) ? Result.fail("the control ship without the mode retreated too, " + detail) : Result.pass(detail);
            }
            return t - start > 10f ? Result.fail("no retreat within 10 s: " + progress) : null;
        }
    }

    // ebc49c4: allied ships with the retreat mode retreat
    static final class RetreatAlly extends Check {
        ShipAPI moded, control;
        float start;

        RetreatAlly() { super("retreat-ally", 20f); }

        private ShipAPI spawnAlly(Vector2f location) {
            FleetMemberAPI member = Global.getFactory().createFleetMember(FleetMemberType.SHIP, TEST_HULL);
            member.setOwner(0);
            member.setAlly(true);
            member.getRepairTracker().setCR(0.7f);
            return spawnMember(member, 0, location, 90f);
        }

        String before = "";
        Boolean savedPrevent;

        private CombatTaskManagerAPI allyTasks() {
            return engine.getFleetManager(0).getTaskManager(true);
        }

        private void dropRetreat(ShipAPI ship) {
            CombatFleetManagerAPI.AssignmentInfo assignment = allyTasks().getAssignmentFor(ship);
            if (assignment != null && assignment.getType() == CombatAssignmentType.RETREAT) allyTasks().removeAssignment(assignment);
        }

        @Override void cleanup() {
            if (savedPrevent != null) allyTasks().setPreventFullRetreat(savedPrevent);
            super.cleanup();
        }

        @Override Result tick(float t, float dt) {
            if (moded == null) {
                savedPrevent = allyTasks().isPreventFullRetreat();
                allyTasks().setPreventFullRetreat(true);
                moded = spawnAlly(site(-1500f, -2500f));
                control = spawnAlly(site(1500f, -2500f));
                if (!moded.isAlly()) return Result.skip("a fleet member marked as an ally did not spawn as an allied ship");
                return null;
            }
            if (t < SETTLE) return null;
            if (stage == 0) {
                before = "before the mode: allies in full retreat " + allyTasks().isInFullRetreat() + "; " + retreatState(moded) + "; control: " + retreatState(control);
                dropRetreat(moded);
                dropRetreat(control);
                start = t;
                stage = -1;
                return null;
            }
            if (stage == -1) {
                if (t < start + 1f) return null;
                if (isRetreating(moded) || isRetreating(control)) {
                    return Result.skip("the simulator keeps allied ships on retreat by itself, so the mode can't be told apart (" + before
                            + "; 1 s after removing their retreat orders: " + retreatState(moded) + "; control: " + retreatState(control) + ")");
                }
                moded.setHitpoints(moded.getMaxHitpoints() * 0.3f);
                control.setHitpoints(control.getMaxHitpoints() * 0.3f);
                ShipModesKt.assignShipModes(List.of("Run(HP<50%)"), moded, false);
                start = t;
                stage = 1;
                return null;
            }
            progress = before + "; then ally " + moded.isAlly() + ", mode installed " + (inner(moded) instanceof CustomShipAI) + "; " + retreatState(moded)
                    + "; control: " + retreatState(control);
            if (isRetreating(moded)) {
                String detail = "after " + f(t - start) + " s at 30% hull: " + progress;
                return isRetreating(control) ? Result.fail("the control ally without the mode retreated too, " + detail) : Result.pass(detail);
            }
            return t - start > 10f ? Result.fail("no retreat within 10 s: " + progress) : null;
        }
    }

    // regression check: the player's own ships still retreat, paying a command point
    static final class RetreatPlayer extends Check {
        ShipAPI moded;
        float start;
        float pointsBefore;

        RetreatPlayer() { super("retreat-player", 20f); }

        @Override Result tick(float t, float dt) {
            if (moded == null) {
                moded = spawn(TEST_HULL, 0, site(0f, -2500f), 90f);
                return null;
            }
            if (t < SETTLE) return null;
            if (stage == 0) {
                pointsBefore = engine.getFleetManager(0).getTaskManager(false).getCommandPointsLeft();
                moded.setHitpoints(moded.getMaxHitpoints() * 0.3f);
                ShipModesKt.assignShipModes(List.of("Run(HP<50%)"), moded, false);
                start = t;
                stage = 1;
                return null;
            }
            float pointsNow = engine.getFleetManager(0).getTaskManager(false).getCommandPointsLeft();
            progress = retreatState(moded) + "; command points " + f(pointsBefore) + " -> " + f(pointsNow);
            if (isRetreating(moded)) return Result.pass("after " + f(t - start) + " s: " + progress);
            return t - start > 10f ? Result.fail("no retreat within 10 s: " + progress) : null;
        }
    }

    // ed02767 and c314d79: the custom weapon AI only picks targets inside the arc, and the friendly fire filter keeps targets
    static final class ArcTargeting extends Check {
        static final List<String> CANDIDATES = List.of("hammerhead_Balanced", "enforcer_Assault", "dominator_Assault", "lasher_CS",
                "wolf_CS", "sunder_CS", "onslaught_Standard", "eagle_Assault");
        ShipAPI ship, outside, inside;
        WeaponAPI weapon;
        TagBasedAI ai;
        float distanceOutside, distanceInside;
        boolean sawOutside;
        ShipAPI targetPlain, targetFriendlyFireFilter;
        Integer savedComplexity;

        ArcTargeting() { super("arc-targeting", 20f); }

        @Override Result tick(float t, float dt) {
            if (stage == 0) {
                for (String variant : CANDIDATES) {
                    if (!Global.getSettings().doesVariantExist(variant)) continue;
                    ShipAPI candidate = spawn(variant, 0, site(-3500f, 0f), 90f);
                    for (WeaponAPI w : candidate.getAllWeapons()) {
                        if (isDecorative(w) || w.getArc() > 30f || w.getRange() < 450f || !AGCUtilsKt.isAimable(w)) continue;
                        if (candidate.getWeaponGroupFor(w) == null) continue;
                        weapon = w;
                        break;
                    }
                    if (weapon != null) {
                        ship = candidate;
                        break;
                    }
                    engine.removeEntity(candidate);
                }
                if (ship == null) return Result.skip("no candidate ship has an aimable weapon with an arc of 30 degrees or less");
                ship.setShipAI(new IdleAI());
                stop(ship);
                stage = 1;
                return null;
            }
            if (stage == 1 && t >= 1f) {
                stop(ship);
                float arcCentre = ship.getFacing() + weapon.getArcFacing();
                distanceOutside = clamp(weapon.getRange() * 0.45f, ship.getCollisionRadius() + 150f, weapon.getRange() * 0.6f);
                distanceInside = Math.min(weapon.getRange() * 0.85f, distanceOutside + 300f);
                outside = spawn(TARGET_HULL, 1, offset(weapon.getLocation(), arcCentre + 90f, distanceOutside), 270f);
                outside.setShipAI(new IdleAI());
                stage = 2;
                return null;
            }
            if (stage == 2 && t >= 2f) {
                stop(ship);
                stop(outside);
                ai = new TagBasedAI(basePlugin(), new ArrayList<>(List.of(new UseCustomAITag(weapon))));
                stage = 3;
            }
            if (stage == 3) {
                ai.advance(dt);
                if (ai.getTargetShip() == outside) sawOutside = true;
                if (t >= 2.5f) {
                    inside = spawn(TARGET_HULL, 1, offset(weapon.getLocation(), ship.getFacing() + weapon.getArcFacing(), distanceInside), 270f);
                    inside.setShipAI(new IdleAI());
                    stage = 4;
                }
                return null;
            }
            if (stage == 4 && t >= 3.5f) {
                stop(outside);
                stop(inside);
                ai.advance(dt);
                if (ai.getTargetShip() == outside) sawOutside = true;
                if (t >= 4f) {
                    targetPlain = ai.getTargetShip();
                    savedComplexity = Settings.INSTANCE.getCustomAIFriendlyFireComplexity().invoke();
                    Settings.INSTANCE.getCustomAIFriendlyFireComplexity().set(2);
                    stage = 5;
                }
                return null;
            }
            if (stage == 5) {
                ai.advance(dt);
                if (t >= 4.5f) {
                    targetFriendlyFireFilter = ai.getTargetShip();
                    restoreComplexity();
                    String detail = ship.getHullSpec().getHullId() + " " + weapon.getId() + " (arc " + f(weapon.getArc()) + ", range " + f(weapon.getRange())
                            + "); out-of-arc target at " + f(distanceOutside) + " (" + f(weapon.distanceFromArc(outside.getLocation()))
                            + " deg outside the arc) picked " + sawOutside + "; with an in-arc target at " + f(distanceInside) + " picked "
                            + describe(targetPlain) + "; with friendly fire complexity 2 picked " + describe(targetFriendlyFireFilter);
                    return !sawOutside && targetPlain == inside && targetFriendlyFireFilter == inside ? Result.pass(detail) : Result.fail(detail);
                }
            }
            return null;
        }

        private AutofireAIPlugin basePlugin() {
            WeaponGroupAPI group = ship.getWeaponGroupFor(weapon);
            AutofireAIPlugin plugin = group.getAutofirePlugin(weapon);
            return plugin instanceof SpecificAIPluginBase specific ? specific.getBaseAI() : plugin;
        }

        private String describe(ShipAPI target) {
            if (target == null) return "nothing";
            if (target == inside) return "the in-arc target";
            if (target == outside) return "the out-of-arc target";
            return target.getHullSpec().getHullId();
        }

        private void restoreComplexity() {
            if (savedComplexity != null) Settings.INSTANCE.getCustomAIFriendlyFireComplexity().set(savedComplexity);
            savedComplexity = null;
        }

        @Override void cleanup() {
            restoreComplexity();
            if (ai != null) ai.setTags(List.of());
            super.cleanup();
        }
    }

    // c234b16: Charge ignores decorative weapons when deciding whether weapons are in range
    static final class ChargeDecorative extends Check {
        ShipAPI ship, target;
        int decorative;
        float minRange, maxRange;

        ChargeDecorative() { super("charge-decorative", 15f); }

        @Override Result tick(float t, float dt) {
            if (stage == 0) {
                String variant = Global.getSettings().doesVariantExist("nova_Standard") ? "nova_Standard" : "invictus_Standard";
                ship = spawn(variant, 0, site(3500f, 0f), 90f);
                ship.setShipAI(new IdleAI());
                stop(ship);
                minRange = Float.MAX_VALUE;
                for (WeaponAPI w : ship.getAllWeapons()) {
                    if (isDecorative(w)) {
                        decorative++;
                        continue;
                    }
                    if (AGCUtilsKt.isPD(w)) continue;
                    minRange = Math.min(minRange, w.getRange());
                    maxRange = Math.max(maxRange, w.getRange());
                }
                if (decorative == 0) return Result.skip(variant + " has no decorative weapons in this game version");
                if (maxRange == 0f) return Result.skip(variant + " has no non-PD weapons");
                stage = 1;
                return null;
            }
            if (stage == 1 && t >= 1f) {
                stop(ship);
                target = spawn(TARGET_HULL, 1, offset(ship.getLocation(), ship.getFacing(), Math.max(minRange * 0.5f, ship.getCollisionRadius() + 150f)), 270f);
                target.setShipAI(new IdleAI());
                stage = 2;
                return null;
            }
            if (stage == 2 && t >= 2f) {
                stop(ship);
                stop(target);
                ship.setShipTarget(target);
                boolean allInRange = true;
                for (WeaponAPI w : ship.getAllWeapons()) {
                    if (isDecorative(w) || AGCUtilsKt.isPD(w)) continue;
                    if (Vector2f.sub(w.getLocation(), target.getLocation(), null).length() >= w.getRange()) allInRange = false;
                }
                if (!allInRange) return Result.skip("could not place the target inside every weapon's range");
                List<ShipCommandWrapper> near = new ChargeShipAI(ship).generateCommands();
                target.getLocation().set(offset(ship.getLocation(), ship.getFacing(), maxRange * 2f + 1000f));
                List<ShipCommandWrapper> far = new ChargeShipAI(ship).generateCommands();
                boolean farCharges = far.stream().anyMatch(c -> c.getCommand() == ShipCommand.ACCELERATE);
                String detail = ship.getHullSpec().getHullId() + " with " + decorative + " decorative weapons; target inside every real weapon's range: "
                        + near.size() + " commands (needs 0); target out of range: accelerates " + farCharges;
                return near.isEmpty() && farCharges ? Result.pass(detail) : Result.fail(detail);
            }
            return null;
        }
    }

    // d6f6bce: AvoidPhase rejects phase ships, not all other ships
    static final class AvoidPhase extends Check {
        ShipAPI ship, phase, plain;

        AvoidPhase() { super("tag-avoid-phase", 10f); }

        @Override Result tick(float t, float dt) {
            if (ship == null) {
                ship = spawn(TEST_HULL, 0, site(-3500f, 0f), 90f);
                phase = spawn("afflictor_Strike", 1, site(-3500f, 1500f), 270f);
                plain = spawn("lasher_CS", 1, site(-2500f, 1500f), 270f);
                for (ShipAPI s : List.of(ship, phase, plain)) s.setShipAI(new IdleAI());
                return null;
            }
            if (t < 1f) return null;
            WeaponAPI weapon = firstWeapon(ship);
            AvoidPhaseTag tag = new AvoidPhaseTag(weapon);
            boolean phaseAllowed = tag.isBaseAiValid(phase);
            boolean plainAllowed = tag.isBaseAiValid(plain);
            String detail = "vanilla AI may target the Afflictor " + phaseAllowed + " (needs false), the Lasher " + plainAllowed + " (needs true)";
            return !phaseAllowed && plainAllowed ? Result.pass(detail) : Result.fail(detail);
        }
    }

    // 83f3fca: AvoidShieldsFT fires at non-ship targets above its flux threshold
    static final class AvoidShieldsAtFluxThreshold extends Check {
        ShipAPI ship;

        AvoidShieldsAtFluxThreshold() { super("tag-avoid-shields-ft", 10f); }

        @Override Result tick(float t, float dt) {
            if (ship == null) {
                ship = spawn(TEST_HULL, 0, site(-3500f, 0f), 90f);
                ship.setShipAI(new IdleAI());
                return null;
            }
            if (t < 1f) return null;
            ship.getFluxTracker().setCurrFlux(ship.getMaxFlux() * 0.8f);
            Vector2f where = offset(ship.getLocation(), 90f, 500f);
            CombatEntityAPI asteroid = engine.spawnAsteroid(0, where.x, where.y, 0f, 0f);
            spawned.add(asteroid);
            AvoidShieldsAtFTTag tag = new AvoidShieldsAtFTTag(firstWeapon(ship), 0.5f, 0.2f);
            boolean fires = tag.shouldFire(new FiringSolution(asteroid, new Vector2f(asteroid.getLocation())));
            float flux = ship.getFluxLevel();
            ship.getFluxTracker().setCurrFlux(0f);
            String detail = "at " + f(flux * 100f) + "% flux (threshold 20%) fires at an asteroid " + fires + " (needs true)";
            return fires ? Result.pass(detail) : Result.fail(detail);
        }
    }

    // 0d2e04a: effective armor counts the 21 vanilla cells (9 full, 12 half)
    static final class ArmorEstimate extends Check {
        ShipAPI ship;

        ArmorEstimate() { super("armor-estimate", 10f); }

        @Override Result tick(float t, float dt) {
            if (ship == null) {
                ship = spawn("dominator_Assault", 0, site(-3500f, 0f), 90f);
                ship.setShipAI(new IdleAI());
                return null;
            }
            if (t < 0.5f) return null;
            ArmorGridAPI grid = ship.getArmorGrid();
            int x = grid.getGrid().length / 2;
            int y = grid.getGrid()[0].length / 2;
            float cell = grid.getArmorValue(x, y);
            for (int dx = -2; dx <= 2; dx++) {
                for (int dy = -2; dy <= 2; dy++) {
                    if (Math.abs(grid.getArmorValue(x + dx, y + dy) - cell) > 0.01f) return Result.skip("armor cells around the centre are not uniform");
                }
            }
            float estimate = AGCUtilsKt.computeEffectiveArmorAroundIndex(grid, x, y);
            String detail = "cell armor " + f(cell) + ", estimate " + f(estimate) + " = " + f(estimate / cell) + " cells (vanilla 15, old code 11)";
            return Math.abs(estimate - 15f * cell) < 0.01f * cell ? Result.pass(detail) : Result.fail(detail);
        }
    }

    static WeaponAPI firstWeapon(ShipAPI ship) {
        for (WeaponAPI w : ship.getAllWeapons()) {
            if (!Check.isDecorative(w)) return w;
        }
        throw new IllegalStateException(ship.getHullSpec().getHullId() + " has no weapons");
    }
}
