package agcchecks;

import com.dp.advancedgunnerycontrol.gui.refitscreen.weapongroups.GunneryContext;
import com.dp.advancedgunnerycontrol.i18n.StyledParagraph;
import com.dp.advancedgunnerycontrol.i18n.StyledParagraphKt;
import com.dp.advancedgunnerycontrol.i18n.StyledText;
import com.dp.advancedgunnerycontrol.i18n.StyledTextKt;
import com.dp.advancedgunnerycontrol.gui.refitscreen.weapongroups.TagCategory;
import com.dp.advancedgunnerycontrol.settings.HotkeySetting;
import com.dp.advancedgunnerycontrol.settings.Settings;
import com.dp.advancedgunnerycontrol.typesandvalues.NamedTag;
import com.dp.advancedgunnerycontrol.typesandvalues.ShipModes;
import com.dp.advancedgunnerycontrol.typesandvalues.TagRequirement;
import com.dp.advancedgunnerycontrol.typesandvalues.Values;
import com.dp.advancedgunnerycontrol.typesandvalues.WeaponAITagsKt;
import com.dp.advancedgunnerycontrol.utils.AGCConsoleCommandsKt;
import com.dp.advancedgunnerycontrol.utils.ReflectionStuffKt;
import com.dp.advancedgunnerycontrol.utils.WeaponTagUtilsKt;
import com.dp.advancedgunnerycontrol.weaponais.AGCUtilsKt;
import com.dp.advancedgunnerycontrol.weaponais.SpecificAIPluginBase;
import com.dp.advancedgunnerycontrol.weaponais.TagBasedAI;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.AutofireAIPlugin;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.WeaponGroupAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.ui.LabelAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import org.json.JSONObject;
import org.lazywizard.lazylib.ui.LazyFont;
import org.lwjgl.input.Keyboard;
import org.lwjgl.util.vector.Vector2f;

import java.awt.Color;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import kotlin.Pair;

import static agcchecks.Checks.TARGET_HULL;
import static agcchecks.Checks.TEST_HULL;
import static agcchecks.Checks.f;
import static agcchecks.Checks.firstWeapon;

final class Checks3 {

    static List<Check> all() {
        return List.of(new EnemySide(), new ZeroVector(), new SuggestedTagPatterns(), new UnusableTagsKept(), new SharedTagFiles(),
                new HiddenConflictDropped(), new HotkeyCharacters(), new ConsoleDefaultFile(),
                new TagRegistry(), new ReflectionCache(), new StyledStrings());
    }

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

    static final class HiddenConflictDropped extends Check {
        FleetMemberAPI member;
        String shipId;
        int group = -1;
        int loadout;
        List<String> saved;

        HiddenConflictDropped() { super("hidden-conflict-dropped", 5f); }

        @Override Result tick(float t, float dt) {
            ShipAPI player = engine.getPlayerShip();
            member = player == null ? null : player.getFleetMember();
            if (member == null) return Result.skip("the player ship has no fleet member");
            ShipVariantAPI variant = member.getVariant();
            for (int i = 0; i < variant.getWeaponGroups().size(); i++) {
                if (WeaponAITagsKt.shouldTagBeDisabled(i, variant, "CnsrvPDAmmo") && !WeaponAITagsKt.shouldTagBeDisabled(i, variant, "Opportunist")) {
                    group = i;
                    break;
                }
            }
            if (group < 0) return Result.skip("no weapon group of the player ship lacks ammo and can use Opportunist");
            GunneryContext context = new GunneryContext(player, member, variant);
            shipId = context.getShipId();
            loadout = context.getLoadoutIndex();
            saved = WeaponTagUtilsKt.loadPersistentTags(shipId, member, group, loadout, variant);
            WeaponTagUtilsKt.persistTags(shipId, member, group, loadout, List.of("ConserveAmmo", "CnsrvPDAmmo"), variant);
            context.toggleTag(group, "Opportunist");
            List<String> stored = WeaponTagUtilsKt.loadPersistentTags(shipId, member, group, loadout, variant);
            String detail = "group " + (group + 1) + " stored [ConserveAmmo, CnsrvPDAmmo] (both hidden), stores " + stored + " after adding Opportunist";
            return stored.contains("ConserveAmmo") && !stored.contains("CnsrvPDAmmo") && stored.contains("Opportunist") ? Result.pass(detail) : Result.fail(detail);
        }

        @Override void cleanup() {
            if (saved != null) WeaponTagUtilsKt.persistTags(shipId, member, group, loadout, saved, member.getVariant());
            super.cleanup();
        }
    }

    static final class HotkeyCharacters extends Check {
        HotkeyCharacters() { super("hotkey-characters", 5f); }

