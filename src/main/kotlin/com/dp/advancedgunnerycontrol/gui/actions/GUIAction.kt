package com.dp.advancedgunnerycontrol.gui.actions

import com.dp.advancedgunnerycontrol.settings.Loadouts
import com.dp.advancedgunnerycontrol.gui.AGCGUI
import com.dp.advancedgunnerycontrol.gui.GUIAttributes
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

    protected val wholeFleetKey = "[Shift]"
    protected val allLoadoutsKey = "[Ctrl]"
    protected val fleetBoilerplateText = "Hold $wholeFleetKey to affect entire fleet."
    protected val loadoutBoilerplateText = "Hold $allLoadoutsKey to affect all loadouts."
    protected val modifiersBoilerplateText = "Affects current ship and current loadout." +
            "\n$loadoutBoilerplateText" + "\n$fleetBoilerplateText"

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

    /**
     * Whether [ship] stands for what the GUI shows, so its id and variant are the GUI's. When the GUI shows a module of
     * a big ship, [attributes] holds the parent's fleet member with the module's id; an action on the whole fleet then
     * treats the parent as itself, as it always did, rather than acting on the module in its place.
     */
    private fun isShownShip(ship: FleetMemberAPI): Boolean =
        ship == attributes.ship && (attributes.shipId == null || attributes.shipId == ship.id || !isWholeFleetKeyHeld())

    /** The storage id of [ship]; for the ship the GUI shows, the one the GUI gave. */
    protected fun idOf(ship: FleetMemberAPI): String =
        attributes.shipId.takeIf { isShownShip(ship) } ?: ship.id

    /** The variant whose weapon groups count for [ship]; for the ship the GUI shows, the one the GUI is editing. */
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
        if(isAllLoadoutsKeyHeld() && allLoadouts) toReturn += " for all loadouts"
        if(isWholeFleetKeyHeld() && wholeFleet) toReturn += " for entire fleet"
        return toReturn
    }
}
