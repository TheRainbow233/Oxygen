package org.oxygen.gui.splash;

import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

public final class SplashAnimation {

    private static final float DESIGN_W = 1920F, DESIGN_H = 1080F;
    private static final float CX = 960F, CY = 486F;
    private static final float WORD_CY = CY + 6F;
    private static final float BIG = 372F, TRACE_O = 304F, FINAL_O = 256F;
    private static final float FONT_SIZE = 196F;
    private static final String WORD = "Oxygen";
    private static final float BAR_W = 760F, BAR_Y = 958F, BAR_H = 8F;
    private static final int TERMS = 110, SAMPLES = 512, PATH = 720;
    private static final float OS = 256F;
    private static final int GLYPH_CANVAS = 320;
    private static final float PAPER = GLYPH_CANVAS / OS;

    private static final int INK_R = 240, INK_G = 245, INK_B = 255;

    private static int glyphTex, grainTex;
    private static final int[] LETTER_TEX = new int[WORD.length()];
    private static final float[] ADVANCE = new float[WORD.length()];
    private static float wordWidth;
    private static float offX, offY;
    private static int[] freq = new int[0];
    private static float[] re = new float[0], im = new float[0], pathX = new float[0], pathY = new float[0];
    private static SplashGlyphFont font15, font12;

    private static long started, lastFrame;
    private static float pxScale = 1F;
    private static boolean initialized, failed, finished, completing;
    private static final SplashStage STAGE = new SplashStage();
    private static final IntBuffer VIEWPORT = BufferUtils.createIntBuffer(16);

    private SplashAnimation() { }

    public static void prepare() {
        if (initialized || failed || !Display.isCreated()) return;
        try {
            initialize();
        } catch (Throwable t) {
            fail(t);
        }
    }

    public static boolean available() {
        return !failed;
    }

    public static void loadingStage(String state) {
        SplashStage.advance(state);
    }

    public static void draw() {
        drawFrame();
    }

    public static void finish() {
        if (finished) return;
        boolean canPresent = !failed && initialized && started != 0L && Display.isCreated();
        if (canPresent) {
            completing = true;
            try {
                drawFrame();
                Display.update();
            } catch (Throwable ignored) {
            } finally {
                completing = false;
            }
        }
        finished = true;
        deleteAllTextures();
    }

    private static void fail(Throwable t) {
        failed = true;
        System.out.println("[Oxygen] Splash animation disabled: " + t);
        t.printStackTrace();
    }

    private static void initialize() {
        Font base = new Font("SansSerif", Font.PLAIN, (int) FONT_SIZE);
        try (InputStream in = SplashAnimation.class
                .getResourceAsStream("/assets/minecraft/oxygen/fonts/MiSans-Medium.ttf")) {
            if (in != null) base = Font.createFont(Font.TRUETYPE_FONT, in);
        } catch (Throwable ignored) {
        }
        Font big = base.deriveFont(FONT_SIZE);

        float baseline = findBaseline(big, 'O', 300F, GLYPH_CANVAS / 2F);

        BufferedImage oImg = renderGlyph(big, 'O', baseline);
        glyphTex = uploadTexture(oImg, false);
        try {
            buildSeries(oImg);
        } catch (Throwable t) {
            freq = new int[0];
        }

        wordWidth = 0F;
        for (int i = 0; i < WORD.length(); i++) {
            char ch = WORD.charAt(i);
            float adv = measureAdvance(big, ch) + (i < WORD.length() - 1 ? 5F : 0F);
            ADVANCE[i] = adv;
            wordWidth += adv;
            if (i == 0) continue;
            LETTER_TEX[i] = uploadTexture(renderGlyph(big, ch, baseline), false);
        }

        font15 = new SplashGlyphFont(base, 15F);
        font12 = new SplashGlyphFont(base, 12F);
        grainTex = uploadTexture(buildGrain(), true);
        initialized = true;
        System.out.println("[Oxygen] Animated splash initialized (" + freq.length + " epicycles)");
    }

