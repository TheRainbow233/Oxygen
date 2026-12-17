package org.oxygen.accounts

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonPrimitive
import org.oxygen.utils.Lang

object MicrosoftLogin {

    private const val CLIENT_ID = "c36a9fb6-4f2a-41ff-90bd-ae7cc92031eb"
    private const val SCOPE = "XboxLive.signin offline_access"
    private const val DEVICE_CODE_URL = "https://login.microsoftonline.com/consumers/oauth2/v2.0/devicecode"
    private const val TOKEN_URL = "https://login.microsoftonline.com/consumers/oauth2/v2.0/token"

    class LoginData(
        val mcToken: String,
        val newRefreshToken: String,
        val uuid: String,
        val username: String
    ) {
        fun isGood(): Boolean = mcToken.isNotBlank() && username.isNotBlank() && uuid.isNotBlank()
    }

    data class DeviceCode(
        val deviceCode: String,
        val userCode: String,
        val verificationUri: String,
        val intervalSec: Int,
        val expiresInSec: Int
    )

    fun requestDeviceCode(): DeviceCode {
        val res = AccountHttp.postForm(
            DEVICE_CODE_URL,
            mapOf("client_id" to CLIENT_ID, "scope" to SCOPE)
        )
        if (!res.ok) {
            throw AccountException(AccountHttp.errorMessage(res, Lang.tr("account.error.ms_device_code", res.code)))
        }
        val obj = res.json()
        val deviceCode = obj.get("device_code")?.asString ?: throw AccountException(Lang.tr("account.error.ms_response"))
        val userCode = obj.get("user_code")?.asString ?: throw AccountException(Lang.tr("account.error.ms_response"))
        val uri = obj.get("verification_uri")?.asString
            ?: obj.get("verification_url")?.asString
            ?: "https://microsoft.com/link"
        val interval = obj.get("interval")?.asInt ?: 5
        val expires = obj.get("expires_in")?.asInt ?: 900
        return DeviceCode(deviceCode, userCode, uri, interval, expires)
    }

    fun pollDeviceLogin(code: DeviceCode, cancelled: () -> Boolean): LoginData? {
        val deadline = System.currentTimeMillis() + code.expiresInSec.coerceAtLeast(60) * 1000L
        var intervalMs = code.intervalSec.coerceAtLeast(2) * 1000L
        while (System.currentTimeMillis() < deadline) {
            if (cancelled()) return null
            val res = AccountHttp.postForm(
                TOKEN_URL,
                mapOf(
                    "grant_type" to "urn:ietf:params:oauth:grant-type:device_code",
                    "client_id" to CLIENT_ID,
                    "device_code" to code.deviceCode
                )
            )
            if (res.ok) {
                val obj = res.json()
                val access = obj.get("access_token")?.asString
                    ?: throw AccountException(Lang.tr("account.error.ms_missing_access"))
                val refresh = obj.get("refresh_token")?.asString
                    ?: throw AccountException(Lang.tr("account.error.ms_missing_refresh"))
                return xboxToMinecraft(access, refresh)
            }
            val errObj = runCatching { res.json() }.getOrNull()
            val err = errObj?.get("error")?.asString ?: "unknown_error"
            when (err) {
                "authorization_pending" -> Unit
                "slow_down" -> intervalMs += 5000L
                "expired_token" -> throw AccountException(Lang.tr("account.error.ms_expired"))
                "authorization_declined" -> throw AccountException(Lang.tr("account.error.ms_declined"))
                "bad_verification_code" -> throw AccountException(Lang.tr("account.error.ms_bad_code"))
                else -> throw AccountException(
                    errObj?.get("error_description")?.asString ?: Lang.tr("account.error.ms_failed", err)
                )
            }
            val end = System.currentTimeMillis() + intervalMs
            while (System.currentTimeMillis() < end) {
                if (cancelled()) return null
                Thread.sleep(200)
            }
        }
        throw AccountException(Lang.tr("account.error.ms_expired"))
    }

