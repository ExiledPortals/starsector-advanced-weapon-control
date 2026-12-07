package com.dp.advancedgunnerycontrol.typesandvalues

import com.dp.advancedgunnerycontrol.WeaponControlPlugin
import com.dp.advancedgunnerycontrol.gui.isElligibleForPD
import com.dp.advancedgunnerycontrol.gui.refitscreen.weapongroups.TagCategory
import com.dp.advancedgunnerycontrol.gui.isEverythingBlacklisted
import com.dp.advancedgunnerycontrol.gui.usesAmmo
import com.dp.advancedgunnerycontrol.settings.Settings
import com.dp.advancedgunnerycontrol.utils.loadPersistentTags
import com.dp.advancedgunnerycontrol.utils.persistTags
import com.dp.advancedgunnerycontrol.weaponais.mapBooleanToSpecificString
import com.dp.advancedgunnerycontrol.weaponais.tags.*
import com.fs.starfarer.api.Global
import com.fs.starfarer.api.combat.ShipVariantAPI
import com.fs.starfarer.api.combat.WeaponAPI
import com.fs.starfarer.api.fleet.FleetMemberAPI
import org.lwjgl.input.Keyboard
import java.util.regex.PatternSyntaxException

// NOTE: Tag names should NOT exceed 13 characters to be able to cleanly fit on buttons!

/** Which weapon groups a tag can be used with; the GUIs grey it out for other groups and combat skips it. */
enum class TagRequirement { NONE, PD, AMMO }

val holdRegex = Regex("Hold\\(Fl?u?x?>(\\d+)%\\)")
val pdFluxRegex = Regex("PD\\(Fl?u?x?>(\\d+)%\\)")
val avoidArmorRegex = Regex("AvdArmor\\((\\d+)%\\)")
val panicFireRegex = Regex("Panic\\(H<(\\d+)%\\)")
val rangeRegex = Regex("Range<(\\d+)%")
val forceFireRegex = Regex("ForceF\\(Fl?u?x?<(\\d+)%\\)")
val rofRegex = Regex("LowRoF\\((\\d+)%\\)")

fun extractRegexThreshold(regex: Regex, name: String): Float {
    return (regex.matchEntire(name)?.groupValues?.get(1)?.toFloat() ?: 0f) / 100f
}

fun extractRegexThresholdAsPercentageString(regex: Regex, name: String): String {
    return "${(extractRegexThreshold(regex, name) * 100f).toInt()}%"
}

/**
 * A tag with a fixed name, such as PD. Each one is declared in [namedTags] once: its name, the Gunnery panel category it
 * is listed under, which weapon groups can use it, its tooltip and how to build it.
 */
class NamedTag(
    val name: String,
    val category: TagCategory,
    val requirement: TagRequirement,
    private val build: (WeaponAPI) -> WeaponAITagBase,
    private val describe: () -> String
) {
    fun create(weapon: WeaponAPI): WeaponAITagBase = build(weapon)
    // built on each use, so it shows the current settings (hotkeys, thresholds) after a settings change
    fun tooltip(): String = describe()
}

/**
 * A tag whose name carries a percentage, such as Hold(Flx>50%). Each one is declared in [thresholdTags] once: how to
 * recognise it, the name it goes by in [tagIncompatibility] with the number left out, which weapon groups can use it,
 * how to build it and its tooltip. All of them are listed under [TagCategory.LIMITS].
 */
class ThresholdTag(
    val pattern: Regex,
    val genericName: String,
    val requirement: TagRequirement,
    private val build: (WeaponAPI, Float) -> WeaponAITagBase,
    private val describe: (percentage: String) -> String
) {
    fun matches(name: String) = pattern.matches(name)
    fun create(name: String, weapon: WeaponAPI): WeaponAITagBase = build(weapon, extractRegexThreshold(pattern, name))
    fun tooltip(name: String): String = describe(extractRegexThresholdAsPercentageString(pattern, name))
}

