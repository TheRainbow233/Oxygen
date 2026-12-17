package org.oxygen.command

import org.oxygen.Oxygen
import org.oxygen.command.logger.CommandLogger
import org.oxygen.utils.Lang
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Method

class CommandParser {

    fun run(input: String, logger: CommandLogger) {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return
        val parts = trimmed.split(Regex("\\s+"))
        val commandName = parts[0]
        val args = parts.drop(1)

        val command = Oxygen.commandManager.find(commandName)
        if (command == null) {
            logger.error(Lang.tr("command.unknown"))
            return
        }

        val startTime = System.nanoTime()
        command.logger = logger
        when (command) {
            is RawCommand -> {
                if (!command.run()) helper(command, logger)
            }
            is SimpleCommand -> {
                if (!command.run(args.toTypedArray())) helper(command, logger)
            }
            is MultiLevelCommand -> runMultiLevel(command, args, logger)
        }
        val elapsed = System.nanoTime() - startTime
        logger.debug(Lang.tr("command.executed_time", elapsed))
    }

    private fun runMultiLevel(command: MultiLevelCommand, args: List<String>, logger: CommandLogger) {
        val methodMap = getSubCommandMethod(command.javaClass)
        if (methodMap == null) {
            logger.error(Lang.tr("command.subcommand.not_found"))
            return
        }
        if (args.isEmpty()) {
            helper(command, logger)
            return
        }
        val subName = args[0]
        val method = methodMap.entries.firstOrNull { it.key.equals(subName, ignoreCase = true) }?.value
        if (method == null) {
            logger.error(Lang.tr("command.subcommand.not_found"))
            helper(command, logger)
            return
        }
        val subArgs = args.drop(1)
        if (method.parameterCount != subArgs.size) {
            logger.error(Lang.tr("command.args.length"))
            helper(command, logger)
            return
        }
        val converted = arrayOfNulls<Any>(subArgs.size)
        for ((index, parameter) in method.parameters.withIndex()) {
            val raw = subArgs[index]
            when (parameter.type) {
                String::class.java -> converted[index] = raw
                Int::class.javaPrimitiveType, Integer::class.java -> {
                    converted[index] = raw.toIntOrNull() ?: run {
                        logger.error(Lang.tr("command.args.number", raw))
                        return
                    }
                }
                Long::class.javaPrimitiveType, java.lang.Long::class.java -> {
                    converted[index] = raw.toLongOrNull() ?: run {
                        logger.error(Lang.tr("command.args.number", raw))
                        return
                    }
                }
                Double::class.javaPrimitiveType, java.lang.Double::class.java -> {
                    converted[index] = raw.toDoubleOrNull() ?: run {
                        logger.error(Lang.tr("command.args.number", raw))
                        return
                    }
                }
                Float::class.javaPrimitiveType, java.lang.Float::class.java -> {
                    converted[index] = raw.toFloatOrNull() ?: run {
                        logger.error(Lang.tr("command.args.number", raw))
                        return
                    }
                }
                Boolean::class.javaPrimitiveType, java.lang.Boolean::class.java -> {
                    converted[index] = parseBoolean(raw) ?: run {
                        logger.error(Lang.tr("command.args.boolean"))
                        return
                    }
                }
                else -> converted[index] = raw
            }
        }
        method.isAccessible = true
        try {
            val result = method.invoke(command, *converted)
            if (result is Boolean && !result) helper(command, logger)
        } catch (e: InvocationTargetException) {
            val cause = e.targetException ?: e
            logger.error(Lang.tr("command.execution_failed", cause.toString()))
            Oxygen.logger.error("[Command] 执行 ${command.name} 子指令 $subName 失败", cause)
        } catch (e: Exception) {
            logger.error(Lang.tr("command.execution_failed", e.toString()))
            Oxygen.logger.error("[Command] 执行 ${command.name} 子指令 $subName 失败", e)
        }
    }

    private fun parseBoolean(raw: String): Boolean? = when (raw.lowercase()) {
        "true" -> true
        "false" -> false
        else -> null
    }

    private fun helper(command: Command, logger: CommandLogger) {
        if (command.helpList.isEmpty()) return
        for (help in command.helpList) {
            logger.info(Lang.tr(help))
        }
    }

    private fun getSubCommandMethod(clazz: Class<*>): Map<String, Method>? {
        val methods = HashMap<String, Method>()
        for (method in clazz.declaredMethods) {
            if (method.isAnnotationPresent(SubCommand::class.java)) {
                val annotation = method.getAnnotation(SubCommand::class.java)
                val key = annotation.name.ifBlank { method.name }
                methods[key] = method
            }
        }
        return if (methods.isEmpty()) null else methods
    }
}
