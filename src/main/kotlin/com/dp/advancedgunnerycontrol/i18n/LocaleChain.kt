package com.dp.advancedgunnerycontrol.i18n

import java.util.Locale

object LocaleChain {
    const val ENGLISH = "en"

    fun of(locale: Locale): String {
        if (locale.language.isEmpty()) return ENGLISH
        return if (locale.country.isEmpty()) locale.language else "${locale.language}_${locale.country}"
    }

    fun highestPriorityFirst(locale: String): List<String> =
        listOf(locale, locale.substringBefore('_'), ENGLISH).distinct()
}
