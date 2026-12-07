package com.dp.advancedgunnerycontrol.settings

import com.fs.starfarer.api.Global
import org.json.JSONException
import org.json.JSONObject
import org.lazywizard.lazylib.ext.json.getFloat
import org.lwjgl.input.Keyboard

// Note: I can't seem to find any info on template/generics-specialization or SFINAE in Kotlin,
// so instead I implemented a "when value is type XYZ" switch
// This whole thing feels unsatisfying...
// Note: Probably should have used delegate
open class Setting<T>(protected val key: String, private val defaultValue: T, private val getFromLunaSettingsIfPossible: Boolean = true) {
    var value: T = defaultValue
    val lunaSettingHandler = LunaSettingHandler(key, defaultValue)

    fun load(json: JSONObject) {
        try {
            if(getFromLunaSettingsIfPossible){
                lunaSettingHandler()?.let {
                    value = it
                    return
                }
            }
            value = (loadImpl(json) ?: kotlin.run {
                logError()
                value
            })
        } catch (e: JSONException) {
            logError()
        }
    }

    open fun loadImpl(json: JSONObject): T? {
        return when (value) {
            is Char -> ((json.get(key) as? String)?.get(0)?.lowercaseChar() as? T)
            is Boolean -> (json.get(key) == true) as? T
            is Int -> json.getInt(key) as? T
            is Float -> json.getFloat(key) as? T
            is String -> json.getString(key) as? T
            is List<*> -> {
                val list = mutableListOf<String>()
                json.apply {
                    val array = getJSONArray(key)
                    for (i in 0 until array.length()) {
                        list.add(array.getString(i))
                    }
                }
                list as? T
            }

            else -> TODO()
        }
    }

    operator fun invoke(): T {
        return value
    }

    fun asString(): String {
        return "$key: $value"
    }

    fun set(value: T) {
        this.value = value
    }

    fun logError() {
        Global.getLogger(this.javaClass).warn(
            """
                Error when loading $key, using default default value $value instead.
            """.trimIndent()
        )
    }

    fun resetToDefault(){
        value = defaultValue
    }
}

/**
 * A key code. Luna stores it as a number; settings.editme gives a character such as "j" (or a LWJGL key name such as "F5").
 * A key that can't be read keeps the default rather than turning the hotkey off.
 */
class HotkeySetting(key: String, defaultValue: Int) : Setting<Int>(key, defaultValue) {
    override fun loadImpl(json: JSONObject): Int? {
        return when (val raw = json.get(key)) {
            is Number -> raw.toInt()
            is String -> raw.trim().takeIf { it.isNotEmpty() }?.let { keyIndexOf(it) }
            else -> null
        }?.takeIf { it != Keyboard.KEY_NONE }
    }

    private fun keyIndexOf(text: String): Int {
        // LWJGL knows punctuation keys only by name (COMMA, not ",")
        val name = PUNCTUATION_KEY_NAMES[text] ?: text.uppercase()
        return Keyboard.getKeyIndex(name)
    }

    companion object {
        private val PUNCTUATION_KEY_NAMES = mapOf(
            "," to "COMMA", "." to "PERIOD", "/" to "SLASH", "\\" to "BACKSLASH", ";" to "SEMICOLON",
            "'" to "APOSTROPHE", "`" to "GRAVE", "-" to "MINUS", "=" to "EQUALS", "[" to "LBRACKET", "]" to "RBRACKET",
        )
    }
}
