package org.oxygen.injection.mixins;

import org.oxygen.gui.splash.SplashAnimation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraftforge.fml.client.SplashProgress$3", remap = false)
public abstract class MixinSplashRenderer {

    @Inject(method = "run", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/Display;update()V"), remap = false)
    private void oxygen$frame(CallbackInfo ci) {
        SplashAnimation.draw();
    }

    @ModifyArg(method = "run", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/Display;sync(I)V"), index = 0, remap = false)
    private int oxygen$frameLimit(int original) {
        return 60;
    }
}
