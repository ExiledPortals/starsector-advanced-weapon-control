package com.dp.advancedgunnerycontrol.i18n

import com.fs.starfarer.api.campaign.TextPanelAPI
import com.fs.starfarer.api.ui.LabelAPI
import com.fs.starfarer.api.ui.TooltipMakerAPI
import com.fs.starfarer.api.util.Misc
import org.lazywizard.lazylib.ui.LazyFont
import java.awt.Color

private const val HIGHLIGHT_BOUNDARY_PUNCTUATION = "/.,;:\"'[]+-=!@$%^&*(){}|\\?<>`~"

fun TooltipMakerAPI.addStyledPara(markup: String, pad: Float, color: Color = Misc.getTextColor()): LabelAPI {
    val paragraph = StyledParagraph.of(markup)
    return addPara("%s", pad, color, color, paragraph.text).also(paragraph::highlight)
}

fun TextPanelAPI.addStyledPara(markup: String, color: Color = Misc.getTextColor()): LabelAPI {
    val paragraph = StyledParagraph.of(markup)
    return addPara("%s", color, color, paragraph.text).also(paragraph::highlight)
}

class StyledParagraph(val text: String, private val highlights: List<String>, private val colors: List<Color>) {

    fun highlight(label: LabelAPI?) {
        if (label == null || highlights.isEmpty()) return
        label.setHighlight(*highlights.toTypedArray())
        label.setHighlightColors(*colors.toTypedArray())
    }

    companion object {
        fun of(markup: String): StyledParagraph = ParagraphBuilder(StyledText.parse(markup)).build()
    }
}

private class ParagraphBuilder(styledText: StyledText) {
    private val plain = styledText.plain
    private val spans = styledText.spans
    private val text = StringBuilder(plain.length + spans.size * 2)
    private val highlights = mutableListOf<String>()
    private val colors = mutableListOf<Color>()
    private var cursor = 0
    private var previousHighlightEnd = -1

    fun build(): StyledParagraph {
        spans.forEach(::addSpan)
        text.append(plain.substring(cursor))
        return StyledParagraph(text.toString(), highlights, colors)
    }

    private fun addSpan(span: StyledSpan) {
        var start = skipWhitespace(maxOf(cursor, span.start), span.end)
        val end = trimWhitespace(start, span.end)
        if (start == cursor && text.length == previousHighlightEnd) start = skipBoundaries(start, end)
        if (start >= end) return
        text.append(plain, cursor, start)
        if (text.isNotEmpty() && !isHighlightBoundary(text.last())) text.append(' ')
        text.append(plain, start, end)
        previousHighlightEnd = text.length
        highlights.add(plain.substring(start, end))
        colors.add(span.style.color)
        cursor = end
        if (cursor < plain.length && !isHighlightBoundary(plain[cursor])) text.append(' ')
    }

    private fun skipWhitespace(from: Int, limit: Int): Int {
        var position = from
        while (position < limit && plain[position].isWhitespace()) position++
        return position
    }

    private fun trimWhitespace(from: Int, end: Int): Int {
        var position = end
        while (position > from && plain[position - 1].isWhitespace()) position--
        return position
    }

    private fun skipBoundaries(from: Int, limit: Int): Int {
        var position = from
        while (position < limit && isHighlightBoundary(plain[position])) position++
        return position
    }

    private fun isHighlightBoundary(character: Char): Boolean =
        character.isWhitespace() || HIGHLIGHT_BOUNDARY_PUNCTUATION.indexOf(character) >= 0
}

fun LazyFont.createStyledText(markup: String, color: Color): LazyFont.DrawableString {
    val styledText = StyledText.parse(markup)
    val drawable = createText("", color)
    var cursor = 0
    styledText.spans.forEach { span ->
        drawable.append(styledText.plain.substring(cursor, span.start), color)
        drawable.append(styledText.plain.substring(span.start, span.end), span.style.color)
        cursor = span.end
    }
    return drawable.append(styledText.plain.substring(cursor), color)
}
