package org.oxygen.injection.mixins;

import org.oxygen.module.modules.combat.KeepSprint;
import net.minecraft.entity.player.EntityPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(EntityPlayer.class)
public class MixinEntityPlayer {

    @ModifyConstant(method = "attackTargetEntityWithCurrentItem", constant = @Constant(doubleValue = 0.6D))
    private double oxygen$keepSprintMotion(double constant) {
        EntityPlayer self = (EntityPlayer) (Object) this;
        if (KeepSprint.isActive() && self.isSprinting()) {
            return KeepSprint.motionAfterAttack(self.onGround);
        }
        return constant;
    }

    @Redirect(
        method = "attackTargetEntityWithCurrentItem",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/EntityPlayer;setSprinting(Z)V")
    )
    private void oxygen$keepSprintState(EntityPlayer instance, boolean sprinting) {
        if (KeepSprint.isActive()) {
            return;
        }
        instance.setSprinting(sprinting);
    }
}