        @Override Result tick(float t, float dt) {
            HotkeySetting setting = new HotkeySetting("agcTestHotkey", Keyboard.KEY_K);
            Map<String, Integer> expected = new HashMap<>();
            expected.put("j", Keyboard.KEY_J);
            expected.put("F5", Keyboard.KEY_F5);
            expected.put(",", Keyboard.KEY_COMMA);
            expected.put("/", Keyboard.KEY_SLASH);
            expected.put("[", Keyboard.KEY_LBRACKET);
            expected.put("§", null);
            expected.put(" ", null);
            StringBuilder detail = new StringBuilder();
            boolean ok = true;
            for (Map.Entry<String, Integer> e : expected.entrySet()) {
                Integer got;
                try {
                    got = setting.loadImpl(new JSONObject().put("agcTestHotkey", e.getKey()));
                } catch (Exception ex) {
                    return Result.fail("reading \"" + e.getKey() + "\" threw " + ex);
                }
                detail.append('"').append(e.getKey()).append("\" -> ").append(got).append("; ");
                if (got == null ? e.getValue() != null : !got.equals(e.getValue())) ok = false;
            }
            return ok ? Result.pass(detail.toString()) : Result.fail(detail.toString());
        }
    }

    static final class ConsoleDefaultFile extends Check {
        int savedIndex;

        ConsoleDefaultFile() { super("console-default-file", 5f); }

        @Override Result tick(float t, float dt) {
            if ((Integer) Settings.INSTANCE.getMaxLoadouts().invoke() < 2) return Result.skip("only one loadout");
            savedIndex = Values.INSTANCE.getStorageIndex();
            Values.INSTANCE.setStorageIndex(1);
            Pair<String, Integer> none = AGCConsoleCommandsKt.parseArgs("");
            Pair<String, Integer> named = AGCConsoleCommandsKt.parseArgs("mine 0");
            Values.INSTANCE.setStorageIndex(savedIndex);
            String detail = "on loadout 2: no arguments gave " + none + ", \"mine 0\" gave " + named;
            return none.getFirst().equals(WeaponTagUtilsKt.sharedWeaponCompGlobalTagsFile(1)) && none.getSecond() == 1
                    && named.getFirst().equals("mine.json") && named.getSecond() == 0 ? Result.pass(detail) : Result.fail(detail);
        }

        @Override void cleanup() {
            Values.INSTANCE.setStorageIndex(savedIndex);
            super.cleanup();
        }
    }

    static final class TagRegistry extends Check {
        TagRegistry() { super("tag-registry", 5f); }

        @Override Result tick(float t, float dt) {
            ShipAPI player = engine.getPlayerShip();
            if (player == null) return Result.skip("no player ship");
            WeaponAPI weapon = firstWeapon(player);
            List<String> problems = new ArrayList<>();
            for (NamedTag tag : WeaponAITagsKt.getNamedTags()) {
                if (WeaponAITagsKt.createTag(tag.getName(), weapon) == null) problems.add(tag.getName() + " doesn't build");
                if (WeaponAITagsKt.getTagTooltip(tag.getName()).startsWith("No description")) problems.add(tag.getName() + " has no tooltip");
            }
            for (String name : List.of("Hold(Flx>50%)", "PD(Flx>10%)", "LowRoF(200%)")) {
                if (WeaponAITagsKt.createTag(name, weapon) == null) problems.add(name + " doesn't build");
            }
            Map<String, TagCategory> categories = new HashMap<>();
            categories.put("PD", TagCategory.TARGET);
            categories.put("ShieldsOff", TagCategory.SHIELDS);
            categories.put("Merge", TagCategory.FIRE);
            categories.put("TargetPhase", TagCategory.PHASE);
            categories.put("PrioDense", TagCategory.PRIORITY);
            categories.put("PD(Flx>50%)", TagCategory.LIMITS);
            categories.put("CustomAI", TagCategory.OTHER);
            categories.put("BlockBeams", TagCategory.OTHER);
            categories.forEach((name, expected) -> {
                if (WeaponAITagsKt.categoryOf(name) != expected) problems.add(name + " is in " + WeaponAITagsKt.categoryOf(name));
            });
            Map<String, TagRequirement> requirements = new HashMap<>();
            requirements.put("PD", TagRequirement.PD);
            requirements.put("NoPD", TagRequirement.PD);
            requirements.put("NoMissiles", TagRequirement.PD);
            requirements.put("PD(Flx>50%)", TagRequirement.PD);
            requirements.put("ConserveAmmo", TagRequirement.AMMO);
            requirements.put("CnsrvPDAmmo", TagRequirement.AMMO);
            requirements.put("Fighter", TagRequirement.NONE);
            requirements.put("Hold(Flx>50%)", TagRequirement.NONE);
            requirements.forEach((name, expected) -> {
                if (WeaponAITagsKt.requirementOf(name) != expected) problems.add(name + " needs " + WeaponAITagsKt.requirementOf(name));
            });
            int count = WeaponAITagsKt.getNamedTags().size();
            if (count != 34) problems.add(count + " named tags, expected 34");
            String detail = count + " named tags; " + (problems.isEmpty() ? "all build, have tooltips, categories and requirements as expected" : problems);
            return problems.isEmpty() ? Result.pass(detail) : Result.fail(detail);
        }
    }

