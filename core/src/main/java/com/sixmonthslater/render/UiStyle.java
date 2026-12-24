package com.sixmonthslater.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.NinePatch;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator;
import com.badlogic.gdx.utils.Disposable;

/**
 * Provides crisp Retina-resolution TrueType fonts (via gdx-freetype) and
 * anti-aliased rounded NinePatch panels/buttons shared across all UI overlays.
 */
public class UiStyle implements Disposable {
    public final BitmapFont smallFont;
    public final BitmapFont bodyFont;
    public final BitmapFont boldFont;
    public final BitmapFont headingFont;
    public final BitmapFont titleFont;

    private final Texture roundedFillTex;
    private final Texture roundedBorderTex;
    public final NinePatch panelFill;
    public final NinePatch panelBorder;

    // Anti-aliased circular moodle medallion & icons
    public final Texture moodleCircle;
    public final Texture moodleRing;
    public final Texture iconHunger;
    public final Texture iconThirst;
    public final Texture iconWeight;
    public final Texture iconExertion;
    public final Texture iconBleed;
    public final Texture iconBuff;

    public UiStyle() {
        // Generate fonts at 3x density with trilinear mipmaps so text stays razor-sharp
        // across Retina windowed mode, high-res native fullscreen, and all UI scales.
        float density = 3.0f;
        FreeTypeFontGenerator regGen = new FreeTypeFontGenerator(Gdx.files.classpath("fonts/ui_regular.ttf"));
        FreeTypeFontGenerator boldGen = new FreeTypeFontGenerator(Gdx.files.classpath("fonts/ui_bold.ttf"));

        smallFont = buildFont(regGen, Math.round(11.5f * density), density);
        bodyFont = buildFont(regGen, Math.round(13.5f * density), density);
        boldFont = buildFont(boldGen, Math.round(13.5f * density), density);
        headingFont = buildFont(boldGen, Math.round(20f * density), density);
        titleFont = buildFont(boldGen, Math.round(38f * density), density);

        regGen.dispose();
        boldGen.dispose();

        roundedFillTex = createRoundedTexture(32, 8, false);
        roundedBorderTex = createRoundedTexture(32, 8, true);
        panelFill = new NinePatch(roundedFillTex, 10, 10, 10, 10);
        panelBorder = new NinePatch(roundedBorderTex, 10, 10, 10, 10);

        moodleCircle = createCircleTexture(96, false);
        moodleRing = createCircleTexture(96, true);
        iconHunger = createMoodleIcon(0);
        iconThirst = createMoodleIcon(1);
        iconWeight = createMoodleIcon(2);
        iconExertion = createMoodleIcon(3);
        iconBleed = createMoodleIcon(4);
        iconBuff = createMoodleIcon(5);
    }

    private BitmapFont buildFont(FreeTypeFontGenerator gen, int pixelSize, float density) {
        FreeTypeFontGenerator.FreeTypeFontParameter p = new FreeTypeFontGenerator.FreeTypeFontParameter();
        p.size = pixelSize;
        p.color = Color.WHITE;
        p.minFilter = Texture.TextureFilter.MipMapLinearLinear;
        p.magFilter = Texture.TextureFilter.Linear;
        p.genMipMaps = true;
        p.hinting = FreeTypeFontGenerator.Hinting.AutoSlight;
        BitmapFont f = gen.generateFont(p);
        f.getData().setScale(1f / density);
        f.setUseIntegerPositions(false);
        return f;
    }

