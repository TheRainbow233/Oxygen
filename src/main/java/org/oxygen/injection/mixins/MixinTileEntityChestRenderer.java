package org.oxygen.injection.mixins;

import org.oxygen.Oxygen;
import org.oxygen.module.modules.render.ChestESP;
import org.oxygen.utils.render.OutlineRenderer;
import net.minecraft.client.model.ModelChest;
import net.minecraft.client.renderer.tileentity.TileEntityChestRenderer;
import net.minecraft.tileentity.TileEntityChest;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TileEntityChestRenderer.class)
public class MixinTileEntityChestRenderer {

    @Final
    @Shadow
    private static net.minecraft.util.ResourceLocation textureTrappedDouble;
    @Final
    @Shadow
    private static net.minecraft.util.ResourceLocation textureChristmasDouble;
    @Final
    @Shadow
    private static net.minecraft.util.ResourceLocation textureNormalDouble;
    @Final
    @Shadow
    private static net.minecraft.util.ResourceLocation textureChristmas;
    @Shadow
    @Final
    private static net.minecraft.util.ResourceLocation textureTrapped;
    @Shadow
    @Final
    private static net.minecraft.util.ResourceLocation textureNormal;
    @Shadow
    private ModelChest simpleChest;
    @Shadow
    private ModelChest largeChest;
    @Shadow
    private boolean isChristmas;

    @Inject(
        method = "renderTileEntityAt(Lnet/minecraft/tileentity/TileEntityChest;DDDFI)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/model/ModelChest;renderAll()V",
            shift = At.Shift.AFTER
        )
    )
    public void renderChestOutline(
        TileEntityChest te, double x, double y, double z, float partialTicks, int destroyStage,
        CallbackInfo ci
    ) {
        ChestESP chestESP = (ChestESP) Oxygen.moduleManager.getModule(ChestESP.class);
        if (chestESP == null || !chestESP.getToggle() || !chestESP.getChest() || !te.hasWorldObj()) {
            return;
        }
        boolean box = chestESP.getModeValue().equalsIgnoreCase("Box");
        if (!box) {
            return;
        }

        ModelChest model = (te.adjacentChestXPos == null && te.adjacentChestZPos == null)
                ? this.simpleChest : this.largeChest;
        if (model == null) {
            return;
        }
        OutlineRenderer.outline(chestESP.getChestESPColours().getRGB(), 3f, false, model::renderAll);
    }
}
