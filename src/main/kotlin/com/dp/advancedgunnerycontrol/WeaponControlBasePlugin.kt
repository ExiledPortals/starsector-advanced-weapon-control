package com.dp.advancedgunnerycontrol

import com.dp.advancedgunnerycontrol.i18n.Translation
import com.dp.advancedgunnerycontrol.gui.GUIShower
import com.dp.advancedgunnerycontrol.gui.GameCompatibilityCheck
import com.dp.advancedgunnerycontrol.settings.LunaSettingHandler
import com.dp.advancedgunnerycontrol.settings.Settings
import com.dp.advancedgunnerycontrol.settings.addLunaSettingListener
import com.dp.advancedgunnerycontrol.utils.ShipModeStorage
import com.dp.advancedgunnerycontrol.utils.backupAllWeaponCompGlobalTagsToFiles
import com.dp.advancedgunnerycontrol.utils.restoreAllWeaponCompGlobalTagsFromFiles
import com.fs.starfarer.api.BaseModPlugin
import com.fs.starfarer.api.Global

class WeaponControlBasePlugin : BaseModPlugin() {

    override fun onApplicationLoad() {
        super.onApplicationLoad()
        Translation.load()
        Settings.loadSettings()
        logSettings()
        GameCompatibilityCheck.logProblems()
        if(LunaSettingHandler.isLunaLibPresent){
            addLunaSettingListener { Settings.loadSettings() }
        }
    }

    override fun onGameLoad(newGame: Boolean) {
        super.onGameLoad(newGame)
        ShipModeStorage.forEach {
            it.purgeIfNecessary<List<String>>()
        }
        Settings.tagStorage.forEach {
            it.purgeIfNecessary<List<String>>()
        }

        Global.getSector().addTransientScript(GUIShower())
        if(Settings.shareTagsBetweenCampaigns()){
            try {
                restoreAllWeaponCompGlobalTagsFromFiles()
            } catch (e: Exception) {
                Global.getLogger(this.javaClass).error("Could not load the tags shared between campaigns", e)
            }
        }
    }

    override fun afterGameSave() {
        super.afterGameSave()
        if(Settings.shareTagsBetweenCampaigns()){
            try {
                backupAllWeaponCompGlobalTagsToFiles()
            } catch (e: Exception) {
                Global.getLogger(this.javaClass).error("Could not save the tags shared between campaigns", e)
            }
        }
    }

    private fun logSettings() {
        Global.getLogger(this.javaClass).info("Loaded AdvancedGunneryControl!")
        Settings.printSettings()
        Global.getLogger(this.javaClass).info("Blacklisted weapons: ${Settings.weaponBlacklist}")
    }

}