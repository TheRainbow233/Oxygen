package org.oxygen.file.files

import org.oxygen.file.FileConfig
import org.oxygen.gui.hud.HudElement
import org.oxygen.gui.hud.HudManager
import com.google.gson.JsonObject

class HudConfig : FileConfig("HUD") {

    override fun openFile() {
        val jsonElement = readJsonFile() ?: return
        if (!jsonElement.isJsonObject) {
            return
        }
        val jsonObject = jsonElement.asJsonObject
        HudManager.elements.forEach { element ->
            if (jsonObject.has(element.id)) {
                val jsonValue = jsonObject[element.id].asJsonObject
                val anchorX = if (jsonValue.has("AnchorX")) jsonValue["AnchorX"].asFloat else return@forEach
                val anchorY = if (jsonValue.has("AnchorY")) jsonValue["AnchorY"].asFloat else return@forEach
                val anchorH = jsonValue.safeEnum("AnchorH", HudElement.AnchorH.Left)
                val anchorV = jsonValue.safeEnum("AnchorV", HudElement.AnchorV.Top)
                element.applyLayout(anchorH, anchorV, anchorX, anchorY)
                element.visible = if (jsonValue.has("Visible")) jsonValue["Visible"].asBoolean else true
            }
        }
    }

    override fun saveFile() {
        val jsonObject = JsonObject()
        HudManager.elements.forEach { element ->
            if (!element.placed) {
                return@forEach
            }
            val jsonValue = JsonObject()
            jsonValue.addProperty("AnchorH", element.horizontalAnchor.name)
            jsonValue.addProperty("AnchorV", element.verticalAnchor.name)
            jsonValue.addProperty("AnchorX", element.anchorX)
            jsonValue.addProperty("AnchorY", element.anchorY)
            jsonValue.addProperty("Visible", element.visible)
            jsonObject.add(element.id, jsonValue)
        }
        write(jsonObject)
    }

    private inline fun <reified T : Enum<T>> JsonObject.safeEnum(key: String, fallback: T): T {
        val value = get(key) ?: return fallback
        return runCatching { enumValueOf<T>(value.asString) }.getOrDefault(fallback)
    }
}
