package org.oxygen.utils

import org.oxygen.Oxygen
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.texture.DynamicTexture
import net.minecraft.util.ResourceLocation
import java.awt.image.BufferedImage
import java.io.InputStream
import java.util.concurrent.ConcurrentHashMap
import javax.imageio.ImageIO

/**
 * Oxygen 自有资源加载入口。
 *
 * 资源统一放在 jar 内 `/assets/oxygen/` 下，但 Oxygen 以 coremod 方式加载（无 @Mod），
 * FML 不会为它注册 FMLFileResourcePack，因此 1.8.9 的资源管理器里不存在 `oxygen` 域，
 * 走 resourceManager / textureManager 直接按 ResourceLocation 加载会抛 FileNotFoundException。
 * 这里统一从 classpath 读流：文本类资源直接给流，贴图用 DynamicTexture 注册进 TextureManager。
 */
object Assets {

    const val DOMAIN = "oxygen"
    private const val ROOT = "/assets/oxygen/"

    private val loadedTextures = ConcurrentHashMap<String, ResourceLocation>()

    @JvmStatic
    fun stream(path: String): InputStream? = Assets::class.java.getResourceAsStream(ROOT + path)

    @JvmStatic
    fun exists(path: String): Boolean = stream(path)?.use { true } ?: false

    /**
     * 读取 jar 内贴图并注册为 `oxygen:<path>`。
     * 需在客户端线程调用（涉及 GL 上传）。重复调用返回同一个 ResourceLocation。
     * 资源缺失或解码失败时注册一张透明占位贴图并返回其位置，避免每帧抛异常刷屏。
     */
    @JvmStatic
    fun texture(path: String): ResourceLocation {
        loadedTextures[path]?.let { return it }
        val stream = stream(path)
        val image = stream?.use { runCatching { ImageIO.read(it) }.getOrNull() }
        if (image == null) {
            Oxygen.logger.warn("[OxygenAssets] 贴图不可用，改用透明占位：$ROOT$path")
        }
        val location = ResourceLocation(DOMAIN, path)
        val texture = if (image != null) {
            DynamicTexture(image)
        } else {
            DynamicTexture(BufferedImage(2, 2, BufferedImage.TYPE_INT_ARGB))
        }
        Minecraft.getMinecraft().textureManager.loadTexture(location, texture)
        loadedTextures[path] = location
        return location
    }
}
