package org.oxygen.utils

import org.apache.http.client.methods.HttpGet
import org.apache.http.impl.client.HttpClients
import org.apache.http.util.EntityUtils
import java.io.IOException

object WebUtils {
    @Throws(IOException::class)
    fun sendGet(url: String): String {
        val httpClient = HttpClients.createDefault()

        httpClient.use { httpClient ->
            val httpGet = HttpGet(url)

            httpGet.addHeader("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
            val response = httpClient.execute(httpGet)
            val content = EntityUtils.toString(response.entity, "UTF-8")

            return content
        }
    }
}
