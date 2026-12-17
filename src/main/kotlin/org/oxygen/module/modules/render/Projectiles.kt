package org.oxygen.module.modules.render

import org.oxygen.annotations.EventTarget
import org.oxygen.annotations.ModuleInfo
import org.oxygen.event.events.Render3DEvent
import org.oxygen.module.Category
import org.oxygen.injection.accessors.IEntityThrowable
import org.oxygen.module.Module
import org.oxygen.module.setting.BooleanValue
import org.oxygen.module.setting.ColorSetting
import org.oxygen.module.setting.NumberValue
import org.oxygen.utils.render.RenderUtil
import net.minecraft.client.entity.EntityPlayerSP
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.entity.Entity
import net.minecraft.entity.EntityLivingBase
import net.minecraft.entity.item.EntityExpBottle
import net.minecraft.entity.player.EntityPlayer
import net.minecraft.entity.projectile.EntityPotion
import net.minecraft.entity.projectile.EntityThrowable
import net.minecraft.item.Item
import net.minecraft.item.ItemBow
import net.minecraft.util.AxisAlignedBB
import net.minecraft.util.MovingObjectPosition
import net.minecraft.util.Vec3
import org.lwjgl.opengl.GL11
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

@ModuleInfo(name = "Projectiles", category = Category.Render)
class Projectiles : Module() {
    private var blockCollision: MovingObjectPosition? = null

    private val trackOthers by setting(BooleanValue("TrackOthers", true))
    private val trajectoryColor by setting(ColorSetting("OtherColor", 0xCCFF5C5C.toInt(), true))
    private val predictTicks by setting(NumberValue("PredictTicks", 120.0, 20.0, 300.0, 10.0))

    @EventTarget
    fun onRender(event: Render3DEvent) {
        drawSelfTrajectory()
        if (trackOthers) {
            drawOtherTrajectories(event)
        }
    }

    private fun drawOtherTrajectories(event: Render3DEvent) {
        val me = player ?: return
        val world = world ?: return
        val partial = event.partialTicks.toDouble()
        val viewerX = mc.renderManager.viewerPosX
        val viewerY = mc.renderManager.viewerPosY
        val viewerZ = mc.renderManager.viewerPosZ
        val maxTicks = predictTicks.toInt()
        val maxDistanceSq = 128.0 * 128.0

        val projectiles = ArrayList<EntityThrowable>()
        for (entity in world.loadedEntityList) {
            if (entity !is EntityThrowable || !entity.isEntityAlive) continue
            val thrower = entity.getThrower() ?: continue
            if (thrower === me || thrower !is EntityPlayer) continue
            if ((entity as IEntityThrowable).isInGroundThrowable()) continue
            if (entity.getDistanceSqToEntity(me) > maxDistanceSq) continue
            projectiles.add(entity)
        }
        if (projectiles.isEmpty()) return

        GL11.glPushMatrix()
        GL11.glDisable(3553)
        GL11.glEnable(3042)
        GL11.glBlendFunc(770, 771)
        GL11.glDisable(2929)
        GL11.glDepthMask(false)
        GL11.glEnable(2848)
        GL11.glLineWidth(2.0f)
        RenderUtil.color(trajectoryColor)

        for (projectile in projectiles) {
            val thrower = projectile.getThrower()
            val candidates = ArrayList<Entity>()
            for (o in world.loadedEntityList) {
                if (o === projectile || o === thrower || o !is EntityLivingBase) continue
                if (o.canBeCollidedWith() && o.getDistanceSqToEntity(projectile) <= maxDistanceSq) {
                    candidates.add(o)
                }
            }
            val gravity = when (projectile) {
                is EntityPotion -> 0.05
                is EntityExpBottle -> 0.07
                else -> 0.03
            }
            var posX = projectile.lastTickPosX + (projectile.posX - projectile.lastTickPosX) * partial
            var posY = projectile.lastTickPosY + (projectile.posY - projectile.lastTickPosY) * partial
            var posZ = projectile.lastTickPosZ + (projectile.posZ - projectile.lastTickPosZ) * partial
            var motionX = projectile.motionX
            var motionY = projectile.motionY
            var motionZ = projectile.motionZ
            if (motionX * motionX + motionY * motionY + motionZ * motionZ < 1.0E-4) continue

            GL11.glBegin(3)
            GL11.glVertex3d(posX - viewerX, posY - viewerY, posZ - viewerZ)
            var steps = 0
            while (steps < maxTicks) {
                steps++
                val nextX = posX + motionX
                val nextY = posY + motionY
                val nextZ = posZ + motionZ
                val start = Vec3(posX, posY, posZ)
                val end = Vec3(nextX, nextY, nextZ)
                var hitVec: Vec3? = null
                var bestDist = Double.MAX_VALUE
                val blockHit = world.rayTraceBlocks(start, end)
                if (blockHit != null) {
                    hitVec = blockHit.hitVec
                    bestDist = start.squareDistanceTo(blockHit.hitVec)
                }
                for (o in candidates) {
                    val intercept = o.entityBoundingBox.expand(0.3, 0.3, 0.3).calculateIntercept(start, end)
                    if (intercept != null) {
                        val dist = start.squareDistanceTo(intercept.hitVec)
                        if (dist < bestDist) {
                            bestDist = dist
                            hitVec = intercept.hitVec
                        }
                    }
                }
                if (hitVec != null) {
                    GL11.glVertex3d(hitVec.xCoord - viewerX, hitVec.yCoord - viewerY, hitVec.zCoord - viewerZ)
                    break
                }
                posX = nextX
                posY = nextY
                posZ = nextZ
                GL11.glVertex3d(posX - viewerX, posY - viewerY, posZ - viewerZ)
                motionX *= 0.99
                motionY *= 0.99
                motionZ *= 0.99
                motionY -= gravity
                if (posY < -64.0) break
            }
            GL11.glEnd()
        }

        GL11.glDisable(2848)
        GL11.glDepthMask(true)
        GL11.glEnable(2929)
        GL11.glEnable(3553)
        GL11.glDisable(3042)
        GL11.glColor4f(1f, 1f, 1f, 1f)
        GL11.glPopMatrix()
    }

