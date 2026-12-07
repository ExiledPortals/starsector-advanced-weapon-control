package com.dp.advancedgunnerycontrol.typesandvalues

import com.dp.advancedgunnerycontrol.gui.AGCGUI
import com.dp.advancedgunnerycontrol.settings.Settings
import com.dp.advancedgunnerycontrol.utils.InShipShipModeStorage
import com.dp.advancedgunnerycontrol.utils.doesShipHaveLocalShipModes
import com.dp.advancedgunnerycontrol.utils.generateUniversalFleetMemberId
import com.dp.advancedgunnerycontrol.weaponais.shipais.*
import com.fs.starfarer.api.combat.ShipAIPlugin
import com.fs.starfarer.api.combat.ShipAPI
import com.fs.starfarer.combat.ai.BasicShipAI
import java.lang.ref.WeakReference

private fun percent(fraction: Float) = "${(fraction * 100f).toInt()}%"

/**
 * Every ship mode, declared once: the name players see and the settings store, its tooltip (built on each use, so
 * the thresholds shown follow the current settings) and the ship AI that carries it out.
 */
enum class ShipModes(
    val modeName: String,
    private val describe: () -> String,
    private val commander: (ShipAPI) -> ShipCommandGenerator = ::ShipCommandGenerator
) {
    DEFAULT("DEFAULT", { "Overwrites all other ship modes and forces default ship AI. Use to quickly turn off all ship mode tags." }),
    FORCE_AUTOFIRE("ForceAF", {
        "Forces autofire for all weapon groups. Use this to make ships obey all modes literally (99% of the time)." +
                "\nUse with caution and make sure to combine with HoldFire-suffixes to prevent the ship from fluxing out."
    }, ::AutofireShipAI),
    SHIELDS_OFF("LowShields", {
        "Force turn off the shield when ship flux exceeds ${percent(Settings.shieldsOffThreshold())}. " +
                "Make sure you have enough armor/PD to pull this off."
    }, { ShieldsOffShipAI(it, Settings.shieldsOffThreshold()) }),
    VENT("Vent(Flx>75%)", {
        "Vent when ship flux exceeds ${percent(Settings.ventFluxThreshold())}. The ship will try to evaluate " +
                "the situation and only vent if it believes" +
                " that it will survive doing so.\nThe ship will feel safer if it has high armor/hull and enemies lack high DPS HE weapons" +
                " and finisher missiles and/or if there are many allies nearby. Works best on big, heavily armored, ships."
    }, { VentShipAI(it, Settings.ventFluxThreshold(), Settings.ventSafetyFactor(), false) }),
    VENT_AGGRESSIVE("VntA(Flx>25%)", {
        "Similar to ${VENT.modeName}, but at ${percent(Settings.aggressiveVentFluxThreshold())} flux and with much less concern for" +
                " the ship's survival. It will also prevent the AI from backing off while venting. Use with caution!"
    }, { VentShipAI(it, Settings.aggressiveVentFluxThreshold(), Settings.aggressiveVentSafetyFactor(), true) }),
    RETREAT("Run(HP<50%)", {
        "Order a retreat command to the ship if hull < ${percent(Settings.retreatHullThreshold())}. This WILL use a CP."
    }, { RetreatShipAI(it, Settings.retreatHullThreshold()) }),
    NO_SYSTEM("NoSystem", { "Ship will not use its ship system." }, ::NoSystemAI),
    SHIELDS_UP("ShieldsUp", {
        "Ship will not turn its shields off while flux < 90% and enemies are within weapon range."
    }, { ShieldsUpAI(it, 0.9f) }),
    SPAM_SYSTEM("SpamSystem", { "Ship will always use the ship system when available." }, ::SpamSystemAI),
    CHARGE("Charge", {
        "If the ship has a target it will accelerate towards it until all weapons are in range." +
                "\nCaution! Might cause suicidal behavior!"
    }, ::ChargeShipAI),
    SHIELDS_UP_PLUS("ShieldsUp+", { "Like shields up, but until 100% flux." }, { ShieldsUpAI(it, 1.1f) }),
    STAY_AWAY("StayAway", {
        "Will move away backwards from enemies that get too close.\n" +
                "Will try to keep the longest range weapon/fighter in range, but keep a distance of at least 1500."
    }, ::StayAwayAI),
    FAR_AWAY("FarAway", {
        "EXPERIMENTAL! Will try to stay far away from all enemies." +
                "\nWhen relevant enemy ships are nearby, the ship will analyze the enemy ship density and select a point " +
                "where there are fewest enemies both at the point and on the route to the point and try to move there."
    }, ::StayFarAI),
    NEVER_VENT("NeverVent", { "Prevents the ship from actively venting flux" }, ::NeverVentAI);

    val description: String get() = describe()
    fun createCommander(ship: ShipAPI): ShipCommandGenerator = commander(ship)
}

const val defaultShipMode = "DEFAULT"

val shipModeFromString: Map<String, ShipModes> = ShipModes.values().associateBy { it.modeName }

val shipModeToString: Map<ShipModes, String> = ShipModes.values().associateWith { it.modeName }

val detailedShipModeDescriptions: Map<ShipModes, String> get() = ShipModes.values().associateWith { it.description }

