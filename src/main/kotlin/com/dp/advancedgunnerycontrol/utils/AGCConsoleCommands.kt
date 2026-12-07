package com.dp.advancedgunnerycontrol.utils

import com.dp.advancedgunnerycontrol.settings.Settings
import com.dp.advancedgunnerycontrol.typesandvalues.Values
import org.lazywizard.console.BaseCommand
import org.lazywizard.console.Console

/** The words of a console command's arguments. Repeated or leading spaces don't produce empty words. */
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
            Console.showMessage("Second argument must be an Integer. Assuming Loadout #$loadout")
        }
    }
    if(loadout < 0 || loadout >= Settings.maxLoadouts()){
        Console.showMessage("Second argument must be an Integer between 0 and ${Settings.maxLoadouts() - 1}. Using current loadout instead")
        loadout = Values.storageIndex
    }
    // without a file, use the loadout's own "share tags between campaigns" file
    return Pair(file ?: sharedWeaponCompGlobalTagsFile(loadout), loadout)
}

class AGCBackupWeaponCompGlobalTags: BaseCommand{
    override fun runCommand(args: String, context: BaseCommand.CommandContext): BaseCommand.CommandResult {
        if(Settings.tagStorageMode != TagStorageModes.WEAPON_COMPOSITION_GLOBAL){
            Console.showMessage("Operation only supported when storage mode is weapon composition global!")
            return BaseCommand.CommandResult.ERROR
        }
        val (file, loadout) = parseArgs(args)
        backupWeaponCompGlobalTagsToFile(file, loadout)
        Console.showMessage("Successfully saved loadout $loadout to $file")
        return BaseCommand.CommandResult.SUCCESS
    }
}

class AGCRestoreWeaponCompGlobalTags: BaseCommand{
    override fun runCommand(args: String, context: BaseCommand.CommandContext): BaseCommand.CommandResult {
        if(Settings.tagStorageMode != TagStorageModes.WEAPON_COMPOSITION_GLOBAL){
            Console.showMessage("Operation only supported when storage mode is weapon composition global!")
            return BaseCommand.CommandResult.ERROR
        }
        val (file, loadout) = parseArgs(args)
        val override = splitArgs(args).getOrNull(2) == "override"
        if(!restoreWeaponCompGlobalTagsFromFile(file, loadout, override)){
            Console.showMessage("Could not read $file (see starsector.log). Nothing was changed.")
            return BaseCommand.CommandResult.ERROR
        }
        Console.showMessage("Successfully loaded loadout $loadout from $file")
        if(Settings.tagStorageByWeaponComposition[loadout].modesByShip["Global"]?.isEmpty() != false){
            Console.showMessage("Warning: Loaded empty tag set. Please make sure the given file exists.")
        }
        return BaseCommand.CommandResult.SUCCESS
    }
}