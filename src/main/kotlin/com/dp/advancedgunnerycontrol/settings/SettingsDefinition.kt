package com.dp.advancedgunnerycontrol.settings

import com.dp.advancedgunnerycontrol.typesandvalues.Values
import com.fs.starfarer.api.Global
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException

open class SettingsDefinition {
    var settings: JSONObject? = null

    private val settinglist = mutableListOf<Setting<*>>()

    protected fun <T> addSetting(key: String, defaultValue: T, tryLunar: Boolean = true): Setting<T> {
        Setting<T>(key, defaultValue, tryLunar).let {
            settinglist.add(it)
            return it
        }
    }

    protected fun addHotkeySetting(key: String, defaultValue: Int): Setting<Int> {
        return HotkeySetting(key, defaultValue).also { settinglist.add(it) }
    }

    fun loadSettings() {
        readSettings()
        applySettings()
    }

    protected open fun readSettings() {
        try {
            Global.getSettings().loadJSON(Values.SETTINGS_FILE_NAME).also { settings = it }
        } catch (e: IOException) {
            Global.getLogger(this.javaClass).warn(
                "Unable to load settings file settings.editme! Falling back to default settings", e
            )
        } catch (e: JSONException) {
            Global.getLogger(this.javaClass).warn(
                "Invalid settings file, please double-check! Falling back to default settings", e
            )
        }
    }

    protected open fun applySettings() {
        // Without a readable settings.editme, LunaLib values still apply; the rest keep their current values.
        val json = settings ?: JSONObject()
        settinglist.forEach { setting -> setting.load(json) }
    }

    open fun printSettings() {
        var toPrint = "\nAdvanced Gunnery Control Settings: \n"
        settinglist.forEach {
            toPrint += "${it.asString()} \n"
        }
        Global.getLogger(this.javaClass).info(toPrint)
    }

}