fun shouldNotOverrideShipAI(ship: ShipAPI): Boolean{
    if (ship.customData.containsKey(Values.CUSTOM_SHIP_DATA_DO_NOT_OVERWRITE_AI_KEY)) return true
    // ship.shipAI is the game's container around the Co-op AI, never the Co-op AI itself
    val runningAI = ship.shipAI?.let { innerShipAI(it) } ?: return false
    return runningAI.javaClass.name == Values.COOP_MOD_SHIP_AI_NAME
}

fun assignShipModes(modes: List<String>, ship: ShipAPI, forceAssign: Boolean = false) {
    val currentAI = ship.shipAI ?: return
    if(shouldNotOverrideShipAI(ship)) return
    if (ship.customData.containsKey(Values.CUSTOM_SHIP_DATA_SHIP_AI_KEY)) {
        ship.customData.remove(Values.CUSTOM_SHIP_DATA_SHIP_AI_KEY)
    }
    // drop the previous ship modes, so they are replaced instead of stacked
    val runningAI = innerShipAI(currentAI)
    if (runningAI is CustomShipAI) ship.shipAI = unwrapCustomShipAI(runningAI)
    val baseAI = ship.shipAI ?: return
    val shipModes = modes.mapNotNull { shipModeFromString[it] }
    if (!forceAssign && (shipModes.contains(ShipModes.DEFAULT) || shipModes.isEmpty())) return

    val commanders = shipModes.map { it.createCommander(ship) }
    val customAI = CustomShipAI(baseAI, ship, commanders)
    ship.setCustomData(Values.CUSTOM_SHIP_DATA_SHIP_AI_KEY, WeakReference(customAI))
    ship.shipAI = customAI
}

private fun unwrapCustomShipAI(ai: CustomShipAI): ShipAIPlugin {
    var current: ShipAIPlugin = ai
    while (current is CustomShipAI) current = innerShipAI(current.baseAI)
    return current
}

fun hasCustomAI(ship: ShipAPI): Boolean {
    if (!ship.customData.containsKey(Values.CUSTOM_SHIP_DATA_SHIP_AI_KEY)) return false
    if (ship.shipAI is BasicShipAI) return false
    return (ship.customData[Values.CUSTOM_SHIP_DATA_SHIP_AI_KEY] as? WeakReference<*>)?.get() != null
}

fun getCustomShipAI(ship: ShipAPI): CustomShipAI? {
    if (!hasCustomAI(ship)) return null
    return ((ship.customData[Values.CUSTOM_SHIP_DATA_SHIP_AI_KEY] as? WeakReference<*>)?.get() as? CustomShipAI)
}

fun persistShipModes(shipId: String, loadoutIndex: Int, tags: List<String>) {
    if (shipId == "") return // no usable id: don't pool every such ship under one shared entry
    Settings.shipModeStorage[loadoutIndex].modesByShip[shipId] = mutableMapOf()
    Settings.shipModeStorage[loadoutIndex].modesByShip[shipId]?.set(0, tags)
}

fun saveShipModesInShip(ship: ShipAPI, tags: List<String>, storageIndex: Int) {
    if (!ship.customData.containsKey(Values.CUSTOM_SHIP_DATA_SHIP_MODES_KEY)) {
        ship.setCustomData(Values.CUSTOM_SHIP_DATA_SHIP_MODES_KEY, InShipShipModeStorage())
    }
    (ship.customData[Values.CUSTOM_SHIP_DATA_SHIP_MODES_KEY] as? InShipShipModeStorage)?.modes?.set(
        storageIndex,
        tags.toMutableList()
    )
}

fun saveShipModes(ship: ShipAPI, loadoutIndex: Int, tags: List<String>) {
    if (Settings.enableCombatChangePersistence()) {
        val shipId = generateUniversalFleetMemberId(ship)
        persistShipModes(shipId, loadoutIndex, tags)
    } else {
        saveShipModesInShip(ship, tags, loadoutIndex)
    }
}

fun loadPersistedShipModes(shipId: String, loadoutIndex: Int): List<String> {
    if (shipId == "") return emptyList()
    return Settings.shipModeStorage[loadoutIndex].modesByShip[shipId]?.get(0) ?: emptyList()
}

fun addPersistentShipMode(shipId: String, loadoutIndex: Int, mode: String){
    val modes = loadPersistedShipModes(shipId, AGCGUI.storageIndex)
    val newModes = (modes + mode).toSet().toList()
    persistShipModes(shipId, loadoutIndex, newModes)
}

fun removePersistentShipMode(shipId: String, loadoutIndex: Int, mode: String){
    val modes = loadPersistedShipModes(shipId, AGCGUI.storageIndex)
    persistShipModes(shipId, loadoutIndex, modes.filter { it != mode })
}

fun loadShipModesFromShip(ship: ShipAPI, storageIndex: Int): List<String> {
    return (ship.customData[Values.CUSTOM_SHIP_DATA_SHIP_MODES_KEY] as? InShipShipModeStorage)?.modes?.get(storageIndex)
        ?: emptyList()
}

fun loadShipModes(ship: ShipAPI, loadoutIndex: Int): List<String> {
    if (Settings.enableCombatChangePersistence() || !doesShipHaveLocalShipModes(ship, loadoutIndex)) {
        val shipId = generateUniversalFleetMemberId(ship)
        return loadPersistedShipModes(shipId, loadoutIndex)
    }
    return loadShipModesFromShip(ship, loadoutIndex)
}