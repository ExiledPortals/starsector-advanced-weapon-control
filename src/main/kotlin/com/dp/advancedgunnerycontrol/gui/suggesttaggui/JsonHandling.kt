package com.dp.advancedgunnerycontrol.gui.suggesttaggui

import com.dp.advancedgunnerycontrol.settings.Settings
import com.dp.advancedgunnerycontrol.typesandvalues.Values
import com.dp.advancedgunnerycontrol.utils.clearJsonMapFile
import com.dp.advancedgunnerycontrol.utils.readJsonMapFromFile
import com.dp.advancedgunnerycontrol.utils.saveJsonMapAsFile

fun backupSuggestedTagsToJson(){
    saveJsonMapAsFile(Values.CUSTOM_SUGGESTED_TAG_JSON_FILE_NAME, Settings.getCurrentSuggestedTags())
}

fun restoreSuggestedTagsFromJson(){
    val restored = readJsonMapFromFile(Values.CUSTOM_SUGGESTED_TAG_JSON_FILE_NAME)
    if (restored.isNullOrEmpty()) return
    Settings.customSuggestedTags = Settings.getCurrentSuggestedTags() + restored
}

fun clearSuggestedTagsToJson(){
    clearJsonMapFile(Values.CUSTOM_SUGGESTED_TAG_JSON_FILE_NAME)
}