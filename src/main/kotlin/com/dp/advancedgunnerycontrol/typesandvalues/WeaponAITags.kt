package com.dp.advancedgunnerycontrol.typesandvalues

import com.dp.advancedgunnerycontrol.WeaponControlPlugin
import com.dp.advancedgunnerycontrol.gui.isElligibleForPD
import com.dp.advancedgunnerycontrol.gui.refitscreen.weapongroups.TagCategory
import com.dp.advancedgunnerycontrol.gui.isEverythingBlacklisted
import com.dp.advancedgunnerycontrol.gui.usesAmmo
import com.dp.advancedgunnerycontrol.i18n.Translation
import com.dp.advancedgunnerycontrol.settings.Settings
import com.dp.advancedgunnerycontrol.utils.loadPersistentTags
import com.dp.advancedgunnerycontrol.utils.persistTags
import com.dp.advancedgunnerycontrol.weaponais.tags.*
import com.fs.starfarer.api.Global
import com.fs.starfarer.api.combat.ShipVariantAPI
import com.fs.starfarer.api.combat.WeaponAPI
import com.fs.starfarer.api.fleet.FleetMemberAPI
import org.lwjgl.input.Keyboard
import java.util.regex.PatternSyntaxException

// NOTE: Tag names should NOT exceed 13 characters to be able to cleanly fit on buttons!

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

class NamedTag(
    val name: String,
    val category: TagCategory,
    val requirement: TagRequirement,
    private val build: (WeaponAPI) -> WeaponAITagBase,
    private val describe: () -> String
) {
    fun create(weapon: WeaponAPI): WeaponAITagBase = build(weapon)
    fun tooltip(): String = describe()
}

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
    describe: () -> String = { Translation.text("tag.$name") }
) = NamedTag(name, category, requirement, build, describe)

private fun percent(fraction: Float) = "${(fraction * 100f).toInt()}%"

private val noRestrictionsText get() = Translation.text("tag.noRestrictions")

private val priorityText get() = Translation.text("tag.priorityBoost", "factor" to Settings.prioXModifier())

private val fighterShieldsText get() =
    Translation.text(if (Settings.ignoreFighterShields()) "tag.fighterShieldsIgnored" else "tag.fighterShieldsTargeted")

private val customAIOffText get() = if (Settings.enableCustomAI()) "" else Translation.text("tag.customAiOff")

private fun describedWith(key: String, vararg extraLines: String) = Translation.lines(Translation.text(key), *extraLines)

private fun strictOrLoose(key: String) = Translation.text(if (Settings.strictBigSmall()) "$key.strict" else key)

val namedTags: List<NamedTag> = listOf(
    tag("PD", TagCategory.TARGET, TagRequirement.PD, { PDTag(it) }),
    tag("PrioritisePD", TagCategory.TARGET, build = { PrioritisePDTag(it, Settings.prioXModifier()) }) {
        val restriction = if (Settings.strictBigSmall()) Translation.text("tag.PrioritisePD.strict") else noRestrictionsText
        describedWith("tag.PrioritisePD", restriction)
    },
    tag("NoPD", TagCategory.TARGET, TagRequirement.PD, { NoPDTag(it) }),
    tag("Fighter", TagCategory.TARGET, build = { FighterTag(it) }),
    tag("AvoidShields", TagCategory.SHIELDS, build = { AvoidShieldsTag(it) }) {
        describedWith("tag.AvoidShields", fighterShieldsText, noRestrictionsText)
    },
    tag("TargetShields", TagCategory.SHIELDS, build = { TargetShieldsTag(it) }) {
        describedWith("tag.TargetShields", fighterShieldsText, Translation.text("tag.TargetShields.tip"), noRestrictionsText)
    },
    tag("AvdShields+", TagCategory.SHIELDS, build = { AvoidShieldsTag(it, 0.02f) }) { describedWith("tag.AvdShields+", fighterShieldsText) },
    tag("TgtShields+", TagCategory.SHIELDS, build = { TargetShieldsTag(it, 0.01f) }) { describedWith("tag.TgtShields+", fighterShieldsText) },
    tag("NoFighters", TagCategory.TARGET, build = { NoFightersTag(it) }),
    tag("ConserveAmmo", TagCategory.FIRE, TagRequirement.AMMO, { ConserveAmmoTag(it, Settings.conserveAmmo()) }) {
        Translation.lines(Translation.text("tag.ConserveAmmo", "percent" to percent(Settings.conserveAmmo())), noRestrictionsText)
    },
    tag("CnsrvPDAmmo", TagCategory.FIRE, TagRequirement.AMMO, { ConservePDAmmoTag(it, Settings.conservePDAmmo()) }) {
        Translation.lines(Translation.text("tag.CnsrvPDAmmo", "percent" to percent(Settings.conservePDAmmo())), noRestrictionsText)
    },
    tag("Opportunist", TagCategory.FIRE, build = { OpportunistTag(it) }) { describedWith("tag.Opportunist", customAIOffText) },
    tag("AvoidDebris", TagCategory.FIRE, build = { AvoidDebrisTag(it) }),
    tag("BigShips", TagCategory.TARGET, build = { BigShipTag(it) }) { strictOrLoose("tag.BigShips") },
    tag("SmallShips", TagCategory.TARGET, build = { SmallShipTag(it) }) { strictOrLoose("tag.SmallShips") },
    tag("ForceAF", TagCategory.FIRE, build = { ForceAutofireTag(it) }),
    tag("AvoidPhased", TagCategory.PHASE, build = { AvoidPhaseTag(it) }) { describedWith("tag.AvoidPhased", noRestrictionsText) },
    tag("TargetPhase", TagCategory.PHASE, build = { TargetPhaseTag(it) }) { describedWith("tag.TargetPhase", noRestrictionsText) },
    tag("ShipTarget", TagCategory.TARGET, build = { ShipTargetTag(it) }),
    tag("TgtShieldsFT", TagCategory.SHIELDS, build = { TargetShieldsAtFTTag(it) }) {
        Translation.lines(Translation.text("tag.TgtShieldsFT", "percent" to percent(Settings.targetShieldsAtFT())), fighterShieldsText)
    },
    tag("AvdShieldsFT", TagCategory.SHIELDS, build = { AvoidShieldsAtFTTag(it) }) {
        Translation.lines(Translation.text("tag.AvdShieldsFT", "percent" to percent(Settings.avoidShieldsAtFT())), fighterShieldsText)
    },
    tag("NoMissiles", TagCategory.TARGET, TagRequirement.PD, { NoMissilesTag(it) }),
    tag("Overloaded", TagCategory.TARGET, build = { OverloadTag(it) }),
    tag("ShieldsOff", TagCategory.SHIELDS, build = { ShieldsOff(it) }),
    tag("Merge", TagCategory.FIRE, build = { MergeTag(it) }) {
        Translation.text("tag.Merge", "key" to Keyboard.getKeyName(Settings.mergeHotkey()))
    },
    tag("PrioFighter", TagCategory.PRIORITY, build = { PrioritizeFightersTag(it, Settings.prioXModifier()) }) {
        describedWith("tag.PrioFighter", priorityText)
    },
    tag("PrioMissile", TagCategory.PRIORITY, TagRequirement.PD, { PrioritizeMissilesTag(it, Settings.prioXModifier()) }) {
        describedWith("tag.PrioMissile", priorityText)
    },
    tag("PrioShips", TagCategory.PRIORITY, build = { PrioritizeShipsTag(it, Settings.prioXModifier()) }) {
        describedWith("tag.PrioShips", priorityText)
    },
    tag("PrioWounded", TagCategory.PRIORITY, build = { PrioritizeWoundedTag(it) }),
    tag("PrioHealthy", TagCategory.PRIORITY, build = { PrioritizeHealthyTag(it) }),
    tag("BlockBeams", TagCategory.OTHER, build = { InterdictBeamsTag(it) }),
    tag("CustomAI", TagCategory.OTHER, build = { CustomAITag(it) }) { describedWith("tag.CustomAI", customAIOffText) },
    tag("PrioDense", TagCategory.PRIORITY, build = { PrioritizeDense(it) }),
    tag("DoNotShoot", TagCategory.FIRE, build = { DoNotShootTag(it) }),
)

