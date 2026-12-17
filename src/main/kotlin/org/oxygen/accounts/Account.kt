package org.oxygen.accounts

import org.oxygen.accounts.types.CrackedAccount
import org.oxygen.accounts.types.MicrosoftAccount
import org.oxygen.accounts.types.SessionAccount
import org.oxygen.accounts.types.TheAlteningAccount
import com.google.gson.JsonObject
import org.oxygen.utils.Lang
import net.minecraft.client.Minecraft
import net.minecraft.util.Session

abstract class Account<T : Account<T>>(
    val type: AccountType,
    protected var name: String
) {

    val cache: AccountCache = AccountCache()

    @Volatile
    var lastError: String? = null

    @Volatile
    var verified: Boolean = false

    open val displayName: String
        get() = cache.username.ifEmpty {
            if (type == AccountType.Cracked) name else Lang.tr("account.unverified_name")
        }

    abstract fun fetchInfo(): Boolean

    open fun login(): Boolean {
        val username = cache.username
        val uuid = cache.uuid
        if (username.isBlank() || uuid.isBlank()) {
            lastError = Lang.tr("account.error.incomplete")
            return false
        }
        val token = if (this is TokenAccount) getToken() else ""
        return applySession(username, uuid, token, if (type == AccountType.Cracked) "legacy" else "mojang")
    }

    open fun write(obj: JsonObject) {
        obj.addProperty("type", type.name)
        obj.addProperty("name", name)
        val cacheObj = JsonObject()
        cache.write(cacheObj)
        obj.add("cache", cacheObj)
    }

    @Suppress("UNCHECKED_CAST")
    open fun read(obj: JsonObject): T {
        name = obj.get("name")?.asString ?: ""
        val cacheObj = obj.getAsJsonObject("cache")
        if (cacheObj != null) cache.read(cacheObj)
        return this as T
    }

    fun identityKey(): String {
        val identity = if (type == AccountType.Cracked) {
            displayName.lowercase()
        } else {
            cache.uuid.ifEmpty { cache.username.lowercase() }
        }
        return "${type.name}:$identity"
    }

    override fun hashCode(): Int = identityKey().hashCode()

    companion object {

        fun fromJson(obj: JsonObject): Account<*> {
            val type = AccountType.fromName(obj.get("type")?.asString)
                ?: throw AccountException(Lang.tr("account.error.unknown_type"))
            return when (type) {
                AccountType.Cracked -> CrackedAccount("").read(obj)
                AccountType.Microsoft -> MicrosoftAccount("").read(obj)
                AccountType.Session -> SessionAccount("").read(obj)
                AccountType.TheAltening -> TheAlteningAccount("").read(obj)
            }
        }

        fun normalizeUuid(uuid: String): String {
            val raw = uuid.trim()
            if (raw.length == 32 && raw.all { it.isLetterOrDigit() }) {
                return buildString {
                    for (i in 0 until 32) {
                        if (i == 8 || i == 12 || i == 16 || i == 20) append('-')
                        append(raw[i].lowercaseChar())
                    }
                }
            }
            return raw
        }

        fun applySession(username: String, uuid: String, token: String, sessionType: String): Boolean {
            return try {
                val mc = Minecraft.getMinecraft()
                mc.session = Session(username, normalizeUuid(uuid), token, sessionType)
                runCatching {
                    mc.skinManager.loadProfileTextures(mc.session.profile, null, false)
                }
                true
            } catch (e: Exception) {
                false
            }
        }
    }
}
