package org.oxygen.gui.splash;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;

final class SplashGlyphFont {

    private static final int SS = 3;
    private static final String CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789%·.- ";

    private static final class Glyph {
        int texture;
        float advance;
        float width;
        float height;
        float top;
        float padLeft;
    }

    private final Map<Character, Glyph> glyphs = new HashMap<Character, Glyph>();
    private final float ascent;

    SplashGlyphFont(Font font, float sizeDesign) {
        Font hi = font.deriveFont(sizeDesign * SS);
        BufferedImage probe = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
        Graphics2D pg = probe.createGraphics();
        quality(pg);
        pg.setFont(hi);
        FontMetrics fm = pg.getFontMetrics();
        ascent = fm.getAscent() / SS;
        pg.dispose();

        int pad = 2;
        int imgH = fm.getHeight() + pad * 2;
        for (int i = 0; i < CHARS.length(); i++) {
            char ch = CHARS.charAt(i);
            Glyph g = new Glyph();
            g.advance = advanceOf(hi, ch) / SS;
            if (ch == ' ') {
                glyphs.put(ch, g);
                continue;
            }
            int imgW = Math.max(1, (int) Math.ceil(advanceOf(hi, ch))) + pad * 2;
            BufferedImage img = new BufferedImage(imgW, imgH, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g2 = img.createGraphics();
            quality(g2);
            g2.setColor(Color.WHITE);
            g2.setFont(hi);
            g2.drawString(String.valueOf(ch), pad, pad + fm.getAscent());
            g2.dispose();
            g.texture = SplashAnimation.uploadTexture(img, false);
            g.width = imgW / (float) SS;
            g.height = imgH / (float) SS;
            g.top = -(pad + fm.getAscent()) / (float) SS;
            g.padLeft = pad / (float) SS;
            glyphs.put(ch, g);
        }
    }

    float width(String text, float tracking) {
        float total = 0F;
        for (int i = 0; i < text.length(); i++) {
            Glyph g = glyphs.get(text.charAt(i));
            total += (g == null ? 0F : g.advance) + tracking;
        }
        return Math.max(0F, total - tracking);
    }

    void draw(String text, float x, float baselineY, float tracking, float alpha, int rgb, boolean alignRight) {
        float total = width(text, tracking);
        float pen = alignRight ? x - total : x;
        float cr = ((rgb >> 16) & 0xFF) / 255F;
        float cg = ((rgb >> 8) & 0xFF) / 255F;
        float cb = (rgb & 0xFF) / 255F;
        for (int i = 0; i < text.length(); i++) {
            Glyph g = glyphs.get(text.charAt(i));
            if (g == null) continue;
            if (g.texture != 0) {
                SplashAnimation.drawTextureTinted(g.texture,
                        pen - g.padLeft, baselineY + g.top, g.width, g.height, alpha, cr, cg, cb);
            }
            pen += g.advance + tracking;
        }
    }

    void drawCentered(String text, float cx, float baselineY, float tracking, float alpha, int rgb) {
        float total = width(text, tracking);
        draw(text, cx - total / 2F, baselineY, tracking, alpha, rgb, false);
    }

    void dispose() {
        for (Glyph g : glyphs.values()) {
            if (g.texture != 0) {
                SplashAnimation.deleteTexture(g.texture);
                g.texture = 0;
            }
        }
        glyphs.clear();
    }

    private static float advanceOf(Font font, char ch) {
        BufferedImage tmp = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = tmp.createGraphics();
        g.setFont(font);
        float adv = font.createGlyphVector(g.getFontRenderContext(), new char[]{ch}).getGlyphMetrics(0).getAdvanceX();
        g.dispose();
        return adv;
    }

    private static void quality(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
    }
}
