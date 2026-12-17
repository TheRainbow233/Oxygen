package org.oxygen.injection.mixins;

import org.oxygen.injection.accessors.IEntityThrowable;
import net.minecraft.entity.projectile.EntityThrowable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(EntityThrowable.class)
public abstract class MixinEntityThrowable implements IEntityThrowable {

    @Accessor("inGround")
    @Override
    public abstract boolean isInGroundThrowable();
}
