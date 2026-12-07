package com.dp.advancedgunnerycontrol.gui

import com.fs.starfarer.api.Global
import com.fs.starfarer.api.ui.PositionAPI
import org.lwjgl.opengl.GL11

/** The mouse position in UI coordinates, the ones [PositionAPI] uses. */
fun interfaceMouseX(): Float = Global.getSettings().mouseX.toFloat()

fun interfaceMouseY(): Float = Global.getSettings().mouseY.toFloat()

/** Whether a point lies in this area, leaving out a strip of [topInset] along its top edge. */
fun PositionAPI.containsPoint(pointX: Float, pointY: Float, topInset: Float = 0f): Boolean {
    return pointX >= x && pointX <= x + width && pointY >= y && pointY <= y + height - topInset
}

/** Fills a rectangle with a flat colour, restoring the GL state it changes. */
fun fillRectangle(x: Float, y: Float, width: Float, height: Float, red: Float, green: Float, blue: Float, alpha: Float) {
    GL11.glPushAttrib(GL11.GL_ENABLE_BIT or GL11.GL_CURRENT_BIT or GL11.GL_COLOR_BUFFER_BIT)
    GL11.glDisable(GL11.GL_TEXTURE_2D)
    GL11.glEnable(GL11.GL_BLEND)
    GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA)
    GL11.glColor4f(red, green, blue, alpha)
    GL11.glRectf(x, y, x + width, y + height)
    GL11.glPopAttrib()
}