    fun login(refreshToken: String): LoginData {
        val res = AccountHttp.postForm(
            TOKEN_URL,
            mapOf(
                "client_id" to CLIENT_ID,
                "refresh_token" to refreshToken,
                "grant_type" to "refresh_token",
                "scope" to SCOPE
            )
        )
        if (!res.ok) {
            throw AccountException(AccountHttp.errorMessage(res, Lang.tr("account.error.ms_refresh_failed", res.code)))
        }
        val obj = res.json()
        val access = obj.get("access_token")?.asString ?: throw AccountException(Lang.tr("account.error.ms_refresh_failed_plain"))
        val newRefresh = obj.get("refresh_token")?.asString ?: refreshToken
        return xboxToMinecraft(access, newRefresh)
    }

    private fun xboxToMinecraft(msAccessToken: String, refreshToken: String): LoginData {
        val xblBody = JsonObject().apply {
            add("Properties", JsonObject().apply {
                addProperty("AuthMethod", "RPS")
                addProperty("SiteName", "user.auth.xboxlive.com")
                addProperty("RpsTicket", "d=$msAccessToken")
            })
            addProperty("RelyingParty", "http://auth.xboxlive.com")
            addProperty("TokenType", "JWT")
        }
        val xblRes = AccountHttp.postJson("https://user.auth.xboxlive.com/user/authenticate", xblBody.toString())
        if (!xblRes.ok) throw AccountException(Lang.tr("account.error.xbl_failed"))
        val xblObj = xblRes.json()
        val xblToken = xblObj.get("Token")?.asString ?: throw AccountException(Lang.tr("account.error.xbl_failed"))
        val uhs = xblObj.getAsJsonObject("DisplayClaims")
            ?.getAsJsonArray("xui")
            ?.firstOrNull()
            ?.asJsonObject
            ?.get("uhs")
            ?.asString
            ?: throw AccountException(Lang.tr("account.error.xbl_response"))

        val xstsBody = JsonObject().apply {
            add("Properties", JsonObject().apply {
                addProperty("SandboxId", "RETAIL")
                add("UserTokens", JsonArray().apply { add(JsonPrimitive(xblToken)) })
            })
            addProperty("RelyingParty", "rp://api.minecraftservices.com/")
            addProperty("TokenType", "JWT")
        }
        val xstsRes = AccountHttp.postJson("https://xsts.auth.xboxlive.com/xsts/authorize", xstsBody.toString())
        if (!xstsRes.ok) {
            val errObj = runCatching { xstsRes.json() }.getOrNull()
            val xerr = errObj?.get("XErr")?.asLong
            throw AccountException(xstsError(xerr))
        }
        val xstsToken = xstsRes.json().get("Token")?.asString ?: throw AccountException(Lang.tr("account.error.xbox_auth_failed"))

        val mcBody = JsonObject().apply { addProperty("identityToken", "XBL3.0 x=$uhs;$xstsToken") }
        val mcRes = AccountHttp.postJson(
            "https://api.minecraftservices.com/authentication/login_with_xbox",
            mcBody.toString()
        )
        if (!mcRes.ok) throw AccountException(Lang.tr("account.error.mc_login_failed"))
        val mcToken = mcRes.json().get("access_token")?.asString
            ?: throw AccountException(Lang.tr("account.error.mc_missing_token"))

        val profileRes = AccountHttp.get("https://api.minecraftservices.com/minecraft/profile", mcToken)
        if (!profileRes.ok) {
            throw AccountException(
                if (profileRes.code == 404) Lang.tr("account.error.no_java_profile")
                else Lang.tr("account.error.profile_failed", profileRes.code)
            )
        }
        val profile = profileRes.json()
        val id = profile.get("id")?.asString ?: throw AccountException(Lang.tr("account.error.mc_missing_uuid"))
        val name = profile.get("name")?.asString ?: throw AccountException(Lang.tr("account.error.mc_missing_name"))
        return LoginData(mcToken, refreshToken, id, name)
    }

    private fun xstsError(xerr: Long?): String = when (xerr) {
        2148916233L -> Lang.tr("account.error.xsts_no_xbox")
        2148916235L -> Lang.tr("account.error.xsts_region")
        2148916236L, 2148916237L -> Lang.tr("account.error.xsts_adult")
        2148916238L -> Lang.tr("account.error.xsts_family")
        else -> Lang.tr("account.error.xsts_unknown", xerr ?: Lang.tr("account.error.xsts_unknown_err"))
    }
}
