package org.oxygen.injection.mixins;

import org.oxygen.utils.MinecraftWrapper;

import org.oxygen.Oxygen;
import org.oxygen.module.modules.client.Rotations;
import org.oxygen.module.modules.render.Nametags;
import org.oxygen.module.modules.render.TrueSight;
import org.oxygen.utils.EntityUtils;
import org.oxygen.utils.render.OutlineRenderer;
import org.oxygen.utils.rotation.RotationManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.RendererLivingEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RendererLivingEntity.class)
public class MixinRendererLivingEntity<T extends EntityLivingBase> extends Render {

    @Shadow
    protected ModelBase mainModel;

    protected MixinRendererLivingEntity(RenderManager renderManagerIn, ModelBase modelBaseIn, float shadowSizeIn) {
        super(renderManagerIn);
        this.mainModel = modelBaseIn;
        this.shadowSize = shadowSizeIn;
    }

    private static float oxygen$partialTicks;

    @Inject(method = "doRender(Lnet/minecraft/entity/EntityLivingBase;DDDFF)V", at = @At("HEAD"))
    private void oxygen$capturePartialTicks(EntityLivingBase entity, double x, double y, double z,
                                            float entityYaw, float partialTicks, CallbackInfo ci) {
        oxygen$partialTicks = partialTicks;
    }

    @Redirect(method = "doRender(Lnet/minecraft/entity/EntityLivingBase;DDDFF)V",
            at = @At(value = "FIELD",
                    target = "Lnet/minecraft/entity/EntityLivingBase;prevRotationPitch:F",
                    opcode = Opcodes.GETFIELD))
    private float oxygen$headPitchPrev(EntityLivingBase entity) {
        return oxygen$computeHeadPitch(entity);
    }

    @Redirect(method = "doRender(Lnet/minecraft/entity/EntityLivingBase;DDDFF)V",
            at = @At(value = "FIELD",
                    target = "Lnet/minecraft/entity/EntityLivingBase;rotationPitch:F",
                    opcode = Opcodes.GETFIELD))
    private float oxygen$headPitchCurrent(EntityLivingBase entity) {
        return oxygen$computeHeadPitch(entity);
    }

    private static float oxygen$computeHeadPitch(EntityLivingBase entity) {
        if (entity == null) {
            return 0.0F;
        }
        if (entity == MinecraftWrapper.getPlayer()
                && RotationManager.isActive()
                && Rotations.INSTANCE.getHeadValue()) {
            return RotationManager.getInterpolatedPitch(oxygen$partialTicks);
        }
        return entity.prevRotationPitch + (entity.rotationPitch - entity.prevRotationPitch) * oxygen$partialTicks;
    }

    @Inject(method = "renderName(Lnet/minecraft/entity/EntityLivingBase;DDD)V", at = @At("HEAD"), cancellable = true)
    public void renderName(EntityLivingBase entity, double x, double y, double z, CallbackInfo ci) {
        if (Oxygen.INSTANCE.moduleManager.getModule(Nametags.class).getToggle() && EntityUtils.isSelected(entity, false))
            ci.cancel();
    }

    @Inject(
        method = "renderModel(Lnet/minecraft/entity/EntityLivingBase;FFFFFF)V",
        at = @At("HEAD"),
        cancellable = true
    )
    public void renderModelOutline(
        EntityLivingBase entity, float limbSwing, float limbSwingAmount,
        float ageInTicks, float netHeadYaw, float headPitch, float scaleFactor,
        CallbackInfo ci
    ) {
        if (!OutlineRenderer.active) {
            return;
        }
        int c = OutlineRenderer.activeColor;
        float r = (float) (c >> 16 & 255) / 255.0F;
        float g = (float) (c >> 8 & 255) / 255.0F;
        float b = (float) (c & 255) / 255.0F;
        float a = (float) (c >>> 24 & 255) / 255.0F;
        if (a <= 0.0F) a = 1.0F;
        GL11.glColor4f(r, g, b, a);
        GlStateManager.color(r, g, b, a);
        this.mainModel.render(entity, limbSwing, limbSwingAmount, ageInTicks,
                netHeadYaw, headPitch, scaleFactor);
        ci.cancel();
    }

    @Redirect(
        method = "renderModel(Lnet/minecraft/entity/EntityLivingBase;FFFFFF)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/entity/EntityLivingBase;isInvisibleToPlayer(Lnet/minecraft/entity/player/EntityPlayer;)Z"
        )
    )
    public boolean redirectInvisibleToPlayer(EntityLivingBase entity, EntityPlayer player) {
        boolean original = entity.isInvisibleToPlayer(player);
        if (!original) {
            return false;
        }
        boolean trueSight = Oxygen.INSTANCE.moduleManager.getModule(TrueSight.class).getToggle()
                || TrueSight.INSTANCE.getEntities();
        return !trueSight;
    }

    @Override
    protected ResourceLocation getEntityTexture(Entity entity) {
        return null;
    }
}
