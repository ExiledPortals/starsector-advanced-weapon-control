package com.dp.advancedgunnerycontrol.gui.actions

import com.dp.advancedgunnerycontrol.gui.GUIAttributes
import com.dp.advancedgunnerycontrol.i18n.Translation
import com.dp.advancedgunnerycontrol.gui.GUIShower
import com.dp.advancedgunnerycontrol.gui.suggesttaggui.SuggestedTagGui
import com.fs.starfarer.api.Global

class GoToSuggestedTagsAction(attributes: GUIAttributes) : GUIAction(attributes) {
    override fun execute() {
        attributes.dialog?.dismiss()
        GUIShower.shouldOpenSuggestedTagGui = true
    }

    override fun getTooltip(): String = Translation.text("action.customizeSuggested.tooltip")

    override fun getName(): String = Translation.text("action.customizeSuggested.name")

}