private fun tag(
    name: String,
    category: TagCategory,
    requirement: TagRequirement = TagRequirement.NONE,
    build: (WeaponAPI) -> WeaponAITagBase,
    describe: () -> String
) = NamedTag(name, category, requirement, build, describe)

private val priorityBoilerplateText get() = "\nIncreases priority by a factor of ${Settings.prioXModifier()} (adjustable in Settigs.editme)." +
        "\nCombine multiple Prio-tags to de-prioritize everything else."

private val fighterShieldsText get() =
    "Shields of fighters will ${mapBooleanToSpecificString(Settings.ignoreFighterShields(), "", "not")} be ignored (configurable in settings)"

val namedTags: List<NamedTag> = listOf(
    tag("PD", TagCategory.TARGET, TagRequirement.PD, { PDTag(it) }) { "Restricts targeting to fighters and missiles." },
    tag("PrioritisePD", TagCategory.TARGET, build = { PrioritisePDTag(it, Settings.prioXModifier()) }) {
        "Weapon will always prioritise from small to large (Missiles > fighters > small ships > big ships)." +
                if (Settings.strictBigSmall()) "\nRestricts targeting to missiles and ships smaller than cruisers." else "\nNo targeting restrictions."
    },
    tag("NoPD", TagCategory.TARGET, TagRequirement.PD, { NoPDTag(it) }) { "Forbids targeting missiles and prioritizes ships over fighters." },
    tag("Fighter", TagCategory.TARGET, build = { FighterTag(it) }) { "Restricts targeting to fighters." },
    tag("AvoidShields", TagCategory.SHIELDS, build = { AvoidShieldsTag(it) }) {
        "Weapon will prioritize targets without shields, flanked shields or high flux/shields off. \n$fighterShieldsText" +
                "\nNo targeting restrictions."
    },
    tag("TargetShields", TagCategory.SHIELDS, build = { TargetShieldsTag(it) }) {
        "Weapon will prioritize targeting shields. Will stop firing against enemies with very high flux or no shields." +
                "\nCan target, but NOT fire against unshielded targets. (Combine with e.g. ForceF(Flx<50%) to still shoot at unshielded targets)" +
                " \n$fighterShieldsText" +
                "\nTip: Keep one kinetic weapon on default to keep up pressure." +
                "\nNo targeting restrictions."
    },
    tag("AvdShields+", TagCategory.SHIELDS, build = { AvoidShieldsTag(it, 0.02f) }) {
        "As AvoidShields, but less aggressive." +
                "\nWill only shoot when flanking shields or shields are disabled." +
                "\n$fighterShieldsText"
    },
    tag("TgtShields+", TagCategory.SHIELDS, build = { TargetShieldsTag(it, 0.01f) }) {
        "As TargetShields, but more aggressive." +
                "\nWill only stop shooting when flanking shields or shields are disabled." +
                "\n$fighterShieldsText"
    },
    tag("NoFighters", TagCategory.TARGET, build = { NoFightersTag(it) }) { "Forbids targeting fighters." },
    tag("ConserveAmmo", TagCategory.FIRE, TagRequirement.AMMO, { ConserveAmmoTag(it, Settings.conserveAmmo()) }) {
        "Weapon will be much more hesitant to fire when ammo below ${(Settings.conserveAmmo() * 100f).toInt()}%." +
                "\nNo targeting restrictions."
    },
    tag("CnsrvPDAmmo", TagCategory.FIRE, TagRequirement.AMMO, { ConservePDAmmoTag(it, Settings.conservePDAmmo()) }) {
        "When ammo is below ${(Settings.conservePDAmmo() * 100f).toInt()}%, weapon will only fire when the target is a fighter/missile." +
                "\nFor non-PD weapons, only fighters will be fired upon in that case." +
                "\nNo targeting restrictions."
    },
    tag("Opportunist", TagCategory.FIRE, build = { OpportunistTag(it) }) {
        "Weapon will be much more hesitant to fire and won't target missiles or fighters. Use for e.g. limited ammo weapons."
    },
    tag("AvoidDebris", TagCategory.FIRE, build = { AvoidDebrisTag(it) }) {
        "Weapon will not fire when the shot is blocked by debris/asteroids." +
                "\nNote: This only affects the custom AI and the Opportunist mode already includes this option."
    },
    tag("BigShips", TagCategory.TARGET, build = { BigShipTag(it) }) {
        "Weapon won't target missiles and prioritize big ships" +
                if (Settings.strictBigSmall()) " and won't target anything smaller than destroyers." else "."
    },
    tag("SmallShips", TagCategory.TARGET, build = { SmallShipTag(it) }) {
        "Weapon will ignore missiles and prioritize small ships (including fighters)" +
                if (Settings.strictBigSmall()) " and won't target anything bigger than destroyers." else "."
    },
    tag("ForceAF", TagCategory.FIRE, build = { ForceAutofireTag(it) }) {
        "Will force AI-controlled ships to set this group to autofire, like the ForceAF ship mode does to all groups." +
                "\nNote: This will modify the ShipAI, as the Starsector API doesn't allow to directly set a weapon group to autofire." +
                "\n      The ShipAI might still try to select this weapon group, but will be forced to deselect it again."
    },
    tag("AvoidPhased", TagCategory.PHASE, build = { AvoidPhaseTag(it) }) {
        "Weapon will ignore phase-ships, unless they are unable to avoid the shot by phasing (due to flux or cooldown)." +
                "\nWhen used to fight phase-ships, it's best to use this on high-impact weapons and set some rapid-fire or beam weapons on TargetPhase." +
                "\nNo targeting restrictions."
    },
    tag("TargetPhase", TagCategory.PHASE, build = { TargetPhaseTag(it) }) {
        "Weapon will prioritize phase-ships. Does not care if the ship is currently phased or not." +
                "\nUseful for rapid-fire or beam weapons to keep up pressure on enemy phase coils." +
                "\nNo targeting restrictions."
    },
    tag("ShipTarget", TagCategory.TARGET, build = { ShipTargetTag(it) }) {
        "Weapon will only target the selected ship target (R-Key). I like to use this for regenerating missiles." +
                "\nFor AI-controlled ships, this will limit them to the maneuver-target that the ShipAI has chosen."
    },
    tag("TgtShieldsFT", TagCategory.SHIELDS, build = { TargetShieldsAtFTTag(it) }) {
        "As TargetShields, but will allow targeting of anything when flux is below ${(Settings.targetShieldsAtFT() * 100f).toInt()}%. \n$fighterShieldsText"
    },
    tag("AvdShieldsFT", TagCategory.SHIELDS, build = { AvoidShieldsAtFTTag(it) }) {
        "As AvoidShields, but will allow targeting of anything when flux is below ${(Settings.avoidShieldsAtFT() * 100f).toInt()}%. \n$fighterShieldsText"
    },
    tag("NoMissiles", TagCategory.TARGET, TagRequirement.PD, { NoMissilesTag(it) }) { "Weapon won't target missiles." },
    tag("Overloaded", TagCategory.TARGET, build = { OverloadTag(it) }) { "Weapon will only target and fire at overloaded or venting ships." },
    tag("ShieldsOff", TagCategory.SHIELDS, build = { ShieldsOff(it) }) {
        "Simplified version of AvoidShields. Will only fire at targets that have no shields or have shields turned off."
    },
    tag("Merge", TagCategory.FIRE, build = { MergeTag(it) }) {
        "Press [${Keyboard.getKeyName(Settings.mergeHotkey())}] to merge all weapons with this tag into current weapon group. " +
                "\nFor player controlled ship only! Press [${Keyboard.getKeyName(Settings.mergeHotkey())}] again to undo." +
                "\nUse this tag to unleash big manually aimed barrages at your enemies!"
    },
    tag("PrioFighter", TagCategory.PRIORITY, build = { PrioritizeFightersTag(it, Settings.prioXModifier()) }) {
        "Prioritize fighters over all other targets but target other things if no fighters present.$priorityBoilerplateText"
    },
    tag("PrioMissile", TagCategory.PRIORITY, build = { PrioritizeMissilesTag(it, Settings.prioXModifier()) }) {
        "Prioritize missiles over all other targets but target other things if no missiles present.$priorityBoilerplateText"
    },
    tag("PrioShips", TagCategory.PRIORITY, build = { PrioritizeShipsTag(it, Settings.prioXModifier()) }) {
        "Prioritize non-fighter ships over all other targets but target other things if no ships present.$priorityBoilerplateText"
    },
    tag("PrioWounded", TagCategory.PRIORITY, build = { PrioritizeWoundedTag(it) }) { "Prioritize targets that have already taken lots of hull damage." },
    tag("PrioHealthy", TagCategory.PRIORITY, build = { PrioritizeHealthyTag(it) }) { "Prioritize targets that have high hull level" },
    tag("BlockBeams", TagCategory.OTHER, build = { InterdictBeamsTag(it) }) {
        "Will shoot at enemies that are shooting this ship with beams, even when out of range. Intended mainly for the SVC Ink Spitter gun."
    },
    tag("CustomAI", TagCategory.OTHER, build = { CustomAITag(it) }) {
        "This tag does nothing but prevent the vanilla AI from doing anything. I use this for devastators to prevent vanilla jank."
    },
    tag("PrioDense", TagCategory.PRIORITY, build = { PrioritizeDense(it) }) {
        "Prioritize target rich areas. Weapon will prioritize shooting at targets that are big and/or have lots of other targets nearby. Good for AoE weapons."
    },
    tag("DoNotShoot", TagCategory.FIRE, build = { DoNotShootTag(it) }) { "Weapon will not fire (unless paired with a ForceFire-tag)" },
)

