package com.dp.advancedgunnerycontrol.weaponais.shipais

import com.dp.advancedgunnerycontrol.typesandvalues.Values
import com.dp.advancedgunnerycontrol.typesandvalues.shouldNotOverrideShipAI
import com.fs.starfarer.api.combat.*
import org.lwjgl.util.vector.Vector2f


open class CustomShipAI(
    val baseAI: ShipAIPlugin,
    protected val ship: ShipAPI,
    protected val commanders: List<ShipCommandGenerator>
) : ShipAIPlugin {

    private var fleetingCommands: MutableList<ShipCommandWrapper> = mutableListOf()
    private var fleetingBlockCommands: MutableSet<ShipCommand> = mutableSetOf()

    fun addFleetingCommand(cmd: ShipCommandWrapper) {
        fleetingCommands.add(cmd)
    }

    fun addFleetingBlockCommand(cmd: ShipCommand){
        fleetingBlockCommands.add(cmd)
    }

    fun containsFleetingCommand(cmd: ShipCommand, index: Int? = null, pos: Vector2f? = null): Boolean {
        return fleetingCommands.any {
            it.command == cmd
                    && (index?.equals(it.index) ?: true)
                    && (pos?.equals(it.position) ?: true)
        }
    }

    /**
     * Runs [action] with [baseAI] installed as the ship's AI. The game's BasicShipAI refuses to run unless it is the
     * ship's active AI. This AI is put back even if [action] throws, so the ship doesn't keep running without its modes.
     */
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
    }

    /**
     * Gives the ship modes' commands and blocks for this frame.
     *
     * The game applies a block to every command of that type in the frame, whoever gave it and in whatever order, so
     * one mode's block would delete another mode's command (Charge blocks backing off, StayAway blocks accelerating:
     * together the ship got no thrust at all). Conflicts are resolved here first: weapon tag commands, then the modes
     * in their listed order, each dropping commands that an earlier one blocked, and no block is passed on for a type
     * a mode is giving. The game AI's commands of a blocked type are still dropped.
     */
    protected fun advanceImpl(p0: Float) {
        val commandsByCommander = commanders.map { it.generateCommands() }
        // blockCommands may depend on generateCommands having run this frame
        val blocksByCommander = commanders.map { it.blockCommands() }
        val sources = listOf(fleetingCommands.toList() to fleetingBlockCommands.toList()) +
                commandsByCommander.zip(blocksByCommander)
        fleetingCommands.clear()
        fleetingBlockCommands.clear()

        val accepted = mutableListOf<ShipCommandWrapper>()
        val blocked = mutableSetOf<ShipCommand>()
        sources.forEach { (commands, blocks) ->
            commands.filterTo(accepted) { it.command !in blocked }
            blocked += blocks
        }
        val given = accepted.map { it.command }.toSet()
        accepted.forEach { ship.giveCommand(it.command, it.position, it.index) }
        (blocked - given).forEach { ship.blockCommandForOneFrame(it) }

        if (commanders.any { it.shouldReevaluate() }) forceCircumstanceEvaluation()
    }

    override fun needsRefit(): Boolean = asBaseAI { baseAI.needsRefit() }

    override fun getAIFlags(): ShipwideAIFlags? = baseAI.aiFlags

    override fun cancelCurrentManeuver() = asBaseAI { baseAI.cancelCurrentManeuver() }

    override fun getConfig(): ShipAIConfig? = baseAI.config
}