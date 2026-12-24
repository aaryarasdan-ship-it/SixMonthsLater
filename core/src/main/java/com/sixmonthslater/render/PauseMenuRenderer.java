package com.sixmonthslater.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.Disposable;
import com.sixmonthslater.settings.VideoSettings;

import java.util.ArrayList;
import java.util.List;

/**
 * Crisp high-DPI Escape (Pause) Menu and Video Settings submenu (with live UI Scaling).
 */
public class PauseMenuRenderer implements Disposable {
    public enum MenuState {
        CLOSED,
        MAIN_PAUSE,
        VIDEO_SETTINGS
    }

    public interface MenuCallbacks {
        void onSaveGame();
        void onReturnToMainMenu();
        void onUiScaleChanged();
        void onQuitGame();
    }

    private static class ButtonEntry {
        final Rectangle bounds = new Rectangle();
        final String label;
        final String value;
        final Runnable onClick;
        final boolean isAccent;

        ButtonEntry(float x, float y, float w, float h, String label, String value, boolean isAccent, Runnable onClick) {
            this.bounds.set(x, y, w, h);
            this.label = label;
            this.value = value;
            this.isAccent = isAccent;
            this.onClick = onClick;
        }
    }

    private final SpriteBatch batch;
    private final GlyphLayout layout = new GlyphLayout();
    private final OrthographicCamera uiCam = new OrthographicCamera();
    private final WorldTextures textures;
    private final UiStyle ui;
    private final VideoSettings settings;
    private final MenuCallbacks callbacks;

    private MenuState state = MenuState.CLOSED;
    private boolean openedFromMainMenu = false;
    private final List<ButtonEntry> buttons = new ArrayList<>();
    private float savedFeedbackTimer = 0f;
    private String feedbackText = "Settings Applied & Saved";

    public PauseMenuRenderer(WorldTextures textures, UiStyle ui, VideoSettings settings, MenuCallbacks callbacks) {
        this.textures = textures;
        this.ui = ui;
        this.settings = settings;
        this.callbacks = callbacks;
        this.batch = new SpriteBatch();
    }

    public boolean isOpen() {
        return state != MenuState.CLOSED;
    }

    public void openVideoSettingsStandalone() {
        openedFromMainMenu = true;
        state = MenuState.VIDEO_SETTINGS;
        rebuildLayout();
    }

    public void handleEscape() {
        if (state == MenuState.CLOSED) {
            openedFromMainMenu = false;
            state = MenuState.MAIN_PAUSE;
            rebuildLayout();
        } else if (state == MenuState.VIDEO_SETTINGS) {
            if (openedFromMainMenu) {
                state = MenuState.CLOSED;
            } else {
                state = MenuState.MAIN_PAUSE;
                rebuildLayout();
            }
        } else {
            state = MenuState.CLOSED;
        }
    }

    public void close() {
        state = MenuState.CLOSED;
    }

    public void resize(int width, int height) {
        float scale = settings.getUiScale();
        uiCam.setToOrtho(false, width / scale, height / scale);
        uiCam.update();
        if (isOpen()) {
            rebuildLayout();
        }
    }

    public boolean handleClick(int screenX, int screenY) {
        if (!isOpen()) return false;
        float scale = settings.getUiScale();
        float uiX = screenX / scale;
        float uiY = (Gdx.graphics.getHeight() - screenY) / scale;
        for (ButtonEntry btn : buttons) {
            if (btn.bounds.contains(uiX, uiY)) {
                btn.onClick.run();
                return true;
            }
        }
        return true;
    }