    static final class ReflectionCache extends Check {
        ReflectionCache() { super("reflection-cache", 5f); }

        @Override Result tick(float t, float dt) {
            ShipAPI player = engine.getPlayerShip();
            if (player == null) return Result.skip("no player ship");
            Object first = ReflectionStuffKt.invokeMethodByName("getHullSpec", player, new Object[0], false, null);
            Object second = ReflectionStuffKt.invokeMethodByName("getHullSpec", player, new Object[0], false, null);
            Object owner = ReflectionStuffKt.invokeMethodByName("getOwner", player, new Object[0], false, null);
            boolean has = ReflectionStuffKt.hasMethodNamed(player, "getHullSpec", null);
            boolean hasNot = ReflectionStuffKt.hasMethodNamed(player, "agcNoSuchMethod", null);
            List<String> names1 = ReflectionStuffKt.getMethodNames(player, null);
            List<String> names2 = ReflectionStuffKt.getMethodNames(player, null);
            String detail = "getHullSpec twice: " + (first == player.getHullSpec()) + "/" + (second == player.getHullSpec())
                    + ", getOwner " + owner + " (direct " + player.getOwner() + "), hasMethodNamed getHullSpec " + has
                    + ", made-up name " + hasNot + ", " + names1.size() + " declared method names, reused " + (names1 == names2);
            return first == player.getHullSpec() && second == player.getHullSpec() && Integer.valueOf(player.getOwner()).equals(owner)
                    && has && !hasNot && names1 == names2 && !names1.isEmpty() ? Result.pass(detail) : Result.fail(detail);
        }
    }

    static final class StyledStrings extends Check {
        private static final List<String> THRESHOLD_TAGS =
                List.of("Hold(Flx>50%)", "PD(Flx>10%)", "AvdArmor(33%)", "Panic(H<25%)", "Range<60%", "ForceF(Flx<50%)", "LowRoF(200%)");

        StyledStrings() { super("styled-strings", 5f); }

        @Override Result tick(float t, float dt) {
            List<String> markups = new ArrayList<>();
            for (NamedTag tag : WeaponAITagsKt.getNamedTags()) markups.add(WeaponAITagsKt.getTagTooltip(tag.getName()));
            for (String name : THRESHOLD_TAGS) markups.add(WeaponAITagsKt.getTagTooltip(name));
            for (ShipModes mode : ShipModes.values()) markups.add(mode.getDescription());
            markups.add(WeaponAITagsKt.isIncompatibleWithExistingTags("PD", List.of("Fighter")).getReason());
            TooltipMakerAPI tooltip = Global.getSettings().createCustom(600f, 600f, null).createUIElement(600f, 600f, false);
            List<String> problems = new ArrayList<>();
            int highlights = 0;
            for (String markup : markups) {
                String start = markup.substring(0, Math.min(40, markup.length()));
                if (markup.contains("[[") || markup.contains("{")) problems.add("unresolved text in: " + start);
                String plain = StyledTextKt.withoutMarkup(markup);
                if (plain.contains("<hl>") || plain.contains("<bad>") || plain.contains("<good>")) problems.add("tag left in: " + start);
                LabelAPI label = StyledParagraphKt.addStyledPara(tooltip, markup, 0f, Color.GREEN);
                String expected = StyledParagraph.Companion.of(markup).getText();
                if (label == null || !expected.equals(label.getText())) problems.add("label differs for: " + start);
                highlights += StyledText.Companion.parse(markup).getSpans().size();
            }
            problems.addAll(combatMessageProblems());
            String detail = markups.size() + " tooltips rendered with " + highlights + " coloured spans, language " + Locale.getDefault();
            return problems.isEmpty() ? Result.pass(detail) : Result.fail(String.join("; ", problems));
        }

        private static List<String> combatMessageProblems() {
            try {
                LazyFont font = LazyFont.loadFont("graphics/fonts/insignia15LTaa.fnt");
                String text = StyledParagraphKt.createStyledText(font, "Press <hl>[K]</hl> again.", Color.GREEN).getText();
                return "Press [K] again.".equals(text) ? List.of() : List.of("combat message reads " + text);
            } catch (Exception exception) {
                return List.of("combat message failed: " + exception);
            }
        }
    }
}
