package com.dp.advancedgunnerycontrol.gui.actions

import com.dp.advancedgunnerycontrol.settings.Loadouts
import com.dp.advancedgunnerycontrol.gui.AGCGUI
import com.dp.advancedgunnerycontrol.gui.GUIAttributes
import com.dp.advancedgunnerycontrol.i18n.Translation
import com.dp.advancedgunnerycontrol.settings.Settings
import com.fs.starfarer.api.Global
import com.fs.starfarer.api.combat.ShipVariantAPI
import com.fs.starfarer.api.fleet.FleetMemberAPI
import org.lwjgl.input.Keyboard
import kotlin.reflect.KProperty

abstract class GUIAction(protected var attributes: GUIAttributes) {
    abstract fun execute()

    abstract fun getTooltip(): String

    abstract fun getName(): String

    open fun getShortcut(): Int? = null

    protected val wholeFleetKey get() = Translation.text("action.key.wholeFleet")
    protected val fleetBoilerplateText get() = Translation.text("action.holdForWholeFleet", "key" to wholeFleetKey)
    protected val loadoutBoilerplateText get() =
        Translation.text("action.holdForAllLoadouts", "key" to Translation.text("action.key.allLoadouts"))
    protected val modifiersBoilerplateText get() =
        Translation.lines(Translation.text("action.affectsCurrent"), loadoutBoilerplateText, fleetBoilerplateText)

    companion object{
        fun isAllLoadoutsKeyHeld(): Boolean {
            return Keyboard.isKeyDown(Keyboard.KEY_RCONTROL) || Keyboard.isKeyDown(Keyboard.KEY_LCONTROL)
        }

        fun isWholeFleetKeyHeld(): Boolean {
            return Keyboard.isKeyDown(Keyboard.KEY_RSHIFT) || Keyboard.isKeyDown(Keyboard.KEY_LSHIFT)
        }

        fun modifierKeys(): Pair<Boolean, Boolean>{
            return Pair(isAllLoadoutsKeyHeld(), isWholeFleetKeyHeld())
        }
    }

    protected fun affectedShips(): List<FleetMemberAPI> {
        return if (isWholeFleetKeyHeld()) {
            Global.getSector().playerFleet.membersWithFightersCopy.filterNot { m -> m.isFighterWing }.filterNotNull()
        } else {
            attributes.ship?.let { listOf(it) } ?: emptyList()
        }
    }

    protected val currentLoadout: Int
        get() = attributes.loadoutIndex?.invoke() ?: AGCGUI.storageIndex

    private fun isShownShip(ship: FleetMemberAPI): Boolean =
        ship == attributes.ship && (attributes.shipId == null || attributes.shipId == ship.id || !isWholeFleetKeyHeld())

    protected fun idOf(ship: FleetMemberAPI): String =
        attributes.shipId.takeIf { isShownShip(ship) } ?: ship.id

    protected fun variantOf(ship: FleetMemberAPI): ShipVariantAPI? =
        attributes.shipVariant.takeIf { isShownShip(ship) } ?: ship.variant

    protected fun groupCountOf(ship: FleetMemberAPI): Int = variantOf(ship)?.weaponGroups?.size ?: 0

    protected fun affectedLoadouts(): List<Int> {
        return if (isAllLoadoutsKeyHeld()) {
            (0 until Settings.maxLoadouts()).toList()
        } else {
            listOf(currentLoadout)
        }
    }

    protected fun lastIndex(): Int = Loadouts.previous(currentLoadout)

    protected fun nameSuffix(allLoadouts: Boolean = true, wholeFleet: Boolean = true) : String {
        var toReturn = ""
        if(isAllLoadoutsKeyHeld() && allLoadouts) toReturn += Translation.text("action.suffix.allLoadouts")
        if(isWholeFleetKeyHeld() && wholeFleet) toReturn += Translation.text("action.suffix.wholeFleet")
        return toReturn
    }
}
