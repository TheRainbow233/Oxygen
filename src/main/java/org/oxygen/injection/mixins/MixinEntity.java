package org.oxygen.injection.mixins;

import org.oxygen.utils.MinecraftWrapper;

import org.oxygen.Oxygen;
import org.oxygen.event.events.StrafeEvent;
import org.oxygen.injection.interfaces.IEntity;
import org.oxygen.module.Module;
import org.oxygen.module.modules.combat.Hitbox;
import org.oxygen.utils.rotation.RotationManager;
import net.minecraft.client.Minecraft;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;

import net.minecraft.entity.Entity;
import net.minecraft.util.AxisAlignedBB;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public class MixinEntity implements IEntity {
	
	@Shadow
    private AxisAlignedBB boundingBox;
	
	@Shadow
	private int nextStepDistance;
	
	@Shadow
	private int fire;

	@Shadow
	public boolean isInWeb;

	@Inject(method = "moveFlying", at = @At("HEAD"), cancellable = true)
	private void handleRotations(float strafe, float forward, float friction, final CallbackInfo callbackInfo) {
		//noinspection ConstantConditions
		if ((Object) this != MinecraftWrapper.getPlayer())
			return;

		final StrafeEvent strafeEvent = new StrafeEvent(strafe, forward, friction);
		strafeEvent.call();

		if (strafeEvent.isCancelled())
			callbackInfo.cancel();
	}

	@Redirect(method = "moveFlying", expect = 2, at = @At(value = "FIELD",
			target = "Lnet/minecraft/entity/Entity;rotationYaw:F", opcode = Opcodes.GETFIELD))
	private float oxygen$moveFlyingYaw(Entity self) {
		return RotationManager.moveFixYaw(self);
	}

	/**
	 * @author TH3RA1NB0W
	 * @reason
	 */
	@Overwrite
	public float getCollisionBorderSize()
	{
        Module hitbox = Oxygen.INSTANCE.moduleManager.getModule(Hitbox.class);
        if (hitbox != null && hitbox.getToggle()) {
            return (float) (0.1F + Hitbox.INSTANCE.getSize());
        } else  {
            return 0.1F;
        }
    }

	@Override
	public AxisAlignedBB oxygen$getBoundingBox() {
		return this.boundingBox;
	}

	@Override
	public int oxygen$getNextStepDistance() {
		return this.nextStepDistance;
	}

	@Override
	public void oxygen$setNextStepDistance(int distance) {
		this.nextStepDistance = distance;
	}

	@Override
	public int oxygen$getFire() {
		return this.fire;		
	}

	@Override
	public void oxygen$setFire(int tick) {
		this.fire = tick;
	}

	@Override
	public boolean oxygen$getInWeb() {
		return isInWeb;
	}

	@Override
	public void oxygen$setInWeb(boolean inWeb) {
		isInWeb = inWeb;
	}

}
