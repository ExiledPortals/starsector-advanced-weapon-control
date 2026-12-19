package com.dp.advancedgunnerycontrol.gui.actions

import com.dp.advancedgunnerycontrol.gui.GUIAttributes
import com.dp.advancedgunnerycontrol.i18n.Translation
import com.dp.advancedgunnerycontrol.settings.Settings
import com.dp.advancedgunnerycontrol.typesandvalues.applySuggestedModes
import com.fs.starfarer.api.fleet.FleetMemberAPI

class ApplySuggestedModeAction(attributes: GUIAttributes) : GUIAction(attributes) {
    override fun execute() {
        affectedLoadouts().forEach { index ->
            affectedShips().forEach { ship ->
                applySuggestedModes(ship, index, true, idOf(ship), variantOf(ship) ?: ship.variant)
            }
        }
    }

    override fun getTooltip(): String {
        return Translation.lines(Translation.text("action.applySuggested.tooltip"), modifiersBoilerplateText)
    }

    override fun getName(): String =  Translation.text("action.applySuggested.name") + nameSuffix()
}