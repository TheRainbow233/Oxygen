package org.oxygen.utils

import net.minecraft.client.entity.EntityPlayerSP
import net.minecraft.client.gui.GuiScreen
import net.minecraft.client.multiplayer.PlayerControllerMP
import net.minecraft.client.multiplayer.WorldClient
import net.minecraft.client.network.NetHandlerPlayClient
import net.minecraft.entity.Entity
import net.minecraft.util.MovingObjectPosition

interface MinecraftContext {
    val player: EntityPlayerSP? get() = MinecraftWrapper.player
    val world: WorldClient? get() = MinecraftWrapper.world
    val connection: NetHandlerPlayClient? get() = MinecraftWrapper.connection
    val gameMode: PlayerControllerMP? get() = MinecraftWrapper.gameMode
    val hitResult: MovingObjectPosition? get() = MinecraftWrapper.hitResult
    val cameraEntity: Entity? get() = MinecraftWrapper.cameraEntity
    val currentScreen: GuiScreen? get() = MinecraftWrapper.currentScreen
    val inGame: Boolean get() = MinecraftWrapper.isInGame
    val inWorld: Boolean get() = MinecraftWrapper.isInWorld
}
