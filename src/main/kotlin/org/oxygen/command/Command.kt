package org.oxygen.command

import org.oxygen.Oxygen
import org.oxygen.command.logger.CommandLogger
import org.oxygen.command.logger.ConsoleCommandLogger
import org.oxygen.file.files.ClientConfig
import org.oxygen.file.files.ModuleConfig
import org.oxygen.module.Category
import org.oxygen.module.Module

abstract class Command {

    val name: String
    val primaryNames: Array<String>
    val helpList: ArrayList<String> = ArrayList()

    var logger: CommandLogger = ConsoleCommandLogger.COMMAND_LOGGER

    val allNames: List<String>
        get() = (listOf(name) + primaryNames).distinctBy { it.lowercase() }

    init {
        val annotation = this::class.java.getAnnotation(CommandInfo::class.java)
            ?: throw IllegalStateException("Command ${this::class.java.name} is missing @CommandInfo")
        name = annotation.name
        primaryNames = annotation.primaryNames
    }

    protected fun addHelp(key: String) {
        helpList.add(key)
    }

    protected fun saveModuleConfig(module: Module) {
        if (module.category == Category.ClientSetting) {
            Oxygen.filemanager.save<ClientConfig>()
        } else {
            Oxygen.filemanager.save<ModuleConfig>()
        }
    }
}
