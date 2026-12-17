package org.oxygen.command

import org.oxygen.Oxygen
import org.oxygen.command.commands.CBind
import org.oxygen.command.commands.CHelper
import org.oxygen.command.commands.CSetting
import java.util.concurrent.CopyOnWriteArrayList

class CommandManager {

    val parser = CommandParser()

    val commands = CopyOnWriteArrayList<Command>()

    init {
        register(CHelper())
        register(CBind())
        register(CSetting())
    }

    fun register(command: Command) {
        val names = command.allNames
        if (names.isEmpty()) {
            Oxygen.logger.error("[CommandMgr] 指令[${command.name}]没有可用的调用名，无法添加")
            return
        }
        val existing = HashMap<String, Command>()
        for (registered in commands) {
            for (alias in registered.allNames) {
                existing[alias.lowercase()] = registered
            }
        }
        val duplicates = names.filter { existing.containsKey(it.lowercase()) }
        if (duplicates.isNotEmpty()) {
            val owners = duplicates.mapNotNull { existing[it.lowercase()]?.name }.distinct()
            Oxygen.logger.error(
                "[CommandMgr] 指令[${command.name}]的调用名 $duplicates 与指令 $owners 重复，无法添加"
            )
            return
        }
        commands.add(command)
    }

    fun find(name: String): Command? =
        commands.firstOrNull { command -> command.allNames.any { it.equals(name, ignoreCase = true) } }
}
