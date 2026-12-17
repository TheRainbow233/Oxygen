package org.oxygen.managers

import org.oxygen.Oxygen
import org.oxygen.gui.font.OFontRenderer
import org.oxygen.module.modules.client.Client
import net.minecraft.client.Minecraft
import net.minecraft.util.ResourceLocation
import java.awt.Font
import java.io.File

class FontManager {

    companion object {
        const val DEFAULT_FONT = "MiSans-Medium.ttf"

        private val SIZES = intArrayOf(10, 12, 13, 14, 15, 16, 17, 18, 20, 22, 30, 35, 40, 56)
        private val FONT_EXTENSIONS = setOf("ttf", "otf")
    }

    val fontDirectory: File = FileManager.fontDir()

    private val renderers = HashMap<String, MutableMap<Int, OFontRenderer>>()
    private val fonts = HashMap<String, Font>()
    private val loggedCustomFonts = HashSet<String>()

    var revision: Int = 0
        private set

    init {
        SIZES.forEach { size -> font(size) }
    }

    fun font(size: Int): OFontRenderer {
        val custom = resolveCustomFont()
        return if (custom != null) getFont(custom.absolutePath, size) else getFont(DEFAULT_FONT, size)
    }

    fun reload() {
        renderers.clear()
        fonts.clear()
        revision++
    }

    fun scanCustomFonts(): List<String> {
        if (!fontDirectory.exists()) {
            fontDirectory.mkdirs()
        }
        val files = fontDirectory.listFiles { file ->
            file.isFile && file.extension.lowercase() in FONT_EXTENSIONS
        } ?: return emptyList()
        return files.map { it.name }.sortedBy { it.lowercase() }
    }

    private fun resolveCustomFont(): File? {
        if (!Oxygen.isLoad) return null
        val module = Oxygen.moduleManager.getModule("Client") as? Client ?: return null
        val name = module.customFontName
        if (name.isBlank() || name.equals(Client.DEFAULT_FONT_OPTION, ignoreCase = true)) return null
        val file = File(fontDirectory, name)
        return if (file.isFile) file else null
    }

    fun getFont(name: String, size: Int, fontType: Int = Font.PLAIN): OFontRenderer {
        val rendererKey = "$name|$fontType"
        val bySize = renderers.getOrPut(rendererKey) { HashMap() }
        bySize[size]?.let { return it }

        Oxygen.logger.info("[OxygenFont] $name $size Loading...")
        val font = fonts.getOrPut("$name|$fontType|$size") { loadFont(name, fontType, size) }
        val keepPrivateUse = name.equals("icons.ttf", ignoreCase = true)
        val renderer = OFontRenderer(font, true, true, keepPrivateUse)
        bySize[size] = renderer
        return renderer
    }

    private fun loadFont(name: String, fontType: Int, size: Int): Font {
        val file = File(name)
        if (file.isAbsolute && file.isFile) {
            try {
                file.inputStream().use {
                    if (loggedCustomFonts.add(file.absolutePath)) {
                        Oxygen.logger.info("[OxygenFont] Using custom font: ${file.name}")
                    }
                    return Font.createFont(Font.TRUETYPE_FONT, it).deriveFont(fontType, size.toFloat())
                }
            } catch (e: Exception) {
                Oxygen.logger.warn("[OxygenFont] Custom font ${file.name} failed, falling back to default: ${e.message}")
            }
        }
        return try {
            val stream = Minecraft.getMinecraft().resourceManager
                .getResource(ResourceLocation("Oxygen/fonts/$name"))
                .inputStream
            stream.use {
                Font.createFont(Font.TRUETYPE_FONT, it).deriveFont(fontType, size.toFloat())
            }
        } catch (e: Exception) {
            System.err.println("[OxygenFont] 加载 $name ($size) 失败，回退到 SansSerif: ${e.message}")
            Font("SansSerif", fontType, size)
        }
    }
}
