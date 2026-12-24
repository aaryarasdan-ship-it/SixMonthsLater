package com.sixmonthslater.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.Disposable;
import com.sixmonthslater.GameVersion;
import com.sixmonthslater.save.SaveData;
import com.sixmonthslater.save.SaveManager;
import com.sixmonthslater.settings.VideoSettings;

import java.util.ArrayList;
import java.util.List;

/**
 * Crisp high-DPI Main Menu and Save Slot Selector screen.
 */
public class MainMenuRenderer implements Disposable {
    public enum Screen {
        TITLE,
        SAVE_SLOTS
    }

    public interface Callbacks {
        void onStartNewSave(int slot);
        void onLoadSave(SaveData data);
        void onDeleteSave(int slot);
        void onOpenVideoSettings();
        void onQuit();
    }

    private static class Btn {
        final Rectangle rect = new Rectangle();
        final String label;
        final String subLabel;
        final boolean accent;
        final boolean danger;
        final Runnable onClick;

        Btn(float x, float y, float w, float h, String label, String subLabel, boolean accent, boolean danger, Runnable onClick) {
            this.rect.set(x, y, w, h);
            this.label = label;
            this.subLabel = subLabel;
            this.accent = accent;
            this.danger = danger;
            this.onClick = onClick;
        }
    }

    private final SpriteBatch batch;
    private final GlyphLayout layout = new GlyphLayout();
    private final OrthographicCamera uiCam = new OrthographicCamera();
    private final WorldTextures textures;
    private final UiStyle ui;
    private final VideoSettings settings;
    private final SaveManager saveManager;
    private final Callbacks callbacks;

    private Screen screen = Screen.TITLE;
    private SaveData[] cachedSlots = new SaveData[SaveManager.MAX_SLOTS];
    private final List<Btn> buttons = new ArrayList<>();

    public MainMenuRenderer(WorldTextures textures, UiStyle ui, VideoSettings settings, SaveManager saveManager, Callbacks callbacks) {
        this.textures = textures;
        this.ui = ui;
        this.settings = settings;
        this.saveManager = saveManager;
        this.callbacks = callbacks;
        this.batch = new SpriteBatch();
        refreshSlots();
    }

    public void showTitle() {
        screen = Screen.TITLE;
        refreshSlots();
    }

    public void refreshSlots() {
        cachedSlots = saveManager.loadAllSlots();
        rebuildLayout();
    }

    public void resize(int width, int height) {
        float scale = settings.getUiScale();
        uiCam.setToOrtho(false, width / scale, height / scale);
        uiCam.update();
        rebuildLayout();
    }

    public boolean handleEscape() {
        if (screen == Screen.SAVE_SLOTS) {
            screen = Screen.TITLE;
            rebuildLayout();
            return true;
        }
        return false;
    }

    public boolean handleClick(int screenX, int screenY) {
        float scale = settings.getUiScale();
        float uiX = screenX / scale;
        float uiY = (Gdx.graphics.getHeight() - screenY) / scale;
        for (Btn b : buttons) {
            if (b.rect.contains(uiX, uiY)) {
                b.onClick.run();
                return true;
            }
        }
        return false;
    }

    public void render() {
        float w = uiCam.viewportWidth;
        float h = uiCam.viewportHeight;
        float scale = settings.getUiScale();
        float mx = Gdx.input.getX() / scale;
        float my = (Gdx.graphics.getHeight() - Gdx.input.getY()) / scale;

        batch.setProjectionMatrix(uiCam.combined);
        batch.begin();

        // Sleek atmospheric dark backdrop
        batch.setColor(0.07f, 0.09f, 0.10f, 1f);
        batch.draw(textures.whitePixel, 0, 0, w, h);
        batch.setColor(0.11f, 0.14f, 0.13f, 0.72f);
        batch.draw(textures.whitePixel, 0, h * 0.48f, w, h * 0.52f);
        batch.setColor(Color.WHITE);

        drawCentered(ui.titleFont, "SIX MONTHS LATER", w * 0.5f, h - 68f, new Color(0.94f, 0.91f, 0.80f, 1f));
        drawCentered(ui.bodyFont, "Permanent 768x768 World   |   Country, Suburbs & Downtown Commercial", w * 0.5f, h - 122f, new Color(0.64f, 0.74f, 0.68f, 1f));

        Color panelBg = new Color(0.08f, 0.10f, 0.13f, 0.94f);
        Color panelBorder = new Color(0.32f, 0.39f, 0.45f, 0.90f);

        if (screen == Screen.TITLE) {
            float pw = 384f;
            float ph = 294f;
            ui.drawRoundedPanel(batch, (w - pw) * 0.5f, (h - ph) * 0.5f - 28f, pw, ph, panelBg, panelBorder);
        } else {
            float pw = 640f;
            float ph = 398f;
            ui.drawRoundedPanel(batch, (w - pw) * 0.5f, (h - ph) * 0.5f - 24f, pw, ph, panelBg, panelBorder);
            drawCentered(ui.boldFont, "SELECT SAVE SLOT  (Empty slot creates a new random-spawn save)",
                    w * 0.5f, (h + ph) * 0.5f - 42f, new Color(0.94f, 0.88f, 0.62f, 1f));
        }

        for (Btn b : buttons) {
            drawButton(b, b.rect.contains(mx, my));
        }

        // Version footer in bottom-right
        String verText = "v" + GameVersion.VERSION;
        layout.setText(ui.smallFont, verText);
        ui.smallFont.setColor(0.54f, 0.60f, 0.64f, 1f);
        ui.smallFont.draw(batch, verText, w - layout.width - 16f, 22f);

        batch.setColor(Color.WHITE);
        batch.end();
    }

