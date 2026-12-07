package com.dp.advancedgunnerycontrol.weaponais.shipais

import com.dp.advancedgunnerycontrol.utils.gameLookup
import com.dp.advancedgunnerycontrol.utils.signature
import com.fs.starfarer.api.combat.ShipAIPlugin
import java.lang.invoke.MethodHandle

private val innerAIGetters = HashMap<Class<*>, MethodHandle?>()

/**
 * Returns the AI plugin a ship is really running.
 *
 * `ship.setShipAI` wraps every plugin the game didn't write itself (such as [CustomShipAI] or another mod's AI) in a
 * container of the game's own, and `ship.shipAI` returns that container, never the plugin. The container has a public
 * `getAI()` returning the plugin. It is looked up by name so no game-internal class is referenced.
 */
fun innerShipAI(ai: ShipAIPlugin): ShipAIPlugin {
    val getter = innerAIGetters.getOrPut(ai.javaClass) { findInnerAIGetter(ai.javaClass) } ?: return ai
    return getter.invoke(ai) as? ShipAIPlugin ?: ai
}

private fun findInnerAIGetter(type: Class<*>): MethodHandle? {
    return try {
        gameLookup.findVirtual(type, "getAI", signature(ShipAIPlugin::class.java))
    } catch (error: ReflectiveOperationException) {
        null
    }
}
