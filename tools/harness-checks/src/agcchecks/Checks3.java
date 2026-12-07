package agcchecks;

import com.dp.advancedgunnerycontrol.gui.refitscreen.weapongroups.GunneryContext;
import com.dp.advancedgunnerycontrol.settings.Settings;
import com.dp.advancedgunnerycontrol.typesandvalues.Values;
import com.dp.advancedgunnerycontrol.typesandvalues.WeaponAITagsKt;
import com.dp.advancedgunnerycontrol.utils.WeaponTagUtilsKt;
import com.dp.advancedgunnerycontrol.weaponais.AGCUtilsKt;
import com.dp.advancedgunnerycontrol.weaponais.SpecificAIPluginBase;
import com.dp.advancedgunnerycontrol.weaponais.TagBasedAI;
import com.fs.starfarer.api.combat.AutofireAIPlugin;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.WeaponGroupAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import org.lwjgl.util.vector.Vector2f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static agcchecks.Checks.TARGET_HULL;
import static agcchecks.Checks.TEST_HULL;
import static agcchecks.Checks.f;
import static agcchecks.Checks.firstWeapon;

/** Checks for the third batch of fixes: enemy-side targeting, storage and suggested tags. */
final class Checks3 {

    static List<Check> all() {
        return List.of(new EnemySide(), new ZeroVector(), new SuggestedTagPatterns(), new UnusableTagsKept(), new SharedTagFiles());
    }

    // 090c2f2: an enemy ship's custom AI shoots at the player's side, not at its own
    static final class EnemySide extends Check {
        ShipAPI shooter, ally, foe;
        WeaponAPI weapon;
        TagBasedAI ai;
        boolean sawAlly;
        ShipAPI picked;

        EnemySide() { super("enemy-side", 15f); }

        @Override Result tick(float t, float dt) {
            if (stage == 0) {
                shooter = spawn(TEST_HULL, 1, site(-3500f, -1500f), 90f);
                shooter.setShipAI(new IdleAI());
                weapon = firstWeapon(shooter);
                if (weapon == null || shooter.getWeaponGroupFor(weapon) == null) return Result.skip("the test ship has no grouped weapon");
                float facing = shooter.getFacing() + weapon.getArcFacing();
                float distance = Math.min(weapon.getRange() * 0.6f, 500f);
                ally = spawn(TARGET_HULL, 1, Check.offset(weapon.getLocation(), facing, distance), 270f);
                foe = spawn(TARGET_HULL, 0, Check.offset(weapon.getLocation(), facing + 8f, distance + 150f), 270f);
                for (ShipAPI s : List.of(ally, foe)) {
                    s.setShipAI(new IdleAI());
                    for (WeaponAPI w : s.getAllWeapons()) w.disable(true);
                }
                stage = 1;
                return null;
            }
            if (stage == 1 && t >= 1.5f) {
                stop(shooter);
                stop(ally);
                stop(foe);
                ai = new TagBasedAI(basePlugin(), new ArrayList<>(List.of(new Checks.UseCustomAITag(weapon))));
                stage = 2;
            }
            if (stage == 2) {
                ai.advance(dt);
                ShipAPI target = ai.getTargetShip();
                if (target == ally) sawAlly = true;
                if (target != null) picked = target;
                if (t >= 3f) {
                    boolean hostileFoe = AGCUtilsKt.isHostile(foe, shooter);
                    boolean hostileAlly = AGCUtilsKt.isHostile(ally, shooter);
                    String detail = "enemy-side shooter " + (sawAlly ? "aimed at its own side" : "never aimed at its own side")
                            + ", last target " + describe(picked) + "; isHostile(player-side ship) " + hostileFoe
                            + ", isHostile(own side) " + hostileAlly;
                    boolean pickedFoeSide = picked != null && picked.getOwner() == 0;
                    return !sawAlly && pickedFoeSide && hostileFoe && !hostileAlly ? Result.pass(detail) : Result.fail(detail);
                }
            }
            return null;
        }

        private AutofireAIPlugin basePlugin() {
            WeaponGroupAPI group = shooter.getWeaponGroupFor(weapon);
            AutofireAIPlugin plugin = group.getAutofirePlugin(weapon);
            return plugin instanceof SpecificAIPluginBase specific ? specific.getBaseAI() : plugin;
        }

        private String describe(ShipAPI target) {
            if (target == null) return "nothing";
            if (target == ally) return "its ally";
            if (target == foe) return "the player-side target";
            return target.getHullSpec().getHullId() + " (owner " + target.getOwner() + ")";
        }

        @Override void cleanup() {
            if (ai != null) ai.setTags(List.of());
            super.cleanup();
        }
    }

    // 6c67d28: the zero-vector fallback is a unit vector
    static final class ZeroVector extends Check {
        ZeroVector() { super("zero-vector", 5f); }