    private fun drawSelfTrajectory() {
        if (this.mc.thePlayer.inventory.getCurrentItem() != null) {
            val player = this.mc.thePlayer
            val stack = player.inventory.getCurrentItem()
            val item = Item.getIdFromItem(this.mc.thePlayer.heldItem.item)
            if (item == 261 || item == 368 || item == 332 || item == 344) {
                var posX = (player.lastTickPosX
                        + (player.posX - player.lastTickPosX) * this.mc.timer.renderPartialTicks.toDouble()
                        - cos(Math.toRadians(player.rotationYaw.toDouble())) * 0.1599999964237213)
                var posY = (player.lastTickPosY
                        + (player.posY - player.lastTickPosY) * this.mc.timer.renderPartialTicks.toDouble() + player.getEyeHeight()
                    .toDouble()) - 0.1
                var posZ = (player.lastTickPosZ
                        + (player.posZ - player.lastTickPosZ) * this.mc.timer.renderPartialTicks.toDouble()
                        - sin(Math.toRadians(player.rotationYaw.toDouble())) * 0.1599999964237213)
                val itemBow = (if (stack.item is ItemBow) 1.0f else 0.4f).toDouble()
                val yaw = Math.toRadians(player.rotationYaw.toDouble())
                val pitch = Math.toRadians(player.rotationPitch.toDouble())
                var trajectoryX = -sin(yaw) * cos(pitch) * itemBow
                var trajectoryY = -sin(pitch) * itemBow
                var trajectoryZ = cos(yaw) * cos(pitch) * itemBow
                val trajectory = sqrt(trajectoryX * trajectoryX + trajectoryY * trajectoryY + trajectoryZ * trajectoryZ)
                trajectoryX /= trajectory
                trajectoryY /= trajectory
                trajectoryZ /= trajectory
                if (stack.item is ItemBow) {
                    var bowPower = (72000 - player.getItemInUseCount()).toFloat() / 20.0f
                    bowPower = (bowPower * bowPower + bowPower * 2.0f) / 3.0f
                    if (bowPower > 1.0f) {
                        bowPower = 1.0f
                    }

                    bowPower *= 3.0f
                    trajectoryX *= bowPower.toDouble()
                    trajectoryY *= bowPower.toDouble()
                    trajectoryZ *= bowPower.toDouble()
                } else {
                    trajectoryX *= 1.5
                    trajectoryY *= 1.5
                    trajectoryZ *= 1.5
                }

                GL11.glPushMatrix()
                GL11.glDisable(3553)
                GL11.glEnable(3042)
                GL11.glBlendFunc(770, 771)
                GL11.glDisable(2929)
                GL11.glDepthMask(false)
                GL11.glEnable(2848)
                GL11.glLineWidth(2.0f)
                val gravity = if (stack.item is ItemBow) 0.05 else 0.03
                GL11.glColor4f(0.0f, 1.0f, 0.2f, 0.5f)
                GL11.glBegin(3)

                this.blockCollision = null
                for (i in 0..1999) {
                    val var10000 = posX - this.mc.renderManager.renderPosX
                    val var10001 = posY - this.mc.renderManager.renderPosY
                    GL11.glVertex3d(var10000, var10001, posZ - this.mc.renderManager.renderPosZ)
                    posX += trajectoryX * 0.1
                    posY += trajectoryY * 0.1
                    posZ += trajectoryZ * 0.1
                    trajectoryX *= 0.999
                    trajectoryY *= 0.999
                    trajectoryZ *= 0.999
                    trajectoryY -= gravity * 0.1
                    val vec = Vec3(player.posX, player.posY + player.getEyeHeight().toDouble(), player.posZ)
                    this.blockCollision = this.mc.theWorld.rayTraceBlocks(vec, Vec3(posX, posY, posZ))

                    for (o in this.mc.theWorld.getLoadedEntityList()) {
                        if (o is EntityLivingBase && o !is EntityPlayerSP) {
                            val entityBoundingBox = o.entityBoundingBox.expand(
                                0.3, 0.3,
                                0.3
                            )
                            val entityCollision = entityBoundingBox.calculateIntercept(
                                vec,
                                Vec3(posX, posY, posZ)
                            )
                            if (entityCollision != null) {
                                this.blockCollision = entityCollision
                            }

                            if (entityCollision != null) {
                                GL11.glColor4f(1.0f, 0.0f, 0.2f, 0.5f)
                            }

                            if (entityCollision != null) {
                                this.blockCollision = entityCollision
                            }
                        }
                    }

                    if (this.blockCollision != null) {
                        break
                    }
                }

                GL11.glEnd()
                val renderX = posX - this.mc.renderManager.renderPosX
                val renderY = posY - this.mc.renderManager.renderPosY
                val renderZ = posZ - this.mc.renderManager.renderPosZ
                GL11.glPushMatrix()
                GL11.glTranslated(renderX - 0.5, renderY - 0.5, renderZ - 0.5)
                val sideHit = this.blockCollision?.sideHit
                if (sideHit != null) {
                    val aim: AxisAlignedBB
                    when (sideHit.index) {
                        2, 3 -> {
                            GlStateManager.rotate(90.0f, 1.0f, 0.0f, 0.0f)
                            aim = AxisAlignedBB(0.0, 0.5, -1.0, 1.0, 0.45, 0.0)
                        }

                        4, 5 -> {
                            GlStateManager.rotate(90.0f, 0.0f, 0.0f, 1.0f)
                            aim = AxisAlignedBB(0.0, -0.5, 0.0, 1.0, -0.45, 1.0)
                        }

                        else -> aim = AxisAlignedBB(0.0, 0.5, 0.0, 1.0, 0.45, 1.0)
                    }

                    drawBox(aim)
                    RenderUtil.drawOutlinedBoundingBox(aim)
                }
                GL11.glPopMatrix()
                GL11.glDisable(3042)
                GL11.glEnable(3553)
                GL11.glEnable(2929)
                GL11.glDepthMask(true)
                GL11.glDisable(2848)
                GL11.glPopMatrix()
            }
        }
    }