private val namedTagsByName: Map<String, NamedTag> = namedTags.associateBy { it.name }

fun namedTagOf(name: String): NamedTag? = namedTagsByName[name]

private fun thresholdText(key: String): (String) -> String = { Translation.text(key, "percent" to it) }

val thresholdTags = listOf(
    ThresholdTag(holdRegex, "Hold(Flx>N%)", TagRequirement.NONE, ::FluxTag, thresholdText("tag.Hold")),
    ThresholdTag(pdFluxRegex, "PD(Flx>N%)", TagRequirement.PD, ::PDAtFluxThresholdTag, thresholdText("tag.PDAtFlux")),
    ThresholdTag(avoidArmorRegex, "AvoidArmor", TagRequirement.NONE, ::AvoidArmorTag, thresholdText("tag.AvoidArmor")),
    ThresholdTag(panicFireRegex, "Panic", TagRequirement.NONE, ::PanicFireTag, thresholdText("tag.Panic")),
    ThresholdTag(rangeRegex, "Range", TagRequirement.NONE, ::RangeTag, thresholdText("tag.Range")),
    ThresholdTag(forceFireRegex, "ForceF(Flx<N%)", TagRequirement.NONE, ::ForceFireTag, thresholdText("tag.ForceFire")),
    ThresholdTag(rofRegex, "LowRoF(N%)", TagRequirement.NONE, ::ReduceRoFTag) {
        Translation.lines(thresholdText("tag.LowRoF")(it), customAIOffText)
    }
)

fun thresholdTagOf(name: String): ThresholdTag? = thresholdTags.firstOrNull { it.matches(name) }

fun requirementOf(tag: String): TagRequirement =
    thresholdTagOf(tag)?.requirement ?: namedTagOf(tag)?.requirement ?: TagRequirement.NONE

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
    namedTagOf(tag)?.tooltip() ?: thresholdTagOf(tag)?.tooltip(tag) ?: Translation.text("tag.noDescription")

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
            TagIncompatability(true, Translation.text("tag.incompatible", "tag" to modTag, "other" to it))
        } ?: TagIncompatability(false, null)
    }
    return TagIncompatability(false, null)
}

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
        if(allowOverriding || loadPersistentTags(id, ship, index, storageIndex, variant).isEmpty()){
            val weaponID = group.slots?.firstOrNull()?.let { variant.getWeaponId(it) } ?: ""
            persistTags(id, ship, index, storageIndex, getSuggestedModesForWeaponId(weaponID), variant)
        }
    }
}

private val weaponKeyPatterns = HashMap<String, Regex?>()

private fun weaponKeyPattern(key: String): Regex? = weaponKeyPatterns.getOrPut(key) {
    try {
        Regex(key)
    } catch (e: PatternSyntaxException) {
        null
    }
}

fun weaponIdMatchesKey(key: String, weaponId: String): Boolean = key == weaponId || weaponKeyPattern(key)?.matches(weaponId) == true

fun getSuggestedModesForWeaponId(weaponID: String) : List<String>{
    val suggestions = Settings.getCurrentSuggestedTags()
    suggestions[weaponID]?.let { return it }
    return suggestions.entries.firstOrNull { weaponIdMatchesKey(it.key, weaponID) }?.value ?: emptyList()
}