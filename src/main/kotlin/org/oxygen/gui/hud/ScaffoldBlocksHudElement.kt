package org.oxygen.gui.hud

import org.oxygen.Oxygen
import org.oxygen.gui.clickgui.flat.FlatUi
import org.oxygen.module.modules.client.HUD
import org.oxygen.module.modules.world.Scaffold
import org.oxygen.utils.MinecraftWrapper
import org.oxygen.utils.render.BlurEngine
import net.minecraft.client.gui.ScaledResolution
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.item.ItemStack

class ScaffoldBlocksHudElement(private val hud: HUD) :
    HudElement("scaffoldblocks", "Scaffold Blocks", 0f, 0f) {

    private companion object {
        const val CARD_H = 22f
        const val RADIUS = 7f
        const val PAD_L = 4f
        const val ICON = 16f
        const val GAP = 2f
        const val PAD_R = 6f
        const val COUNT_FONT = 13
        const val DEFAULT_OFFSET_Y = 24.5f

        const val BG_BLUR = 0xAD252229.toInt()
        const val BG_SOLID = 0xEB252229.toInt()
        const val TEXT_COLOR = 0xFFECECF1.toInt()
    }

    private val flatUi = FlatUi()

    override fun render(sr: ScaledResolution): Boolean {
        val scaffold = Oxygen.moduleManager.getModule("Scaffold") as? Scaffold
        val stack = if (scaffold != null && scaffold.toggle) scaffold.currentBlock else null
        if (stack == null) {
            setSize(placeholderWidth(), CARD_H)
            if (!placed) {
                placeCentered(sr)
            } else {
                updatePosition(sr)
            }
            return false
        }

        val countText = countBlocks(stack).toString()
        val font = Oxygen.fontmanager.font(COUNT_FONT)
        val textWidth = font.getStringWidth(countText).toFloat()
        val w = PAD_L + ICON + GAP + textWidth + PAD_R
        val h = CARD_H
        setSize(w, h)
        if (!placed) {
            placeCentered(sr)
        } else {
            updatePosition(sr)
        }

        val blurred = hud.blur && BlurEngine.isAvailable() && BlurEngine.panel(x, y, w, h)
            .round(RADIUS)
            .tint(BG_BLUR)
            .noGlow()
            .draw()

        drawCardShapes(sr, stack, w, h, blurred)

        val textY = y + (h - font.getHeight()) / 2f + 0.5f
        GlStateManager.enableBlend()
        GlStateManager.color(1f, 1f, 1f, 1f)
        font.drawString(countText, x + PAD_L + ICON + GAP, textY, TEXT_COLOR)
        return true
    }

    private fun drawCardShapes(sr: ScaledResolution, stack: ItemStack, w: Float, h: Float, blurred: Boolean) {
        val ui = flatUi
        ui.update(sr)
        val s = ui.scale
        if (s <= 0f) return

        val vx = ui.toVirtualX(x)
        val vy = ui.toVirtualY(y)
        val vw = w / s
        val vh = h / s

        GlStateManager.pushMatrix()
        GlStateManager.translate(ui.originX, ui.originY, 0f)
        GlStateManager.scale(s, s, 1f)
        GlStateManager.disableDepth()
        GlStateManager.enableBlend()
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0)
        try {
            if (!blurred) {
                ui.drawRoundedRect(vx, vy, vw, vh, RADIUS / s, BG_SOLID)
            }
            val iconV = ICON / s
            ui.drawItemIcon(
                stack,
                vx + PAD_L / s,
                vy + ((h - ICON) / 2f) / s,
                iconV,
                iconV
            )
        } finally {
            ui.clearScissor()
            GlStateManager.color(1f, 1f, 1f, 1f)
            GlStateManager.enableDepth()
            GlStateManager.popMatrix()
        }
    }

    private fun placeCentered(sr: ScaledResolution) {
        placeDefault(
            sr.scaledWidth / 2f - width / 2f,
            sr.scaledHeight / 2f - height / 2f + DEFAULT_OFFSET_Y,
            sr
        )
    }

    private fun placeholderWidth(): Float =
        PAD_L + ICON + GAP + Oxygen.fontmanager.font(COUNT_FONT).getStringWidth("64").toFloat() + PAD_R

    private fun countBlocks(stack: ItemStack): Int {
        val player = MinecraftWrapper.player ?: return stack.stackSize
        val inventory = player.inventory ?: return stack.stackSize
        var total = 0
        for (i in 0..8) {
            val other = inventory.mainInventory.getOrNull(i) ?: continue
            if (other.item === stack.item && other.itemDamage == stack.itemDamage) {
                total += other.stackSize
            }
        }
        return if (total > 0) total else stack.stackSize
    }
}
