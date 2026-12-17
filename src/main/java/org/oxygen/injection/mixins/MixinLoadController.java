package org.oxygen.injection.mixins;

import org.oxygen.gui.splash.SplashAnimation;
import net.minecraftforge.fml.common.LoadController;
import net.minecraftforge.fml.common.LoaderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = LoadController.class, remap = false)
public abstract class MixinLoadController {

    @Inject(
            method = "distributeStateMessage(Lnet/minecraftforge/fml/common/LoaderState;[Ljava/lang/Object;)V",
            at = @At("HEAD"),
            remap = false
    )
    private void oxygen$loadingStage(LoaderState state, Object[] arguments, CallbackInfo ci) {
        SplashAnimation.loadingStage(state.name());
    }
}
