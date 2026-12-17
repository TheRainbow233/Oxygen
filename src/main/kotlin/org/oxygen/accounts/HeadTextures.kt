package org.oxygen.accounts

import org.oxygen.managers.FileManager
import com.google.gson.JsonParser
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.texture.DynamicTexture
import net.minecraft.util.ResourceLocation
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.File
import java.util.Base64
import javax.imageio.ImageIO
import kotlin.math.roundToInt

object HeadTextures {

    private const val SIZE = 64
    private const val CORNER_RADIUS = 14f

    private val cache = HashMap<String, ResourceLocation>()
    private val skinPalettes = intArrayOf(
        0xD9A17C, 0xE7B58D, 0xF0C3A0, 0xD8A57F, 0xE2B592, 0xC98F6B, 0xF2CBA6, 0xD3A07B
    )
    private val hairPalettes = intArrayOf(
        0x2F3B52, 0x3C6D49, 0x5D4599, 0x1F6D61, 0x4F617C, 0x6B4A3A, 0x2C3E50, 0x7A3E3E
    )
    private val shirtPalettes = intArrayOf(
        0x6B8AF6, 0x8BB6FF, 0xC9B6FF, 0x7FD9CB, 0xC9D6EA, 0xF2A6A0, 0x9BD08F, 0xF0C36B
    )

    fun defaultHead(name: String): ResourceLocation {
        val mc = Minecraft.getMinecraft()
        val key = "default_" + Integer.toHexString(name.lowercase().hashCode())
        cache[key]?.let { return it }
        val image = generateDefaultHead(name)
        val location = ResourceLocation("oxygen", "heads/$key")
        mc.renderEngine.loadTexture(location, DynamicTexture(image))
        cache[key] = location
        return location
    }

    fun register(uuid: String, name: String, image: BufferedImage?): ResourceLocation {
        val mc = Minecraft.getMinecraft()
        val id = uuid.replace("-", "").lowercase()
        val key = if (id.length == 32) id else "default_" + Integer.toHexString(name.lowercase().hashCode())
        cache[key]?.let { return it }
        val img = image ?: generateDefaultHead(name)
        val location = ResourceLocation("oxygen", "heads/$key")
        mc.renderEngine.loadTexture(location, DynamicTexture(img))
        cache[key] = location
        return location
    }

    fun loadHeadImage(uuid: String): BufferedImage? {
        val id = uuid.replace("-", "").lowercase()
        if (id.length != 32) return null
        val dir = FileManager.headCacheDir()
        val file = File(dir, "$id.png")
        if (file.isFile) {
            runCatching { ImageIO.read(file) }.getOrNull()?.let { return it }
        }
        return try {
            val res = AccountHttp.get("https://sessionserver.mojang.com/session/minecraft/profile/$id")
            if (!res.ok) return null
            val obj = res.json()
            val props = obj.getAsJsonArray("properties") ?: return null
            val encoded = props.firstOrNull()?.asJsonObject?.get("value")?.asString ?: return null
            val decoded = String(Base64.getDecoder().decode(encoded), Charsets.UTF_8)
            val textures = JsonParser().parse(decoded).asJsonObject.getAsJsonObject("textures") ?: return null
            val skin = textures.getAsJsonObject("SKIN") ?: return null
            val url = skin.get("url")?.asString ?: return null
            val raw = ImageIO.read(ByteArrayInputStream(AccountHttp.getBytes(url))) ?: return null
            val head = cropHead(raw)
            runCatching { ImageIO.write(head, "png", file) }
            head
        } catch (_: Throwable) {
            null
        }
    }

    private fun cropHead(skin: BufferedImage): BufferedImage {
        val out = BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB)
        val g = out.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR)
        g.drawImage(skin, 0, 0, SIZE, SIZE, 8, 8, 16, 16, null)
        if (skin.width >= 64 && skin.height >= 64) {
            g.drawImage(skin, 0, 0, SIZE, SIZE, 40, 8, 48, 16, null)
        }
        g.dispose()
        return roundCorners(out)
    }

    private fun generateDefaultHead(name: String): BufferedImage {
        val hash = name.lowercase().hashCode()
        val skin = skinPalettes[(hash and 0x7FFFFFFF) % skinPalettes.size]
        val hair = hairPalettes[((hash shr 4) and 0x7FFFFFFF) % hairPalettes.size]
        val shirt = shirtPalettes[((hash shr 8) and 0x7FFFFFFF) % shirtPalettes.size]

        val out = BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB)
        val g = out.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR)
        val pixel = 8
        for (y in 0 until 8) {
            for (x in 0 until 8) {
                val color = when {
                    y >= 6 && x in 1..6 -> shirt
                    y <= 1 -> hair
                    x == 0 || x == 7 -> hair
                    y in 2..5 && x in 1..6 -> skin
                    else -> hair
                }
                g.color = java.awt.Color(color, false)
                g.fillRect(x * pixel, y * pixel, pixel, pixel)
            }
        }
        // eyes
        g.color = java.awt.Color(0x2A3446, false)
        g.fillRect(2 * pixel, 3 * pixel, pixel, pixel)
        g.fillRect(5 * pixel, 3 * pixel, pixel, pixel)
        // mouth
        g.color = java.awt.Color(darken(skin, 0.82f), false)
        g.fillRect(3 * pixel, 5 * pixel, 2 * pixel, pixel)
        g.dispose()
        return roundCorners(out)
    }

    private fun darken(color: Int, factor: Float): Int {
        val r = (((color shr 16) and 0xFF) * factor).roundToInt().coerceIn(0, 255)
        val gr = (((color shr 8) and 0xFF) * factor).roundToInt().coerceIn(0, 255)
        val b = ((color and 0xFF) * factor).roundToInt().coerceIn(0, 255)
        return (r shl 16) or (gr shl 8) or b
    }

    private fun roundCorners(image: BufferedImage): BufferedImage {
        val out = BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB)
        val r = CORNER_RADIUS
        for (y in 0 until SIZE) {
            for (x in 0 until SIZE) {
                val px = x + 0.5f
                val py = y + 0.5f
                val cx = px.coerceIn(r, SIZE - r)
                val cy = py.coerceIn(r, SIZE - r)
                val dist = kotlin.math.sqrt((px - cx) * (px - cx) + (py - cy) * (py - cy))
                val argb = image.getRGB(x, y)
                val alpha = ((argb ushr 24) and 0xFF) * ((r - dist + 0.5f).coerceIn(0f, 1f))
                out.setRGB(x, y, (argb and 0xFFFFFF) or ((alpha.roundToInt().coerceIn(0, 255)) shl 24))
            }
        }
        return out
    }
}
