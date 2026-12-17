package org.oxygen.command.commands

import org.oxygen.Oxygen
import org.oxygen.command.CommandInfo
import org.oxygen.command.SimpleCommand
import org.oxygen.module.Module
import org.oxygen.module.setting.BooleanValue
import org.oxygen.module.setting.ColorSetting
import org.oxygen.module.setting.ListSelectionMode
import org.oxygen.module.setting.ListValue
import org.oxygen.module.setting.ModeValue
import org.oxygen.module.setting.NumberValue
import org.oxygen.module.setting.Setting
import org.oxygen.module.setting.TextSetting
import org.oxygen.utils.Lang

@CommandInfo(name = "Setting", primaryNames = ["setting", "set"])
class CSetting : SimpleCommand() {

    init {
        addHelp("command.setting.usage")
    }

    override fun run(args: Array<String>): Boolean {
        if (args.size != 3) return false
        val module = Oxygen.moduleManager.getModule(args[0])
        if (module == null) {
            logger.error(Lang.tr("command.setting.module_not_found", args[0]))
            return false
        }
        val setting = module.settings.firstOrNull { it.name.replace(" ", "").equals(args[1], ignoreCase = true) }
        if (setting == null) {
            logger.error(Lang.tr("command.setting.not_found", args[1]))
            return false
        }
        val input = args[2]
        when (setting) {
            is ModeValue -> setModeValue(module, setting, input)
            is NumberValue -> setNumberValue(module, setting, input)
            is BooleanValue -> setBooleanValue(module, setting, input)
            is TextSetting -> setTextValue(module, setting, input)
            is ColorSetting -> setColorValue(module, setting, input)
            is ListValue -> setListValue(module, setting, input)
            else -> {
                logger.error(Lang.tr("command.setting.unsupported", setting.name))
                return true
            }
        }
        saveModuleConfig(module)
        return true
    }

    private fun setModeValue(module: Module, setting: ModeValue, input: String) {
        if (setting.setMode(input)) {
            logger.info(Lang.tr("command.setting.mode_set", module.name, setting.name, setting.value))
        } else {
            logger.error(
                Lang.tr(
                    "command.setting.mode_invalid",
                    input,
                    setting.getOptions().joinToString(", "),
                    setting.value
                )
            )
        }
    }

    private fun setNumberValue(module: Module, setting: NumberValue, input: String) {
        val value = input.toDoubleOrNull()
        if (value == null || value.isNaN() || value.isInfinite()) {
            logger.error(Lang.tr("command.setting.number_invalid", input))
            return
        }
        val accepted = setting.accepts(value)
        setting.value = value
        if (accepted) {
            logger.info(Lang.tr("command.setting.number_set", module.name, setting.name, setting.value))
        } else {
            logger.error(
                Lang.tr(
                    "command.setting.number_out_of_range",
                    input,
                    setting.minValue,
                    setting.maxValue,
                    setting.value
                )
            )
        }
    }

    private fun setBooleanValue(module: Module, setting: BooleanValue, input: String) {
        val value = when (input.lowercase()) {
            "true" -> true
            "false" -> false
            else -> {
                logger.error(Lang.tr("command.setting.boolean_invalid"))
                return
            }
        }
        setting.value = value
        logger.info(Lang.tr("command.setting.boolean_set", module.name, setting.name, setting.value))
    }

    private fun setTextValue(module: Module, setting: TextSetting, input: String) {
        if (!setting.accepts(input)) {
            logger.error(Lang.tr("command.setting.text_too_long", setting.name, setting.maxLength))
            return
        }
        setting.value = input
        logger.info(Lang.tr("command.setting.text_set", module.name, setting.name, setting.value))
    }

    private fun setColorValue(module: Module, setting: ColorSetting, input: String) {
        val color = parseColor(input)
        if (color == null) {
            logger.error(Lang.tr("command.setting.color_invalid", input))
            return
        }
        setting.value = color
        logger.info(Lang.tr("command.setting.color_set", module.name, setting.name, String.format("#%08X", setting.value)))
    }

    private fun setListValue(module: Module, setting: ListValue, input: String) {
        val tokens = if (setting.mode == ListSelectionMode.MULTIPLE) {
            input.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        } else {
            listOf(input.trim())
        }
        val matched = ArrayList<String>()
        for (token in tokens) {
            val option = setting.getOptions().firstOrNull { it.equals(token, ignoreCase = true) }
            if (option == null) {
                logger.error(
                    Lang.tr(
                        "command.setting.list_invalid",
                        token,
                        setting.getOptions().joinToString(", ")
                    )
                )
                return
            }
            if (matched.none { it.equals(option, ignoreCase = true) }) {
                matched.add(option)
            }
        }
        setting.setSelected(matched)
        logger.info(Lang.tr("command.setting.list_set", module.name, setting.name, setting.value.joinToString(", ")))
    }

    private fun parseColor(raw: String): Int? {
        var text = raw.trim()
        if (text.startsWith("#")) text = text.substring(1)
        if (text.startsWith("0x", ignoreCase = true)) text = text.substring(2)
        return try {
            when (text.length) {
                6 -> 0xFF000000.toInt() or text.toLong(16).toInt()
                8 -> text.toLong(16).toInt()
                else -> null
            }
        } catch (_: NumberFormatException) {
            null
        }
    }
}
