package com.dp.advancedgunnerycontrol.gui.gunnerywindow

import com.dp.advancedgunnerycontrol.gui.NewGuiFallback
import com.dp.advancedgunnerycontrol.gui.fillRectangle
import com.fs.starfarer.api.campaign.BaseCustomUIPanelPlugin
import com.fs.starfarer.api.input.InputEventAPI
import com.fs.starfarer.api.ui.CustomPanelAPI
import org.lwjgl.input.Keyboard

private const val BACKDROP_ALPHA = 0.96f
private const val DIM_ALPHA = 0.55f

class GunneryWindowPlugin(private val onCloseRequested: () -> Unit) : BaseCustomUIPanelPlugin() {
    var window: GunneryWindow? = null
    var panel: CustomPanelAPI? = null

    override fun renderBelow(alphaMult: Float) {
        val area = panel?.position ?: return
        fillRectangle(area.x, area.y, area.width, area.height, 0.04f, 0.05f, 0.07f, BACKDROP_ALPHA * alphaMult)
    }

    override fun advance(amount: Float) {
        if (!advanceWindow()) onCloseRequested()
    }

    private fun advanceWindow(): Boolean {
        if (!NewGuiFallback.isActive) return false
        return NewGuiFallback.guarded("gunnery window") {
            window?.advance()
            true
        } == true
    }

    override fun processInput(events: MutableList<InputEventAPI>?) {
        val escapePress = events?.firstOrNull { !it.isConsumed && it.isKeyDownEvent && it.eventValue == Keyboard.KEY_ESCAPE } ?: return
        escapePress.consume()
        onCloseRequested()
    }
}

class InputBlockerPlugin : BaseCustomUIPanelPlugin() {
    var panel: CustomPanelAPI? = null

    override fun renderBelow(alphaMult: Float) {
        val area = panel?.position ?: return
        fillRectangle(area.x, area.y, area.width, area.height, 0f, 0f, 0f, DIM_ALPHA * alphaMult)
    }

    override fun processInput(events: MutableList<InputEventAPI>?) {
        events?.filter { !it.isConsumed }?.forEach { it.consume() }
    }
}
