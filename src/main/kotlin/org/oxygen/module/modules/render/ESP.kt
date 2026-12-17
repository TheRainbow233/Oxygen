package org.oxygen.module.modules.render

import org.oxygen.Oxygen
import org.oxygen.annotations.EventTarget
import org.oxygen.annotations.ModuleInfo
import org.oxygen.event.events.Render2DEvent
import org.oxygen.event.events.Render3DEvent
import org.oxygen.module.Category
import org.oxygen.module.Module
import org.oxygen.module.modules.client.Client
import org.oxygen.module.setting.BooleanValue
import org.oxygen.module.setting.ColorSetting
import org.oxygen.module.setting.ModeValue
import org.oxygen.module.setting.NumberValue
import org.oxygen.utils.EntityUtils.isSelected
import org.oxygen.utils.render.ColorUtils
import org.oxygen.utils.render.ESP2D
import org.oxygen.utils.render.GlowEspRenderer
import org.oxygen.utils.render.OutlineRenderer
import org.oxygen.utils.render.RenderUtil
import net.minecraft.entity.Entity
import net.minecraft.entity.EntityLivingBase
import org.lwjgl.opengl.GL11
import java.awt.Color

@ModuleInfo(name = "ESP", category = Category.Render)
class ESP : Module() {

    private val mode by setting(ModeValue("Mode", "Glow", arrayOf("Box", "2D", "Outline", "Glow")))
    private val glowColors = LinkedHashMap(ColorUtils.defaultColors)
    private val customGlowColor by setting(ColorSetting("CustomGlowColor", Color.WHITE.rgb,
        visible = {
            glowColor.equals("custom", true)
        },
        onChanged = { value ->
            glowColors["Custom"] = Color(value, true)
        })
    )

    private val glowColor by setting(ModeValue("GlowColor", "Blue", glowColors.keys.toTypedArray()))
    private val glowOpacity by setting(
        NumberValue("GlowOpacity", 100.0, 5.0, 100.0, 5.0, { mode.equals("Glow", true) })
    )
    private val glowRadius by setting(
        NumberValue("GlowRadius", 5.0, 2.0, 16.0, 1.0, { mode.equals("Glow", true) })
    )
    val healthColor by setting(ModeValue("HPColor", "Health", arrayOf("Health", "Static")))
    val health by setting(BooleanValue("HPBar", true))
    val armor by setting(BooleanValue("Armor", true))
    val box by setting(BooleanValue("Box", true))
    val tags by setting(BooleanValue("Tags", true))

    @EventTarget
    fun onRender(event: Render3DEvent) {
        this.displayName = this.mode
        if (this.mode.equals("Box", ignoreCase = true)) {
            this.doBoxESP(event)
        }
        if (this.mode.equals("2D", ignoreCase = true)) {
            ESP2D.updatePositions(mc)
        }
        if (this.mode.equals("Outline", ignoreCase = true)) {
            outLineESP(event)
        }
        if (this.mode.equals("Glow", ignoreCase = true)) {
            glowESP(event)
        }
    }

    @EventTarget
    fun onRender(event: Render2DEvent) {
        if (this.mode.equals("2D", ignoreCase = true)) {
            ESP2D.renderBox(mc)
        }
    }

    private fun outLineESP(event: Render3DEvent) {
        for (o in this.mc.theWorld.loadedEntityList) {
            if (isSelected(o, false)) {
                OutlineRenderer.outlineEntity(o, event.partialTicks, Color.WHITE.rgb)
            }
        }
    }

    private fun glowESP(event: Render3DEvent) {
        val base = glowColors[glowColor] ?: glowColors["Blue"]!!
        val opacity = (glowOpacity.toFloat() / 100f).coerceIn(0f, 1f)
        val radius = glowRadius.toFloat()
        val targets = ArrayList<Entity>()
        for (o in this.mc.theWorld.loadedEntityList) {
            if (isSelected(o, false)) {
                targets.add(o)
            }
        }
        if (targets.isEmpty()) {
            return
        }
        GlowEspRenderer.renderGlow(targets, event.partialTicks, base.rgb, radius, opacity)
    }

    private fun doBoxESP(event: Render3DEvent) {
        GL11.glBlendFunc(770, 771)
        GL11.glEnable(3042)
        GL11.glEnable(2848)
        GL11.glLineWidth(2.0f)
        GL11.glDisable(3553)
        GL11.glDisable(2929)
        GL11.glDepthMask(false)
        val client = Oxygen.moduleManager.getModule("Client") as? Client
        for (o in this.mc.theWorld.loadedEntityList) {
            if (isSelected(o, false)) {
                if (o is EntityLivingBase && o.hurtTime > 0) {
                    RenderUtil.entityESPBox(o, Color(255, 0, 0), event)
                } else if (o.isInvisible && client?.targetEnabled("Invisibles") == true) {
                    RenderUtil.entityESPBox(o, Color(255, 255, 0), event)
                } else {
                    RenderUtil.entityESPBox(o, Color(255, 255, 255), event)
                }
            }
        }
        GL11.glDisable(2848)
        GL11.glEnable(3553)
        GL11.glEnable(2929)
        GL11.glDepthMask(true)
        GL11.glDisable(3042)
    }

    fun pre() {
        GL11.glDisable(2929)
        GL11.glDisable(3553)
        GL11.glEnable(3042)
        GL11.glBlendFunc(770, 771)
    }

    fun post() {
        GL11.glDisable(3042)
        GL11.glEnable(3553)
        GL11.glEnable(2929)
        GL11.glColor3d(1.0, 1.0, 1.0)
    }

    companion object {
        @JvmField
        var espColours: Color = Color.GRAY
        @JvmField
        var healthColors: Color = Color.GREEN
    }
}
