package com.dp.advancedgunnerycontrol.combatgui.agccombatgui


import com.dp.advancedgunnerycontrol.i18n.Translation
import com.dp.advancedgunnerycontrol.settings.Loadouts
import org.magiclib.combatgui.MagicCombatGuiBase
import org.magiclib.combatgui.MagicCombatRenderShapes.Highlight
import org.magiclib.combatgui.MagicCombatRenderShapes.renderHighlights
import org.magiclib.combatgui.buttons.MagicCombatButtonAction
import org.magiclib.combatgui.buttons.MagicCombatActionButton
import com.dp.advancedgunnerycontrol.gui.groupAsString
import com.dp.advancedgunnerycontrol.settings.Settings
import com.dp.advancedgunnerycontrol.typesandvalues.*
import com.dp.advancedgunnerycontrol.utils.*
import com.fs.starfarer.api.Global
import com.fs.starfarer.api.combat.ShipAPI
import kotlin.math.max
import kotlin.reflect.KProperty

class AGCCombatGui(private val ship: ShipAPI, private val campaignMode: Boolean = false) : MagicCombatGuiBase(AGCGridLayout) {

    override fun getTitleString(): String {
        val variantName = ship.fleetMember?.variant?.fullDesignationWithHullNameForShip ?: Translation.plainText("combat.unknownShipType")
        return Translation.plainText("combat.title", "ship" to ship.name, "variant" to variantName, "scrollbar" to tagListView.asciiScrollBar())
    }

    override fun getMessageString(): String? {
        ship.variant?.weaponGroups?.let { groups ->
            val firstEmpty = groups.indexOf(groups.find { it.slots.size == 0 })
            val lastFilled = groups.indexOf(groups.findLast { it.slots.size != 0 })
            if((firstEmpty != -1) && (firstEmpty - 1 != lastFilled)){
                return Translation.plainText("combat.nonContiguousGroups")
            }
//            if(ship.weaponGroupsCopy.filter { it.weaponsCopy.size != 0 }.size != ship.variant.weaponGroups.filter { it.slots.size != 0 }.size){
//                return "Ship variant weapon groups size doesn't match ship. Try refreshing by selecting a different ship."
//            }
        }
        return null
    }

    private val viewScaleMult = Global.getSector()?.viewport?.viewMult ?: 1.0f
    private var highlights = mutableListOf<Highlight>()

    private val tagListView = TagListView()
    private val shipAiModesText : String by object {
        operator fun getValue(thisRef: Any?, property: KProperty<*>) : String{
            return if(Settings.isAdvancedMode) Translation.plainText("combat.shipAiModes") else ""
        }
        operator fun setValue(thisRef: Any?, property: KProperty<*>, value: String){
        }
    }

    init {
        initializeUi()
        refreshButtons()
    }

    override fun render() {
        super.render()
        if(Settings.enableWeaponHighlighting()){
            renderHighlights(highlights, Global.getCombatEngine()?.viewport?.viewMult ?: 1.0f)
            highlights.forEach { it.a = max(0.0f, it.a - 0.008f) }
        }
    }

