package com.dp.advancedgunnerycontrol.typesandvalues

import com.dp.advancedgunnerycontrol.settings.Settings
import com.dp.advancedgunnerycontrol.utils.inShipShipModes
import com.dp.advancedgunnerycontrol.utils.doesShipHaveLocalShipModes
import com.dp.advancedgunnerycontrol.utils.generateUniversalFleetMemberId
import com.dp.advancedgunnerycontrol.weaponais.shipais.*
import com.fs.starfarer.api.combat.ShipAPI

private fun percent(fraction: Float) = "${(fraction * 100f).toInt()}%"

enum class ShipModes(
    val modeName: String,
    private val describe: () -> String,
    private val commander: (ShipAPI) -> ShipCommandGenerator = ::ShipCommandGenerator
) {
    DEFAULT("DEFAULT", { "Overwrites all other ship modes and forces default ship AI. Use to quickly turn off all ship mode tags." }),
    FORCE_AUTOFIRE("ForceAF", {
        "Forces autofire for all weapon groups, so tags choose the targets of every group." +
                "\nUse with caution and make sure to combine with Hold(Flx>N%) to prevent the ship from fluxing out."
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
        "Order a retreat command to the ship if hull < ${percent(Settings.retreatHullThreshold())}. For your own ships this WILL use a CP."
    }, { RetreatShipAI(it, Settings.retreatHullThreshold()) }),
    NO_SYSTEM("NoSystem", { "Ship will not use its ship system." }, ::NoSystemAI),
    SHIELDS_UP("ShieldsUp", {
        "Ship will not turn its shields off while flux < 90% and enemies are within weapon range."
    }, { ShieldsUpAI(it, 0.9f) }),
    SPAM_SYSTEM("SpamSystem", { "Ship will always use the ship system when available." }, ::SpamSystemAI),
    CHARGE("Charge", {
        "If the ship targets an enemy, it will accelerate towards it while facing it, until all non-PD weapons are in range." +
                "\nCaution! Might cause suicidal behavior!"
    }, ::ChargeShipAI),
    SHIELDS_UP_PLUS("ShieldsUp+", { "Like shields up, but until 100% flux." }, { ShieldsUpAI(it, 1.1f) }),
    STAY_AWAY("StayAway", {
        "Will move away backwards from its target enemy when it gets too close.\n" +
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
    val runningAI = ship.shipAI?.let { innerShipAI(it) } ?: return false
    return runningAI.javaClass.name == Values.COOP_MOD_SHIP_AI_NAME
}

fun assignShipModes(modes: List<String>, ship: ShipAPI, forceAssign: Boolean = false) {
    if (shouldNotOverrideShipAI(ship)) return
    ship.removeListenerOfClass(ShipModeListener::class.java)
    val shipModes = modes.mapNotNull { shipModeFromString[it] }
    if (!forceAssign && (shipModes.contains(ShipModes.DEFAULT) || shipModes.isEmpty())) return
    ship.addListener(ShipModeListener(ship, shipModes.map { it.createCommander(ship) }))
}

fun hasShipModes(ship: ShipAPI): Boolean = ship.hasListenerOfClass(ShipModeListener::class.java)

fun persistShipModes(shipId: String, loadoutIndex: Int, tags: List<String>) {
    if (shipId == "") return
    Settings.shipModeStorage[loadoutIndex].modesByShip[shipId] = mutableMapOf()
    Settings.shipModeStorage[loadoutIndex].modesByShip[shipId]?.set(0, tags)
}

fun saveShipModesInShip(ship: ShipAPI, tags: List<String>, storageIndex: Int) {
    inShipShipModes.set(ship, storageIndex, tags.toList())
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
    val modes = loadPersistedShipModes(shipId, loadoutIndex)
    val newModes = (modes + mode).toSet().toList()
    persistShipModes(shipId, loadoutIndex, newModes)
}

fun removePersistentShipMode(shipId: String, loadoutIndex: Int, mode: String){
    val modes = loadPersistedShipModes(shipId, loadoutIndex)
    persistShipModes(shipId, loadoutIndex, modes.filter { it != mode })
}

fun loadShipModesFromShip(ship: ShipAPI, storageIndex: Int): List<String> = inShipShipModes.get(ship, storageIndex) ?: emptyList()

fun loadShipModes(ship: ShipAPI, loadoutIndex: Int): List<String> {
    if (Settings.enableCombatChangePersistence() || !doesShipHaveLocalShipModes(ship, loadoutIndex)) {
        val shipId = generateUniversalFleetMemberId(ship)
        return loadPersistedShipModes(shipId, loadoutIndex)
    }
    return loadShipModesFromShip(ship, loadoutIndex)
}