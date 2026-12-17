package org.oxygen.module.setting

import org.oxygen.Oxygen
import org.oxygen.module.Module
import java.lang.IllegalAccessException
import java.util.ArrayList
import java.util.concurrent.CopyOnWriteArrayList

class SettingManager {

    init {
        verifySettings()
    }

    private fun verifySettings() {
        for (mod in Oxygen.moduleManager.modules) {
            val registered = HashSet<Setting<*>>(mod.settings)
            for (field in mod.javaClass.declaredFields) {
                if (!Setting::class.java.isAssignableFrom(field.type)) {
                    continue
                }
                try {
                    field.isAccessible = true
                    val value = field.get(mod) as? Setting<*> ?: continue
                    if (registered.none { it === value }) {
                        Oxygen.logger.warn(
                            "[Setting] ${mod.name}.${field.name} 存在但未通过 setting() 注册，" +
                                    "不会保存/显示；请在模块里改为 setting(...) 声明"
                        )
                    }
                } catch (e: IllegalAccessException) {
                    e.printStackTrace()
                }
            }
        }
    }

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
