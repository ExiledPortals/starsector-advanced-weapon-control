package com.dp.advancedgunnerycontrol.gui.actions

import com.dp.advancedgunnerycontrol.gui.GUIAttributes
import com.dp.advancedgunnerycontrol.i18n.Translation
import com.dp.advancedgunnerycontrol.settings.Settings
import com.dp.advancedgunnerycontrol.typesandvalues.TagListView

class ReloadSettingsAction(attributes: GUIAttributes) : GUIAction(attributes) {
    override fun execute() {
        Settings.loadSettings()
        attributes.tagView = TagListView()
    }

    override fun getTooltip(): String = Translation.text("action.reloadSettings.tooltip")

    override fun getName(): String = Translation.text("action.reloadSettings.name")
}