package com.dp.advancedgunnerycontrol.typesandvalues

import com.dp.advancedgunnerycontrol.i18n.Translation
import com.dp.advancedgunnerycontrol.settings.Settings
import com.dp.advancedgunnerycontrol.utils.inShipShipModes
import com.dp.advancedgunnerycontrol.utils.doesShipHaveLocalShipModes
import com.dp.advancedgunnerycontrol.utils.generateUniversalFleetMemberId
import com.dp.advancedgunnerycontrol.weaponais.shipais.*
import com.fs.starfarer.api.combat.ShipAPI

private fun percent(fraction: Float) = "${(fraction * 100f).toInt()}%"

enum class ShipModes(
    val modeName: String,
    private val commander: (ShipAPI) -> ShipCommandGenerator = ::ShipCommandGenerator,
    private val descriptionArguments: () -> Array<Pair<String, Any>> = { emptyArray() }
) {
    DEFAULT("DEFAULT"),
    FORCE_AUTOFIRE("ForceAF", ::AutofireShipAI),
    SHIELDS_OFF(
        "LowShields",
        { ShieldsOffShipAI(it, Settings.shieldsOffThreshold()) },
        { arrayOf("percent" to percent(Settings.shieldsOffThreshold())) }
    ),
    VENT(
        "Vent(Flx>75%)",
        { VentShipAI(it, Settings.ventFluxThreshold(), Settings.ventSafetyFactor(), false) },
        { arrayOf("percent" to percent(Settings.ventFluxThreshold())) }
    ),
    VENT_AGGRESSIVE(
        "VntA(Flx>25%)",
        { VentShipAI(it, Settings.aggressiveVentFluxThreshold(), Settings.aggressiveVentSafetyFactor(), true) },
        { arrayOf("percent" to percent(Settings.aggressiveVentFluxThreshold()), "vent" to VENT.modeName) }
    ),
    RETREAT(
        "Run(HP<50%)",
        { RetreatShipAI(it, Settings.retreatHullThreshold()) },
        { arrayOf("percent" to percent(Settings.retreatHullThreshold())) }
    ),
    NO_SYSTEM("NoSystem", ::NoSystemAI),
    SHIELDS_UP("ShieldsUp", { ShieldsUpAI(it, 0.9f) }),
    SPAM_SYSTEM("SpamSystem", ::SpamSystemAI),
    CHARGE("Charge", ::ChargeShipAI),
    SHIELDS_UP_PLUS("ShieldsUp+", { ShieldsUpAI(it, 1.1f) }),
    STAY_AWAY("StayAway", ::StayAwayAI),
    FAR_AWAY("FarAway", ::StayFarAI),
    NEVER_VENT("NeverVent", ::NeverVentAI);

    val description: String get() = Translation.text("shipMode.$name", *descriptionArguments())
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