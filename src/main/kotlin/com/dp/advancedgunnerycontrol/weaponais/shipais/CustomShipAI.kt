package com.dp.advancedgunnerycontrol.weaponais.shipais

import com.dp.advancedgunnerycontrol.typesandvalues.Values
import com.dp.advancedgunnerycontrol.typesandvalues.shouldNotOverrideShipAI
import com.fs.starfarer.api.combat.*


open class CustomShipAI(
    val baseAI: ShipAIPlugin,
    protected val ship: ShipAPI,
    protected val commanders: List<ShipCommandGenerator>
) : ShipAIPlugin {

    companion object {
        private val MOVEMENT_COMMANDS = setOf(
            ShipCommand.ACCELERATE, ShipCommand.ACCELERATE_BACKWARDS, ShipCommand.DECELERATE,
            ShipCommand.TURN_LEFT, ShipCommand.TURN_RIGHT, ShipCommand.STRAFE_LEFT, ShipCommand.STRAFE_RIGHT
        )
    }

    private inline fun <T> asBaseAI(action: () -> T): T {
        ship.shipAI = baseAI
        try {
            return action()
        } finally {
            ship.shipAI = this
        }
    }

    override fun setDoNotFireDelay(p0: Float) = asBaseAI { baseAI.setDoNotFireDelay(p0) }

    override fun forceCircumstanceEvaluation() = asBaseAI { baseAI.forceCircumstanceEvaluation() }

    override fun advance(p0: Float) {
        if(shouldNotOverrideShipAI(ship)){
            ship.shipAI = baseAI
            return
        }
        advanceImpl(p0)
        asBaseAI { baseAI.advance(p0) }
        commanders.forEach { it.afterBaseAIAdvance() }
    }

    protected fun advanceImpl(p0: Float) {
        val commandsByCommander = commanders.map { it.generateCommands() }
        val blocksByCommander = commanders.map { it.blockCommands() }
        val sources = commandsByCommander.zip(blocksByCommander)

        val accepted = mutableListOf<ShipCommandWrapper>()
        val blockedMovement = mutableSetOf<ShipCommand>()
        val otherBlocks = mutableSetOf<ShipCommand>()
        sources.forEach { (commands, blocks) ->
            commands.filterTo(accepted) { it.command !in blockedMovement }
            blocks.forEach { if (it in MOVEMENT_COMMANDS) blockedMovement += it else otherBlocks += it }
        }
        val given = accepted.map { it.command }.toSet()
        accepted.forEach { ship.giveCommand(it.command, it.position, it.index) }
        (blockedMovement - given).forEach { ship.blockCommandForOneFrame(it) }
        otherBlocks.forEach { ship.blockCommandForOneFrame(it) }

        if (commanders.any { it.shouldReevaluate() }) forceCircumstanceEvaluation()
    }

    override fun needsRefit(): Boolean = asBaseAI { baseAI.needsRefit() }

    override fun getAIFlags(): ShipwideAIFlags? = baseAI.aiFlags

    override fun cancelCurrentManeuver() = asBaseAI { baseAI.cancelCurrentManeuver() }

    override fun getConfig(): ShipAIConfig? = baseAI.config
}