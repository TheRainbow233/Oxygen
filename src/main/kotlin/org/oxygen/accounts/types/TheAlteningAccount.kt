package org.oxygen.accounts.types

import org.oxygen.accounts.Account
import org.oxygen.accounts.AccountException
import org.oxygen.accounts.AccountHttp
import org.oxygen.accounts.AccountType
import org.oxygen.accounts.TokenAccount
import com.google.gson.JsonObject
import org.oxygen.utils.Lang
import java.util.UUID

class TheAlteningAccount(token: String) : Account<TheAlteningAccount>(AccountType.TheAltening, token), TokenAccount {

    private var alteningToken: String = token
    private var accessToken: String? = null

    override fun fetchInfo(): Boolean {
        val token = alteningToken.trim()
        if (token.isBlank()) {
            lastError = Lang.tr("account.error.altening_need_token")
            return false
        }
        return try {
            val body = JsonObject().apply {
                addProperty("agent", "MINECRAFT")
                addProperty("username", token)
                addProperty("password", "Meteor on Crack!")
                addProperty("clientToken", UUID.randomUUID().toString())
                addProperty("requestUser", true)
            }
            val res = AccountHttp.postJson("$API_HOST/authenticate", body.toString())
            if (!res.ok) {
                lastError = AccountHttp.errorMessage(res, Lang.tr("account.error.altening_auth_http", res.code))
                verified = false
                return false
            }
            val obj = res.json()
            val newAccessToken = obj.get("accessToken")?.asString
            val profile = obj.getAsJsonObject("selectedProfile")
            val id = profile?.get("id")?.asString
            val name = profile?.get("name")?.asString
            if (newAccessToken.isNullOrBlank() || id.isNullOrBlank() || name.isNullOrBlank()) {
                lastError = Lang.tr("account.error.altening_incomplete")
                verified = false
                return false
            }
            alteningToken = token
            accessToken = newAccessToken
            cache.username = name
            cache.uuid = normalizeUuid(id)
            verified = true
            lastError = null
            true
        } catch (e: AccountException) {
            lastError = e.message ?: Lang.tr("account.error.altening_auth_failed")
            verified = false
            false
        } catch (e: Exception) {
            lastError = Lang.tr("account.error.altening_auth_detail", e.message ?: e.javaClass.simpleName)
            verified = false
            false
        }
    }

    override fun login(): Boolean {
        val token = accessToken
        if (token.isNullOrBlank() || cache.username.isBlank() || cache.uuid.isBlank()) {
            lastError = Lang.tr("account.error.not_verified")
            return false
        }
        return applySession(cache.username, cache.uuid, token, "mojang")
    }

    override fun getToken(): String = alteningToken

    override fun write(obj: JsonObject) {
        super.write(obj)
        obj.addProperty("token", alteningToken)
    }

    override fun read(obj: JsonObject): TheAlteningAccount {
        super.read(obj)
        alteningToken = obj.get("token")?.asString ?: ""
        return this
    }

    override fun equals(other: Any?): Boolean {
        return other is TheAlteningAccount && other.alteningToken == alteningToken
    }

    override fun hashCode(): Int = alteningToken.hashCode()

    companion object {
        private const val API_HOST = "http://authserver.thealtening.com"
    }
}