    /**
     * Generates an anti-aliased rounded rectangle texture for NinePatch panels and buttons.
     */
    private Texture createRoundedTexture(int size, int radius, boolean borderOnly) {
        Pixmap pm = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        float r = radius;
        float half = size * 0.5f;
        float innerHalf = half - r;
        float borderThick = 1.6f;

        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                float px = (x + 0.5f) - half;
                float py = (y + 0.5f) - half;
                float qx = Math.abs(px) - innerHalf;
                float qy = Math.abs(py) - innerHalf;
                float dist = (float) Math.sqrt(Math.max(qx, 0f) * Math.max(qx, 0f) + Math.max(qy, 0f) * Math.max(qy, 0f))
                        + Math.min(Math.max(qx, qy), 0f) - r;

                float alpha;
                if (!borderOnly) {
                    alpha = clamp(0.5f - dist);
                } else {
                    float outer = clamp(0.5f - dist);
                    float inner = clamp(0.5f - (dist + borderThick));
                    alpha = clamp(outer - inner);
                }
                if (alpha > 0.005f) {
                    pm.setColor(1f, 1f, 1f, alpha);
                    pm.drawPixel(x, y);
                }
            }
        }
        Texture tex = new Texture(pm);
        tex.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        pm.dispose();
        return tex;
    }

    public void drawRoundedPanel(SpriteBatch batch, float x, float y, float w, float h, Color fill, Color border) {
        // Subtle drop shadow
        batch.setColor(0f, 0f, 0f, 0.32f * fill.a);
        panelFill.draw(batch, x + 2f, y - 3f, w, h);

        batch.setColor(fill);
        panelFill.draw(batch, x, y, w, h);

        if (border != null && border.a > 0f) {
            batch.setColor(border);
            panelBorder.draw(batch, x, y, w, h);
        }
        batch.setColor(Color.WHITE);
    }

    public void drawRoundedRect(SpriteBatch batch, float x, float y, float w, float h, Color fill, Color border) {
        batch.setColor(fill);
        panelFill.draw(batch, x, y, w, h);
        if (border != null && border.a > 0f) {
            batch.setColor(border);
            panelBorder.draw(batch, x, y, w, h);
        }
        batch.setColor(Color.WHITE);
    }

    private Texture createCircleTexture(int size, boolean ringOnly) {
        Pixmap pm = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        float half = size * 0.5f;
        float radius = half - 2f;
        float ringThick = 5.0f;
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                float dx = (x + 0.5f) - half;
                float dy = (y + 0.5f) - half;
                float d = (float) Math.sqrt(dx * dx + dy * dy);
                float alpha;
                if (!ringOnly) {
                    alpha = clamp(radius - d + 0.5f);
                } else {
                    float outer = clamp(radius - d + 0.5f);
                    float inner = clamp((radius - ringThick) - d + 0.5f);
                    alpha = clamp(outer - inner);
                }
                if (alpha > 0.005f) {
                    pm.setColor(1f, 1f, 1f, alpha);
                    pm.drawPixel(x, y);
                }
            }
        }
        Texture tex = new Texture(pm, true);
        tex.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear);
        pm.dispose();
        return tex;
    }

    /**
     * Generates crisp high-res 64x64 white silhouette icons for moodles:
     * 0=Hunger (fork/spoon), 1=Thirst (water drop), 2=Weight (kettlebell),
     * 3=Exertion (lightning/breath), 4=Bleed (blood droplet), 5=Buff (plus/star).
     */
    private Texture createMoodleIcon(int kind) {
        int s = 64;
        Pixmap pm = new Pixmap(s, s, Pixmap.Format.RGBA8888);
        pm.setColor(Color.WHITE);
        switch (kind) {
            case 0: // Hunger: fork & knife
                pm.fillRectangle(20, 14, 4, 36);
                pm.fillRectangle(16, 14, 3, 14);
                pm.fillRectangle(25, 14, 3, 14);
                pm.fillRectangle(16, 25, 12, 4);
                pm.fillRectangle(40, 14, 5, 36);
                pm.fillCircle(42, 21, 6);
                break;
            case 1: // Thirst: water droplet
            case 4: // Bleed: blood droplet
                pm.fillCircle(32, 39, 13);
                pm.fillTriangle(32, 13, 19, 38, 45, 38);
                break;
            case 2: // Weight / Encumbrance: kettlebell
                pm.fillRectangle(23, 15, 18, 4);
                pm.fillRectangle(23, 15, 4, 12);
                pm.fillRectangle(37, 15, 4, 12);
                pm.fillCircle(32, 38, 14);
                pm.fillRectangle(18, 38, 28, 12);
                break;
            case 3: // Exertion: lightning bolt
                pm.fillTriangle(36, 12, 19, 35, 33, 35);
                pm.fillTriangle(28, 52, 45, 29, 31, 29);
                break;
            case 5: // Buff: cross/spark
            default:
                pm.fillRectangle(28, 14, 8, 36);
                pm.fillRectangle(14, 28, 36, 8);
                break;
        }
        Texture tex = new Texture(pm, true);
        tex.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear);
        pm.dispose();
        return tex;
    }

    private float clamp(float v) {
        return Math.max(0f, Math.min(1f, v));
    }

    @Override
    public void dispose() {
        smallFont.dispose();
        bodyFont.dispose();
        boldFont.dispose();
        headingFont.dispose();
        titleFont.dispose();
        roundedFillTex.dispose();
        roundedBorderTex.dispose();
        moodleCircle.dispose();
        moodleRing.dispose();
        iconHunger.dispose();
        iconThirst.dispose();
        iconWeight.dispose();
        iconExertion.dispose();
        iconBleed.dispose();
        iconBuff.dispose();
    }
}
