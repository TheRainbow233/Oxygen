package org.oxygen.gui.clickgui.flat

import org.oxygen.module.setting.ItemSetting
import net.minecraft.item.ItemStack

internal class FlatItemCard(screen: FlatClickGui, private val set: ItemSetting) :
    FlatSettingCard(screen, set) {

    private var hover = 0f
    private var chipRect = FlatRect(0f, 0f, 0f, 0f)

    override fun height(): Float = 62f

    override fun draw(mx: Float, my: Float) {
        drawCard()
        val cy = y + 31f

        ui.drawText(16, ui.fitText(16, set.name, width - 32f - 160f), x + 16f, cy, pal.ink)

        val selected = set.value
        val tiles = selected.take(3)
        val stackW = if (tiles.isEmpty()) 0f else 24f + 18f * (tiles.size - 1)
        val countText = selected.size.toString()
        val countW = ui.textWidth(13, countText)
        var chipW = 7f + 8f + countW + 8f + 20f + 8f
        if (tiles.isNotEmpty()) chipW += stackW + 8f
        val chipH = 36f
        val chipX = x + width - 16f - chipW
        val chipY = cy - chipH / 2f
        chipRect = FlatRect(chipX, chipY, chipW, chipH)

        hover = screen.approach(hover, if (chipRect.contains(mx, my)) 1f else 0f, 16f)
        drawChip(chipX, chipY, chipW, chipH, 11f, hover)

        var cursor = chipX + 7f
        if (tiles.isNotEmpty()) {
            val tileY = cy - 12f
            for (i in tiles.indices) {
                val tileX = cursor + i * 18f
                drawItemTile(tiles[i], tileX, tileY, 24f, 6f)
            }
            cursor += stackW + 8f
        }
        ui.drawText(13, countText, cursor, cy, pal.accentDeep)
        cursor += countW + 8f
        ui.drawIcon(20, FlatIcons.EXPAND, cursor + 10f, cy, pal.muted)
    }

    private fun drawItemTile(stack: ItemStack, tx: Float, ty: Float, size: Float, radius: Float) {
        ui.drawRoundedRect(tx, ty, size, size, radius, pal.blockTile)
        ui.drawItemIcon(stack, tx + 2f, ty + 2f, size - 4f, size - 4f)
        ui.drawRoundedOutline(tx, ty, size, size, radius, pal.window, 2f)
        ui.drawRoundedOutline(tx, ty, size, size, radius, pal.cardBorder, 1f)
    }

    override fun mouseClicked(mx: Float, my: Float, button: Int): Boolean {
        if (button == 0 && isHovered(mx, my)) {
            screen.openPopup(FlatItemPopup(screen, set))
            return true
        }
        return false
    }
}