private val namedTagsByName: Map<String, NamedTag> = namedTags.associateBy { it.name }

fun namedTagOf(name: String): NamedTag? = namedTagsByName[name]

val thresholdTags = listOf(
    ThresholdTag(holdRegex, "Hold(Flx>N%)", TagRequirement.NONE, ::FluxTag) { "Weapon will stop firing if ship flux exceeds $it." },
    ThresholdTag(pdFluxRegex, "PD(Flx>N%)", TagRequirement.PD, ::PDAtFluxThresholdTag) { "Weapon will act as PD mode while ship flux > $it." },
    ThresholdTag(avoidArmorRegex, "AvoidArmor", TagRequirement.NONE, ::AvoidArmorTag) {
        "Weapon will fire when the shot is likely to hit shields (as TargetShields) OR a section of hull " +
                "\nwhere the armor is low enough to achieve at least $it effectiveness vs armor." +
                "\nCombine with AvoidShields to also avoid shields (e.g. for frag weapons)."
    },
    ThresholdTag(panicFireRegex, "Panic", TagRequirement.NONE, ::PanicFireTag) {
        "Weapon will blindly fire without considering if/what the shot will hit as long as the ship hull level is below $it." +
                "\nFor AI-controlled ships, this will put the weapon group into ForceAF-mode once the hull threshold has been reached."
    },
    ThresholdTag(rangeRegex, "Range", TagRequirement.NONE, ::RangeTag) {
        "Weapon will only target and fire at targets if they are closer than $it of weapon range." +
                "\nThis is useful for weapons (especially missiles) with slow projectiles, such as e.g. sabots" +
                " or shotgun-style weapons, such as the devastator cannon." +
                "\nNote: This does not modify the actual range of the weapon, it only affects autofire behavior!"
    },
    ThresholdTag(forceFireRegex, "ForceF(Flx<N%)", TagRequirement.NONE, ::ForceFireTag) {
        "ForceFire: Weapon will ignore firing restrictions of other tags while flux < $it." +
                "\nNote: This will not circumvent targeting restrictions, only firing restrictions."
    },
    ThresholdTag(rofRegex, "LowRoF(N%)", TagRequirement.NONE, ::ReduceRoFTag) {
        "Reduces the rate of fire of the weapon by a factor of $it. E.g. LowRoF(200%) makes the weapon shot half as often."
    }
)

