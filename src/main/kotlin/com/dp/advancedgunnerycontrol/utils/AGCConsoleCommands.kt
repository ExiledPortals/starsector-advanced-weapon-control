package com.dp.advancedgunnerycontrol.utils

import com.dp.advancedgunnerycontrol.i18n.Translation
import com.dp.advancedgunnerycontrol.settings.Settings
import com.dp.advancedgunnerycontrol.typesandvalues.Values
import org.lazywizard.console.BaseCommand
import org.lazywizard.console.Console

private fun splitArgs(args: String): List<String> = args.split(" ").filter { it.isNotBlank() }

class AGCHotloadTags : BaseCommand {
    override fun runCommand(args: String, context: BaseCommand.CommandContext): BaseCommand.CommandResult {
        val tagsToAdd = splitArgs(args)
        if (tagsToAdd.isEmpty()) return BaseCommand.CommandResult.BAD_SYNTAX
        Settings.hotAddTags(tagsToAdd, true)
        return BaseCommand.CommandResult.SUCCESS
    }
}

fun parseArgs(args: String): Pair<String, Int>{
    val argsList = splitArgs(args)
    var file: String? = null
    var loadout = Values.storageIndex
    if(argsList.isNotEmpty()){
        file = argsList[0]
        file = if(".json" in file) file else "$file.json"
    }
    if(argsList.size >= 2){
        try {
            loadout = argsList[1].toInt()
        }catch (e: NumberFormatException){
            Console.showMessage(Translation.plainText("console.loadoutNotANumber", "loadout" to loadout))
        }
    }
    if(loadout < 0 || loadout >= Settings.maxLoadouts()){
        Console.showMessage(Translation.plainText("console.loadoutOutOfRange", "highest" to Settings.maxLoadouts() - 1))
        loadout = Values.storageIndex
    }
    return Pair(file ?: sharedWeaponCompGlobalTagsFile(loadout), loadout)
}

class AGCBackupWeaponCompGlobalTags: BaseCommand{
    override fun runCommand(args: String, context: BaseCommand.CommandContext): BaseCommand.CommandResult {
        if(Settings.tagStorageMode != TagStorageModes.WEAPON_COMPOSITION_GLOBAL){
            Console.showMessage(Translation.plainText("console.needsGlobalStorage"))
            return BaseCommand.CommandResult.ERROR
        }
        val (file, loadout) = parseArgs(args)
        backupWeaponCompGlobalTagsToFile(file, loadout)
        Console.showMessage(Translation.plainText("console.saved", "loadout" to loadout, "file" to file))
        return BaseCommand.CommandResult.SUCCESS
    }
}

class AGCRestoreWeaponCompGlobalTags: BaseCommand{
    override fun runCommand(args: String, context: BaseCommand.CommandContext): BaseCommand.CommandResult {
        if(Settings.tagStorageMode != TagStorageModes.WEAPON_COMPOSITION_GLOBAL){
            Console.showMessage(Translation.plainText("console.needsGlobalStorage"))
            return BaseCommand.CommandResult.ERROR
        }
        val (file, loadout) = parseArgs(args)
        val override = splitArgs(args).getOrNull(2) == "override"
        if(!restoreWeaponCompGlobalTagsFromFile(file, loadout, override)){
            Console.showMessage(Translation.plainText("console.unreadable", "file" to file))
            return BaseCommand.CommandResult.ERROR
        }
        Console.showMessage(Translation.plainText("console.loaded", "loadout" to loadout, "file" to file))
        if(Settings.tagStorageByWeaponComposition[loadout].modesByShip["Global"]?.isEmpty() != false){
            Console.showMessage(Translation.plainText("console.loadedEmpty"))
        }
        return BaseCommand.CommandResult.SUCCESS
    }
}