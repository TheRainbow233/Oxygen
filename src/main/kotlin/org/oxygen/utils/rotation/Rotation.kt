package org.oxygen.utils.rotation

import org.oxygen.module.modules.client.Rotations
import org.oxygen.utils.block.PlaceInfo
import net.minecraft.client.Minecraft
import net.minecraft.entity.player.EntityPlayer
import net.minecraft.util.Vec3

data class Rotation(var yaw: Float, var pitch: Float) {

    val mc = Minecraft.getMinecraft()

    fun set(yaw: Float, pitch: Float) {
        this.yaw = yaw
        this.pitch = pitch
    }

    fun set(other: Rotation) {
        this.yaw = other.yaw
        this.pitch = other.pitch
    }

    fun toPlayer(player: EntityPlayer) {
        if ((yaw.isNaN() || pitch.isNaN()) && Rotations.nanValue) {
            return
        }

        fixedSensitivity(mc.gameSettings.mouseSensitivity)

        player.rotationYaw = yaw
        player.rotationPitch = pitch
    }

    fun fixedSensitivity(sensitivity: Float) {
        if (Rotations.fixedValue == "None") return
        if (Rotations.fixedValue == "Old") {
            val f = sensitivity * 0.6F + 0.2F
            val gcd = f * f * f * 1.2F

            yaw -= yaw % gcd
            pitch -= pitch % gcd
            return
        }
        val f = sensitivity * 0.6F + 0.2F
        val gcd = f * f * f * 1.2F

        val rotation = RotationUtils.serverRotation

        var deltaYaw = yaw - rotation.yaw
        deltaYaw -= deltaYaw % gcd
        yaw = rotation.yaw + deltaYaw

        var deltaPitch = pitch - rotation.pitch
        deltaPitch -= deltaPitch % gcd
        pitch = rotation.pitch + deltaPitch
    }

    override fun toString(): String {
        return "Rotation(yaw=$yaw, pitch=$pitch)"
    }
}

data class VecRotation(val vec: Vec3, val rotation: Rotation)

data class PlaceRotation(val placeInfo: PlaceInfo, val rotation: Rotation)
