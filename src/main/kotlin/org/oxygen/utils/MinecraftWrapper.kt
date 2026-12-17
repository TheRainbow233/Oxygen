package org.oxygen.utils

import net.minecraft.client.Minecraft
import net.minecraft.client.entity.EntityPlayerSP
import net.minecraft.client.gui.GuiScreen
import net.minecraft.client.multiplayer.PlayerControllerMP
import net.minecraft.client.multiplayer.WorldClient
import net.minecraft.client.network.NetHandlerPlayClient
import net.minecraft.entity.Entity
import net.minecraft.util.MovingObjectPosition

object MinecraftWrapper {

    @JvmStatic
    val mc: Minecraft
        get() = Minecraft.getMinecraft()

    @JvmStatic
    val player: EntityPlayerSP?
        get() = mc.thePlayer

    @JvmStatic
    val world: WorldClient?
        get() = mc.theWorld

    @JvmStatic
    val connection: NetHandlerPlayClient?
        get() = mc.netHandler

    @JvmStatic
    val gameMode: PlayerControllerMP?
        get() = mc.playerController

    @JvmStatic
    val hitResult: MovingObjectPosition?
        get() = mc.objectMouseOver

    @JvmStatic
    val cameraEntity: Entity?
        get() = mc.renderViewEntity

    @JvmStatic
    val currentScreen: GuiScreen?
        get() = mc.currentScreen

    @JvmStatic
    val isInGame: Boolean
        get() = mc.thePlayer != null && mc.theWorld != null

    @JvmStatic
    val isInWorld: Boolean
        get() = mc.theWorld != null
}
