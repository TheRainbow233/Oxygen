package org.oxygen.module

import org.oxygen.utils.MinecraftContext

import org.oxygen.Oxygen
import org.oxygen.event.EventManager
import org.oxygen.annotations.EventTarget
import org.oxygen.annotations.ModuleInfo
import org.oxygen.event.events.UpdateEvent
import org.oxygen.file.files.ClientConfig
import org.oxygen.file.files.ModuleConfig
import org.oxygen.module.modules.client.Notification
import org.oxygen.module.setting.ModeValue
import org.oxygen.module.setting.Setting
import org.oxygen.module.setting.SettingHost
import net.minecraft.client.Minecraft
import java.util.concurrent.CopyOnWriteArrayList

open class Module : SettingHost, MinecraftContext {

    protected fun setSubModes(
        defaultModeName: String,
        subModeList: Array<SubMode>,
        modeName: String = "Mode"
    ) {
        require(subModeList.isNotEmpty()) { "SubModes: ${name} 未提供子模式" }
        require(modeName.isNotBlank()) { "SubModes: ${name} 的模式设置名称不能为空" }
        val modeKey = modeName.lowercase()
        require(settings.none { it.name.equals(modeName, ignoreCase = true) }) {
            "SubModes: ${name} 已存在名为 $modeName 的设置"
        }

        val duplicateModes = subModeList
            .groupBy { it.name.lowercase() }
            .filterValues { it.size > 1 }
            .keys
        require(duplicateModes.isEmpty()) { "SubModes: ${name} 子模式名称重复: $duplicateModes" }

        val usedSettingNames = HashSet<String>()
        settings.forEach { usedSettingNames.add(it.name.lowercase()) }
        usedSettingNames.add(modeKey)
        for (sub in subModeList) {
            require(sub.module == null) { "SubModes: ${name} 的 ${sub.name} 已绑定到其它模块" }
            for (subSetting in sub.settings) {
                val key = subSetting.name.lowercase()
                require(key != modeKey) { "SubModes: ${name}.${sub.name} 不能声明名为 $modeName 的设置" }
                require(usedSettingNames.add(key)) {
                    "SubModes: ${name} 的设置名称重复: ${subSetting.name}（${sub.name}）"
                }
            }
        }

        val names = subModeList.map { it.name }
        val defaultMode = names.firstOrNull { it.equals(defaultModeName, ignoreCase = true) } ?: names.first()
        val modeValue = ModeValue(modeName, defaultMode, names.toTypedArray())

        this.subMode = true
        this.subModes = subModeList
        this.subModeValue = modeValue
        addSetting(modeValue)

        for (sub in subModeList) {
            sub.module = this
            for (subSetting in sub.settings) {
                subSetting.addVisibility(Setting.Visibility {
                    modeValue.value.equals(sub.name, ignoreCase = true)
                })
                addSetting(subSetting)
            }
        }
    }

    @JvmField
    val mc: Minecraft = Minecraft.getMinecraft()

    val name: String
    val category: Category
    var keyCode = 0
    val noSetToggle: Boolean

    private var subMode = false
    private var subModeValue: ModeValue? = null
    var subModes: Array<SubMode>? = null
        private set

    @Volatile
    var activeSubMode: SubMode? = null
        private set

    val settings = CopyOnWriteArrayList<Setting<*>>()

    override fun settings(): MutableList<Setting<*>> {
        return settings
    }

    override fun <T : Setting<*>> addSetting(setting: T): T {
        settings.add(setting)
        return setting
    }

    override fun <T : Setting<*>> setting(value: T): T {
        return addSetting(value)
    }

    open fun onEnable() {}
    open fun onDisable() {}

    var displayName = ""

    var toggle = false
    set(value) {
        if (noSetToggle || !Oxygen.isLoad) return
        if (field == value) return
        field = value
        val applying = applyingConfig
        if (value) {
            if (!applying) {
                if (category == Category.ClientSetting) Oxygen.filemanager.save<ClientConfig>() else Oxygen.filemanager.save<ModuleConfig>()
                if (inGame) {
                    Notification.info(name, "Enabled")
                    mc.thePlayer.playSound("random.click", 1.0F, 1.0F)
                }
            }
            onEnable()
            EventManager.register(this)
            if (subMode) toggleSubMode(value)
        } else {
            if (!applying && inGame) {
                Notification.info(name, "Disable")
                mc.thePlayer.playSound("random.click", 1.0F, 0.8F)
            }
            if (subMode) toggleSubMode(value)
            EventManager.unregister(this)
            onDisable()
        }
    }

    companion object {
        @JvmStatic
        @Volatile
        var applyingConfig = false
    }

    init {
        val moduleInfo = javaClass.getAnnotation(ModuleInfo::class.java)
            ?: throw NullPointerException("Module Not Found!")
        name = moduleInfo.name
        category = moduleInfo.category
        toggle = moduleInfo.toggle
        keyCode = moduleInfo.keyCode
        noSetToggle = moduleInfo.noSetEnable
    }

    @EventTarget
    fun updateSubMode(event: UpdateEvent) {
        if (!subMode) return
        syncSubMode()
    }

    private fun syncSubMode() {
        val modeValue = subModeValue ?: return
        val current = activeSubMode
        if (current != null && current.name.equals(modeValue.value, ignoreCase = true)) {
            return
        }

        if (current != null) {
            EventManager.unregister(current)
            current.onDisable()
            activeSubMode = null
        }

        val next = getSubMode(modeValue.value) ?: return
        next.onEnable()
        EventManager.register(next)
        activeSubMode = next
    }

    private fun toggleSubMode(enabled: Boolean) {
        if (!subMode) return
        if (enabled) {
            syncSubMode()
        } else {
            val current = activeSubMode ?: return
            EventManager.unregister(current)
            current.onDisable()
            activeSubMode = null
        }
    }

    private fun getSubMode(name: String): SubMode? {
        return subModes?.firstOrNull { it.name.equals(name, ignoreCase = true) }
    }
}
