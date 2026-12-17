package org.oxygen.module.modules.render

import org.oxygen.annotations.EventTarget
import org.oxygen.annotations.ModuleInfo
import org.oxygen.event.events.RenderGuiEvent
import org.oxygen.gui.hud.HudManager
import org.oxygen.module.Category
import org.oxygen.module.Module
import org.oxygen.module.setting.BooleanValue
import org.oxygen.module.setting.NumberValue

@ModuleInfo(name = "TargetHUD", category = Category.Render)
class TargetHUD : Module() {

    val positionX by setting(NumberValue("PositionX", 50.0, 0.0, 100.0, 1.0))
    val positionY by setting(NumberValue("PositionY", 35.0, 0.0, 100.0, 1.0))
    val scale by setting(NumberValue("Scale", 1.0, 0.5, 1.5, 0.05))
    val linger by setting(NumberValue("Linger", 0.3, 0.0, 2.0, 0.05))
    val frosted by setting(BooleanValue("FrostedGlass", true))
    val showHealth by setting(BooleanValue("ShowHealth", true))
    val showDistance by setting(BooleanValue("ShowDistance", true))
    val showArmor by setting(BooleanValue("ShowArmor", true))
    val hitAnimation by setting(BooleanValue("HitAnimation", true))
    val hitParticles by setting(BooleanValue("HitParticles", true))
    val particleAmount by setting(NumberValue("ParticleAmount", 1.2, 0.0, 3.0, 0.1))
    val burstForce by setting(NumberValue("BurstForce", 1.0, 0.2, 2.5, 0.05))

    private val renderer = TargetHudRenderer(this)

    @EventTarget
    private fun onRenderGui(event: RenderGuiEvent) {
        if (isShowDebug() || HudManager.editorOpen) {
            return
        }
        renderer.render(event.sr)
    }

    private fun isShowDebug(): Boolean = this.mc.gameSettings.showDebugInfo
}
