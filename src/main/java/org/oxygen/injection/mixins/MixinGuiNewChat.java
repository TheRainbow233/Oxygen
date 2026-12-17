package org.oxygen.injection.mixins;

import java.util.List;

import org.oxygen.Oxygen;
import org.oxygen.event.events.ChatEvent;
import org.oxygen.gui.chat.ChatAnim;
import org.oxygen.gui.clickgui.flat.FlatUi;
import org.oxygen.module.modules.client.HUD;
import org.oxygen.module.modules.render.BetterChat;
import org.oxygen.utils.render.BlurEngine;
import com.mojang.realmsclient.gui.ChatFormatting;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ChatLine;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiNewChat;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.MathHelper;

@Mixin(GuiNewChat.class)
public abstract class MixinGuiNewChat extends Gui {

	@Shadow
	@Final
	private Minecraft mc;

	@Shadow
	@Final
	private List<ChatLine> drawnChatLines;

	@Shadow
	private int scrollPos;

	@Shadow
    private boolean isScrolled;

    private String lastMessage;
    private int sameMessageAmount;
    private int line;

    @Unique
    private final FlatUi oxygen$chatUi = new FlatUi();
    @Unique
    private final ChatAnim oxygen$chatVisAnim = new ChatAnim();
    @Unique
    private final ChatAnim oxygen$chatHeightAnim = new ChatAnim();
    @Unique
    private float oxygen$chatLastAlpha = 127.0F;

    @Unique
    private BetterChat oxygen$betterChat() {
        Object module = Oxygen.INSTANCE.moduleManager.getModule("BetterChat");
        if (module instanceof BetterChat && ((BetterChat) module).getToggle()) {
            return (BetterChat) module;
        }
        return null;
    }

    @Unique
    private void oxygen$resetChatAnim() {
        oxygen$chatVisAnim.reset();
        oxygen$chatHeightAnim.reset();
        oxygen$chatLastAlpha = 127.0F;
    }

    @Unique
    private float oxygen$prepareChatPanel(HUD hud, int updateCounter, int maxLines, boolean isOpen,
                                          float opacityFactor, float chatScale, int chatWidth) {
        int visible = 0;
        int maxL1 = 0;
        for (int i1 = 0; i1 + this.scrollPos < this.drawnChatLines.size() && i1 < maxLines; ++i1) {
            ChatLine chatline = this.drawnChatLines.get(i1 + this.scrollPos);
            if (chatline == null) continue;
            int j1 = updateCounter - chatline.getUpdatedCounter();
            if (j1 < 200 || isOpen) {
                double d0 = (double) j1 / 200.0D;
                d0 = 1.0D - d0;
                d0 *= 10.0D;
                d0 = MathHelper.clamp_double(d0, 0.0D, 1.0D);
                d0 *= d0;
                int l1 = (int) (255.0D * d0);
                if (isOpen) l1 = 255;
                l1 = (int) ((float) l1 * opacityFactor);
                if (l1 > 3) {
                    ++visible;
                    if (l1 > maxL1) maxL1 = l1;
                }
            }
        }

        long now = System.currentTimeMillis();
        boolean wanted = visible > 0;
        float contentHeightGui = (visible * 9.0F + 6.0F) * chatScale;
        oxygen$chatVisAnim.setTarget(wanted ? 1.0F : 0.0F, 180, now);
        oxygen$chatHeightAnim.setTarget(wanted ? contentHeightGui : 0.0F, 210, now);
        oxygen$chatVisAnim.update(now);
        oxygen$chatHeightAnim.update(now);

        float vis = oxygen$chatVisAnim.getValue();
        if (wanted && maxL1 > 0) {
            oxygen$chatLastAlpha = maxL1 * 0.5F;
        }
        float animHeight = oxygen$chatHeightAnim.getValue();
        if (vis <= 0.01F || animHeight <= 0.01F) {
            return 0.0F;
        }

        float slideLocal = (1.0F - vis) * 3.0F;
        float drawHeightGui = wanted ? Math.max(animHeight, contentHeightGui) : animHeight;
        ScaledResolution sr = new ScaledResolution(this.mc);
        float baseGuiY = sr.getScaledHeight() - 48.0F + 20.0F;
        float gx = 2.0F - 4.0F * chatScale;
        float gw = (chatWidth + 8.0F) * chatScale;
        float bottomGui = baseGuiY + 3.0F * chatScale + slideLocal * chatScale;
        float gy = bottomGui - drawHeightGui;
        float radius = Math.min(4.5F * chatScale, Math.min(gw, drawHeightGui) * 0.5F);
        int alpha = (int) MathHelper.clamp_float(oxygen$chatLastAlpha * vis, 0.0F, 255.0F);
        if (alpha > 1) {
            oxygen$drawChatPanel(sr, gx, gy, gw, drawHeightGui, radius, alpha << 24, hud != null && hud.getBlur());
        }
        return slideLocal;
    }

