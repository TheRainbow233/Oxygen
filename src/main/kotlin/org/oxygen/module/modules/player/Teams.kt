package org.oxygen.module.modules.player

import org.oxygen.utils.MinecraftWrapper

import org.oxygen.Oxygen
import org.oxygen.module.setting.BooleanValue
import org.oxygen.module.Category
import org.oxygen.module.Module
import org.oxygen.annotations.ModuleInfo
import net.minecraft.client.Minecraft

import net.minecraft.entity.Entity
import net.minecraft.entity.player.EntityPlayer
import net.minecraft.item.ItemArmor

@ModuleInfo(name = "Teams", category = Category.Player)
class Teams : Module() {

    private val armor by setting(BooleanValue("Armor", false))

    fun isOnSameTeam(entity: Entity): Boolean {

        if (player != null && !Oxygen.moduleManager.getModule(Teams::class.java)!!.toggle)
            return false

        if (armor) {
            if (entity is EntityPlayer && mc.thePlayer.inventory.armorInventory[3] != null &&
                entity.inventory.armorInventory[3] != null) {
                val myHead = mc.thePlayer.inventory.armorInventory[3]
                val myItemArmor = myHead.item as ItemArmor
                val entityHead = entity.inventory.armorInventory[3]
                val entityItemArmor = myHead.item as ItemArmor
                return myItemArmor.getColor(myHead) == entityItemArmor.getColor(entityHead)
            }
        }
        if (mc.thePlayer.displayName.unformattedText.startsWith("\u00a7")) {
            if (mc.thePlayer.displayName.unformattedText.length <= 2 ||
                entity.displayName.unformattedText.length <= 2) {
                return false
            }
            if (mc.thePlayer.displayName.unformattedText.substring(0, 2) ==
                entity.displayName.unformattedText.substring(0, 2)) {
                return true
            }
        }
        return false
    }

}