fun thresholdTagOf(name: String): ThresholdTag? = thresholdTags.firstOrNull { it.matches(name) }

/** Which weapon groups [tag] can be used with. Unknown tags have no requirement. */
fun requirementOf(tag: String): TagRequirement =
    thresholdTagOf(tag)?.requirement ?: namedTagOf(tag)?.requirement ?: TagRequirement.NONE

/** The Gunnery panel category [tag] is listed under. */
fun categoryOf(tag: String): TagCategory =
    if (thresholdTagOf(tag) != null) TagCategory.LIMITS else namedTagOf(tag)?.category ?: TagCategory.OTHER

fun shouldTagBeDisabled(groupIndex: Int, sh: FleetMemberAPI, tag: String): Boolean = shouldTagBeDisabled(groupIndex, sh.variant, tag)

fun shouldTagBeDisabled(groupIndex: Int, variant: ShipVariantAPI, tag: String): Boolean {
    when (requirementOf(tag)) {
        TagRequirement.PD -> if (!isElligibleForPD(groupIndex, variant)) return true
        TagRequirement.AMMO -> if (!usesAmmo(groupIndex, variant)) return true
        TagRequirement.NONE -> {}
    }
    return isEverythingBlacklisted(groupIndex, variant)
}

fun getTagTooltip(tag: String): String =
    namedTagOf(tag)?.tooltip() ?: thresholdTagOf(tag)?.tooltip(tag) ?: "No description available."