    @Unique
    private void oxygen$drawChatPanel(ScaledResolution sr, float gx, float gy, float gw, float gh,
                                      float radius, int argb, boolean useBlur) {
        boolean blurred = false;
        if (useBlur && BlurEngine.isAvailable()) {
            boolean depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
            boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
            GlStateManager.pushMatrix();
            try {
                this.mc.entityRenderer.setupOverlayRendering();
                blurred = BlurEngine.panel(gx, gy, gw, gh)
                        .round(radius)
                        .tint(argb)
                        .noGlow()
                        .draw();
            } finally {
                GlStateManager.popMatrix();
                GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
                if (depth) GlStateManager.enableDepth(); else GlStateManager.disableDepth();
                if (blend) GlStateManager.enableBlend(); else GlStateManager.disableBlend();
            }
        }
        if (blurred) {
            return;
        }
        FlatUi ui = oxygen$chatUi;
        ui.update(sr);
        float sc = ui.getScale();
        if (sc <= 0.0F) {
            return;
        }
        boolean depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
        GlStateManager.pushMatrix();
        try {
            this.mc.entityRenderer.setupOverlayRendering();
            GlStateManager.translate(ui.getOriginX(), ui.getOriginY(), 0.0F);
            GlStateManager.scale(sc, sc, 1.0F);
            GlStateManager.disableDepth();
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
            ui.drawRoundedRect(ui.toVirtualX(gx), ui.toVirtualY(gy), gw / sc, gh / sc, radius / sc, argb);
        } finally {
            ui.clearScissor();
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            if (depth) GlStateManager.enableDepth(); else GlStateManager.disableDepth();
            if (blend) GlStateManager.enableBlend(); else GlStateManager.disableBlend();
            GlStateManager.popMatrix();
        }
    }

    @Shadow
    public abstract void printChatMessageWithOptionalDeletion(IChatComponent chatComponent, int chatLineId);

    /**
     * @author Liuli
     */
    @Overwrite
    public void printChatMessage(IChatComponent chatComponent) {
        final BetterChat chat = oxygen$betterChat();
        if (chat == null || !chat.getChatCombine()) {
            this.printChatMessageWithOptionalDeletion(chatComponent, 0);
            return;
        }

        String text = oxygen$fixString(chatComponent.getFormattedText());

        if (text.equals(this.lastMessage)) {
            (Minecraft.getMinecraft()).ingameGUI.getChatGUI().deleteChatLine(this.line);
            this.sameMessageAmount++;
            chatComponent.appendText(ChatFormatting.WHITE + " [" + "x" + this.sameMessageAmount + "]");
        } else {
            this.sameMessageAmount = 1;
        }

        this.lastMessage = text;
        this.line++;
        if (this.line > 256)
            this.line = 0;

        printChatMessageWithOptionalDeletion(chatComponent, this.line);
    }

    @Unique
    private String oxygen$fixString(String str) {
        str = str.replaceAll("\uF8FF", "");

        StringBuilder sb=new StringBuilder();
        for (char c : str.toCharArray()) {
            if ((int) c > (33 + 65248) && (int) c < (128 + 65248)) {
                sb.append(Character.toChars((int) c - 65248));
            } else {
                sb.append(c);
            }
        }

        return sb.toString();
    }

