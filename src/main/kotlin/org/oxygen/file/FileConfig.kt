package org.oxygen.file

import org.oxygen.Oxygen
import org.oxygen.managers.FileManager
import com.google.gson.GsonBuilder
import com.google.gson.JsonElement
import com.google.gson.JsonParser
import java.io.File

abstract class FileConfig(val name: String) {

    val file: File = FileManager.file("$name.json")

    abstract fun openFile()

    abstract fun saveFile()

    fun readJsonFile(): JsonElement? {
        if (!file.isFile) return null
        return try {
            file.bufferedReader(Charsets.UTF_8).use { JsonParser().parse(it) }
        } catch (e: Exception) {
            Oxygen.logger.warn("[FileConfig] 读取 ${file.name} 失败: ${e.message}")
            null
        }
    }

    fun write(value: Any) {
        writeText(GSON.toJson(value))
    }

    fun writeText(data: String) {
        FileManager.writeText(file, data)
    }

    fun hasConfig(): Boolean = file.isFile

    private companion object {
        val GSON = GsonBuilder().serializeNulls().setPrettyPrinting().create()
    }
}
