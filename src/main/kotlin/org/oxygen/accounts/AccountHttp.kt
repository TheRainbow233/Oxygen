package org.oxygen.accounts

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import org.oxygen.utils.Lang
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

object AccountHttp {

    data class Response(val code: Int, val body: String) {
        val ok: Boolean get() = code in 200..299

        fun json(): JsonObject {
            return try {
                JsonParser().parse(body).asJsonObject
            } catch (e: Exception) {
                throw AccountException(Lang.tr("account.error.http", code))
            }
        }
    }

    fun request(
        method: String,
        url: String,
        body: String? = null,
        contentType: String? = null,
        bearer: String? = null,
        timeoutMs: Int = 12000
    ): Response {
        var connection: HttpURLConnection? = null
        try {
            connection = URL(url).openConnection() as HttpURLConnection
            connection.requestMethod = method
            connection.connectTimeout = timeoutMs
            connection.readTimeout = timeoutMs
            connection.instanceFollowRedirects = true
            connection.setRequestProperty("User-Agent", "Mozilla/5.0")
            connection.setRequestProperty("Accept", "application/json")
            if (bearer != null) {
                connection.setRequestProperty("Authorization", "Bearer $bearer")
            }
            if (contentType != null) {
                connection.setRequestProperty("Content-Type", contentType)
            }
            if (body != null) {
                connection.doOutput = true
                val bytes = body.toByteArray(StandardCharsets.UTF_8)
                connection.setFixedLengthStreamingMode(bytes.size)
                connection.outputStream.use { it.write(bytes) }
            }
            val code = connection.responseCode
            val stream: InputStream? = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.use { readAll(it) } ?: ""
            return Response(code, text)
        } catch (e: AccountException) {
            throw e
        } catch (e: Exception) {
            throw AccountException(Lang.tr("account.error.network", e.message ?: e.javaClass.simpleName))
        } finally {
            connection?.disconnect()
        }
    }

    fun get(url: String, bearer: String? = null): Response = request("GET", url, bearer = bearer)

    fun getJson(url: String, bearer: String? = null): JsonObject = get(url, bearer).let { res ->
        if (!res.ok) throw AccountException(errorMessage(res, Lang.tr("account.error.request_failed", res.code)))
        res.json()
    }

    fun postJson(url: String, json: String, bearer: String? = null): Response =
        request("POST", url, json, "application/json", bearer)

    fun postForm(url: String, form: Map<String, String>): Response {
        val encoded = form.entries.joinToString("&") { (k, v) ->
            URLEncoder.encode(k, "UTF-8") + "=" + URLEncoder.encode(v, "UTF-8")
        }
        return request("POST", url, encoded, "application/x-www-form-urlencoded")
    }

    fun getBytes(url: String): ByteArray {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 8000
            connection.readTimeout = 8000
            connection.instanceFollowRedirects = true
            connection.setRequestProperty("User-Agent", "Mozilla/5.0")
            if (connection.responseCode !in 200..299) {
                throw AccountException(Lang.tr("account.error.download_failed", connection.responseCode))
            }
            return connection.inputStream.use { readBytes(it) }
        } finally {
            connection.disconnect()
        }
    }

    fun errorMessage(res: Response, fallback: String): String {
        return try {
            val obj = JsonParser().parse(res.body).asJsonObject
            val desc = obj.get("error_description")?.asString
                ?: obj.get("errorMessage")?.asString
                ?: obj.get("message")?.asString
                ?: obj.get("error")?.asString
            if (!desc.isNullOrBlank()) desc else fallback
        } catch (e: Exception) {
            fallback
        }
    }

    private fun readAll(input: InputStream): String {
        return String(readBytes(input), StandardCharsets.UTF_8)
    }

    private fun readBytes(input: InputStream): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }
}
