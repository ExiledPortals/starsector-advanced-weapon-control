package com.dp.advancedgunnerycontrol.i18n

import com.fs.starfarer.api.util.Misc
import java.awt.Color

enum class TextStyle(val tag: String, private val colorSource: () -> Color) {
    HIGHLIGHT("hl", Misc::getHighlightColor),
    GOOD("good", Misc::getPositiveHighlightColor),
    BAD("bad", Misc::getNegativeHighlightColor);

    val color: Color get() = colorSource()

    companion object {
        fun byTag(tag: String): TextStyle? = values().firstOrNull { it.tag == tag }
    }
}

class StyledSpan(val start: Int, val end: Int, val style: TextStyle)

class StyledText(val plain: String, val spans: List<StyledSpan>) {
    companion object {
        fun parse(markup: String): StyledText = MarkupReader(markup).read()
    }
}

fun String.withoutMarkup(): String = StyledText.parse(this).plain

private class MarkupReader(private val markup: String) {
    private val plain = StringBuilder()
    private val spans = mutableListOf<StyledSpan>()
    private var openStyle: TextStyle? = null
    private var openStart = 0
    private var position = 0

    fun read(): StyledText {
        while (position < markup.length) {
            if (!readTag()) {
                plain.append(markup[position])
                position++
            }
        }
        closeSpan()
        return StyledText(plain.toString(), spans)
    }

    private fun readTag(): Boolean {
        if (markup[position] != '<') return false
        val tagEnd = markup.indexOf('>', position + 1)
        if (tagEnd < 0) return false
        val tagName = markup.substring(position + 1, tagEnd)
        val isClosing = tagName.startsWith("/")
        val style = TextStyle.byTag(tagName.removePrefix("/")) ?: return false
        if (isClosing) closeSpan() else openSpan(style)
        position = tagEnd + 1
        return true
    }

    private fun openSpan(style: TextStyle) {
        closeSpan()
        openStyle = style
        openStart = plain.length
    }

    private fun closeSpan() {
        val style = openStyle ?: return
        if (plain.length > openStart) spans.add(StyledSpan(openStart, plain.length, style))
        openStyle = null
    }
}
