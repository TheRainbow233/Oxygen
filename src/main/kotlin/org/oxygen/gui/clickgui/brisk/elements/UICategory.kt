package org.oxygen.gui.clickgui.brisk.elements

import org.oxygen.Oxygen
import org.oxygen.gui.clickgui.brisk.ClickGuiTheme
import org.oxygen.gui.clickgui.brisk.ClickUI
import org.oxygen.gui.clickgui.brisk.elements.mod.UIMods
import org.oxygen.module.Category
import org.oxygen.utils.render.RenderUtil
import kotlin.math.abs

class UICategory(private var parent: ClickUI, private val category: Category) {
    private val width = 100
    private val height = 23
    var x: Int = 0
    var y: Double = 0.0

    init {
        animationY = 35.0
    }

    fun draw() {
        if (this.category == currentCategory) {
            val targetY = this.y - this.parent.y
            val speed: Double = (if (targetY < animationY) (animationY - targetY) else abs(animationY - targetY)) * 20
            animationY = RenderUtil.getAnimationState(animationY, targetY, speed)
            RenderUtil.drawRoundedRect(
                this.parent.x.toFloat(),
                (this.parent.y + animationY - 8).toFloat(),
                (this.parent.x + this.width).toFloat(),
                (this.parent.y + animationY + this.height).toFloat(),
                3.0f,
                ClickGuiTheme.categoryHighlight
            )
        }

        Oxygen.fontmanager.font(20).drawString(
            this.category.name,
            this.x.toFloat(),
            this.y.toInt().toFloat(),
            ClickGuiTheme.categoryText
        )
    }

    fun mouseClicked(mouseX: Int, mouseY: Int, mouseButton: Int) {
        if (mouseButton == 0 && this.isHovered(mouseX, mouseY)) {
            currentCategory = this.category
            UIMods.startY = 0f
        }
    }

    fun isHovered(mouseX: Int, mouseY: Int): Boolean {
        return mouseX >= this.x && mouseX <= this.x + this.width && mouseY >= this.y - 6 && mouseY <= this.y + this.height
    }

    companion object {
        var currentCategory: Category? = null
        private var animationY = 0.0
    }
}