var unknownTagWarnCounter = 0
fun createTag(name: String, weapon: WeaponAPI): WeaponAITagBase? {
    thresholdTagOf(name)?.let { return it.create(name, weapon) }
    namedTagOf(name)?.let { return it.create(weapon) }
    unknownTagWarnCounter++
    when {
        unknownTagWarnCounter < 10 -> Global.getLogger(WeaponControlPlugin.Companion::class.java)
            .warn("Unknown weapon tag: $name! Will be ignored.")

        unknownTagWarnCounter == 10 -> Global.getLogger(WeaponControlPlugin.Companion::class.java).warn(
            "Unknown weapon tag: $name! Future warnings of this type will be skipped."
        )
    }
    return null
}

fun tagNameToRegexName(tag: String): String = thresholdTagOf(tag)?.genericName ?: tag

// Each conflict is declared once and applies both ways, so adding a tag before or after another gives the same result.
private infix fun String.conflictsWith(others: List<String>): List<Pair<String, String>> = others.map { this to it }

private fun exclusiveGroup(vararg tags: String): List<Pair<String, String>> =
    tags.flatMap { first -> tags.filter { it != first }.map { first to it } }

private val tagConflicts: List<Pair<String, String>> =
    exclusiveGroup("ShieldsOff", "AvoidShields", "TargetShields", "TgtShields+", "AvdShields+", "AvdShieldsFT", "TgtShieldsFT") +
    exclusiveGroup("TargetPhase", "AvoidPhased") +
    exclusiveGroup("PrioHealthy", "PrioWounded") +
    exclusiveGroup("BigShips", "SmallShips") +
    ("PD" conflictsWith listOf("Fighter", "Opportunist", "NoPD", "PD(Flx>N%)", "BigShips", "SmallShips", "CnsrvPDAmmo", "PrioritisePD")) +
    ("Fighter" conflictsWith listOf("NoFighters", "Opportunist", "NoPD", "PD(Flx>N%)", "BigShips", "SmallShips", "PrioritisePD", "CnsrvPDAmmo")) +
    ("PrioritisePD" conflictsWith listOf("Opportunist", "NoPD", "BigShips", "SmallShips")) +
    ("NoPD" conflictsWith listOf("PD(Flx>N%)", "CnsrvPDAmmo")) +
    ("Opportunist" conflictsWith listOf("NoFighters", "PD(Flx>N%)", "CnsrvPDAmmo", "NoMissiles")) +
    ("PD(Flx>N%)" conflictsWith listOf("BigShips", "SmallShips"))

