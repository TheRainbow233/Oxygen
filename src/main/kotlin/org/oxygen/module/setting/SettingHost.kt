package org.oxygen.module.setting

interface SettingHost {

    fun settings(): MutableList<Setting<*>>

    fun <T : Setting<*>> addSetting(setting: T): T {
        settings().add(setting)
        return setting
    }

    fun <T : Setting<*>> setting(value: T): T {
        return addSetting(value)
    }
}