package org.oxygen.accounts.types

import org.oxygen.accounts.Account
import org.oxygen.accounts.AccountException
import org.oxygen.accounts.AccountType
import org.oxygen.accounts.MicrosoftLogin
import com.google.gson.JsonObject
import org.oxygen.utils.Lang

class MicrosoftAccount(refreshToken: String) : Account<MicrosoftAccount>(AccountType.Microsoft, refreshToken) {

    private var refreshToken: String = refreshToken
    private var mcToken: String? = null

    internal fun applyData(data: MicrosoftLogin.LoginData) {
        refreshToken = data.newRefreshToken
        name = refreshToken
        mcToken = data.mcToken
        cache.username = data.username
        cache.uuid = normalizeUuid(data.uuid)
        verified = true
        lastError = null
    }

    override fun fetchInfo(): Boolean {
        val token = refreshToken.trim()
        if (token.isBlank()) {
            lastError = Lang.tr("account.error.ms_missing_refresh_token")
            return false
        }
        return try {
            val data = MicrosoftLogin.login(token)
            if (!data.isGood()) {
                lastError = Lang.tr("account.error.ms_verify_failed")
                verified = false
                return false
            }
            refreshToken = data.newRefreshToken
            name = refreshToken
            mcToken = data.mcToken
            cache.username = data.username
            cache.uuid = normalizeUuid(data.uuid)
            verified = true
            lastError = null
            true
        } catch (e: AccountException) {
            lastError = e.message ?: Lang.tr("account.error.ms_verify_failed")
            verified = false
            false
        } catch (e: Exception) {
            lastError = Lang.tr("account.error.ms_verify_detail", e.message ?: e.javaClass.simpleName)
            verified = false
            false
        }
    }

    override fun login(): Boolean {
        val token = mcToken ?: run {
            if (!fetchInfo()) return false
            mcToken
        }
        if (token.isNullOrBlank() || cache.username.isBlank() || cache.uuid.isBlank()) {
            lastError = Lang.tr("account.error.not_verified")
            return false
        }
        return applySession(cache.username, cache.uuid, token, "mojang")
    }

    override fun write(obj: JsonObject) {
        super.write(obj)
        obj.addProperty("token", refreshToken)
    }

    override fun read(obj: JsonObject): MicrosoftAccount {
        super.read(obj)
        refreshToken = obj.get("token")?.asString ?: name
        name = refreshToken
        return this
    }

    override fun equals(other: Any?): Boolean {
        return other is MicrosoftAccount && other.refreshToken == refreshToken
    }

    override fun hashCode(): Int = refreshToken.hashCode()
}
