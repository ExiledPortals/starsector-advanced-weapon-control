package com.dp.advancedgunnerycontrol.i18n

import com.fs.starfarer.api.Global
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

private const val STRINGS_DIRECTORY = "data/strings/agc/"
private const val MISSING_FILE_MESSAGE = "resource, not found in"

class Catalogue(val locale: String, private val stringsByKey: Map<String, String>) {
    private val reportedMissingKeys = ConcurrentHashMap.newKeySet<String>()

    val size: Int get() = stringsByKey.size

    fun raw(key: String): String = stringsByKey[key] ?: missing(key)

    private fun missing(key: String): String {
        if (reportedMissingKeys.add(key)) {
            Global.getLogger(Catalogue::class.java).warn("Missing AGC string for locale $locale: $key")
        }
        return "[[$key]]"
    }

    companion object {
        fun load(locale: String): Catalogue {
            val merged = LinkedHashMap<String, String>()
            LocaleChain.highestPriorityFirst(locale).asReversed().forEach { merged.putAll(readFile(it)) }
            return Catalogue(locale, merged)
        }

        private fun readFile(locale: String): Map<String, String> {
            val path = "$STRINGS_DIRECTORY$locale.json"
            return try {
                flatten(Global.getSettings().getMergedJSON(path))
            } catch (exception: Exception) {
                if (locale == LocaleChain.ENGLISH || exception.message?.contains(MISSING_FILE_MESSAGE) != true) {
                    Global.getLogger(Catalogue::class.java).error("Could not read AGC strings from $path", exception)
                }
                emptyMap()
            }
        }

        private fun flatten(json: JSONObject?): Map<String, String> {
            json ?: return emptyMap()
            return json.keys().asSequence().map { it.toString() }
                .mapNotNull { key -> (json.opt(key) as? String)?.let { key to it } }
                .toMap()
        }
    }
}
