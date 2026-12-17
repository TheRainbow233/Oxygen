package org.oxygen.file.files

import org.oxygen.managers.FileManager
import org.oxygen.module.Category
import com.google.gson.JsonParser

class ClientConfig : ModuleConfig("clientsetting", { it.category == Category.ClientSetting }) {

    override fun saveFile() {
        if (!hasConfig()) {
            val legacy = FileManager.file("Module.json")
            val legacyText = FileManager.readText(legacy)
            if (legacyText != null) {
                try {
                    val element = JsonParser().parse(legacyText)
                    if (element.isJsonObject) {
                        applyJson(element.asJsonObject)
                    }
                } catch (_: Exception) {
                }
            }
        }
        super.saveFile()
    }
}
