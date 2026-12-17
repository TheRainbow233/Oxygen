package org.oxygen.accounts.types

import org.oxygen.accounts.Account
import org.oxygen.accounts.AccountException
import org.oxygen.accounts.AccountHttp
import org.oxygen.accounts.AccountType
import org.oxygen.accounts.TokenAccount
import com.google.gson.JsonObject
import org.oxygen.utils.Lang

class SessionAccount(label: String) : Account<SessionAccount>(AccountType.Session, label), TokenAccount {

    private var accessToken: String = label

    override fun fetchInfo(): Boolean {
        val token = accessToken.trim()
        if (token.isBlank()) {
            lastError = Lang.tr("account.error.need_session_token")
            return false
        }
        return try {
            val res = AccountHttp.get("https://api.minecraftservices.com/minecraft/profile", token)
            if (!res.ok) {
                lastError = when (res.code) {
                    401, 403 -> Lang.tr("account.error.session_invalid")
                    404 -> Lang.tr("account.error.session_no_profile")
                    else -> AccountHttp.errorMessage(res, Lang.tr("account.error.session_verify_http", res.code))
                }
                verified = false
                return false
            }
            val obj = res.json()
            val id = obj.get("id")?.asString
            val username = obj.get("name")?.asString
            if (id.isNullOrBlank() || username.isNullOrBlank()) {
                lastError = Lang.tr("account.error.session_incomplete")
                verified = false
                return false
            }
            accessToken = token
            cache.username = username
            cache.uuid = normalizeUuid(id)
            name = username
            verified = true
            lastError = null
            true
        } catch (e: AccountException) {
            lastError = e.message ?: Lang.tr("accounts.error.verify_failed")
            verified = false
            false
        } catch (e: Exception) {
            lastError = Lang.tr("account.error.verify_failed_detail", e.message ?: e.javaClass.simpleName)
            verified = false
            false
        }
    }

    override fun getToken(): String = accessToken

    override fun write(obj: JsonObject) {
        super.write(obj)
        obj.addProperty("token", accessToken)
    }

    override fun read(obj: JsonObject): SessionAccount {
        super.read(obj)
        accessToken = obj.get("token")?.asString ?: ""
        return this
    }

    override fun equals(other: Any?): Boolean {
        return other is SessionAccount && other.accessToken == accessToken
    }

    override fun hashCode(): Int = accessToken.hashCode()
}
