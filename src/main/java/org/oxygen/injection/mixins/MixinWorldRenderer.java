package org.oxygen.injection.mixins;

import org.oxygen.module.modules.render.Xray;
import net.minecraft.client.renderer.WorldRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.nio.IntBuffer;

@Mixin(WorldRenderer.class)
public class MixinWorldRenderer {

    @Redirect(
        method = "putColorMultiplier",
        at = @At(value = "INVOKE", target = "Ljava/nio/IntBuffer;put(II)Ljava/nio/IntBuffer;")
    )
    private IntBuffer oxygen$putColor(IntBuffer buffer, int index, int color) {
        if (Xray.isSemiEnabled() && !Xray.isCurrentBlockVisible()) {
            int alpha = Xray.getOpacityAlpha();
            color = (color & 0xFFFFFF) | (alpha << 24);
        }
        return buffer.put(index, color);
    }
}
