package org.oxygen.gui.hud

import org.oxygen.Oxygen
import org.oxygen.file.files.HudConfig
import net.minecraft.client.gui.ScaledResolution
import java.util.concurrent.CopyOnWriteArrayList

object HudManager {

    val elements = CopyOnWriteArrayList<HudElement>()

    @JvmStatic
    var editorOpen = false

    fun register(element: HudElement) {
        if (get(element.id) == null) {
            elements.add(element)
        }
    }

    fun get(id: String): HudElement? = elements.firstOrNull { it.id == id }

    @JvmStatic
    fun render(sr: ScaledResolution) {
        if (editorOpen) {
            return
        }
        renderAll(sr)
    }

    @JvmStatic
    fun renderAll(sr: ScaledResolution) {
        elements.forEach { element ->
            element.updatePosition(sr)
            if (element.visible) {
                element.render(sr)
            }
        }
    }

    @JvmStatic
    fun save() {
        Oxygen.filemanager.save<HudConfig>()
    }
}