    public void render(float dt) {
        if (!isOpen()) return;
        if (savedFeedbackTimer > 0f) {
            savedFeedbackTimer = Math.max(0f, savedFeedbackTimer - dt);
        }

        float w = uiCam.viewportWidth;
        float h = uiCam.viewportHeight;
        float scale = settings.getUiScale();
        float mouseX = Gdx.input.getX() / scale;
        float mouseY = (Gdx.graphics.getHeight() - Gdx.input.getY()) / scale;

        batch.setProjectionMatrix(uiCam.combined);
        batch.begin();

        batch.setColor(0.03f, 0.04f, 0.06f, 0.66f);
        batch.draw(textures.whitePixel, 0, 0, w, h);

        Color panelBg = new Color(0.08f, 0.10f, 0.13f, 0.96f);
        Color panelBorder = new Color(0.36f, 0.42f, 0.50f, 0.92f);

        if (state == MenuState.MAIN_PAUSE) {
            float pw = 348f;
            float ph = 376f;
            float px = (w - pw) * 0.5f;
            float py = (h - ph) * 0.5f;
            ui.drawRoundedPanel(batch, px, py, pw, ph, panelBg, panelBorder);
            drawCenteredText(ui.headingFont, "PAUSED", px + pw * 0.5f, py + ph - 24f, new Color(0.95f, 0.92f, 0.82f, 1f));
            if (savedFeedbackTimer > 0f) {
                drawCenteredText(ui.boldFont, feedbackText, px + pw * 0.5f, py + ph - 58f,
                        new Color(0.45f, 0.88f, 0.56f, Math.min(1f, savedFeedbackTimer * 2f)));
            }
        } else if (state == MenuState.VIDEO_SETTINGS) {
            float pw = 516f;
            float ph = 512f;
            float px = (w - pw) * 0.5f;
            float py = (h - ph) * 0.5f;
            ui.drawRoundedPanel(batch, px, py, pw, ph, panelBg, panelBorder);
            drawCenteredText(ui.headingFont, "VIDEO SETTINGS", px + pw * 0.5f, py + ph - 24f, new Color(0.95f, 0.90f, 0.68f, 1f));

            if (savedFeedbackTimer > 0f) {
                drawCenteredText(ui.boldFont, feedbackText, px + pw * 0.5f, py + ph - 56f,
                        new Color(0.45f, 0.88f, 0.56f, Math.min(1f, savedFeedbackTimer * 2f)));
            }
        }

        for (ButtonEntry btn : buttons) {
            drawButton(btn, btn.bounds.contains(mouseX, mouseY));
        }

        batch.setColor(Color.WHITE);
        batch.end();
    }

    private void rebuildLayout() {
        buttons.clear();
        float w = uiCam.viewportWidth;
        float h = uiCam.viewportHeight;
        if (w <= 0 || h <= 0) return;

        if (state == MenuState.MAIN_PAUSE) {
            float pw = 348f;
            float ph = 376f;
            float px = (w - pw) * 0.5f;
            float py = (h - ph) * 0.5f;
            float bw = pw - 48f;
            float bh = 42f;
            float bx = px + 24f;
            float topY = py + ph - 122f;
            float gap = 54f;

            buttons.add(new ButtonEntry(bx, topY, bw, bh, "Resume Game", null, true, this::close));
            buttons.add(new ButtonEntry(bx, topY - gap, bw, bh, "Save Game", null, false, () -> {
                callbacks.onSaveGame();
                feedbackText = "Game Saved!";
                savedFeedbackTimer = 2.0f;
            }));
            buttons.add(new ButtonEntry(bx, topY - gap * 2f, bw, bh, "Video Settings", null, false, () -> {
                state = MenuState.VIDEO_SETTINGS;
                rebuildLayout();
            }));
            buttons.add(new ButtonEntry(bx, topY - gap * 3f, bw, bh, "Save & Main Menu", null, false, () -> {
                close();
                callbacks.onSaveGame();
                callbacks.onReturnToMainMenu();
            }));
            buttons.add(new ButtonEntry(bx, topY - gap * 4f, bw, bh, "Quit to Desktop", null, false, callbacks::onQuitGame));
        } else if (state == MenuState.VIDEO_SETTINGS) {
            float pw = 516f;
            float ph = 512f;
            float px = (w - pw) * 0.5f;
            float py = (h - ph) * 0.5f;
            float bw = pw - 48f;
            float bh = 38f;
            float bx = px + 24f;
            float topY = py + ph - 114f;
            float gap = 45f;

            buttons.add(new ButtonEntry(bx, topY, bw, bh,
                    "Display Mode", settings.fullscreen ? "< Fullscreen >" : "< Windowed >", false, () -> {
                settings.fullscreen = !settings.fullscreen;
                rebuildLayout();
            }));

            buttons.add(new ButtonEntry(bx, topY - gap, bw, bh,
                    "Window Resolution", settings.fullscreen ? "(Matches Desktop Scale)" : ("< " + settings.getResolutionLabel() + " >"), false, () -> {
                if (!settings.fullscreen && !settings.availableResolutions.isEmpty()) {
                    settings.resolutionIndex = (settings.resolutionIndex + 1) % settings.availableResolutions.size();
                    rebuildLayout();
                }
            }));

            buttons.add(new ButtonEntry(bx, topY - gap * 2f, bw, bh,
                    "UI Scale", "< " + settings.getUiScaleLabel() + " >", false, () -> {
                settings.uiScaleIndex = (settings.uiScaleIndex + 1) % VideoSettings.UI_SCALES.length;
                callbacks.onUiScaleChanged();
            }));

            buttons.add(new ButtonEntry(bx, topY - gap * 3f, bw, bh,
                    "VSync", settings.vsync ? "< On >" : "< Off >", false, () -> {
                settings.vsync = !settings.vsync;
                rebuildLayout();
            }));

            buttons.add(new ButtonEntry(bx, topY - gap * 4f, bw, bh,
                    "FPS Limit", "< " + settings.getFpsLabel() + " >", false, () -> {
                settings.fpsLimitIndex = (settings.fpsLimitIndex + 1) % VideoSettings.FPS_LIMITS.length;
                rebuildLayout();
            }));

            buttons.add(new ButtonEntry(bx, topY - gap * 5f, bw, bh,
                    "Vision Shadow", "< " + settings.getShadowLabel() + " >", false, () -> {
                settings.shadowDarknessIndex = (settings.shadowDarknessIndex + 1) % VideoSettings.SHADOW_ALPHAS.length;
                rebuildLayout();
            }));

            buttons.add(new ButtonEntry(bx, topY - gap * 6f, bw, bh,
                    "Screen Shake", settings.screenShake ? "< On >" : "< Off >", false, () -> {
                settings.screenShake = !settings.screenShake;
                rebuildLayout();
            }));

            buttons.add(new ButtonEntry(bx, topY - gap * 7f, bw, bh,
                    "Show FPS Counter", settings.showFps ? "< On >" : "< Off >", false, () -> {
                settings.showFps = !settings.showFps;
                rebuildLayout();
            }));

            float bottomY = py + 20f;
            float colW = (bw - 20f) / 3f;
            buttons.add(new ButtonEntry(bx, bottomY, colW, 40f, "Apply & Save", null, true, () -> {
                settings.applyDisplaySettings();
                settings.save();
                callbacks.onUiScaleChanged();
                feedbackText = "Settings Applied & Saved";
                savedFeedbackTimer = 2.0f;
            }));
            buttons.add(new ButtonEntry(bx + colW + 10f, bottomY, colW, 40f, "Defaults", null, false, () -> {
                settings.resetDefaults();
                settings.applyDisplaySettings();
                settings.save();
                callbacks.onUiScaleChanged();
                feedbackText = "Reset to Defaults";
                savedFeedbackTimer = 2.0f;
            }));
            buttons.add(new ButtonEntry(bx + (colW + 10f) * 2f, bottomY, colW, 40f, "Back", null, false, () -> {
                if (openedFromMainMenu) {
                    state = MenuState.CLOSED;
                } else {
                    state = MenuState.MAIN_PAUSE;
                    rebuildLayout();
                }
            }));
        }
    }