    private fun createActionButtons() {
        // RESET BUTTON
        val resetButtonAction = object : MagicCombatButtonAction {
            override fun execute() {
                val noTags = listOf<String>()
                for (i in 0 until ship.weaponGroupsCopy.size) {
                    applyTagsToWeaponGroup(ship, i, noTags)
                    saveTags(ship, i, Values.storageIndex, noTags)
                }
                saveShipModes(ship, Values.storageIndex, noTags)
                assignShipModes(noTags, ship)
                refreshButtons()
            }
        }
        addButton(resetButtonAction, Translation.plainText("combat.reset.name"), Translation.plainText("combat.reset.tooltip"))

        // CYCLE LOADOUT BUTTON
        val cycleLoadoutButtonInfo = createButtonInfo(standaloneButtons.size, "", "")
        var cycleActionButton: MagicCombatActionButton? = null
        fun updateCycleLoadoutInfo(){
            val loadoutNumbers = arrayOf("current" to Values.storageIndex + 1, "count" to Settings.maxLoadouts())
            val loadoutName = Settings.loadoutNames().getOrNull(Values.storageIndex) ?: Translation.plainText("loadout.unnamed")
            cycleLoadoutButtonInfo.txt = Translation.plainText("combat.cycleLoadout.name", *loadoutNumbers)
            cycleLoadoutButtonInfo.tooltip.txt = Translation.plainText("combat.cycleLoadout.tooltip", *loadoutNumbers, "name" to loadoutName)
            cycleActionButton?.isDisabled = !Settings.isAdvancedMode
        }
        val cycleLoadoutAction = object : MagicCombatButtonAction {
            override fun execute() {
                Values.storageIndex = Loadouts.next(Values.storageIndex)
                updateCycleLoadoutInfo()
                refreshButtons()
                reloadAllShips(Values.storageIndex)
                refreshButtons()
            }
        }
        cycleActionButton = MagicCombatActionButton(cycleLoadoutAction, cycleLoadoutButtonInfo)
        updateCycleLoadoutInfo()
        addCustomButton(cycleActionButton)

        // RELOAD BUTTON
        val reloadAction = object : MagicCombatButtonAction {
            override fun execute() {
                reloadAllShips(Values.storageIndex)
            }
        }
        addButton(
            reloadAction,
            Translation.plainText("combat.reload.name"),
            Translation.plainText("combat.reload.tooltip")
        )

        // SAVE BUTTON
        val saveAction = object : MagicCombatButtonAction {
            override fun execute() {
                persistTemporaryShipData(Values.storageIndex, Global.getCombatEngine().ships ?: listOf())
            }
        }
        addButton(
            saveAction,
            Translation.plainText("combat.save.name"),
            Translation.plainText("combat.save.tooltip"),
            Settings.enableCombatChangePersistence()
        )
        addButton(null, Translation.plainText("combat.help.name"), Translation.plainText("combat.help.tooltip"), true)

        // SIMPLE/ADVANCED MODE BUTTON
        val simpleAdvancedButtonInfo = createButtonInfo(standaloneButtons.size, "", "")
        fun updateSimpleAdvancedTexts() {
            val modeKey = if (Settings.isAdvancedMode) "combat.toSimple" else "combat.toAdvanced"
            simpleAdvancedButtonInfo.txt = Translation.plainText("$modeKey.name")
            simpleAdvancedButtonInfo.tooltip.txt = Translation.plainText("$modeKey.tooltip")
        }
        updateSimpleAdvancedTexts()
        val simpleAdvancedAction = object : MagicCombatButtonAction{
            override fun execute() {
                Settings.isAdvancedMode = !Settings.isAdvancedMode
                updateSimpleAdvancedTexts()
                updateCycleLoadoutInfo()
                tagListView.reset()
                // this isn't pretty and will break if I ever add another button group...
                // TODO: Maybe add IDs to button groups?
                buttonGroups.last().descriptionText = shipAiModesText
                ship.fleetMember?.let { Settings.hotAddTags(loadAllTags(it, generateUniversalFleetMemberId(ship))) }
                reRenderButtonGroups()
            }
        }
        addCustomButton(MagicCombatActionButton(simpleAdvancedAction, simpleAdvancedButtonInfo))

        // Suggested modes Button
        val suggestedModeAction = object : MagicCombatButtonAction{
            override fun execute() {
                if(ship.fleetMember == null) return
                applySuggestedModes(ship.fleetMember, Values.storageIndex, true, generateUniversalFleetMemberId(ship))
                reloadAllShips(Values.storageIndex)
                ship.fleetMember.let { Settings.hotAddTags(loadAllTags(it, generateUniversalFleetMemberId(ship))) }
                refreshButtons()
                reRenderButtonGroups()
            }

        }
        addButton(
            suggestedModeAction,
            Translation.plainText("combat.suggested.name"),
            Translation.plainText("combat.suggested.tooltip")
        )
    }

    override fun advance() {
        super.advance()
        tagListView.advance()
        if (tagListView.hasChanged()) {
            super.reRenderButtonGroups()
        }
    }

    private fun createWeaponGroupDescription(index: Int): String {
        val group = ship.weaponGroupsCopy?.getOrNull(index)
        val weapons = group?.let { groupAsString(it, ship.fleetMember) } ?: Translation.plainText("group.noWeapons")
        return Translation.plainText("group.heading", "number" to index + 1, "weapons" to weapons)
    }

    private fun initializeUi() {
        ship.fleetMember?.let { Settings.hotAddTags(loadAllTags(it, generateUniversalFleetMemberId(ship))) }

        for (i in 0 until (ship.variant.weaponGroups?.filter { it.slots?.size != 0 }?.size ?: 0)) {
            addButtonGroup(
                WeaponGroupAction(ship, i, highlights, viewScaleMult, campaignMode),
                CreateWeaponButtons(tagListView),
                RefreshWeaponButtons(ship, i),
                createWeaponGroupDescription(i)
            )
        }

        addButtonGroup(ShipAiAction(ship), CreateShipAiButtons(), RefreshShipAiButtons(ship), shipAiModesText)
        createActionButtons()
    }
}