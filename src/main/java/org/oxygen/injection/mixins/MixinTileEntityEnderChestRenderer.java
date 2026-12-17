package org.oxygen.injection.mixins;

import org.oxygen.Oxygen;
import org.oxygen.module.modules.render.ChestESP;
import org.oxygen.utils.render.OutlineRenderer;
import net.minecraft.client.model.ModelChest;
import net.minecraft.client.renderer.tileentity.TileEntityEnderChestRenderer;
import net.minecraft.tileentity.TileEntityEnderChest;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TileEntityEnderChestRenderer.class)
public class MixinTileEntityEnderChestRenderer {

    @Shadow
    @Final
    private static ResourceLocation ENDER_CHEST_TEXTURE;
    @Shadow
    private ModelChest field_147521_c;

    @Inject(
        method = "renderTileEntityAt(Lnet/minecraft/tileentity/TileEntityEnderChest;DDDFI)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/model/ModelChest;renderAll()V",
            shift = At.Shift.AFTER
        )
    )
    public void renderEnderChestOutline(
        TileEntityEnderChest te, double x, double y, double z, float partialTicks, int destroyStage,
        CallbackInfo ci
    ) {
        ChestESP chestESP = (ChestESP) Oxygen.moduleManager.getModule(ChestESP.class);
        if (chestESP == null || !chestESP.getToggle() || !chestESP.getEnderChest() || !te.hasWorldObj()) {
            return;
        }
        boolean box = chestESP.getModeValue().equalsIgnoreCase("Box");
        if (!box) {
            return;
        }
        if (this.field_147521_c == null) {
            return;
        }
        OutlineRenderer.outline(chestESP.getChestESPColours().getRGB(), 3f, false,
                this.field_147521_c::renderAll);
    }
}
