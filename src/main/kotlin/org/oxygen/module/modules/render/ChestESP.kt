package org.oxygen.module.modules.render

import org.oxygen.annotations.EventTarget
import org.oxygen.event.events.Render3DEvent
import org.oxygen.module.Category
import org.oxygen.module.Module
import org.oxygen.annotations.ModuleInfo
import org.oxygen.module.setting.BooleanValue
import org.oxygen.module.setting.ModeValue
import org.oxygen.utils.render.RenderUtil
import net.minecraft.tileentity.TileEntityChest
import net.minecraft.util.AxisAlignedBB
import net.minecraft.util.Vec3
import org.lwjgl.opengl.GL11
import java.awt.Color

@ModuleInfo(name = "ChestESP", category = Category.Render)
class ChestESP : Module() {

    val modeValue by setting(ModeValue("Mode", "2D", arrayOf("2D", "Box")))
    val chest by setting(BooleanValue( "Chest", true))
    val enderChest by setting(BooleanValue( "EnderChest", true))

    val chestESPColours: Color = Color(-14848033).brighter()

    @EventTarget
    private fun onEvent(e: Render3DEvent) {
            for (tileEntity in mc.theWorld.loadedTileEntityList) {
                if (tileEntity is TileEntityChest) {
                    if (modeValue.equals("2D", true)) {
                        drawESPOnStorage(tileEntity, tileEntity.pos.x.toDouble(), tileEntity.pos.y.toDouble(), tileEntity.pos.z.toDouble())
                    }
                }
            }
        }

    private fun drawESPOnStorage(chest: TileEntityChest, x: Double, y: Double, z: Double) {
        assert(!chest.isLocked)
        var vec = Vec3(0.0, 0.0, 0.0)
        var vec2 = Vec3(0.0, 0.0, 0.0)
        if (chest.adjacentChestZNeg != null) {
            vec = Vec3(x + 0.0625, y, z - 0.9375)
            vec2 = Vec3(x + 0.9375, y + 0.875, z + 0.9375)
        } else if (chest.adjacentChestXNeg != null) {
            vec = Vec3(x + 0.9375, y, z + 0.0625)
            vec2 = Vec3(x - 0.9375, y + 0.875, z + 0.9375)
        } else if (chest.adjacentChestXPos == null && chest.adjacentChestZPos == null) {
            vec = Vec3(x + 0.0625, y, z + 0.0625)
            vec2 = Vec3(x + 0.9375, y + 0.875, z + 0.9375)
        } else {
            return
        }
        GL11.glPushMatrix()
        RenderUtil.pre3D()
        mc.entityRenderer.setupCameraTransform(mc.timer.renderPartialTicks, 2)
        if (chest.chestType == 1) {
            GL11.glColor4d(0.7, 0.1, 0.1, 0.5)
        } else {
            RenderUtil.color(RenderUtil.reAlpha(Color(-14848033).brighter().rgb, 0.35f))
        }
        RenderUtil.drawBoundingBox(AxisAlignedBB(vec.xCoord - mc.renderManager.renderPosX,
            vec.yCoord - mc.renderManager.renderPosY,
            vec.zCoord - mc.renderManager.renderPosZ,
            vec2.xCoord - mc.renderManager.renderPosX,
            vec2.yCoord - mc.renderManager.renderPosY,
            vec2.zCoord - mc.renderManager.renderPosZ))
        GL11.glColor4f(0.0f, 0.0f, 0.0f, 1.0f)
        RenderUtil.post3D()
        GL11.glPopMatrix()
    }
}