	/**
     * @author Rainbow
     */
	@Overwrite
	public void drawChat(int p_146230_1_) {
        final HUD hud = (HUD) Oxygen.INSTANCE.moduleManager.getModule("HUD");
        final BetterChat chat = oxygen$betterChat();

        if (this.mc.gameSettings.chatVisibility == EntityPlayer.EnumChatVisibility.HIDDEN) {
            return;
        }
        int i = this.getLineCount();
        boolean flag = this.getChatOpen();
        int j = 0;
        int k = this.drawnChatLines.size();
        float f = this.mc.gameSettings.chatOpacity * 0.9F + 0.1F;
        if (k <= 0) {
            oxygen$resetChatAnim();
            return;
        }

        float f1 = this.getChatScale();
        int l = MathHelper.ceiling_float_int((float) this.getChatWidth() / f1);
        boolean roundedChat = chat != null && chat.getChatFont() && chat.getChatRect();
        if (!roundedChat) {
            oxygen$resetChatAnim();
        }

        float slideLocal = 0.0F;
        if (roundedChat) {
            slideLocal = oxygen$prepareChatPanel(hud, p_146230_1_, i, flag, f, f1, l);
        }

        GlStateManager.pushMatrix();
        try {
            if (roundedChat) {
                this.mc.entityRenderer.setupOverlayRendering();
                double baseGuiY = new ScaledResolution(this.mc).getScaledHeight() - 48.0D + 20.0D;
                GlStateManager.translate(2.0F, (float) baseGuiY + slideLocal * f1, 0.0F);
                GlStateManager.scale(f1, f1, 1.0F);
            } else {
                GlStateManager.translate(2.0F, 20.0F, 0.0F);
                GlStateManager.scale(f1, f1, 1.0F);
            }

            float textVis = roundedChat ? oxygen$chatVisAnim.getValue() : 1.0F;
            for (int i1 = 0; i1 + this.scrollPos < this.drawnChatLines.size() && i1 < i; ++i1) {
                ChatLine chatline = this.drawnChatLines.get(i1 + this.scrollPos);

                if (chatline != null) {
                    int j1 = p_146230_1_ - chatline.getUpdatedCounter();

                    if (j1 < 200 || flag) {
                        double d0 = (double) j1 / 200.0D;
                        d0 = 1.0D - d0;
                        d0 = d0 * 10.0D;
                        d0 = MathHelper.clamp_double(d0, 0.0D, 1.0D);
                        d0 = d0 * d0;
                        int l1 = (int) (255.0D * d0);

                        if (flag) {
                            l1 = 255;
                        }

                        l1 = (int) ((float) l1 * f);
                        ++j;

                        if (l1 > 3) {
                            int textAlpha = roundedChat ? (int) (l1 * textVis) : l1;
                            if (roundedChat && textAlpha <= 3) {
                                continue;
                            }
                            int i2 = 0;
                            int j2 = -i1 * 9;

                            GlStateManager.pushMatrix();
                            try {
                                if (chat != null && chat.getChatAnim() && !flag) {
                                    if (j1 <= 20) {
                                        GL11.glTranslatef((float) (-(l + 4) * easeInQuart(1 - ((j1 + mc.timer.renderPartialTicks) / 20.0))), 0F, 0F);
                                    }
                                    if (j1 >= 180) {
                                        GL11.glTranslatef((float) (-(l + 4) * easeInQuart(((j1 + mc.timer.renderPartialTicks) - 180) / 20.0)), 0F, 0F);
                                    }
                                }

                                if (chat != null && chat.getChatRect() && !roundedChat) {
                                    Gui.drawRect(i2, j2 - 9, i2 + l + 4, j2, l1 / 2 << 24);
                                }

                                String s = chatline.getChatComponent().getFormattedText();

                                GlStateManager.enableBlend();
                                if (chat != null && chat.getChatFont()) {
                                    Oxygen.INSTANCE.fontmanager.font(18).drawStringWithShadow(s, i2, j2 - 7.5f, 16777215 + (textAlpha << 24));
                                } else {
                                    this.mc.fontRendererObj.drawStringWithShadow(s, (float) i2, (float) (j2 - 8), 16777215 + (textAlpha << 24));
                                }
                                GlStateManager.disableAlpha();
                                GlStateManager.disableBlend();
                            } finally {
                                GlStateManager.popMatrix();
                            }
                        }
                    }
                }
            }

            if (flag) {
                int k2 = this.mc.fontRendererObj.FONT_HEIGHT;
                GlStateManager.translate(-3.0F, 0.0F, 0.0F);
                int l2 = k * k2 + k;
                int i3 = j * k2 + j;
                int j3 = this.scrollPos * i3 / k;
                int k1 = i3 * i3 / l2;

                if (l2 != i3) {
                    int k3 = j3 > 0 ? 170 : 96;
                    int l3 = this.isScrolled ? 13382451 : 3355562;
                    Gui.drawRect(0, -j3, 2, -j3 - k1, l3 + (k3 << 24));
                    Gui.drawRect(2, -j3, 1, -j3 - k1, 13421772 + (k3 << 24));
                }
            }
        } finally {
            GlStateManager.popMatrix();
        }
    }

    private double easeInQuart(double x) {
        return x * x * x * x;
    }

	@Inject(method = "printChatMessageWithOptionalDeletion", at = @At("HEAD"), cancellable = true)
    public void eventChat(IChatComponent chatComponent, int chatLineId, CallbackInfo callbackInfo) {
    	ChatEvent ec = new ChatEvent(chatComponent.getUnformattedText());
        ec.call();

        if (ec.isCancelled()) {
        	callbackInfo.cancel();
        }
    }

	@Shadow
	public int getLineCount() {
		return 0;
	}

	@Shadow
	public boolean getChatOpen() {
		return false;
	}

	@Shadow
	public int getChatWidth() {
		return 0;
	}

	@Shadow
	public float getChatScale() {
		return 0;

	}

}
