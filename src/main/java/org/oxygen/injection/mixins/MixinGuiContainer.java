package org.oxygen.injection.mixins;

import org.oxygen.Oxygen;
import org.oxygen.module.modules.client.HUD;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.GlStateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiContainer.class)
public class MixinGuiContainer {

	@Unique
	private static final float OXYGEN_ANIM_MS = 52.0F;

	@Unique
	private float oxygen$progress = 0.0F;

	@Unique
	private long oxygen$lastMs = 0L;

	@Unique
	private float oxygen$frameScale = 1.0F;

	@Unique
	private int oxygen$pushed = 0;

	@Inject(method = "drawScreen", at = @At("HEAD"))
	private void oxygen$recoverLeakedMatrix(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
		while (this.oxygen$pushed > 0) {
			GlStateManager.popMatrix();
			this.oxygen$pushed--;
		}
		this.oxygen$frameScale = 1.0F;
	}

	@Inject(method = "drawScreen", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/inventory/GuiContainer;drawGuiContainerBackgroundLayer(FII)V",
			shift = At.Shift.BEFORE))
	private void oxygen$scaleBackground(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
		HUD hud = (HUD) Oxygen.INSTANCE.moduleManager.getModule(HUD.class);
        if (hud != null && hud.getGuiAnimation()) {
            float scale = this.oxygen$advance();
            this.oxygen$frameScale = scale;
            if (scale < 1.0F) {
                this.oxygen$push(scale);
            }
        }
    }

	@Inject(method = "drawScreen", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiScreen;drawScreen(IIF)V",
			shift = At.Shift.BEFORE))
	private void oxygen$unscaleButtons(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
		this.oxygen$popAll();
	}

	@Inject(method = "drawScreen", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiScreen;drawScreen(IIF)V",
			shift = At.Shift.AFTER))
	private void oxygen$scaleItems(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
		if (this.oxygen$frameScale < 1.0F) {
			this.oxygen$push(this.oxygen$frameScale);
		}
	}

	@Inject(method = "drawScreen", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/GlStateManager;popMatrix()V",
			shift = At.Shift.BEFORE))
	private void oxygen$restoreMatrix(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
		this.oxygen$popAll();
	}

	@Inject(method = "drawScreen", at = @At("RETURN"))
	private void oxygen$restoreMatrixOnReturn(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
		this.oxygen$popAll();
	}

	@Unique
	private void oxygen$push(float scale) {
		GuiScreen screen = (GuiScreen) (Object) this;
		float width = screen.width;
		float height = screen.height;
		GlStateManager.pushMatrix();
		GlStateManager.translate((width - width * scale) / 2.0F, (height - height * scale) / 2.0F, 0.0F);
		GlStateManager.scale(scale, scale, 1.0F);
		this.oxygen$pushed++;
	}

	@Unique
	private void oxygen$popAll() {
		while (this.oxygen$pushed > 0) {
			GlStateManager.popMatrix();
			this.oxygen$pushed--;
		}
	}

	@Unique
	private float oxygen$advance() {
		long now = Minecraft.getSystemTime();
		if (this.oxygen$lastMs == 0L) {
			this.oxygen$lastMs = now;
			return this.oxygen$progress;
		}
		long dt = now - this.oxygen$lastMs;
		this.oxygen$lastMs = now;
		if (dt <= 0L) {
			return this.oxygen$progress;
		}
		if (dt > 100L) {
			dt = 100L;
		}
		this.oxygen$progress += (1.0F - this.oxygen$progress) * (float) (1.0D - Math.exp(-dt / (double) OXYGEN_ANIM_MS));
		if (this.oxygen$progress > 0.995F) {
			this.oxygen$progress = 1.0F;
		}
		return this.oxygen$progress;
	}
}
