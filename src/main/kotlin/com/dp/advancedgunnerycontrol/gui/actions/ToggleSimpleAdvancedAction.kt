package com.dp.advancedgunnerycontrol.gui.actions

import com.dp.advancedgunnerycontrol.gui.GUIAttributes
import com.dp.advancedgunnerycontrol.i18n.Translation
import com.dp.advancedgunnerycontrol.settings.Settings

class ToggleSimpleAdvancedAction(attributes: GUIAttributes) : GUIAction(attributes) {
    override fun execute() {
        attributes.tagView.reset()
        Settings.isAdvancedMode = !Settings.isAdvancedMode
    }

    override fun getTooltip(): String {
        return Translation.text(if (Settings.isAdvancedMode) "action.toSimple.tooltip" else "action.toAdvanced.tooltip")
    }

    override fun getName(): String = Translation.text(if (Settings.isAdvancedMode) "action.toSimple.name" else "action.toAdvanced.name")
}