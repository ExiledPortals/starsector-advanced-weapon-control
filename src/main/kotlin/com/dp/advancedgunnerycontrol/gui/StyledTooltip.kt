package com.dp.advancedgunnerycontrol.gui

import com.dp.advancedgunnerycontrol.i18n.addStyledPara
import com.dp.advancedgunnerycontrol.i18n.withoutMarkup
import com.fs.starfarer.api.ui.TooltipMakerAPI
import java.awt.Color
import kotlin.math.min

private const val TOOLTIP_CHARACTER_WIDTH = 7f
private const val TOOLTIP_MAX_WIDTH = 850f
private const val TOOLTIP_PAD = 5f

fun styledTooltip(markup: () -> String): TooltipMakerAPI.TooltipCreator = object : TooltipMakerAPI.TooltipCreator {
    override fun isTooltipExpandable(tooltipParameter: Any?): Boolean = false

    override fun getTooltipWidth(tooltipParameter: Any?): Float =
        min(markup().withoutMarkup().length * TOOLTIP_CHARACTER_WIDTH, TOOLTIP_MAX_WIDTH)

    override fun createTooltip(tooltip: TooltipMakerAPI?, expanded: Boolean, tooltipParameter: Any?) {
        tooltip?.addStyledPara(markup(), TOOLTIP_PAD, Color.GREEN)
    }
}