    fun drawBox(bb: AxisAlignedBB) {
        GL11.glBegin(7)
        GL11.glVertex3d(bb.minX, bb.minY, bb.minZ)
        GL11.glVertex3d(bb.maxX, bb.minY, bb.minZ)
        GL11.glVertex3d(bb.maxX, bb.minY, bb.maxZ)
        GL11.glVertex3d(bb.minX, bb.minY, bb.maxZ)
        GL11.glVertex3d(bb.minX, bb.maxY, bb.minZ)
        GL11.glVertex3d(bb.minX, bb.maxY, bb.maxZ)
        GL11.glVertex3d(bb.maxX, bb.maxY, bb.maxZ)
        GL11.glVertex3d(bb.maxX, bb.maxY, bb.minZ)
        GL11.glVertex3d(bb.minX, bb.minY, bb.minZ)
        GL11.glVertex3d(bb.minX, bb.maxY, bb.minZ)
        GL11.glVertex3d(bb.maxX, bb.maxY, bb.minZ)
        GL11.glVertex3d(bb.maxX, bb.minY, bb.minZ)
        GL11.glVertex3d(bb.maxX, bb.minY, bb.minZ)
        GL11.glVertex3d(bb.maxX, bb.maxY, bb.minZ)
        GL11.glVertex3d(bb.maxX, bb.maxY, bb.maxZ)
        GL11.glVertex3d(bb.maxX, bb.minY, bb.maxZ)
        GL11.glVertex3d(bb.minX, bb.minY, bb.maxZ)
        GL11.glVertex3d(bb.maxX, bb.minY, bb.maxZ)
        GL11.glVertex3d(bb.maxX, bb.maxY, bb.maxZ)
        GL11.glVertex3d(bb.minX, bb.maxY, bb.maxZ)
        GL11.glVertex3d(bb.minX, bb.minY, bb.minZ)
        GL11.glVertex3d(bb.minX, bb.minY, bb.maxZ)
        GL11.glVertex3d(bb.minX, bb.maxY, bb.maxZ)
        GL11.glVertex3d(bb.minX, bb.maxY, bb.minZ)
        GL11.glEnd()
    }
}