    private static float findBaseline(Font font, char ch, float guess, float targetCenter) {
        int size = 512;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        quality(g);
        g.setColor(Color.WHITE);
        g.setFont(font);
        g.drawString(String.valueOf(ch), size / 2F - measureAdvance(font, ch) / 2F, guess);
        g.dispose();
        int minY = size, maxY = -1;
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                if (((img.getRGB(x, y) >>> 24) & 0xFF) > 100) {
                    if (y < minY) minY = y;
                    if (y > maxY) maxY = y;
                }
            }
        }
        if (maxY < 0) return guess;
        float c = (minY + maxY + 1) / 2F;
        return guess + (targetCenter - c);
    }

    private static BufferedImage renderGlyph(Font font, char ch, float baseline) {
        BufferedImage img = new BufferedImage(GLYPH_CANVAS, GLYPH_CANVAS, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        quality(g);
        g.setColor(Color.WHITE);
        g.setFont(font);
        g.drawString(String.valueOf(ch), GLYPH_CANVAS / 2F - measureAdvance(font, ch) / 2F, baseline);
        g.dispose();
        return img;
    }

    private static float measureAdvance(Font font, char ch) {
        BufferedImage tmp = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = tmp.createGraphics();
        g.setFont(font);
        float adv = font.createGlyphVector(g.getFontRenderContext(), new char[]{ch}).getGlyphMetrics(0).getAdvanceX();
        g.dispose();
        return adv;
    }

    private static BufferedImage buildGrain() {
        int n = 128;
        BufferedImage img = new BufferedImage(n, n, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                int i = y * n + x;
                int v = 180 + (int) Math.floor(rnd(i, 9) * 75);
                int a = 6 + (int) Math.floor(rnd(i, 3) * 8);
                img.setRGB(x, y, (a << 24) | (v << 16) | (v << 8) | v);
            }
        }
        return img;
    }

    private static void buildSeries(BufferedImage image) {
        int w = image.getWidth(), h = image.getHeight();
        boolean[] mask = new boolean[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                mask[y * w + x] = ((image.getRGB(x, y) >>> 24) & 0xFF) > 100;
            }
        }

        int[] label = new int[w * h], stack = new int[w * h];
        int next = 1, best = 0, bestSize = 0;
        for (int i = 0; i < mask.length; i++) {
            if (!mask[i] || label[i] != 0) continue;
            int top = 0, count = 0;
            stack[top++] = i;
            label[i] = next;
            while (top > 0) {
                int p = stack[--top];
                count++;
                int px = p % w, py = p / w;
                int[] around = {px > 0 ? p - 1 : -1, px < w - 1 ? p + 1 : -1, py > 0 ? p - w : -1, py < h - 1 ? p + w : -1};
                for (int q : around) {
                    if (q >= 0 && mask[q] && label[q] == 0) {
                        label[q] = next;
                        stack[top++] = q;
                    }
                }
            }
            if (count > bestSize) {
                bestSize = count;
                best = next;
            }
            next++;
        }
        int start = -1;
        for (int i = 0; i < mask.length; i++) {
            mask[i] = label[i] == best && best != 0;
            if (mask[i] && start < 0) start = i;
        }
        if (start < 0) return;

        int minX = w, minY = h, maxX = -1, maxY = -1;
        for (int i = 0; i < mask.length; i++) {
            if (!mask[i]) continue;
            int mx = i % w, my = i / w;
            if (mx < minX) minX = mx;
            if (mx > maxX) maxX = mx;
            if (my < minY) minY = my;
            if (my > maxY) maxY = my;
        }
        offX = (minX + maxX + 1) / 2F - w / 2F;
        offY = (minY + maxY + 1) / 2F - h / 2F;

        int[] dx = {-1, -1, 0, 1, 1, 1, 0, -1}, dy = {0, -1, -1, -1, 0, 1, 1, 1};
        int sx = start % w, sy = start / w, x = sx, y = sy, dir = 0;
        List<float[]> outline = new ArrayList<float[]>();
        for (int step = 0; step < w * h * 4; step++) {
            outline.add(new float[]{x + 0.5F - w / 2F - offX, y + 0.5F - h / 2F - offY});
            boolean moved = false;
            for (int k = 0; k < 8; k++) {
                int d = (dir + k) % 8, nx = x + dx[d], ny = y + dy[d];
                if (nx >= 0 && ny >= 0 && nx < w && ny < h && mask[ny * w + nx]) {
                    x = nx;
                    y = ny;
                    dir = (d + 5) % 8;
                    moved = true;
                    break;
                }
            }
            if (!moved || (x == sx && y == sy && outline.size() > 2)) break;
        }
        if (outline.size() < 16) return;

        int n = outline.size();
        float[] length = new float[n + 1];
        for (int i = 0; i < n; i++) {
            float[] a = outline.get(i), b = outline.get((i + 1) % n);
            length[i + 1] = length[i] + (float) Math.hypot(b[0] - a[0], b[1] - a[1]);
        }
        float total = length[n];
        float[] zr = new float[SAMPLES], zi = new float[SAMPLES];
        int seg = 0;
        for (int s = 0; s < SAMPLES; s++) {
            float target = total * s / SAMPLES;
            while (seg < n - 1 && length[seg + 1] < target) seg++;
            float span = Math.max(1e-4F, length[seg + 1] - length[seg]);
            float u = (target - length[seg]) / span;
            float[] a = outline.get(seg), b = outline.get((seg + 1) % n);
            zr[s] = mix(a[0], b[0], u);
            zi[s] = mix(a[1], b[1], u);
        }

        final float[] cr = new float[SAMPLES], ci = new float[SAMPLES];
        for (int k = 0; k < SAMPLES; k++) {
            double sr = 0, si = 0;
            for (int s = 0; s < SAMPLES; s++) {
                double a = -2 * Math.PI * k * s / SAMPLES, c = Math.cos(a), sn = Math.sin(a);
                sr += zr[s] * c - zi[s] * sn;
                si += zr[s] * sn + zi[s] * c;
            }
            cr[k] = (float) (sr / SAMPLES);
            ci[k] = (float) (si / SAMPLES);
        }
        Integer[] order = new Integer[SAMPLES];
        for (int k = 0; k < SAMPLES; k++) order[k] = k;
        Arrays.sort(order, new Comparator<Integer>() {
            @Override
            public int compare(Integer a, Integer b) {
                return Float.compare(cr[b] * cr[b] + ci[b] * ci[b], cr[a] * cr[a] + ci[a] * ci[a]);
            }
        });
        int terms = Math.min(TERMS, SAMPLES);
        int[] f = new int[terms];
        float[] r = new float[terms], i2 = new float[terms];
        for (int k = 0; k < terms; k++) {
            int idx = order[k];
            f[k] = idx <= SAMPLES / 2 ? idx : idx - SAMPLES;
            r[k] = cr[idx];
            i2[k] = ci[idx];
        }
        float[] px = new float[PATH + 1], py = new float[PATH + 1];
        for (int p = 0; p <= PATH; p++) {
            double theta = 2 * Math.PI * p / PATH, sxv = 0, syv = 0;
            for (int k = 0; k < terms; k++) {
                double a = f[k] * theta, c = Math.cos(a), sn = Math.sin(a);
                sxv += r[k] * c - i2[k] * sn;
                syv += r[k] * sn + i2[k] * c;
            }
            px[p] = (float) sxv;
            py[p] = (float) syv;
        }
        assert px != null && py != null;
        freq = f;
        re = r;
        im = i2;
        pathX = px;
        pathY = py;
    }

    private static void drawFrame() {
        if (finished || failed || !Display.isCreated()) return;
        int pw = Math.max(1, Display.getWidth()), ph = Math.max(1, Display.getHeight());
        float scale = Math.min(pw / DESIGN_W, ph / DESIGN_H);
        if (scale <= 0F) return;
        if (!initialized) {
            try {
                initialize();
            } catch (Throwable t) {
                fail(t);
                return;
            }
        }
        pxScale = scale;
        float w = pw / scale, h = ph / scale;
        float stageX = w / 2F - DESIGN_W / 2F, stageY = h / 2F - DESIGN_H / 2F;

        if (started == 0L) {
            started = System.nanoTime();
            lastFrame = started;
        }
        long now = System.nanoTime();
        float dt = (now - lastFrame) / 1.0e9F;
        lastFrame = now;
        if (dt <= 0F || dt > 0.25F) dt = 1F / 60F;
        float t = (now - started) / 1.0e9F;

        VIEWPORT.clear();
        GL11.glGetInteger(GL11.GL_VIEWPORT, VIEWPORT);
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL11.glMatrixMode(GL11.GL_PROJECTION);
        GL11.glPushMatrix();
        GL11.glLoadIdentity();
        GL11.glOrtho(0, w, h, 0, -1, 1);
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
        GL11.glPushMatrix();
        GL11.glLoadIdentity();
        try {
            GL11.glViewport(0, 0, pw, ph);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
            GL11.glDisable(GL11.GL_FOG);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glEnable(GL11.GL_LINE_SMOOTH);
            GL11.glHint(GL11.GL_LINE_SMOOTH_HINT, GL11.GL_NICEST);
            GL11.glShadeModel(GL11.GL_SMOOTH);
            GL11.glDisable(GL11.GL_TEXTURE_2D);

            GL11.glClearColor(4 / 255F, 6 / 255F, 11 / 255F, 1F);
            GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);

            GL11.glTranslatef(stageX, stageY, 0F);
            render(t, dt);
        } catch (Throwable t2) {
            fail(t2);
        } finally {
            GL11.glMatrixMode(GL11.GL_MODELVIEW);
            GL11.glPopMatrix();
            GL11.glMatrixMode(GL11.GL_PROJECTION);
            GL11.glPopMatrix();
            GL11.glPopAttrib();
            GL11.glViewport(VIEWPORT.get(0), VIEWPORT.get(1), VIEWPORT.get(2), VIEWPORT.get(3));
        }
    }

    private static void render(float t, float dt) {
        radialGradient(CX, CY - 40F, 1050F,
                new int[]{rgbaF(72, 102, 235, 0.115F), rgbaF(40, 60, 140, 0.045F), 0x00000000},
                new float[]{0F, 0.45F, 1F});
        drawGrain();

        float intro = emphasized(t / 0.7F);
        float trace = smooth((t - 0.35F) / 3.0F);
        float reveal = standard((t - 3.35F) / 0.6F);
        float settle = emphasized((t - 3.7F) / 1.0F);
        boolean traced = freq.length > 0;
        float revealEased = traced ? reveal : intro;
        float idle = smooth((t - 5.0F) / 0.8F);
        float dust = smooth((t - 9.4F) / 0.9F);

        float wordLeft = CX - wordWidth / 2F;
        float oCellCx = wordLeft + ADVANCE[0] / 2F;

        float containerScale = mix(mix(0.6F, 1F, intro), 0.88F, settle);
        float containerAlpha = intro * (1F - settle);
        float containerSize = BIG * containerScale;

        float oSideTrace = TRACE_O * mix(mix(0.6F, 1F, intro), 1F, settle);
        float oSide = mix(oSideTrace, FINAL_O, settle);
        float oCx = mix(CX, oCellCx + 1F, settle);
        float oCy = mix(CY, WORD_CY, settle);

        float lightBase = (0.55F + 0.10F * (float) Math.sin(t * 1.6F) * idle + (1F - settle) * 0.35F) * intro;
        float lightFlash = 0.55F * pulse(t, 3.35F, 0.9F);
        float glowCy = mix(CY, WORD_CY, settle);
        float glowR = mix(BIG * 1.55F, wordWidth * 0.74F, settle);
        float glowA = mix(1F, 0.82F, settle);
        if (lightBase + lightFlash > 0.01F) {
            float k = lightBase + lightFlash;
            radialGradient(CX, glowCy, glowR, new int[]{
                    rgbaF(123, 152, 255, 0.16F * k * glowA),
                    rgbaF(210, 222, 255, 0.17F * k * glowA),
                    0x00000000
            }, new float[]{0F, 0.42F, 1F});
        }

        openingSeeds(CX, CY, t);
        tonalLayers(CX, CY, containerSize, containerAlpha, t, settle);
        contourMotion(CX, CY, containerSize, t, intro, revealEased);
        ripples(CX, CY, t);
        if (settle > 0.01F) {
            periodicRipple(CX, mix(CY, WORD_CY, settle), Math.max(BIG * 0.62F, wordWidth * 0.55F), t, settle);
        }
        if (containerAlpha > 0.004F) {
            fillRR(CX - containerSize / 2F, CY - containerSize / 2F, containerSize, containerSize,
                    containerSize / 2F, 0xFFFFFFFF, 0.045F * containerAlpha);
            strokeRR(CX - containerSize / 2F, CY - containerSize / 2F, containerSize, containerSize,
                    containerSize / 2F, 0xFFFFFFFF, 0.16F * containerAlpha, 2F);
        }
        float unit = oSideTrace / OS;
        float epiAlpha = intro * (1F - revealEased);
        if (traced && epiAlpha > 0.01F) epicycles(CX, CY, unit, trace, epiAlpha);
        if (traced) burst(CX, CY, (BIG * 0.72F) / OS, t);
        float glyphK = oSide / OS;
        float glyphZoom = mix(0.92F, 1F, revealEased);
        float gs = oSide * glyphZoom;
        if (revealEased > 0.01F) {
            float cs = gs * PAPER;
            drawTextureTinted(glyphTex,
                    oCx - cs / 2F - offX * glyphK, oCy - cs / 2F - offY * glyphK,
                    cs, cs, revealEased, 1F, 1F, 1F);
        }
        brackets(wordLeft, wordWidth, t, idle);
        waitingDust(wordLeft, wordWidth, t, dust);
        drawWordmark(t);
        drawProgress(t, dt);
    }

    private static void drawGrain() {
        if (grainTex == 0) return;
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, grainTex);
        GL11.glColor4f(1F, 1F, 1F, 0.55F);
        float u = DESIGN_W / 128F, v = DESIGN_H / 128F;
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2f(0F, 0F); GL11.glVertex2f(0F, 0F);
        GL11.glTexCoord2f(0F, v); GL11.glVertex2f(0F, DESIGN_H);
        GL11.glTexCoord2f(u, v); GL11.glVertex2f(DESIGN_W, DESIGN_H);
        GL11.glTexCoord2f(u, 0F); GL11.glVertex2f(DESIGN_W, 0F);
        GL11.glEnd();
        GL11.glDisable(GL11.GL_TEXTURE_2D);
    }

    private static void openingSeeds(float x, float y, float t) {
        if (t >= 1.15F) return;
        for (int i = 0; i < 4; i++) {
            float age = t - i * 0.055F;
            float p = emphasized(age / 0.8F);
            float a = smooth(age / 0.18F) * (1F - smooth((age - 0.5F) / 0.4F));
            if (a <= 0.003F) continue;
            double angle = i * Math.PI / 2 - Math.PI / 4 + (1 - p) * 0.35;
            float distance = mix(330F, 48F, p);
            float px = x + (float) Math.cos(angle) * distance;
            float py = y + (float) Math.sin(angle) * distance;
            float w = mix(56F, 21F, p), h = mix(21F, 11F, p);
            GL11.glPushMatrix();
            GL11.glTranslatef(px, py, 0F);
            GL11.glRotatef((float) Math.toDegrees(angle), 0F, 0F, 1F);
            fillRRHorizontalGradient(-w / 2F, -h / 2F, w, h, h / 2F, -w / 2F, w / 2F,
                    new int[]{rgbaF(160, 184, 255, 0.62F * a), rgbaF(107, 138, 246, 0.42F * a)},
                    new float[]{0F, 1F}, 1F);
            GL11.glPopMatrix();
        }
    }

    private static void tonalLayers(float x, float y, float size, float alphaIn, float t, float settle) {
        if (size <= 0F) return;
        float a = emphasized((t - 3.3F) / 0.85F) * alphaIn;
        if (a <= 0.003F) return;
        float radius = size / 2F;
        for (int i = 1; i >= 0; i--) {
            float side = i == 0 ? -1F : 1F;
            float sway = (float) Math.sin(t * 0.7F + i * 1.8F);
            float angle = side * (8F + 5F * (1F - settle) + 1.5F * sway) * (float) Math.PI / 180F * a;
            float extent = size * (1.06F + 0.04F * i);
            GL11.glPushMatrix();
            GL11.glTranslatef(x + side * 10F * a, y + 6F * a, 0F);
            GL11.glRotatef((float) Math.toDegrees(angle), 0F, 0F, 1F);
            fillRR(-extent / 2F, -extent / 2F, extent, extent, radius * 1.06F,
                    0xFFFFFFFF, (i == 0 ? 0.042F : 0.032F) * a);
            strokeRR(-extent / 2F, -extent / 2F, extent, extent, radius * 1.06F,
                    0xFFFFFFFF, 0.10F * a, 1.6F);
            GL11.glPopMatrix();
        }
    }

    private static void contourMotion(float x, float y, float size, float t, float intro, float reveal) {
        float a = intro * (1F - reveal) * 0.55F;
        if (a <= 0.003F) return;
        float r = size / 2F + 32F;
        arcStroke(x, y, r, t * 28F - 110F, 74F * intro, 3F, 0xFFFFFFFF, a * 0.55F);
        arcStroke(x, y, r + 18F, 146F - t * 20F, 44F * intro, 2F, rgbF(123, 152, 255), a * 0.75F);
    }

    private static void ripples(float x, float y, float t) {
        for (int i = 0; i < 3; i++) {
            float k = (t - 3.35F - i * 0.16F) / 1.05F;
            if (k > 0F && k < 1F) {
                float r = BIG / 2F + emphasized(k) * 280F;
                circleStroke(x, y, r, 2.6F, rgbF(180, 200, 255), (1F - k) * (1F - k) * 0.32F);
            }
        }
    }

    private static void periodicRipple(float x, float y, float radius, float t, float settle) {
        if (t <= 5.6F) return;
        float k = ((t - 5.6F) % 3.8F) / 1.6F;
        if (k >= 1F) return;
        float rx = radius + emphasized(k) * 120F;
        float ry = Math.min(rx, 170F + emphasized(k) * 60F);
        ellipseStroke(x, y, rx, ry, 2F, 0xFFFFFFFF, (1F - k) * (1F - k) * 0.095F * (0.5F + 0.5F * settle));
    }

    private static void epicycles(float cx, float cy, float unit, float progress, float alpha) {
        double theta = 2 * Math.PI * progress;
        float x = cx, y = cy;
        for (int k = 0; k < freq.length; k++) {
            double a = freq[k] * theta, c = Math.cos(a), s = Math.sin(a);
            float nx = x + unit * (float) (re[k] * c - im[k] * s);
            float ny = y + unit * (float) (re[k] * s + im[k] * c);
            float radius = unit * (float) Math.hypot(re[k], im[k]);
            if (freq[k] != 0 && radius > 1.1F) {
                float weight = Math.min(1F, radius / 34F);
                circleStroke(x, y, radius, 1.4F, rgbF(150, 175, 255), alpha * (0.07F + 0.16F * weight));
                line(x, y, nx, ny, 1.4F, rgbF(190, 208, 255), alpha * (0.16F + 0.30F * weight));
            }
            x = nx;
            y = ny;
        }
        int end = Math.min(PATH, (int) Math.floor(progress * PATH));
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glColor4f(234 / 255F, 241 / 255F, 1F, alpha * 0.92F);
        GL11.glLineWidth(lineWidth(4.2F));
        GL11.glBegin(GL11.GL_LINE_STRIP);
        for (int p = 0; p <= end; p++) GL11.glVertex2f(cx + pathX[p] * unit, cy + pathY[p] * unit);
        if (progress < 1F) GL11.glVertex2f(x, y);
        GL11.glEnd();

        if (progress < 1F && end > 2) {
            int tailLen = 54;
            int from = Math.max(0, end - tailLen);
            GL11.glLineWidth(lineWidth(11F));
            GL11.glBegin(GL11.GL_LINE_STRIP);
            for (int p = from; p <= end; p++) {
                float k = (p - from) / (float) Math.max(1, end - from);
                float r = mix(123F, 143F, k) / 255F, g = mix(152F, 168F, k) / 255F, b = 1F;
                GL11.glColor4f(r, g, b, alpha * 0.55F * k);
                GL11.glVertex2f(cx + pathX[p] * unit, cy + pathY[p] * unit);
            }
            GL11.glColor4f(143 / 255F, 168 / 255F, 1F, alpha * 0.55F);
            GL11.glVertex2f(x, y);
            GL11.glEnd();
        }
        if (progress < 1F) {
            radialGradient(x, y, 26F, new int[]{
                    rgbaF(255, 255, 255, alpha * 0.9F),
                    rgbaF(143, 168, 255, alpha * 0.45F),
                    rgbaF(123, 152, 255, 0F)
            }, new float[]{0F, 0.3F, 1F});
            disc(x, y, 5.2F, 0xFFFFFFFF, alpha);
        }
    }

    private static void burst(float cx, float cy, float unit, float t) {
        float k = (t - 3.3F) / 1.25F;
        if (k <= 0F || k >= 1F || pathX.length == 0) return;
        float e = 1F - (1F - k) * (1F - k) * (1F - k);
        for (int i = 0; i < 140; i++) {
            int p = i * PATH / 140;
            float sx = pathX[p] * unit, sy = pathY[p] * unit;
            double angle = Math.atan2(sy, sx) + (rnd(i, 2) - 0.5F) * 0.7F;
            float d = (42F + 180F * rnd(i, 1)) * e;
            float rr2 = 1.2F + 1.6F * rnd(i, 5);
            float a = (float) Math.sin(Math.PI * k) * (0.28F + 0.48F * rnd(i, 3));
            int col = i % 3 == 0 ? rgbF(143, 168, 255) : rgbF(235, 242, 255);
            disc(cx + sx + (float) Math.cos(angle) * d, cy + sy + (float) Math.sin(angle) * d, rr2, col, a);
        }
    }

    private static void brackets(float wordLeft, float wordWidth, float t, float idle) {
        if (idle <= 0.01F) return;
        float pad = 42F + 6F * (float) Math.sin(t * 2.2F);
        float left = wordLeft - pad;
        float right = wordLeft + wordWidth + pad;
        float top = WORD_CY - 104F - pad * 0.32F;
        float bottom = WORD_CY + 150F + pad * 0.32F;
        float len = 26F * idle;
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glLineWidth(lineWidth(2.6F));
        GL11.glColor4f(210 / 255F, 224 / 255F, 1F, 0.40F * idle);
        float[][] corners = {
                {left, top, 1F, 1F}, {right, top, -1F, 1F},
                {right, bottom, -1F, -1F}, {left, bottom, 1F, -1F}
        };
        for (float[] c : corners) {
            GL11.glBegin(GL11.GL_LINE_STRIP);
            GL11.glVertex2f(c[0] + c[2] * len, c[1]);
            GL11.glVertex2f(c[0], c[1]);
            GL11.glVertex2f(c[0], c[1] + c[3] * len);
            GL11.glEnd();
        }
        float s = ((t - 5.4F) % 4.0F) / 1.4F;
        if (t > 5.4F && s < 1F) {
            float ly = top + 14F + (bottom - top - 28F) * standard(s);
            float a = (float) Math.sin(Math.PI * s) * idle;
            GL11.glLineWidth(lineWidth(2F));
            GL11.glBegin(GL11.GL_LINES);
            GL11.glColor4f(143 / 255F, 168 / 255F, 1F, 0F);
            GL11.glVertex2f(left, ly);
            GL11.glColor4f(143 / 255F, 168 / 255F, 1F, 0.55F * a);
            GL11.glVertex2f((left + right) / 2F, ly);
            GL11.glVertex2f((left + right) / 2F, ly);
            GL11.glColor4f(143 / 255F, 168 / 255F, 1F, 0F);
            GL11.glVertex2f(right, ly);
            GL11.glEnd();
        }
    }

    private static void waitingDust(float wordLeft, float wordWidth, float t, float dust) {
        if (dust <= 0.01F) return;
        for (int i = 0; i < 84; i++) {
            float baseAngle = rnd(i, 1) * (float) Math.PI * 2F;
            float rx = wordWidth * (0.62F + rnd(i, 2) * 0.62F);
            float ry = 120F + rnd(i, 8) * 200F;
            float drift = t * (0.02F + 0.045F * rnd(i, 3)) * (rnd(i, 4) > 0.5F ? 1F : -1F);
            float ang = baseAngle + drift;
            float px = CX + (float) Math.cos(ang) * rx;
            float py = WORD_CY + (float) Math.sin(ang) * ry + (float) Math.sin(t * 0.9F + i * 1.3F) * 10F;
            float tw = 0.72F + 0.28F * (float) Math.sin(t * 1.8F + i * 1.7F);
            float a = dust * (0.10F + 0.28F * rnd(i, 5)) * tw;
            float r = 0.9F + 1.9F * rnd(i, 6);
            if (i % 4 == 0) disc(px, py, r, rgbF(143, 168, 255), a * 1.25F);
            else disc(px, py, r, rgbF(225, 235, 255), a);
        }
    }

    private static void drawWordmark(float t) {
        float wordLeft = CX - wordWidth / 2F;

        float x = wordLeft + ADVANCE[0];
        for (int i = 1; i < WORD.length(); i++) {
            float delay = 3.95F + (i - 1) * 0.06F;
            float d = emphasized((t - delay) / 0.75F);
            float rebound = pulse(t, 4.12F + (i - 1) * 0.06F, 0.66F);
            float wave = t > 9.8F ? pulse((t - 9.8F) % 6.8F, (i - 1) * 0.09F, 0.9F) : 0F;
            if (d > 0.005F) {
                float gy = WORD_CY + 44F * (1F - d) - 7F * rebound - 4.5F * wave;
                float sc = mix(1.17F, 1F, d) + 0.022F * rebound;
                float rot = ((i % 2 == 0) ? -5F : 5F) * (1F - d);
                GL11.glPushMatrix();
                GL11.glTranslatef(x + ADVANCE[i] / 2F, gy, 0F);
                GL11.glRotatef(rot, 0F, 0F, 1F);
                GL11.glScalef(sc, sc, 1F);
                drawTextureTinted(LETTER_TEX[i], -GLYPH_CANVAS / 2F, -GLYPH_CANVAS / 2F,
                        GLYPH_CANVAS, GLYPH_CANVAS, d, INK_R / 255F, INK_G / 255F, INK_B / 255F);
                GL11.glPopMatrix();
            }
            x += ADVANCE[i];
        }

        float ul = emphasized((t - 4.6F) / 0.8F);
        if (ul > 0.01F) {
            float uy = WORD_CY + 132F;
            float pad = 8F;
            float w = Math.max(4F, (wordWidth - pad * 2F) * ul);
            fillRRHorizontalGradient(wordLeft + pad, uy, w, 4F, 2F, wordLeft, wordLeft + wordWidth,
                    new int[]{
                            rgbaF(107, 138, 246, 0.50F * ul),
                            rgbaF(169, 189, 255, 0.80F * ul),
                            rgbaF(107, 138, 246, 0.50F * ul)
                    }, new float[]{0F, 0.5F, 1F}, 1F);
            if (t > 5.4F) {
                float s = ((t - 5.4F) % 2.6F) / 1.2F;
                if (s < 1F) {
                    float hx = wordLeft + pad + (wordWidth - pad * 2F) * standard(s);
                    float a = (float) Math.sin(Math.PI * s);
                    radialGradient(hx, uy + 2F, 34F, new int[]{
                            rgbaF(180, 200, 255, a * 0.55F),
                            rgbaF(143, 168, 255, 0F)
                    }, new float[]{0F, 1F});
                    disc(hx, uy + 2F, 4.4F, 0xFFFFFFFF, a * 0.95F);
                }
            }
        }
    }

    private static void drawProgress(float t, float dt) {
        float appear = completing ? 1F : emphasized((t - 0.3F) / 0.8F);
        if (appear <= 0.01F) return;

        float p;
        if (completing) {
            STAGE.complete();
            p = 1F;
        } else {
            float local = clamp01((t - 0.55F) / 10.9F);
            p = STAGE.sample(local, System.nanoTime(), dt);
        }

        String status;
        if (p < 0.12F) status = "BOOTING CLIENT";
        else if (p < 0.32F) status = "INJECTING HOOKS";
        else if (p < 0.68F) status = "LOADING MODULES";
        else if (p < 0.84F) status = "PREPARING INTERFACE";
        else if (p < 0.995F) status = "FINALIZING";
        else status = "READY";

        float left = CX - BAR_W / 2F;
        float cy = BAR_Y;
        float trackH = BAR_H;
        float alpha = appear;

        if (font15 != null) {
            font15.draw(status, left, cy - 26F, 3.4F, alpha * 0.62F, 0xC0CEF0, false);
            font15.draw(Math.round(p * 100F) + "%", left + BAR_W, cy - 26F, 0.6F, alpha * 0.85F, 0xD6E1FF, true);
            font12.drawCentered("OXYGEN CLIENT · MINECRAFT 1.8.9 · FORGE", CX, cy + 52F, 4.6F, alpha * 0.30F, 0xAABAE0);
        }

        fillRR(left, cy - trackH / 2F, BAR_W, trackH, trackH / 2F, 0xFFFFFFFF, 0.13F * alpha);

        float span = BAR_W * p;
        if (span > 0.5F) {
            fillRRHorizontalGradient(left, cy - trackH / 2F, Math.max(trackH, span), trackH, trackH / 2F,
                    left, left + BAR_W,
                    new int[]{rgbF(107, 138, 246), rgbF(143, 168, 255), rgbF(185, 201, 255)},
                    new float[]{0F, 0.6F, 1F}, alpha);
        }
    }

    private static final float[] PERIM_X = new float[48];
    private static final float[] PERIM_Y = new float[48];

    private static int rrPerimeter(float x, float y, float w, float h, float r) {
        int n = 0;
        n = corner(n, x + r, y + r, r, 180F, 270F);
        n = corner(n, x + w - r, y + r, r, 270F, 360F);
        n = corner(n, x + w - r, y + h - r, r, 0F, 90F);
        n = corner(n, x + r, y + h - r, r, 90F, 180F);
        return n;
    }

    private static int corner(int n, float cx, float cy, float r, float from, float to) {
        for (int i = 0; i <= 10; i++) {
            double a = Math.toRadians(from + (to - from) * i / 10.0);
            PERIM_X[n] = cx + (float) Math.cos(a) * r;
            PERIM_Y[n] = cy + (float) Math.sin(a) * r;
            n++;
        }
        return n;
    }

    private static float lineWidth(float designWidth) {
        return Math.max(1F, designWidth * pxScale);
    }

    private static void glColor(int argb, float alphaMul) {
        float a = (((argb >>> 24) & 0xFF) / 255F) * alphaMul;
        GL11.glColor4f(((argb >> 16) & 0xFF) / 255F, ((argb >> 8) & 0xFF) / 255F,
                (argb & 0xFF) / 255F, Math.max(0F, Math.min(1F, a)));
    }

    private static int rgbF(int r, int g, int b) {
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private static int rgbaF(int r, int g, int b, float a) {
        return ((int) (clamp01(a) * 255F + 0.5F) << 24) | (r << 16) | (g << 8) | b;
    }

    private static int lerpColor(int a, int b, float k) {
        int aa = (a >>> 24) & 0xFF, ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int ba = (b >>> 24) & 0xFF, br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        int ca = clamp255(aa + (ba - aa) * k);
        int cr = clamp255(ar + (br - ar) * k);
        int cg = clamp255(ag + (bg - ag) * k);
        int cb = clamp255(ab + (bb - ab) * k);
        return (ca << 24) | (cr << 16) | (cg << 8) | cb;
    }

    private static int clamp255(float v) {
        int i = (int) (v + 0.5F);
        return i < 0 ? 0 : (i > 255 ? 255 : i);
    }

    private static int evalStops(int[] colors, float[] stops, float u) {
        u = clamp01(u);
        int n = colors.length;
        if (u <= stops[0]) return colors[0];
        for (int i = 0; i < n - 1; i++) {
            if (u <= stops[i + 1]) {
                float k = (u - stops[i]) / Math.max(1e-5F, stops[i + 1] - stops[i]);
                return lerpColor(colors[i], colors[i + 1], k);
            }
        }
        return colors[n - 1];
    }

    private static void fillRR(float x, float y, float w, float h, float r, int argb, float alphaMul) {
        if (w <= 0F || h <= 0F) return;
        r = Math.max(0F, Math.min(r, Math.min(w, h) / 2F));
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        glColor(argb, alphaMul);
        int n = rrPerimeter(x, y, w, h, r);
        GL11.glBegin(GL11.GL_TRIANGLE_FAN);
        GL11.glVertex2f(x + w / 2F, y + h / 2F);
        for (int i = 0; i < n; i++) GL11.glVertex2f(PERIM_X[i], PERIM_Y[i]);
        GL11.glEnd();
    }

    private static void strokeRR(float x, float y, float w, float h, float r, int argb, float alphaMul, float lw) {
        if (w <= 0F || h <= 0F) return;
        r = Math.max(0F, Math.min(r, Math.min(w, h) / 2F));
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        glColor(argb, alphaMul);
        GL11.glLineWidth(lineWidth(lw));
        int n = rrPerimeter(x, y, w, h, r);
        GL11.glBegin(GL11.GL_LINE_LOOP);
        for (int i = 0; i < n; i++) GL11.glVertex2f(PERIM_X[i], PERIM_Y[i]);
        GL11.glEnd();
    }

    private static void fillRRHorizontalGradient(float x, float y, float w, float h, float r,
                                                 float gx0, float gx1, int[] colors, float[] stops, float alphaMul) {
        if (w <= 0F || h <= 0F) return;
        r = Math.max(0F, Math.min(r, Math.min(w, h) / 2F));
        float span = Math.max(1e-4F, gx1 - gx0);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        int n = rrPerimeter(x, y, w, h, r);
        GL11.glBegin(GL11.GL_TRIANGLE_FAN);
        glColor(evalStops(colors, stops, (x + w / 2F - gx0) / span), alphaMul);
        GL11.glVertex2f(x + w / 2F, y + h / 2F);
        for (int i = 0; i < n; i++) {
            glColor(evalStops(colors, stops, (PERIM_X[i] - gx0) / span), alphaMul);
            GL11.glVertex2f(PERIM_X[i], PERIM_Y[i]);
        }
        GL11.glEnd();
    }

    private static void disc(float cx, float cy, float r, int argb, float alphaMul) {
        if (r <= 0F) return;
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        glColor(argb, alphaMul);
        int seg = Math.max(10, Math.min(48, (int) (r * pxScale * 0.9F)));
        GL11.glBegin(GL11.GL_TRIANGLE_FAN);
        GL11.glVertex2f(cx, cy);
        for (int i = 0; i <= seg; i++) {
            double a = i * Math.PI * 2 / seg;
            GL11.glVertex2f(cx + (float) Math.cos(a) * r, cy + (float) Math.sin(a) * r);
        }
        GL11.glEnd();
    }

    private static void circleStroke(float cx, float cy, float r, float lw, int argb, float alphaMul) {
        if (r <= 0F) return;
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        glColor(argb, alphaMul);
        GL11.glLineWidth(lineWidth(lw));
        int seg = Math.max(16, Math.min(96, (int) (r * pxScale * 0.9F)));
        GL11.glBegin(GL11.GL_LINE_LOOP);
        for (int i = 0; i < seg; i++) {
            double a = i * Math.PI * 2 / seg;
            GL11.glVertex2f(cx + (float) Math.cos(a) * r, cy + (float) Math.sin(a) * r);
        }
        GL11.glEnd();
    }

    private static void ellipseStroke(float cx, float cy, float rx, float ry, float lw, int argb, float alphaMul) {
        if (rx <= 0F || ry <= 0F) return;
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        glColor(argb, alphaMul);
        GL11.glLineWidth(lineWidth(lw));
        int seg = Math.max(24, Math.min(96, (int) (Math.max(rx, ry) * pxScale * 0.9F)));
        GL11.glBegin(GL11.GL_LINE_LOOP);
        for (int i = 0; i < seg; i++) {
            double a = i * Math.PI * 2 / seg;
            GL11.glVertex2f(cx + (float) Math.cos(a) * rx, cy + (float) Math.sin(a) * ry);
        }
        GL11.glEnd();
    }

    private static void arcStroke(float cx, float cy, float r, float degStart, float sweep, float lw, int argb, float alphaMul) {
        if (r <= 0F || Math.abs(sweep) < 0.05F) return;
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        glColor(argb, alphaMul);
        GL11.glLineWidth(lineWidth(lw));
        int steps = 32;
        GL11.glBegin(GL11.GL_LINE_STRIP);
        for (int i = 0; i <= steps; i++) {
            double a = Math.toRadians(degStart + sweep * i / steps);
            GL11.glVertex2f(cx + (float) Math.cos(a) * r, cy + (float) Math.sin(a) * r);
        }
        GL11.glEnd();
        double s = Math.toRadians(degStart), e = Math.toRadians(degStart + sweep);
        float cap = lw / 2F;
        disc(cx + (float) Math.cos(s) * r, cy + (float) Math.sin(s) * r, cap, argb, alphaMul);
        disc(cx + (float) Math.cos(e) * r, cy + (float) Math.sin(e) * r, cap, argb, alphaMul);
    }

    private static void line(float x1, float y1, float x2, float y2, float lw, int argb, float alphaMul) {
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        glColor(argb, alphaMul);
        GL11.glLineWidth(lineWidth(lw));
        GL11.glBegin(GL11.GL_LINES);
        GL11.glVertex2f(x1, y1);
        GL11.glVertex2f(x2, y2);
        GL11.glEnd();
    }

    private static void radialGradient(float cx, float cy, float radius, int[] colors, float[] stops) {
        if (radius <= 0F) return;
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        final int rings = 48;
        int seg = Math.max(20, Math.min(64, (int) (radius * pxScale / 12F)));
        float[] cosT = new float[seg + 1], sinT = new float[seg + 1];
        for (int s = 0; s <= seg; s++) {
            double a = s * Math.PI * 2 / seg;
            cosT[s] = (float) Math.cos(a);
            sinT[s] = (float) Math.sin(a);
        }
        GL11.glBegin(GL11.GL_QUADS);
        for (int k = 0; k < rings; k++) {
            float r0 = radius * k / rings, r1 = radius * (k + 1) / rings;
            int c0 = evalStops(colors, stops, k / (float) rings);
            int c1 = evalStops(colors, stops, (k + 1) / (float) rings);
            for (int s = 0; s < seg; s++) {
                glColor(c0, 1F);
                GL11.glVertex2f(cx + cosT[s] * r0, cy + sinT[s] * r0);
                GL11.glVertex2f(cx + cosT[s + 1] * r0, cy + sinT[s + 1] * r0);
                glColor(c1, 1F);
                GL11.glVertex2f(cx + cosT[s + 1] * r1, cy + sinT[s + 1] * r1);
                GL11.glVertex2f(cx + cosT[s] * r1, cy + sinT[s] * r1);
            }
        }
        GL11.glEnd();
    }

    static void drawTextureTinted(int tex, float x, float y, float w, float h, float alpha, float cr, float cg, float cb) {
        if (tex == 0 || alpha <= 0.003F) return;
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, tex);
        GL11.glColor4f(cr, cg, cb, Math.min(1F, Math.max(0F, alpha)));
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2f(0F, 0F); GL11.glVertex2f(x, y);
        GL11.glTexCoord2f(0F, 1F); GL11.glVertex2f(x, y + h);
        GL11.glTexCoord2f(1F, 1F); GL11.glVertex2f(x + w, y + h);
        GL11.glTexCoord2f(1F, 0F); GL11.glVertex2f(x + w, y);
        GL11.glEnd();
        GL11.glDisable(GL11.GL_TEXTURE_2D);
    }

    static int uploadTexture(BufferedImage image, boolean repeat) {
        int id = GL11.glGenTextures();
        int w = image.getWidth(), h = image.getHeight();
        ByteBuffer bytes = BufferUtils.createByteBuffer(w * h * 4);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int c = image.getRGB(x, y);
                bytes.put((byte) (c >> 16)).put((byte) (c >> 8)).put((byte) c).put((byte) (c >> 24));
            }
        }
        bytes.flip();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, id);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        int wrap = repeat ? GL11.GL_REPEAT : GL12.GL_CLAMP_TO_EDGE;
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, wrap);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, wrap);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA, w, h, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, bytes);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0);
        return id;
    }

    static void deleteTexture(int id) {
        if (id == 0) return;
        try {
            GL11.glDeleteTextures(id);
        } catch (Throwable ignored) {
        }
    }

    private static void deleteAllTextures() {
        if (!initialized || failed) return;
        if (Display.isCreated()) {
            try {
                deleteTexture(glyphTex);
                deleteTexture(grainTex);
                for (int i = 0; i < LETTER_TEX.length; i++) {
                    deleteTexture(LETTER_TEX[i]);
                    LETTER_TEX[i] = 0;
                }
                if (font15 != null) font15.dispose();
                if (font12 != null) font12.dispose();
                font15 = null;
                font12 = null;
            } catch (Throwable ignored) {
            }
        }
        glyphTex = 0;
        grainTex = 0;
        initialized = false;
    }

    private static void quality(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
    }

    private static float clamp01(float v) {
        return v < 0F ? 0F : (v > 1F ? 1F : v);
    }

    private static float mix(float a, float b, float t) {
        return a + (b - a) * t;
    }

    private static float smooth(float t) {
        t = clamp01(t);
        return t * t * (3F - 2F * t);
    }

    private static float cubic(float u, float p1, float p2) {
        float v = 1F - u;
        return 3F * v * v * u * p1 + 3F * v * u * u * p2 + u * u * u;
    }

    private static float bezier(float t, float x1, float y1, float x2, float y2) {
        t = clamp01(t);
        if (t <= 0F || t >= 1F) return t;
        float lo = 0F, hi = 1F, u = t;
        for (int i = 0; i < 22; i++) {
            u = (lo + hi) / 2F;
            if (cubic(u, x1, x2) < t) lo = u;
            else hi = u;
        }
        return cubic(u, y1, y2);
    }

    private static float emphasized(float t) {
        return bezier(t, 0.05F, 0.7F, 0.1F, 1.0F);
    }

    private static float standard(float t) {
        return bezier(t, 0.2F, 0.0F, 0.0F, 1.0F);
    }

    private static float pulse(float t, float at, float length) {
        float k = (t - at) / length;
        return k <= 0F || k >= 1F ? 0F : (float) Math.sin(Math.PI * k);
    }

    private static float rnd(int i, int salt) {
        int h = (i * 0x9E3779B1) ^ (salt * 0x85EBCA77);
        h ^= h >>> 15;
        h *= 0x2C1B3C6D;
        h ^= h >>> 12;
        h *= 0x297A2D39;
        h ^= h >>> 15;
        return (h >>> 8) / 16777216F;
    }
}
