package com.dp.advancedgunnerycontrol.gui

import com.dp.advancedgunnerycontrol.i18n.addStyledPara
import com.dp.advancedgunnerycontrol.i18n.withoutMarkup
import com.dp.advancedgunnerycontrol.i18n.Translation
import com.dp.advancedgunnerycontrol.gui.actions.ExitAction
import com.dp.advancedgunnerycontrol.gui.actions.GUIAction
import com.dp.advancedgunnerycontrol.gui.actions.generateShipActions
import com.dp.advancedgunnerycontrol.gui.suggesttaggui.SuggestedTagGui
import com.dp.advancedgunnerycontrol.settings.Settings
import com.dp.advancedgunnerycontrol.typesandvalues.Values
import com.fs.starfarer.api.Global
import com.fs.starfarer.api.campaign.FleetMemberPickerListener
import com.fs.starfarer.api.campaign.InteractionDialogAPI
import com.fs.starfarer.api.campaign.InteractionDialogPlugin
import com.fs.starfarer.api.campaign.rules.MemoryAPI
import com.fs.starfarer.api.combat.EngagementResultAPI
import com.fs.starfarer.api.fleet.FleetMemberAPI

class AGCGUI : InteractionDialogPlugin {
    companion object {
        var storageIndex = Values.storageIndex //
    }

    private var attributes = GUIAttributes()
    private var shipView: ShipView? = null
    private var lastModifierKeys = GUIAction.modifierKeys()

    private fun addAction(action: GUIAction) {
        attributes.options?.addOption(action.getName(), action, action.getTooltip().withoutMarkup())
        action.getShortcut()?.let {
            attributes.options?.setShortcut(action, it, false, false, false, false)
        }
    }

    override fun init(dialog: InteractionDialogAPI?) {
        storageIndex = 0
        attributes.init(dialog)
        if (!Settings.enablePersistentModes()) {
            attributes.text?.addStyledPara(Translation.text("gui.persistenceDisabled"))
            addAction(ExitAction(attributes))
            return
        }
        displayOptions()
    }

    override fun optionSelected(str: String?, data: Any?) {
        (data as? GUIAction)?.execute()
        displayOptions()
        return
    }

    private fun displayOptions() {
        attributes.options?.clearOptions()
        when (attributes.level) {
            Level.TOP -> displayFleetOptions()
            Level.SHIP -> displayShipOptions()
        }
    }

    private fun showModeGUI() {
        shipView = ShipView(attributes.tagView)
        shipView?.showShipModes(attributes)
    }

    private fun displayFleetOptions() {
        clear()
        attributes.dialog?.showFleetMemberPickerDialog(Translation.plainText("gui.pickShip"),
            Translation.plainText("gui.pickShip.confirm"),
            Translation.plainText("gui.pickShip.exit"),
            5,
            6,
            100f,
            true,
            false,
            Global.getSector().playerFleet.membersWithFightersCopy.filter { !it.isFighterWing },
            object : FleetMemberPickerListener {
                override fun pickedFleetMembers(selected: MutableList<FleetMemberAPI>?) {
                    selected?.firstOrNull()?.let {
                        attributes.ship = it
                        attributes.level = Level.SHIP
                        displayOptions()
                        return
                    } ?: attributes.dialog?.dismiss()
                }

                override fun cancelledFleetMemberPicking() {
                    attributes.dialog?.dismiss()
                }
            })
    }

    private fun displayShipOptions() {
        clear()
        showModeGUI()
        generateShipActions(attributes).forEach {
            addAction(it)
        }
    }

    private fun clear() {
        attributes.text?.clear()
        attributes.visualPanel?.fadeVisualOut()
    }

    override fun optionMousedOver(optionString: String?, optionData: Any?) {}
    override fun advance(p0: Float) {
        if (shipView?.shouldRegenerate() == true) {
            showModeGUI()
        }
        if(lastModifierKeys != GUIAction.modifierKeys()){
            displayOptions()
            lastModifierKeys = GUIAction.modifierKeys()
        }
    }

    override fun backFromEngagement(p0: EngagementResultAPI?) {}
    override fun getContext(): Any? = null
    override fun getMemoryMap(): MutableMap<String, MemoryAPI>? = null
}