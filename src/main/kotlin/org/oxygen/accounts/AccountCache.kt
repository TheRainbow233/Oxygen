package org.oxygen.accounts

import com.google.gson.JsonObject
import net.minecraft.client.Minecraft
import net.minecraft.util.ResourceLocation
import java.awt.image.BufferedImage

class AccountCache {

    var username: String = ""
    var uuid: String = ""

    @Volatile
    private var headTexture: ResourceLocation? = null

    @Volatile
    private var loadingHead: Boolean = false

    fun getHeadTexture(displayName: String): ResourceLocation {
        return headTexture ?: HeadTextures.defaultHead(displayName)
    }

    fun loadHead(online: Boolean = true, callback: (() -> Unit)? = null) {
        if (headTexture != null) {
            if (callback != null) Minecraft.getMinecraft().addScheduledTask(callback)
            return
        }
        if (loadingHead) return
        loadingHead = true
        val targetUuid = uuid
        val targetName = username.ifBlank { "Steve" }
        AccountExecutor.execute {
            val image = if (online && targetUuid.isNotBlank()) HeadTextures.loadHeadImage(targetUuid) else null
            Minecraft.getMinecraft().addScheduledTask {
                val location = HeadTextures.register(targetUuid, targetName, image)
                headTexture = location
                loadingHead = false
                callback?.invoke()
            }
        }
    }

    fun write(obj: JsonObject) {
        obj.addProperty("username", username)
        obj.addProperty("uuid", uuid)
    }

    fun read(obj: JsonObject) {
        username = obj.get("username")?.asString ?: ""
        uuid = obj.get("uuid")?.asString ?: ""
    }
}
