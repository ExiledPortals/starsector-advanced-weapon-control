package com.dp.advancedgunnerycontrol.i18n

import com.fs.starfarer.api.Global
import java.util.Locale

private val placeholderPattern = Regex("\\{([A-Za-z][A-Za-z0-9_]*)}")

object Translation {
    private var loadedCatalogue: Catalogue? = null

    private val catalogue: Catalogue get() = loadedCatalogue ?: load()

    fun load(): Catalogue {
        val catalogue = Catalogue.load(LocaleChain.of(Locale.getDefault()))
        loadedCatalogue = catalogue
        Global.getLogger(Translation::class.java).info("AGC language ${catalogue.locale} (${catalogue.size} strings)")
        return catalogue
    }

    fun text(key: String, vararg arguments: Pair<String, Any>): String =
        fillPlaceholders(catalogue.raw(key), arguments.toMap())

    fun plainText(key: String, vararg arguments: Pair<String, Any>): String = text(key, *arguments).withoutMarkup()

    fun lines(vararg lines: String): String = lines.filter { it.isNotEmpty() }.joinToString("\n")

    private fun fillPlaceholders(raw: String, arguments: Map<String, Any>): String =
        placeholderPattern.replace(raw) { match -> arguments[match.groupValues[1]]?.toString() ?: match.value }
}
