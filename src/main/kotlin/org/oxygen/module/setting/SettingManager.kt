package org.oxygen.module.setting

import org.oxygen.Oxygen
import org.oxygen.module.Module
import java.lang.IllegalAccessException
import java.util.ArrayList
import java.util.concurrent.CopyOnWriteArrayList

class SettingManager {

    fun getSettings(): ArrayList<Setting<*>> {
        val settings = ArrayList<Setting<*>>()
        for (mod in Oxygen.moduleManager.modules) {
            settings.addAll(mod.settings)
        }
        return settings
    }

    fun getSettingsByMod(mod: Module): CopyOnWriteArrayList<Setting<*>> {
        return mod.settings
    }

    fun getSetting(mod: Module, name: String): Setting<*>? {
        for (setting in mod.settings) {
            if (setting.name.equals(name, ignoreCase = true)) {
                return setting
            }
        }
        return null
    }

    fun getModBySettings(setting: Setting<*>): Module? {
        for (mod in Oxygen.moduleManager.modules) {
            if (mod.settings.contains(setting)) {
                return mod
            }
        }
        return null
    }
}
