package org.oxygen

import org.oxygen.command.CommandManager
import org.oxygen.event.EventManager
import org.oxygen.managers.AccountManager
import org.oxygen.managers.ConfigManager
import org.oxygen.managers.FileManager
import org.oxygen.managers.FontManager
import org.oxygen.managers.ModuleManager
import org.oxygen.module.setting.SettingManager
import org.oxygen.utils.RandomUtils
import org.oxygen.utils.WebUtils
import org.oxygen.utils.other.ServerUtils
import org.oxygen.utils.rotation.RotationManager
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import net.minecraft.client.Minecraft
import net.minecraftforge.fml.common.FMLCommonHandler
import org.apache.logging.log4j.LogManager
import org.apache.logging.log4j.Logger
import org.lwjgl.opengl.Display
import java.util.*
import javax.swing.JOptionPane

object Oxygen {

    const val NAME = "Oxygen"
    const val VERSION = "20261201"
    const val DEV_MODE = true
    @JvmStatic
    val logger: Logger = LogManager.getLogger("Oxygen")

    lateinit var fontmanager: FontManager
    lateinit var settingManager: SettingManager
    lateinit var moduleManager: ModuleManager
    lateinit var commandManager: CommandManager
    lateinit var filemanager: FileManager

    var isLoad = false

    fun start() {
        logger.info("[Oxygen] Loading...")
        this.fontmanager = FontManager()
        this.moduleManager = ModuleManager()
        this.settingManager = SettingManager()
        this.commandManager = CommandManager()
        isLoad = true
        this.filemanager = FileManager()
        filemanager.loadAll()
        AccountManager.load()
        ConfigManager.init()
        Display.setTitle(getHitokoto())
        registerEvent()
        Runtime.getRuntime().addShutdownHook(Thread(this::shutdown))
    }

    fun shutdown() {
        this.filemanager.saveAll()
    }

    fun exit() {
        try {
            shutdown()
            Minecraft.getMinecraft().shutdown()
            val fml = FMLCommonHandler.instance()
            val method = fml.javaClass.getMethod("exitJava", Int::class.java, Boolean::class.java)
            method.invoke(fml, 0, true)
        } catch (e: Exception) {
            val runtime = Runtime.getRuntime()
            val method = runtime.javaClass.getMethod("exit", Int::class.java)
            method.invoke(runtime, 0)
        }
    }

    private fun registerEvent() {
        EventManager.register(RotationManager)
        EventManager.register(ServerUtils())
    }

    private fun getHitokoto(): String {
        var hitokoto = "null"
        var from = ""
        var success = false
        var failed = 0
        while (!success) {
            try {
                if (failed > 5) break
                val json = WebUtils.sendGet("https://v1.hitokoto.cn/?c=a&c=b&c=d&charset=utf-8")
                val obj = JsonParser().parse(json) as JsonObject
                hitokoto = obj["hitokoto"].asString
                from = obj["from"].asString
                success = true
            } catch (e: Exception) {
                failed ++
            }
        }
        return if (hitokoto.equals("null", ignoreCase = true)) {
            "$NAME $VERSION"
        } else {
            "${RandomUtils.randomString(5 + Random().nextInt(5))} | $hitokoto --- $from"
        }
    }

    fun showMessageDialog(text: String, title: String, type: Int) {
        JOptionPane.showMessageDialog(null, text, title, type)
    }
}
