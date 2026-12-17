package org.oxygen.command.commands

import org.oxygen.Oxygen
import org.oxygen.command.CommandInfo
import org.oxygen.command.RawCommand
import org.oxygen.utils.Lang
import org.oxygen.utils.Message

@CommandInfo(name = "Help", primaryNames = ["help"])
class CHelper : RawCommand() {

    init {
        addHelp("command.help.usage")
    }

    override fun run(): Boolean {
        val lines = ArrayList<String>()
        for (command in Oxygen.commandManager.commands) {
            for (help in command.helpList) {
                lines.add(Lang.tr(help))
            }
        }
        if (lines.isEmpty()) {
            Message.tellPlayer("Help", Lang.tr("command.help.empty"))
        } else {
            Message.tellPlayer("Help", *lines.toTypedArray())
        }
        return true
    }
}
