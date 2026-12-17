package org.oxygen.injection.mixins;

import org.oxygen.module.modules.render.Xray;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.BlockRendererDispatcher;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.util.BlockPos;
import net.minecraft.world.IBlockAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockRendererDispatcher.class)
public class MixinBlockRendererDispatcher {

    @Inject(method = "renderBlock", at = @At("HEAD"), cancellable = true)
    private void oxygen$renderBlock(IBlockState state, BlockPos pos, IBlockAccess blockAccess, WorldRenderer worldRendererIn, CallbackInfoReturnable<Boolean> cir) {
        if (!Xray.isActive()) {
            return;
        }
        Block block = state.getBlock();
        if (Xray.isHiddenLiquid(block)) {
            cir.setReturnValue(false);
            return;
        }
        boolean visible = Xray.isVisible(block);
        if (!visible && Xray.isFull()) {
            cir.setReturnValue(false);
            return;
        }
        Xray.setCurrentBlockVisible(visible);
    }
}