    private void rebuildLayout() {
        buttons.clear();
        float w = uiCam.viewportWidth;
        float h = uiCam.viewportHeight;
        if (w <= 0 || h <= 0) return;

        if (screen == Screen.TITLE) {
            float pw = 384f;
            float ph = 294f;
            float px = (w - pw) * 0.5f;
            float py = (h - ph) * 0.5f - 28f;
            float bw = pw - 48f;
            float bh = 46f;
            float bx = px + 24f;
            float topY = py + ph - 74f;
            float gap = 58f;

            buttons.add(new Btn(bx, topY, bw, bh, "New Save (Random Spawn)", null, true, false, () -> {
                int slot = saveManager.findNextFreeSlot();
                callbacks.onStartNewSave(slot);
            }));

            int existingCount = 0;
            for (SaveData s : cachedSlots) if (s != null) existingCount++;
            buttons.add(new Btn(bx, topY - gap, bw, bh,
                    "Load / Manage Saves (" + existingCount + "/" + SaveManager.MAX_SLOTS + ")", null, false, false, () -> {
                screen = Screen.SAVE_SLOTS;
                refreshSlots();
            }));

            buttons.add(new Btn(bx, topY - gap * 2f, bw, bh, "Video Settings", null, false, false, callbacks::onOpenVideoSettings));
            buttons.add(new Btn(bx, topY - gap * 3f, bw, bh, "Quit to Desktop", null, false, false, callbacks::onQuit));
        } else {
            float pw = 640f;
            float ph = 398f;
            float px = (w - pw) * 0.5f;
            float py = (h - ph) * 0.5f - 24f;
            float topY = py + ph - 118f;
            float gap = 64f;

            for (int i = 0; i < SaveManager.MAX_SLOTS; i++) {
                final int slotNum = i + 1;
                final SaveData data = cachedSlots[i];
                float rowY = topY - i * gap;

                if (data == null) {
                    buttons.add(new Btn(px + 24f, rowY, pw - 48f, 54f,
                            "Slot " + slotNum + "  —  Empty",
                            "Click to start a new save with a random house spawn",
                            false, false, () -> callbacks.onStartNewSave(slotNum)));
                } else {
                    int mins = (int) (data.timeSurvived / 60f);
                    int secs = (int) (data.timeSurvived % 60f);
                    String sub = String.format("HP %d  |  HGR %d  |  THR %d  |  Kills %d  |  Time %dm %02ds  |  Pos (%d,%d)",
                            Math.round(data.health), Math.round(data.hunger), Math.round(data.thirst),
                            data.zombiesKilled, mins, secs, Math.round(data.playerX), Math.round(data.playerY));
                    buttons.add(new Btn(px + 24f, rowY, pw - 134f, 54f,
                            "Slot " + slotNum + "  —  " + data.saveName, sub,
                            true, false, () -> callbacks.onLoadSave(data)));
                    buttons.add(new Btn(px + pw - 100f, rowY, 76f, 54f,
                            "Delete", null, false, true, () -> {
                        callbacks.onDeleteSave(slotNum);
                        refreshSlots();
                    }));
                }
            }

            buttons.add(new Btn(px + pw * 0.5f - 90f, py + 16f, 180f, 38f, "Back", null, false, false, () -> {
                screen = Screen.TITLE;
                rebuildLayout();
            }));
        }
    }

    private void drawButton(Btn b, boolean hovered) {
        Rectangle r = b.rect;
        Color fill;
        if (b.danger) {
            fill = hovered ? new Color(0.64f, 0.20f, 0.20f, 0.96f) : new Color(0.44f, 0.15f, 0.15f, 0.92f);
        } else if (b.accent) {
            fill = hovered ? new Color(0.24f, 0.50f, 0.38f, 0.96f) : new Color(0.17f, 0.38f, 0.29f, 0.92f);
        } else {
            fill = hovered ? new Color(0.20f, 0.25f, 0.32f, 0.96f) : new Color(0.13f, 0.16f, 0.21f, 0.92f);
        }
        Color border = hovered ? new Color(0.76f, 0.84f, 0.90f, 0.95f) : new Color(0.30f, 0.36f, 0.42f, 0.82f);
        ui.drawRoundedRect(batch, r.x, r.y, r.width, r.height, fill, border);

        if (b.subLabel == null) {
            drawCentered(ui.boldFont, b.label, r.x + r.width * 0.5f, r.y + r.height * 0.5f + 5f,
                    hovered ? Color.WHITE : new Color(0.92f, 0.93f, 0.94f, 1f));
        } else {
            ui.boldFont.setColor(hovered ? Color.WHITE : new Color(0.94f, 0.93f, 0.88f, 1f));
            ui.boldFont.draw(batch, b.label, r.x + 14f, r.y + r.height - 11f);
            ui.smallFont.setColor(0.72f, 0.78f, 0.82f, 1f);
            ui.smallFont.draw(batch, b.subLabel, r.x + 14f, r.y + 18f);
        }
    }

    private void drawCentered(BitmapFont f, String text, float cx, float y, Color c) {
        layout.setText(f, text);
        f.setColor(c);
        f.draw(batch, text, cx - layout.width * 0.5f, y);
    }

    @Override
    public void dispose() {
        batch.dispose();
    }
}
