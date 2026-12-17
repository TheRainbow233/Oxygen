package org.oxygen.command.sender

import org.oxygen.Oxygen
import org.oxygen.command.logger.CMinecraftLogger
import org.oxygen.command.logger.CommandLogger
import org.oxygen.command.logger.ConsoleCommandLogger

object CommandSender {

    fun forMinecraft(command: String) {
        Oxygen.commandManager.parser.run(command, CMinecraftLogger)
    }

    fun forCmd(command: String) {
        Oxygen.commandManager.parser.run(command, ConsoleCommandLogger.COMMAND_LOGGER)
    }

    fun send(command: String, commandLogger: CommandLogger) {
        Oxygen.commandManager.parser.run(command, commandLogger)
    }
}
