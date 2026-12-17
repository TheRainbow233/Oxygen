package org.oxygen.managers

import org.oxygen.Oxygen
import com.google.gson.JsonParser
import java.io.File

object ConfigManager {

    const val DEFAULT_PROFILE = "Default"

    private val CONFIG_FILES = listOf("Module.json", "clientsetting.json", "HUD.json")
    private const val ACTIVE_FILE = "active.txt"

    private val profilesDir: File
        get() = FileManager.dir("configs")

    private val activeFile: File
        get() = File(profilesDir, ACTIVE_FILE)

    var activeProfile: String = DEFAULT_PROFILE
        private set

    fun init() {
        profilesDir.mkdirs()
        ensureDefault()
        val saved = FileManager.readText(activeFile)?.trim().orEmpty()
        activeProfile = if (saved.isNotEmpty() && devices().contains(saved)) saved else DEFAULT_PROFILE
    }

    private fun ensureDefault() {
        val dir = File(profilesDir, DEFAULT_PROFILE)
        val missing = CONFIG_FILES.any { !File(dir, it).isFile }
        if (!dir.isDirectory || missing) {
            dir.mkdirs()
            Oxygen.filemanager.saveAll()
            copyRootTo(dir)
        }
    }

    private fun devices(): List<String> {
        val dirs = profilesDir.listFiles { f -> f.isDirectory }?.map { it.name } ?: emptyList()
        val list = ArrayList<String>()
        list.add(DEFAULT_PROFILE)
        list.addAll(dirs.filter { it != DEFAULT_PROFILE }.sortedBy { it.lowercase() })
        return list
    }

    fun profiles(): List<String> {
        profilesDir.mkdirs()
        ensureDefault()
        return devices()
    }

    fun isValidName(name: String): Boolean {
        val trimmed = name.trim()
        if (trimmed.isEmpty() || trimmed.length > 24) return false
        if (trimmed.startsWith(".")) return false
        if (trimmed.equals(ACTIVE_FILE, ignoreCase = true)) return false
        return trimmed.none { it in "\\/:*?\"<>|" }
    }

    private fun copyRootTo(dir: File) {
        dir.mkdirs()
        for (name in CONFIG_FILES) {
            val text = FileManager.readText(FileManager.file(name)) ?: continue
            FileManager.writeText(File(dir, name), text)
        }
    }

    private fun copyDirToRoot(dir: File) {
        for (name in CONFIG_FILES) {
            val text = FileManager.readText(File(dir, name)) ?: continue
            FileManager.writeText(FileManager.file(name), text)
        }
    }

    fun createProfile(name: String): Boolean {
        val trimmed = name.trim()
        if (!isValidName(trimmed)) return false
        val dir = File(profilesDir, trimmed)
        if (dir.exists()) return false
        Oxygen.filemanager.saveAll()
        copyRootTo(dir)
        return true
    }

    fun duplicateProfile(source: String, newName: String): Boolean {
        val src = File(profilesDir, source)
        if (!src.isDirectory) return false
        val trimmed = newName.trim()
        if (!isValidName(trimmed)) return false
        val dst = File(profilesDir, trimmed)
        if (dst.exists()) return false
        dst.mkdirs()
        for (name in CONFIG_FILES) {
            val text = FileManager.readText(File(src, name)) ?: continue
            FileManager.writeText(File(dst, name), text)
        }
        return true
    }

    fun saveProfile(name: String): Boolean {
        val dir = File(profilesDir, name)
        if (!dir.isDirectory) return false
        Oxygen.filemanager.saveAll()
        copyRootTo(dir)
        return true
    }

    fun loadProfile(name: String): Boolean {
        val dir = File(profilesDir, name)
        if (!dir.isDirectory) return false
        copyDirToRoot(dir)
        activeProfile = name
        FileManager.writeText(activeFile, activeProfile)
        Oxygen.filemanager.loadAll()
        Oxygen.filemanager.saveAll()
        return true
    }

    fun deleteProfile(name: String): Boolean {
        if (name == DEFAULT_PROFILE || name == activeProfile) return false
        val dir = File(profilesDir, name)
        if (!dir.isDirectory) return false
        return dir.deleteRecursively()
    }

    fun uniqueDuplicateName(source: String): String {
        var candidate = "$source Copy"
        var index = 2
        while (File(profilesDir, candidate).exists()) {
            candidate = "$source Copy $index"
            index++
        }
        return candidate
    }

    fun profileModuleCount(name: String): Int {
        val dir = File(profilesDir, name)
        val text = FileManager.readText(File(dir, "Module.json")) ?: return 0
        return try {
            val obj = JsonParser().parse(text).asJsonObject
            var count = 0
            for ((_, value) in obj.entrySet()) {
                if (value.isJsonObject && value.asJsonObject.get("Toggled")?.asBoolean == true) {
                    count++
                }
            }
            count
        } catch (_: Exception) {
            0
        }
    }

    fun profileFileCount(name: String): Int {
        val dir = File(profilesDir, name)
        return CONFIG_FILES.count { File(dir, it).isFile }
    }

    fun profileUpdatedAt(name: String): Long {
        val dir = File(profilesDir, name)
        return CONFIG_FILES.mapNotNull { file ->
            File(dir, file).takeIf { it.isFile }?.lastModified()
        }.maxOrNull() ?: dir.lastModified()
    }

    fun openProfilesFolder() {
        try {
            val dir = profilesDir
            dir.mkdirs()
            if (java.awt.Desktop.isDesktopSupported()) {
                java.awt.Desktop.getDesktop().open(dir)
            }
        } catch (_: Exception) {
        }
    }
}
