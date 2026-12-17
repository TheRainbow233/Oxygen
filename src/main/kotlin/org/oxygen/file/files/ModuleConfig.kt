package org.oxygen.file.files

import org.oxygen.Oxygen
import org.oxygen.annotations.ModuleInfo
import org.oxygen.file.FileConfig
import org.oxygen.module.Module
import org.oxygen.module.setting.ItemSetting
import org.oxygen.module.setting.Setting
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonPrimitive
import net.minecraft.item.ItemStack

open class ModuleConfig(
    fileName: String = "Module",
    private val filter: (Module) -> Boolean = { true }
) : FileConfig(fileName) {

    override fun openFile() {
        val jsonElement = readJsonFile()
        if (jsonElement == null || !jsonElement.isJsonObject) {
            Oxygen.logger.warn("[ModuleConfig] ${file.name} 不是有效的 JSON，已重置为默认配置")
            applyJson(JsonObject())
            saveFile()
            return
        }
        applyJson(jsonElement.asJsonObject)
    }

    protected fun applyJson(jsonObject: JsonObject) {
        val previous = Module.applyingConfig
        Module.applyingConfig = true
        try {
            for (module in Oxygen.moduleManager.modules) {
                if (!filter(module)) {
                    continue
                }
                val info = module.javaClass.getAnnotation(ModuleInfo::class.java)
                val jsonValue = jsonObject[module.name]?.takeIf { it.isJsonObject }?.asJsonObject
                if (jsonValue == null) {
                    module.toggle = info?.toggle ?: false
                    module.keyCode = info?.keyCode ?: 0
                    for (setting in module.settings) {
                        resetSetting(setting)
                    }
                    continue
                }
                module.toggle = if (jsonValue.has("Toggled")) jsonValue["Toggled"].asBoolean else info?.toggle ?: false
                module.keyCode = if (jsonValue.has("Key")) jsonValue["Key"].asInt else info?.keyCode ?: 0
                val settingsObject = if (jsonValue.has("Settings")) {
                    jsonValue["Settings"].asJsonArray.firstOrNull { it.isJsonObject }?.asJsonObject
                } else null
                for (setting in module.settings) {
                    if (settingsObject != null && settingsObject.has(setting.name)) {
                        readSetting(setting, settingsObject[setting.name])
                    } else {
                        resetSetting(setting)
                    }
                }
            }
        } finally {
            Module.applyingConfig = previous
        }
    }

    private fun resetSetting(setting: Setting<*>) {
        try {
            setting.reset()
        } catch (e: Exception) {
            Oxygen.logger.warn("[ModuleConfig] 重置设置 ${setting.name} 失败: ${e.message}")
        }
    }

    private fun readSetting(setting: Setting<*>, element: JsonElement) {
        try {
            when {
                setting.getBooleanValue() != null -> {
                    if (element.isJsonPrimitive) {
                        setting.getBooleanValue()!!.value = element.asBoolean
                    }
                }
                setting.getNumberValue() != null -> {
                    if (element.isJsonPrimitive) {
                        setting.getNumberValue()!!.value = element.asDouble
                    }
                }
                setting.getModeValue() != null -> {
                    if (element.isJsonPrimitive) {
                        setting.getModeValue()!!.value = element.asString
                    }
                }
                setting.getTextValue() != null -> {
                    if (element.isJsonPrimitive) {
                        setting.getTextValue()!!.value = element.asString
                    }
                }
                setting.getColorValue() != null -> {
                    val color = parseColor(element) ?: return
                    setting.getColorValue()!!.value = color
                }
                setting.getListValue() != null -> {
                    if (!element.isJsonArray) {
                        return
                    }
                    val listSetting = setting.getListValue()!!
                    val values = ArrayList<String>()
                    for (entry in element.asJsonArray) {
                        if (entry.isJsonPrimitive) {
                            values.add(entry.asString)
                        }
                    }
                    listSetting.value = values
                }
                setting.getItemValue() != null -> {
                    if (!element.isJsonArray) {
                        return
                    }
                    val itemSetting = setting.getItemValue()!!
                    val stacks = ArrayList<ItemStack>()
                    for (entry in element.asJsonArray) {
                        if (!entry.isJsonPrimitive) {
                            continue
                        }
                        val stack = ItemSetting.byId(entry.asString, itemSetting.type) ?: continue
                        stacks.add(stack)
                    }
                    itemSetting.value = stacks
                }
            }
        } catch (e: Exception) {
            Oxygen.logger.warn("[ModuleConfig] 读取设置 ${setting.name} 失败: ${e.message}")
        }
    }

    private fun parseColor(element: JsonElement): Int? {
        if (!element.isJsonPrimitive) {
            return null
        }
        val primitive: JsonPrimitive = element.asJsonPrimitive
        if (!primitive.isString) {
            return primitive.asLong.toInt()
        }
        var text = primitive.asString.trim()
        if (text.startsWith("#")) {
            text = text.substring(1)
        }
        if (text.startsWith("0x", ignoreCase = true)) {
            text = text.substring(2)
        }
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

    override fun saveFile() {
        val jsonObject = JsonObject()
        for (module in Oxygen.moduleManager.modules) {
            if (!filter(module)) {
                continue
            }
            val jsonModule = JsonObject()
            jsonModule.addProperty("Toggled", module.toggle)
            jsonModule.addProperty("Key", module.keyCode.toString())
            if (module.settings.isNotEmpty()) {
                val jsonSetting = JsonObject()
                for (value in module.settings) {
                    when {
                        value.getBooleanValue() != null -> {
                            jsonSetting.addProperty(value.name, value.getBooleanValue()!!.value)
                        }
                        value.getNumberValue() != null -> {
                            jsonSetting.addProperty(value.name, value.getNumberValue()!!.value)
                        }
                        value.getModeValue() != null -> {
                            jsonSetting.addProperty(value.name, value.getModeValue()!!.value)
                        }
                        value.getTextValue() != null -> {
                            jsonSetting.addProperty(value.name, value.getTextValue()!!.value)
                        }
                        value.getColorValue() != null -> {
                            val color = value.getColorValue()!!.value
                            jsonSetting.addProperty(value.name, String.format("#%08X", color))
                        }
                        value.getListValue() != null -> {
                            val array = JsonArray()
                            for (item in value.getListValue()!!.value) {
                                array.add(JsonPrimitive(item))
                            }
                            jsonSetting.add(value.name, array)
                        }
                        value.getItemValue() != null -> {
                            val array = JsonArray()
                            for (stack in value.getItemValue()!!.value) {
                                val id = ItemSetting.idOf(stack) ?: continue
                                array.add(JsonPrimitive(id))
                            }
                            jsonSetting.add(value.name, array)
                        }
                    }
                }
                val jsonArray = JsonArray()
                jsonArray.add(jsonSetting)
                jsonModule.add("Settings", jsonArray)
            }
            jsonObject.add(module.name, jsonModule)
        }
        write(jsonObject)
    }
}
