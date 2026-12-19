package com.dp.advancedgunnerycontrol.gui.actions

import com.dp.advancedgunnerycontrol.gui.GUIAttributes
import com.dp.advancedgunnerycontrol.i18n.Translation
import com.dp.advancedgunnerycontrol.settings.Settings
import com.dp.advancedgunnerycontrol.utils.ShipModeStorage
import com.dp.advancedgunnerycontrol.utils.loadPersistentTags
import com.dp.advancedgunnerycontrol.utils.persistTags

class CopyLoadoutAction(attributes: GUIAttributes) : GUIAction(attributes) {
    override fun execute() {
        affectedShips().forEach { ship ->
            val id = idOf(ship)
            ShipModeStorage[currentLoadout].modesByShip[id] =
                (ShipModeStorage[lastIndex()].modesByShip[id]?.toMutableMap() ?: mutableMapOf())
            for(i in 0 until groupCountOf(ship)) {
                val tags = loadPersistentTags(id, ship, i, lastIndex(), variantOf(ship))
                persistTags(id, ship, i, currentLoadout, tags, variantOf(ship))
            }
        }
    }

    override fun getTooltip(): String {
        return Translation.lines(Translation.text("action.copyLoadout.tooltip", "number" to lastIndex() + 1), fleetBoilerplateText)
    }

    override fun getName(): String = Translation.text("action.copyLoadout.name") + nameSuffix(allLoadouts = false)
}