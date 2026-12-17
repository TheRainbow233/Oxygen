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

    protected fun setSubModes(mainModeName: String, subModeList: Array<SubMode>) {
        if (subModeList.isNotEmpty()) {
            val modeValue = ModeValue("Mode", mainModeName)
            subModeList.forEach { s ->
                try {
                    modeValue.addValue(s.name)
                } catch (e: Exception) {
                    throw e
                }
            }
            this.subMode = true
            this.subModes = subModeList
            this.subModeValue = modeValue
            this.addSetting(modeValue)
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
    private var lastSubMode: SubMode? = null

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
        if (this.subModeValue != null && this.lastSubMode != null) {
            if (!this.lastSubMode!!.name.equals(this.subModeValue!!.value, ignoreCase = true)) {

                EventManager.unregister(lastSubMode!!)
                this.lastSubMode!!.onDisable()

                val subMode = getSubMode(this.subModeValue!!.value) ?: return
                subMode.onEnable()
                EventManager.register(subMode)

                lastSubMode = subMode
            }
        }
    }

    private fun toggleSubMode(toggle: Boolean) {
        if (this.subModeValue == null) return
        val subMode = getSubMode(this.subModeValue!!.value) ?: return
        if (toggle) {
            subMode.onEnable()
            EventManager.register(subMode)
            this.lastSubMode = subMode
        } else {
            EventManager.unregister(subMode)
            subMode.onDisable()
        }
    }

    private fun getSubMode(name: String): SubMode? {
        var subMode: SubMode? = null
        for (sub in subModes!!) {
            if (sub.name.equals(name, ignoreCase = true)) {
                subMode = sub
                break
            }
        }
        return subMode
    }
}

open class SubMode(val name: String) {

    @JvmField
    protected val mc = Minecraft.getMinecraft()

    open fun onEnable() {}
    open fun onDisable() {}
}