/** For each tag (with thresholds replaced by N, see [tagNameToRegexName]), the tags it can't be combined with. */
val tagIncompatibility: Map<String, List<String>> = (tagConflicts + tagConflicts.map { (a, b) -> b to a })
    .groupBy({ it.first }, { it.second }).mapValues { (_, others) -> others.distinct() }

data class TagIncompatability(
    val isIncompatible: Boolean,
    val reason: String?
)

fun isIncompatibleWithExistingTags(tag: String, existingTags: List<String>): TagIncompatability {
    val modTag = tagNameToRegexName(tag)
    if (tagIncompatibility.containsKey(modTag)) {
        return existingTags.map { tagNameToRegexName(it) }.firstOrNull { tagIncompatibility[modTag]?.contains(it) == true }?.let {
            TagIncompatability(true, "$modTag is incompatible with $it")
        } ?: TagIncompatability(false, null)
    }
    return TagIncompatability(false, null)
}

/**
 * [storedTags] with [tag] added. Stored tags the group's weapons can't use stay stored but hidden, so the conflict check
 * never sees them; any of those that conflict with [tag] are dropped, or they would apply alongside it once the weapons
 * can use them again.
 */
fun withTagAdded(groupIndex: Int, variant: ShipVariantAPI, storedTags: List<String>, tag: String): List<String> {
    val hiddenConflicts = storedTags.filter {
        shouldTagBeDisabled(groupIndex, variant, it) && isIncompatibleWithExistingTags(tag, listOf(it)).isIncompatible
    }
    return storedTags - hiddenConflicts.toSet() + tag
}

fun createTags(names: List<String>, weapon: WeaponAPI): List<WeaponAITagBase> {
    return names.mapNotNull { createTag(it, weapon) }.filter { it.isValid() }
}

fun applySuggestedModes(
    ship: FleetMemberAPI,
    storageIndex: Int,
    allowOverriding: Boolean = true,
    shipId: String? = null,
    variant: ShipVariantAPI = ship.variant
) {
    val id = shipId ?: ship.id
    val groups = variant.weaponGroups

    groups.forEachIndexed { index, group ->
        // keyed by the same variant the groups come from, which in the weapon groups dialog is its working copy
        if(allowOverriding || loadPersistentTags(id, ship, index, storageIndex, variant).isEmpty()){
            val weaponID = group.slots?.firstOrNull()?.let { variant.getWeaponId(it) } ?: ""
            persistTags(id, ship, index, storageIndex, getSuggestedModesForWeaponId(weaponID), variant)
        }
    }
}

// Compiled suggested-tag keys. Null for keys that aren't valid patterns, such as weapon ids with brackets in them.
private val weaponKeyPatterns = HashMap<String, Regex?>()

private fun weaponKeyPattern(key: String): Regex? = weaponKeyPatterns.getOrPut(key) {
    try {
        Regex(key)
    } catch (e: PatternSyntaxException) {
        null
    }
}

/** Whether a weapon id is listed under a key that is either the id itself or a pattern; a key that isn't a valid pattern only matches its exact id. */
fun weaponIdMatchesKey(key: String, weaponId: String): Boolean = key == weaponId || weaponKeyPattern(key)?.matches(weaponId) == true

/** Suggested tags for a weapon: those listed under its exact id, else under the first key that matches it as a pattern. */
fun getSuggestedModesForWeaponId(weaponID: String) : List<String>{
    val suggestions = Settings.getCurrentSuggestedTags()
    suggestions[weaponID]?.let { return it }
    return suggestions.entries.firstOrNull { weaponIdMatchesKey(it.key, weaponID) }?.value ?: emptyList()
}