package com.dp.advancedgunnerycontrol.weaponais.shipais

import com.dp.advancedgunnerycontrol.utils.gameLookup
import com.dp.advancedgunnerycontrol.utils.signature
import com.fs.starfarer.api.combat.ShipAIPlugin
import java.lang.invoke.MethodHandle

private val innerAIGetters = HashMap<Class<*>, MethodHandle?>()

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
