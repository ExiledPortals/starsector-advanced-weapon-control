package com.dp.advancedgunnerycontrol.utils

import com.dp.advancedgunnerycontrol.typesandvalues.Values
import com.dp.advancedgunnerycontrol.weaponais.tags.WeaponAITagBase
import com.fs.starfarer.api.combat.ShipAPI
import java.lang.ref.WeakReference

class InShipStorage<T : Any>(private val customDataKey: String) {
    private class ByLoadout<T>(val values: MutableMap<Int, T> = mutableMapOf())

    @Suppress("UNCHECKED_CAST")
    private fun valuesOf(ship: ShipAPI): MutableMap<Int, T>? = (ship.customData[customDataKey] as? ByLoadout<T>)?.values

    private fun valuesOrCreate(ship: ShipAPI): MutableMap<Int, T> =
        valuesOf(ship) ?: ByLoadout<T>().also { ship.setCustomData(customDataKey, it) }.values

    fun get(ship: ShipAPI, loadoutIndex: Int): T? = valuesOf(ship)?.get(loadoutIndex)

    fun getOrPut(ship: ShipAPI, loadoutIndex: Int, create: () -> T): T = valuesOrCreate(ship).getOrPut(loadoutIndex, create)

    fun set(ship: ShipAPI, loadoutIndex: Int, value: T) {
        valuesOrCreate(ship)[loadoutIndex] = value
    }
}

val inShipTags = InShipStorage<MutableMap<Int, List<String>>>(Values.CUSTOM_SHIP_DATA_WEAPONS_TAG_KEY)

val inShipShipModes = InShipStorage<List<String>>(Values.CUSTOM_SHIP_DATA_SHIP_MODES_KEY)

class InEngineTagStorage {
    var tags: MutableSet<WeakReference<WeaponAITagBase>> = mutableSetOf()
}