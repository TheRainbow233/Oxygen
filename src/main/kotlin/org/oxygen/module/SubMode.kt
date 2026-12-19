package org.oxygen.module

import net.minecraft.client.Minecraft
import org.oxygen.module.setting.Setting
import org.oxygen.module.setting.SettingHost
import org.oxygen.utils.MinecraftContext
import java.util.concurrent.CopyOnWriteArrayList

/**
 * A switchable sub-mode owned by a [Module.setSubModes] module.
 * Settings declared via [setting] are exposed on the parent module only while this sub-mode is selected.
 */
abstract class SubMode(val name: String) : SettingHost, MinecraftContext {

    @JvmField
    protected val mc: Minecraft = Minecraft.getMinecraft()

    val settings = CopyOnWriteArrayList<Setting<*>>()

    var module: Module? = null
        internal set

    override fun settings(): MutableList<Setting<*>> = settings

    protected val owner: Module
        get() = module ?: error("SubMode '$name' is not attached to a module")

    fun isCurrent(): Boolean = module?.activeSubMode === this

    open fun onEnable() {}
    open fun onDisable() {}
}
