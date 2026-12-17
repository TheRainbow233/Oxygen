package org.oxygen.utils

import org.oxygen.managers.FileManager
import net.minecraft.client.Minecraft
import java.io.File
import java.util.concurrent.ConcurrentHashMap

object Lang {

    private const val FALLBACK_LOCALE = "en_us"
    private const val RESOURCE_ROOT = "/assets/oxygen/lang/"

    private val cache = ConcurrentHashMap<String, Map<String, String>>()
    private val externalLocales = ConcurrentHashMap.newKeySet<String>()

    private fun readLines(stream: java.io.InputStream): LinkedHashMap<String, String> {
        val entries = LinkedHashMap<String, String>()
        stream.bufferedReader(Charsets.UTF_8).use { reader ->
            reader.forEachLine { raw ->
                val line = raw.trim()
                if (line.isEmpty() || line.startsWith("#")) return@forEachLine
                val split = line.indexOf('=')
                if (split <= 0) return@forEachLine
                entries[line.substring(0, split).trim()] = line.substring(split + 1).trim()
            }
        }
        return entries
    }

    private fun readLocale(locale: String): Map<String, String>? {
        val stream = Lang::class.java.getResourceAsStream("$RESOURCE_ROOT$locale.lang") ?: return null
        return readLines(stream)
    }

    private fun loadBuiltIn(locale: String): Map<String, String> =
        cache.getOrPut("builtin:$locale") { readLocale(locale) ?: emptyMap() }

    private fun externalFile(locale: String): File = File(FileManager.langDir(), "$locale.lang")

    private fun ensureExternalTemplate(locale: String) {
        val file = externalFile(locale)
        if (file.exists()) return
        val keys = loadBuiltIn(FALLBACK_LOCALE).keys
        val builder = StringBuilder()
        builder.append("# Oxygen translation file (").append(locale).append(")\n")
        builder.append("# Fill in values after '='. Empty or missing entries fall back to English.\n")
        for (key in keys) {
            builder.append(key).append("=\n")
        }
        FileManager.writeText(file, builder.toString())
    }

    private fun loadExternal(locale: String): Map<String, String> {
        if (externalLocales.add(locale)) {
            ensureExternalTemplate(locale)
        }
        val file = externalFile(locale)
        if (!file.isFile) return emptyMap()
        return try {
            readLines(file.inputStream())
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun load(locale: String): Map<String, String> {
        if (locale == FALLBACK_LOCALE) return loadBuiltIn(FALLBACK_LOCALE)
        if (locale == "zh_cn") return loadBuiltIn("zh_cn")
        return cache.getOrPut("external:$locale") {
            val fallback = loadBuiltIn(FALLBACK_LOCALE)
            val external = loadExternal(locale)
            val merged = LinkedHashMap<String, String>(fallback)
            for ((key, value) in external) {
                if (value.isNotEmpty()) {
                    merged[key] = value
                }
            }
            merged
        }
    }

    private fun currentLocale(): String {
        val mc = Minecraft.getMinecraft() ?: return FALLBACK_LOCALE
        val code = mc.gameSettings?.language?.lowercase()?.replace('-', '_') ?: FALLBACK_LOCALE
        return when {
            code.startsWith("zh") -> "zh_cn"
            code.startsWith("en") -> FALLBACK_LOCALE
            else -> code
        }
    }

    fun tr(key: String): String {
        val locale = currentLocale()
        return load(locale)[key] ?: loadBuiltIn(FALLBACK_LOCALE)[key] ?: key
    }

    fun tr(key: String, vararg args: Any?): String = String.format(tr(key), *args)
}
