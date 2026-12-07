package com.dp.advancedgunnerycontrol.utils

import com.fs.starfarer.api.Global
import org.json.JSONArray
import org.lazywizard.lazylib.JSONUtils
import org.magiclib.kotlin.toStringList

private object JsonFiles

fun clearJsonMapFile(file: String){
    val data = JSONUtils.loadCommonJSON(file)
    val keys = mutableListOf<String>()
    data.keys().forEach {k->
        (k as? String)?.let { keys.add(it) }
    }
    keys.forEach {
        data.remove(it)
    }
    data.save()
}

fun saveJsonMapAsFile(file: String, map: Map<String, List<String>>){
    clearJsonMapFile(file)
    val data = JSONUtils.loadCommonJSON(file)
    map.forEach{
        data.put(it.key, it.value.toSet().toList())
    }
    data.save()
}

/**
 * Reads a map of string lists from saves/common. These files can be edited by hand, so a file that can't be parsed reads
 * as empty and entries that aren't lists of strings are skipped, each with an error in the log, instead of throwing.
 */
fun readJsonMapFromFile(file:String): Map<String, List<String>>{
    val logger = Global.getLogger(JsonFiles::class.java)
    val data = try {
        JSONUtils.loadCommonJSON(file)
    } catch (e: Exception) {
        logger.error("AGC: could not read saves/common/$file, ignoring it", e)
        return emptyMap()
    }
    val m = mutableMapOf <String, List<String>>()
    data.keys().forEach { key ->
        (key as? String)?.let {
            val list = data.optJSONArray(key)
            if (list == null) {
                logger.error("AGC: skipping entry \"$key\" in saves/common/$file, it is not a list")
            } else {
                m[key] = list.toStringList()
            }
        }
    }
    return m
}