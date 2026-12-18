package org.oxygen.managers

import org.oxygen.module.Module
import org.oxygen.module.modules.client.Client
import org.oxygen.module.modules.client.ClickGui
import org.oxygen.module.modules.client.Demo
import org.oxygen.module.modules.client.HUD
import org.oxygen.module.modules.combat.*
import org.oxygen.module.modules.client.Rotations
import org.oxygen.module.modules.render.*
import org.oxygen.module.modules.client.NoCommand
import org.oxygen.module.modules.movement.*
import org.oxygen.module.modules.player.*
import org.oxygen.module.modules.world.Check
import org.oxygen.module.modules.world.LagBack
import org.oxygen.module.modules.world.NoFall
import org.oxygen.module.modules.world.Scaffold

class ModuleManager {

    val modules: ArrayList<Module> = ArrayList()

    init {
        loadModules()
    }

    private fun loadModules() {
        addModule(Aimbot())
        addModule(BowAimBot())
        addModule(AntiBot())
        addModule(AutoClicker())
        addModule(AutoPot())
        addModule(AutoSword())
        addModule(Criticals())
        addModule(Hitbox)
        addModule(KillAura())
        addModule(KeepSprint)
        addModule(Reach)
        addModule(Velocity())
        addModule(Demo())

        addModule(Fly())
        addModule(InvMove())
        addModule(NoSlow())
        addModule(Speed())
        addModule(Sprint())
        addModule(TargetStrafe())

        addModule(Animation())
        addModule(BetterChat())
        addModule(BlockOverlay())
        addModule(BlockESP())
        addModule(ChestESP())
        addModule(Xray())
        addModule(ESP())
        addModule(Fullbright())
        addModule(ItemPhysic())
        addModule(KeyStrokes)
        addModule(MoreParticle())
        addModule(Nametags())
        addModule(Projectiles())
        addModule(Scoreboard())
        addModule(TargetHUD())
        addModule(TrueSight)

        addModule(AntiVoid())
        addModule(NoRotate())
        addModule(BlockBreaker())
        addModule(AutoArmor())
        addModule(AutoTool())
        addModule(ChestStealer())
        addModule(ChestAura())
        addModule(Eagle())
        addModule(FastUse())
        addModule(InvManager())
        addModule(Teams())

        addModule(LagBack())
        addModule(Check())
        addModule(NoFall())
        addModule(Scaffold())

        addModule(Client())
        addModule(Rotations)
        addModule(NoCommand())
        addModule(HUD())
        addModule(ClickGui)
    }

    fun addModule(module: Module) {
        modules.add(module)
    }

    fun getModule(clazz: Class<out Module>): Module? {
        for (module in modules) {
            if (module.javaClass == clazz) {
                return module
            }
        }
        return null
    }

    fun getModule(moduleName: String): Module? {
        for (module in modules) {
            if (module.name.equals(moduleName, ignoreCase = true)) {
                return module
            }
        }
        return null
    }

    fun setKeyCode(m: Module, key: Int) {
        for (mod in modules) {
            if (mod == m) {
                mod.keyCode = key
            }
        }
    }

    fun getEnableMods(): ArrayList<Module> {
        val list = ArrayList<Module>()
        for (m in modules) {
            if (m.toggle)
                list.add(m)
        }
        return list
    }
}
