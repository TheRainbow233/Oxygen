package org.oxygen.injection.mixins;

import org.oxygen.utils.Helper;
import org.oxygen.Oxygen;
import org.oxygen.event.events.ClickMouseEvent;
import org.oxygen.event.events.KeyEvent;
import org.oxygen.event.events.TickEvent;
import org.oxygen.module.Module;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.Session;

import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.Display;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public class MixinMinecraft {

    @Shadow
    public Session session;

    @Shadow
    public GuiScreen currentScreen;

    @Shadow
    public EntityPlayerSP thePlayer;

    @Inject(method = "runGameLoop", at = @At("HEAD"))
    private void runGameLoop(CallbackInfo ci) {
        Helper.onGameLoop();
    }

    @Inject(method = "startGame", at = @At(value = "FIELD", target = "Lnet/minecraft/client/Minecraft;ingameGUI:Lnet/minecraft/client/gui/GuiIngame;", shift = At.Shift.AFTER))
    private void startGame(CallbackInfo callbackInfo) {
        Oxygen.INSTANCE.start();
    }

    @Inject(method = "shutdownMinecraftApplet", at = @At("HEAD"))
    private void stopClient(CallbackInfo callbackInfo) {
        Oxygen.INSTANCE.shutdown();
    }

    @Inject(method = "runTick", at = @At("HEAD"))
    private void eventTick(CallbackInfo callbackInfo) {
        new TickEvent().call();
    }

    @Inject(method = "runTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;dispatchKeypresses()V", shift = At.Shift.AFTER))
    private void onKey(CallbackInfo callbackInfo) {
        int k = Keyboard.getEventKey() == 0 ? Keyboard.getEventCharacter() + 256 : Keyboard.getEventKey();
        if (Keyboard.getEventKeyState() && this.currentScreen == null) {
            new KeyEvent(k).call();
            for(Module m : Oxygen.moduleManager.getModules()) {
                if(k == m.getKeyCode()) {
                    m.setToggle(!m.getToggle());
                }
            }
        }
    }

    @Inject(method = "clickMouse", at = @At("HEAD"))
    private void clickMouse(CallbackInfo ci) {
        new ClickMouseEvent(0).call();
    }

    @Inject(method = "rightClickMouse", at = @At("HEAD"))
    private void rightClickMouse(CallbackInfo ci) {
        new ClickMouseEvent(1).call();
    }

    @Inject(method = "createDisplay", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/Display;setTitle(Ljava/lang/String;)V", shift = At.Shift.AFTER))
    private void createDisplay(CallbackInfo callbackInfo) {
        Display.setTitle(Oxygen.NAME + " " + Oxygen.VERSION + (Oxygen.DEV_MODE ? " | DevMode" : ""));
    }
}
