package org.oxygen.utils

import org.oxygen.Oxygen
import org.oxygen.module.modules.combat.AntiBot
import org.oxygen.module.modules.client.Client
import org.oxygen.module.modules.player.Teams
import net.minecraft.client.Minecraft
import net.minecraft.entity.Entity
import net.minecraft.entity.EntityLivingBase
import net.minecraft.entity.boss.EntityDragon
import net.minecraft.entity.monster.EntityGhast
import net.minecraft.entity.monster.EntityGolem
import net.minecraft.entity.monster.EntityMob
import net.minecraft.entity.monster.EntitySlime
import net.minecraft.entity.passive.EntityAnimal
import net.minecraft.entity.passive.EntityBat
import net.minecraft.entity.passive.EntitySquid
import net.minecraft.entity.passive.EntityVillager
import net.minecraft.entity.player.EntityPlayer

object EntityUtils {

    @JvmStatic
    fun isSelected(entity: Entity, canAttackCheck: Boolean): Boolean {
        val mc = Minecraft.getMinecraft()
        val client = Oxygen.moduleManager.getModule("Client") as? Client ?: return false
        val antiBot = Oxygen.moduleManager.getModule(AntiBot::class.java) as AntiBot
        val teams = Oxygen.moduleManager.getModule(Teams::class.java) as Teams
        val dead = client.targetEnabled("Dead")
        val invis = client.targetEnabled("Invisibles")
        val players = client.targetEnabled("Players")
        val mobs = client.targetEnabled("Mobs")
        val animals = client.targetEnabled("Animals")

        if (entity is EntityLivingBase && (dead || entity.isEntityAlive) && entity !== mc.thePlayer) {
            if (invis || !entity.isInvisible) {
                if (players && entity is EntityPlayer) {
                    if (canAttackCheck) {
                        if (antiBot.isBot(entity)) {
                            return false
                        }

                        if (entity.isSpectator) {
                            return false
                        }

                        if (entity.isPlayerSleeping) {
                            return false
                        }

                        return !teams.isOnSameTeam(entity)
                    }
                    return true
                }
                return mobs && isMob(entity) || animals && isAnimal(entity)
            }
        }
        return false
    }

    fun isAnimal(entity: Entity): Boolean {
        return entity is EntityAnimal || entity is EntitySquid || entity is EntityGolem || entity is EntityVillager || entity is EntityBat
    }

    fun isMob(entity: Entity): Boolean {
        return entity is EntityMob || entity is EntitySlime || entity is EntityGhast || entity is EntityDragon
    }
}