        @Override Result tick(float t, float dt) {
            Vector2f zero = AGCUtilsKt.normaliseNoThrow(new Vector2f(0f, 0f));
            Vector2f normal = AGCUtilsKt.normaliseNoThrow(new Vector2f(3f, 4f));
            String detail = "zero vector became (" + zero.x + ", " + zero.y + ") with length " + zero.length()
                    + "; (3, 4) became length " + f(normal.length());
            return Math.abs(zero.length() - 1f) < 1e-4f && Math.abs(normal.length() - 1f) < 1e-4f ? Result.pass(detail) : Result.fail(detail);
        }
    }

    // c494de0: suggested-tag keys that aren't valid patterns match their exact id and don't throw
    static final class SuggestedTagPatterns extends Check {
        Map<String, List<String>> saved;

        SuggestedTagPatterns() { super("suggested-tag-patterns", 5f); }

        @Override Result tick(float t, float dt) {
            saved = Settings.INSTANCE.getCustomSuggestedTags();
            Map<String, List<String>> test = new HashMap<>();
            test.put("agc_test[weapon", List.of("PD"));
            test.put("agc_regex_.*", List.of("NoPD"));
            Settings.INSTANCE.setCustomSuggestedTags(test);
            List<String> exact = WeaponAITagsKt.getSuggestedModesForWeaponId("agc_test[weapon");
            List<String> pattern = WeaponAITagsKt.getSuggestedModesForWeaponId("agc_regex_gun");
            List<String> none = WeaponAITagsKt.getSuggestedModesForWeaponId("agc_nothing");
            String detail = "bracketed id gave " + exact + ", pattern key gave " + pattern + ", unmatched id gave " + none;
            return exact.equals(List.of("PD")) && pattern.equals(List.of("NoPD")) && none.isEmpty() ? Result.pass(detail) : Result.fail(detail);
        }

        @Override void cleanup() {
            if (saved != null) Settings.INSTANCE.setCustomSuggestedTags(saved);
            super.cleanup();
        }
    }

    // c8ef019: tags the group's weapons can't use stay stored, hidden from the Gunnery panel
    static final class UnusableTagsKept extends Check {
        FleetMemberAPI member;
        String shipId;
        int group = -1;
        int loadout;
        List<String> saved;

        UnusableTagsKept() { super("unusable-tags-kept", 5f); }

        @Override Result tick(float t, float dt) {
            ShipAPI player = engine.getPlayerShip();
            member = player == null ? null : player.getFleetMember();
            if (member == null) return Result.skip("the player ship has no fleet member");
            ShipVariantAPI variant = member.getVariant();
            for (int i = 0; i < variant.getWeaponGroups().size(); i++) {
                if (WeaponAITagsKt.shouldTagBeDisabled(i, variant, "ConserveAmmo")) {
                    group = i;
                    break;
                }
            }
            if (group < 0) return Result.skip("every weapon group of the player ship uses ammo");
            GunneryContext context = new GunneryContext(player, member, variant);
            shipId = context.getShipId();
            loadout = context.getLoadoutIndex();
            saved = WeaponTagUtilsKt.loadPersistentTags(shipId, member, group, loadout, variant);
            WeaponTagUtilsKt.persistTags(shipId, member, group, loadout, List.of("ConserveAmmo"), variant);
            List<String> shown = context.tagsOf(group);
            context.toggleTag(group, "NoFighters");
            List<String> stored = WeaponTagUtilsKt.loadPersistentTags(shipId, member, group, loadout, variant);
            String detail = "group " + (group + 1) + " shows " + shown + " and stores " + stored + " after adding NoFighters";
            return shown.isEmpty() && stored.contains("ConserveAmmo") && stored.contains("NoFighters") ? Result.pass(detail) : Result.fail(detail);
        }

        @Override void cleanup() {
            if (saved != null) WeaponTagUtilsKt.persistTags(shipId, member, group, loadout, saved, member.getVariant());
            super.cleanup();
        }
    }

    // caddf56: every loadout has its own shared-tags file, loadout 1 keeps the old name
    static final class SharedTagFiles extends Check {
        SharedTagFiles() { super("shared-tag-files", 5f); }

        @Override Result tick(float t, float dt) {
            String first = WeaponTagUtilsKt.sharedWeaponCompGlobalTagsFile(0);
            String second = WeaponTagUtilsKt.sharedWeaponCompGlobalTagsFile(1);
            String detail = "loadout 1 uses " + first + ", loadout 2 uses " + second;
            return first.equals(Values.WEAPON_COMP_GLOBAL_TAGS_JSON_FILE_NAME) && second.equals("AGC_weaponCompGlobalTags_loadout2.json")
                    ? Result.pass(detail) : Result.fail(detail);
        }
    }
}
