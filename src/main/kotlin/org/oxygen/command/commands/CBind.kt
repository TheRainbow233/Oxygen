package org.oxygen.command.commands

import org.oxygen.Oxygen
import org.oxygen.command.CommandInfo
import org.oxygen.command.SimpleCommand
import org.oxygen.utils.Lang
import org.lwjgl.input.Keyboard

@CommandInfo(name = "Bind", primaryNames = ["bind"])
class CBind : SimpleCommand() {

    init {
        addHelp("command.bind.usage")
    }

    override fun run(args: Array<String>): Boolean {
        if (args.size != 2) return false
        val module = Oxygen.moduleManager.getModule(args[0])
        if (module == null) {
            logger.error(Lang.tr("command.bind.module_not_found", args[0]))
            return false
        }
        val key = Keyboard.getKeyIndex(args[1].uppercase())
        val noneAllowed = args[1].equals("NONE", ignoreCase = true) || args[1] == "0"
        if (key == Keyboard.KEY_NONE && !noneAllowed) {
            logger.error(Lang.tr("command.bind.key_invalid", args[1]))
            return true
        }
        module.keyCode = key
        saveModuleConfig(module)
        val keyName = Keyboard.getKeyName(key) ?: args[1].uppercase()
        logger.tellPlayer("Bind", Lang.tr("command.bind.success", module.name, keyName))
        return true
    }
}
