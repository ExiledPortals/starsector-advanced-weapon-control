package com.dp.advancedgunnerycontrol.gui.refitscreen

import com.dp.advancedgunnerycontrol.gui.fillRectangle
import com.fs.starfarer.api.Global
import com.fs.starfarer.api.campaign.CustomUIPanelPlugin
import com.fs.starfarer.api.input.InputEventAPI
import com.fs.starfarer.api.ui.PositionAPI
import com.fs.starfarer.api.ui.UIPanelAPI
import org.magiclib.combatgui.MagicCombatGuiBase

class RefitScreenPanel(private val gui: MagicCombatGuiBase, private val parent: UIPanelAPI): CustomUIPanelPlugin {
    var panel: UIPanelAPI? = null
    var pos: PositionAPI? = null
    override fun positionChanged(p: PositionAPI?) {
        pos = p
    }

    override fun renderBelow(amount: Float) {
        if (pos == null) return
        // dims the whole screen behind the classic AGC menu
        fillRectangle(0f, 0f, Global.getSettings().screenWidth, Global.getSettings().screenHeight, 0.3f, 0.3f, 0.3f, 0.4f)
    }

    override fun render(p0: Float) {
        gui.render()
    }

    override fun advance(p0: Float) {
        gui.advance()
    }

    override fun processInput(events: MutableList<InputEventAPI>?) {
        if(panel == null) return
        events?.forEach { event ->
            if(!event.isConsumed && event.isKeyboardEvent || event.isMouseEvent || event.isMouseDownEvent){
                event.consume()
            }
        }
    }

    override fun buttonPressed(p0: Any?) {
    }

    fun close(){
        parent.removeComponent(panel)
    }
}