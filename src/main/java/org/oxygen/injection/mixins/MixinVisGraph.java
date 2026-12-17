package org.oxygen.injection.mixins;

import org.oxygen.module.modules.render.Xray;
import net.minecraft.client.renderer.chunk.SetVisibility;
import net.minecraft.client.renderer.chunk.VisGraph;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(VisGraph.class)
public class MixinVisGraph {

    @Inject(method = "computeVisibility", at = @At("HEAD"), cancellable = true)
    private void oxygen$computeVisibility(CallbackInfoReturnable<SetVisibility> cir) {
        if (Xray.isActive()) {
            SetVisibility visibility = new SetVisibility();
            visibility.setAllVisible(true);
            cir.setReturnValue(visibility);
        }
    }
}
