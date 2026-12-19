package com.dp.advancedgunnerycontrol.gui.suggesttaggui

import com.dp.advancedgunnerycontrol.gui.GUIShower
import com.dp.advancedgunnerycontrol.i18n.Translation
import com.dp.advancedgunnerycontrol.i18n.addStyledPara
import com.dp.advancedgunnerycontrol.i18n.withoutMarkup
import com.dp.advancedgunnerycontrol.settings.LunaSettingHandler
import com.dp.advancedgunnerycontrol.settings.Settings
import com.dp.advancedgunnerycontrol.typesandvalues.TagListView
import com.fs.starfarer.api.campaign.InteractionDialogAPI
import com.fs.starfarer.api.campaign.InteractionDialogPlugin
import com.fs.starfarer.api.campaign.OptionPanelAPI
import com.fs.starfarer.api.campaign.rules.MemoryAPI
import com.fs.starfarer.api.combat.EngagementResultAPI
import java.awt.Color

class SuggestedTagGui : InteractionDialogPlugin {

    private var dialog : InteractionDialogAPI? = null
    private var view: SuggestedTagGuiView? = null
    private var tagListView = TagListView()
    private var weaponListView = WeaponListView(8)
    private var isFilterView = false
    override fun init(i: InteractionDialogAPI?) {
        if(Settings.customSuggestedTags.isEmpty()) Settings.customSuggestedTags = Settings.defaultSuggestedTags
        dialog = i
        show()
    }

    private fun clear(){
        dialog?.textPanel?.clear()
        dialog?.visualPanel?.fadeVisualOut()
    }

    private fun show(){
        clear()
        showOptions()
        showView()
    }

    private fun resetTags(){
        Settings.customSuggestedTags = Settings.defaultSuggestedTags
        show()
    }

    private fun OptionPanelAPI.addSuggestedOption(option: SuggestedTagOption, color: Color? = null) {
        val tooltip = option.tooltip()?.withoutMarkup()
        if (color == null) addOption(option.text(), option, tooltip) else addOption(option.text(), option, color, tooltip)
        option.shortcut?.let { setShortcut(option, it, false, false, false, false) }
    }

    private fun showDefaultOptions(){
        dialog?.optionPanel?.let {
            it.clearOptions()
            it.addSuggestedOption(SuggestedTagOption.NEXT_PAGE)
            it.addSuggestedOption(SuggestedTagOption.PREVIOUS_PAGE)
            it.addSuggestedOption(SuggestedTagOption.FILTER)
            it.addSuggestedOption(SuggestedTagOption.RESET)
            if(!LunaSettingHandler.isLunaLibPresent){
                it.addSuggestedOption(if (Settings.autoApplySuggestedTags) SuggestedTagOption.DISABLE_AUTO_APPLY else SuggestedTagOption.ENABLE_AUTO_APPLY)
            }
            it.addSuggestedOption(SuggestedTagOption.BACKUP)
            it.addSuggestedOption(SuggestedTagOption.RESTORE)
            it.addSuggestedOption(SuggestedTagOption.BACK)
            it.addSuggestedOption(SuggestedTagOption.EXIT)
        }
    }

    private fun showFilterOptions(weaponList: WeaponListView){
        dialog?.optionPanel?.let { p ->
            p.clearOptions()
            p.addSuggestedOption(SuggestedTagOption.NEXT_PAGE)
            p.addSuggestedOption(SuggestedTagOption.PREVIOUS_PAGE)
            WeaponFilter.allFilters.forEach { f ->
                if (weaponList.containsFilter(f)){
                    p.addOption(f.name(), f, Color.GREEN, Translation.text("suggestedTags.filter.deactivate"))
                }else{
                    p.addOption(f.name(), f, Translation.text("suggestedTags.filter.activate"))
                }
            }
            p.addSuggestedOption(SuggestedTagOption.RESET_FILTERS)
            p.addSuggestedOption(SuggestedTagOption.CLOSE_FILTERS)
        }
    }

    private fun showOptions(){
        if(isFilterView){
            showFilterOptions(weaponListView)
        }else{
            showDefaultOptions()
        }
    }

    private fun showView(){
        view = SuggestedTagGuiView(tagListView, weaponListView)
        dialog?.visualPanel?.let { view?.show(it) }
    }

    override fun optionSelected(str: String?, data: Any?) {
        (data as? WeaponFilter)?.let {
            weaponListView.toggleFilter(it)
            show()
            return
        }
        when (data as? SuggestedTagOption) {
            SuggestedTagOption.NEXT_PAGE -> weaponListView.cycle()
            SuggestedTagOption.PREVIOUS_PAGE -> weaponListView.cycleBackwards()
            SuggestedTagOption.RESET -> resetTags()
            SuggestedTagOption.RESET_FILTERS -> {
                weaponListView.clearFilters()
                show()
            }
            SuggestedTagOption.FILTER -> showFilterView(true)
            SuggestedTagOption.CLOSE_FILTERS -> showFilterView(false)
            SuggestedTagOption.BACK -> {
                dialog?.dismiss()
                GUIShower.shouldOpenAgcGui = true
            }
            SuggestedTagOption.DISABLE_AUTO_APPLY -> setAutoApply(false)
            SuggestedTagOption.ENABLE_AUTO_APPLY -> setAutoApply(true)
            SuggestedTagOption.BACKUP -> showErrorOnFailure { backupSuggestedTagsToJson() }
            SuggestedTagOption.RESTORE -> showErrorOnFailure {
                restoreSuggestedTagsFromJson()
                show()
            }
            else -> dialog?.dismiss()
        }
    }

    private fun showFilterView(isShown: Boolean) {
        isFilterView = isShown
        show()
    }

    private fun setAutoApply(isEnabled: Boolean) {
        Settings.autoApplySuggestedTags = isEnabled
        show()
    }

    private fun showErrorOnFailure(action: () -> Unit) {
        try {
            action()
        } catch (e: Throwable) {
            dialog?.textPanel?.clear()
            dialog?.visualPanel?.fadeVisualOut()
            dialog?.textPanel?.addStyledPara(Translation.text("suggestedTags.error", "message" to (e.message ?: "")), Color.RED)
        }
    }
    override fun advance(p0: Float) {
        if (tagListView.hasChanged() || weaponListView.hasChanged() ) show()
    }

    override fun optionMousedOver(p0: String?, p1: Any?) {}

    override fun backFromEngagement(p0: EngagementResultAPI?) {}

    override fun getContext(): Any? = null

    override fun getMemoryMap(): MutableMap<String, MemoryAPI>? = null
}