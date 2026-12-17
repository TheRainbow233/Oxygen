package org.oxygen.managers

import org.oxygen.Oxygen
import org.oxygen.file.FileConfig
import org.oxygen.file.files.ClientConfig
import org.oxygen.file.files.HudConfig
import org.oxygen.file.files.ModuleConfig
import java.io.File
import java.nio.charset.StandardCharsets

class FileManager {

    @PublishedApi
    internal val configs = LinkedHashMap<String, FileConfig>()

    val files: List<FileConfig> get() = configs.values.toList()

    init {
        ensureRoot()
        register(ModuleConfig())
        register(ClientConfig())
        register(HudConfig())
    }

    fun <T : FileConfig> register(config: T): T {
        configs[config.name] = config
        return config
    }

    fun get(name: String): FileConfig? = configs[name]

    inline fun <reified T : FileConfig> get(): T? = configs.values.firstOrNull { it is T } as? T

    fun loadAll() {
        configs.values.forEach { load(it) }
    }

    fun load(config: FileConfig) {
        if (!config.hasConfig()) {
            config.saveFile()
        } else {
            config.openFile()
        }
    }

    fun saveAll() {
        configs.values.forEach { it.saveFile() }
    }

    fun save(config: FileConfig) {
        config.saveFile()
    }

    inline fun <reified T : FileConfig> save() {
        get<T>()?.saveFile()
    }

    companion object {
        @JvmStatic
        val path: File = File(System.getProperty("user.dir"), "${Oxygen.NAME}-1.8.9")

        @JvmStatic
        fun ensureRoot(): File {
            if (!path.exists()) {
                path.mkdirs()
            }
            return path
        }

        @JvmStatic
        fun file(name: String): File {
            ensureRoot()
            return File(path, name)
        }

        @JvmStatic
        fun dir(name: String): File {
            val dir = File(ensureRoot(), name)
            if (!dir.exists()) {
                dir.mkdirs()
            }
            return dir
        }

        @JvmStatic
        fun langDir(): File = dir("lang")

        @JvmStatic
        fun fontDir(): File = dir("Font")

        @JvmStatic
        fun headCacheDir(): File = dir("cache/heads")

        @JvmStatic
        fun readText(file: File): String? {
            if (!file.isFile) return null
            return try {
                file.readText(StandardCharsets.UTF_8)
            } catch (_: Exception) {
                null
            }
        }

        @JvmStatic
        fun writeText(file: File, text: String) {
            ensureRoot()
            file.parentFile?.mkdirs()
            val temp = File(file.parentFile, file.name + ".tmp")
            try {
                temp.writeText(text, StandardCharsets.UTF_8)
                if (file.exists() && !file.delete()) {
                    file.writeText(text, StandardCharsets.UTF_8)
                    temp.delete()
                } else if (!temp.renameTo(file)) {
                    file.writeText(text, StandardCharsets.UTF_8)
                    temp.delete()
                }
            } catch (e: Exception) {
                Oxygen.logger.warn("[FileManager] 写入 ${file.name} 失败: ${e.message}")
            }
        }
    }
}
