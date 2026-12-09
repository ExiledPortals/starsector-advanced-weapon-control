package com.dp.advancedgunnerycontrol.weaponais.shipais

import com.dp.advancedgunnerycontrol.typesandvalues.shouldNotOverrideShipAI
import com.fs.starfarer.api.combat.ShipAPI
import com.fs.starfarer.api.combat.ShipCommand
import com.fs.starfarer.api.combat.listeners.AdvanceableListener

class ShipModeListener(
    private val ship: ShipAPI,
    val commanders: List<ShipCommandGenerator>
) : AdvanceableListener {

    companion object {
        private val MOVEMENT_COMMANDS = setOf(
            ShipCommand.ACCELERATE, ShipCommand.ACCELERATE_BACKWARDS, ShipCommand.DECELERATE,
            ShipCommand.TURN_LEFT, ShipCommand.TURN_RIGHT, ShipCommand.STRAFE_LEFT, ShipCommand.STRAFE_RIGHT
        )
    }

    override fun advance(amount: Float) {
        val shipAI = ship.shipAI ?: return
        if (ship.isHulk || shouldNotOverrideShipAI(ship)) return
        applyCommands()
        commanders.forEach { it.actOnShip() }
        if (commanders.any { it.shouldReevaluate() }) shipAI.forceCircumstanceEvaluation()
    }

    private fun applyCommands() {
        val accepted = mutableListOf<ShipCommandWrapper>()
        val blockedMovement = mutableSetOf<ShipCommand>()
        val otherBlocks = mutableSetOf<ShipCommand>()
        commanders.forEach { commander ->
            commander.generateCommands().filterTo(accepted) { it.command !in blockedMovement }
            commander.blockCommands().forEach { if (it in MOVEMENT_COMMANDS) blockedMovement += it else otherBlocks += it }
        }
        val given = accepted.map { it.command }.toSet()
        accepted.forEach { ship.giveCommand(it.command, it.position, it.index) }
        (blockedMovement - given).forEach { ship.blockCommandForOneFrame(it) }
        otherBlocks.forEach { ship.blockCommandForOneFrame(it) }
    }
}