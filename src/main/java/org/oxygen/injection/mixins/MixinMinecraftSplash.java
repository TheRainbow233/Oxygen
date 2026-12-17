package org.oxygen.injection.mixins;

import org.oxygen.gui.splash.SplashAnimation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureManager;
import org.lwjgl.opengl.Display;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public class MixinMinecraftSplash {

    @Inject(method = "createDisplay", at = @At("RETURN"))
    private void oxygen$splashPrepare(CallbackInfo ci) {
        SplashAnimation.prepare();
    }

    @Inject(method = "drawSplashScreen", at = @At("HEAD"), cancellable = true)
    private void oxygen$earlySplash(TextureManager textureManager, CallbackInfo ci) {
        if (!SplashAnimation.available()) return;
        try {
            SplashAnimation.draw();
            Display.update();
        } catch (Throwable ignored) {
        }
        ci.cancel();
    }
}
