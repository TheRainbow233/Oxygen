package org.oxygen.injection.mixins;

import org.oxygen.gui.splash.SplashAnimation;
import net.minecraftforge.fml.client.SplashProgress;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = SplashProgress.class, remap = false)
public final class MixinSplashProgress {

    @Inject(method = "getBool", at = @At("HEAD"), cancellable = true, remap = false)
    private static void oxygen$forceSplash(String key, boolean fallback, CallbackInfoReturnable<Boolean> cir) {
        if ("enabled".equals(key)) cir.setReturnValue(Boolean.TRUE);
    }

    @Inject(method = "finish", at = @At("RETURN"), remap = false)
    private static void oxygen$finished(CallbackInfo ci) {
        SplashAnimation.finish();
    }
}