    private void drawButton(ButtonEntry btn, boolean hovered) {
        Rectangle r = btn.bounds;
        Color fill = btn.isAccent
                ? (hovered ? new Color(0.24f, 0.50f, 0.38f, 0.96f) : new Color(0.17f, 0.38f, 0.29f, 0.92f))
                : (hovered ? new Color(0.20f, 0.25f, 0.32f, 0.96f) : new Color(0.13f, 0.16f, 0.21f, 0.92f));
        Color border = hovered ? new Color(0.76f, 0.84f, 0.90f, 0.95f) : new Color(0.30f, 0.36f, 0.42f, 0.82f);
        ui.drawRoundedRect(batch, r.x, r.y, r.width, r.height, fill, border);

        float textY = r.y + r.height * 0.5f + 5f;
        if (btn.value == null) {
            drawCenteredText(ui.boldFont, btn.label, r.x + r.width * 0.5f, textY,
                    hovered ? Color.WHITE : new Color(0.92f, 0.93f, 0.94f, 1f));
        } else {
            ui.bodyFont.setColor(0.86f, 0.88f, 0.92f, 1f);
            ui.bodyFont.draw(batch, btn.label, r.x + 14f, textY);

            layout.setText(ui.boldFont, btn.value);
            ui.boldFont.setColor(hovered ? new Color(0.98f, 0.90f, 0.52f, 1f) : new Color(0.88f, 0.82f, 0.55f, 1f));
            ui.boldFont.draw(batch, btn.value, r.x + r.width - layout.width - 14f, textY);
        }
    }

    private void drawCenteredText(BitmapFont f, String text, float cx, float y, Color color) {
        layout.setText(f, text);
        f.setColor(color);
        f.draw(batch, text, cx - layout.width * 0.5f, y);
    }

    @Override
    public void dispose() {
        batch.dispose();
    }
}
