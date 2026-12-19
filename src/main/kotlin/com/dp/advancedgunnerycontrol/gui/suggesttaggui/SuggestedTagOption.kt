package com.dp.advancedgunnerycontrol.gui.suggesttaggui

import com.dp.advancedgunnerycontrol.i18n.Translation
import com.dp.advancedgunnerycontrol.typesandvalues.Values
import org.lwjgl.input.Keyboard

enum class SuggestedTagOption(private val key: String, val shortcut: Int? = null, private val hasTooltip: Boolean = true) {
    NEXT_PAGE("nextPage", Keyboard.KEY_RIGHT),
    PREVIOUS_PAGE("previousPage", Keyboard.KEY_LEFT),
    FILTER("filter", Keyboard.KEY_F),
    RESET("reset"),
    DISABLE_AUTO_APPLY("disableAutoApply"),
    ENABLE_AUTO_APPLY("enableAutoApply"),
    BACKUP("backup"),
    RESTORE("restore"),
    BACK("back", Keyboard.KEY_ESCAPE, false),
    EXIT("exit", hasTooltip = false),
    RESET_FILTERS("resetFilters", hasTooltip = false),
    CLOSE_FILTERS("closeFilters", Keyboard.KEY_ESCAPE, false);

    fun text(): String = Translation.text("suggestedTags.option.$key")

    fun tooltip(): String? =
        if (hasTooltip) Translation.text("suggestedTags.option.$key.tooltip", "file" to Values.CUSTOM_SUGGESTED_TAG_JSON_FILE_NAME) else null
}
