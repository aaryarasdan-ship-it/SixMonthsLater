package com.sixmonthslater.settings;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Graphics;
import com.badlogic.gdx.Preferences;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Stores, persists, and applies video settings across macOS and Windows.
 * Dynamically detects all real monitor resolutions via Gdx.graphics.getDisplayModes()
 * so Fullscreen can run at the monitor's true native resolution.
 */
public class VideoSettings {
    private static final String PREFS_NAME = "SixMonthsLater_VideoSettings";

    public interface WindowPositioner {
        void setWindowPosition(int x, int y);
    }

    public static class ResolutionOption {
        public final int width;
        public final int height;
        public final Graphics.DisplayMode displayMode;
        public final boolean isNativeMax;
        public final boolean isDesktopDefault;

        public ResolutionOption(int width, int height, Graphics.DisplayMode displayMode,
                                boolean isNativeMax, boolean isDesktopDefault) {
            this.width = width;
            this.height = height;
            this.displayMode = displayMode;
            this.isNativeMax = isNativeMax;
            this.isDesktopDefault = isDesktopDefault;
        }

        public String getLabel() {
            String base = width + " x " + height;
            if (isNativeMax) return base + " (Native)";
            if (isDesktopDefault) return base + " (Desktop)";
            return base;
        }
    }

    public static final int[] FPS_LIMITS = {30, 60, 120, 144, 0}; // 0 = Unlimited
    public static final String[] SHADOW_LABELS = {"Light", "Normal", "Medium"};
    public static final float[] SHADOW_ALPHAS = {0.24f, 0.34f, 0.44f};
    public static final float[] UI_SCALES = {0.80f, 0.90f, 1.00f, 1.15f, 1.30f};
    public static final String[] UI_SCALE_LABELS = {"80%", "90%", "100%", "115%", "130%"};

    public final List<ResolutionOption> availableResolutions = new ArrayList<>();

    public boolean fullscreen = false;
    public int resolutionIndex = 0;
    public boolean vsync = true;
    public int fpsLimitIndex = 1; // 60 FPS
    public int shadowDarknessIndex = 1; // Normal (0.34)
    public int uiScaleIndex = 2; // 100%
    public boolean screenShake = true;
    public boolean showFps = true;

    private int defaultWindowedIndex = 0;
    private WindowPositioner windowPositioner;

    public void setWindowPositioner(WindowPositioner windowPositioner) {
        this.windowPositioner = windowPositioner;
    }

    public void detectDisplayModes() {
        availableResolutions.clear();

        Graphics.DisplayMode desktopMode = Gdx.graphics.getDisplayMode();
        Graphics.DisplayMode[] allModes = Gdx.graphics.getDisplayModes();

        // Deduplicate by WxH, keeping highest refresh rate for each resolution
        Map<String, Graphics.DisplayMode> bestBySize = new LinkedHashMap<>();
        if (allModes != null) {
            for (Graphics.DisplayMode m : allModes) {
                if (m.width < 800 || m.height < 600) continue;
                String key = m.width + "x" + m.height;
                Graphics.DisplayMode prev = bestBySize.get(key);
                if (prev == null || m.refreshRate > prev.refreshRate) {
                    bestBySize.put(key, m);
                }
            }
        }
        if (desktopMode != null) {
            String key = desktopMode.width + "x" + desktopMode.height;
            bestBySize.putIfAbsent(key, desktopMode);
        }

        List<Graphics.DisplayMode> sorted = new ArrayList<>(bestBySize.values());
        sorted.sort(Comparator.comparingInt((Graphics.DisplayMode m) -> m.width * m.height).reversed()
                .thenComparing(Comparator.comparingInt((Graphics.DisplayMode m) -> m.width).reversed()));

        int maxPixels = sorted.isEmpty() ? 0 : (sorted.get(0).width * sorted.get(0).height);
        for (Graphics.DisplayMode m : sorted) {
            boolean isNative = (m.width * m.height == maxPixels);
            boolean isDesktop = desktopMode != null && m.width == desktopMode.width && m.height == desktopMode.height;
            availableResolutions.add(new ResolutionOption(m.width, m.height, m, isNative, isDesktop));
        }

        // Ensure 1280x720 is available as a clean fallback if monitor didn't report it
        if (availableResolutions.isEmpty()) {
            availableResolutions.add(new ResolutionOption(1280, 720, desktopMode, true, true));
        }

        // Pick a comfortable default windowed resolution (~1280x720 or closest <= 1920x1080)
        defaultWindowedIndex = 0;
        for (int i = 0; i < availableResolutions.size(); i++) {
            ResolutionOption opt = availableResolutions.get(i);
            if (opt.width == 1280 && opt.height == 720) {
                defaultWindowedIndex = i;
                break;
            }
            if (opt.width <= 1920 && opt.height <= 1080) {
                defaultWindowedIndex = i;
            }
        }
    }

    public void load() {
        detectDisplayModes();
        Preferences prefs = Gdx.app.getPreferences(PREFS_NAME);
        fullscreen = prefs.getBoolean("fullscreen", false);
        int savedW = prefs.getInteger("resWidth", -1);
        int savedH = prefs.getInteger("resHeight", -1);
        resolutionIndex = findResolutionIndex(savedW, savedH, fullscreen ? 0 : defaultWindowedIndex);
        vsync = prefs.getBoolean("vsync", true);
        fpsLimitIndex = clampIndex(prefs.getInteger("fpsLimitIndex", 1), FPS_LIMITS.length);
        shadowDarknessIndex = clampIndex(prefs.getInteger("shadowDarknessIndex", 1), SHADOW_ALPHAS.length);
        uiScaleIndex = clampIndex(prefs.getInteger("uiScaleIndex", 2), UI_SCALES.length);
        screenShake = prefs.getBoolean("screenShake", true);
        showFps = prefs.getBoolean("showFps", true);
    }

    public void save() {
        Preferences prefs = Gdx.app.getPreferences(PREFS_NAME);
        ResolutionOption opt = getSelectedResolution();
        prefs.putBoolean("fullscreen", fullscreen);
        prefs.putInteger("resWidth", opt.width);
        prefs.putInteger("resHeight", opt.height);
        prefs.putBoolean("vsync", vsync);
        prefs.putInteger("fpsLimitIndex", fpsLimitIndex);
        prefs.putInteger("shadowDarknessIndex", shadowDarknessIndex);
        prefs.putInteger("uiScaleIndex", uiScaleIndex);
        prefs.putBoolean("screenShake", screenShake);
        prefs.putBoolean("showFps", showFps);
        prefs.flush();
    }

    public void resetDefaults() {
        fullscreen = false;
        resolutionIndex = defaultWindowedIndex;
        vsync = true;
        fpsLimitIndex = 1;
        shadowDarknessIndex = 1;
        uiScaleIndex = 2;
        screenShake = true;
        showFps = true;
    }

    public void selectHighestNativeResolution() {
        if (!availableResolutions.isEmpty()) {
            resolutionIndex = 0; // Sorted highest native resolution first
        }
    }

    public void applyDisplaySettings() {
        Gdx.graphics.setVSync(vsync);
        Gdx.graphics.setForegroundFPS(FPS_LIMITS[fpsLimitIndex]);

        Graphics.DisplayMode desktop = Gdx.graphics.getDisplayMode();
        if (fullscreen) {
            // True fullscreen using the exact current desktop scaled display mode:
            // hides the Dock/menu bar/taskbar without changing system display scaling.
            Gdx.graphics.setUndecorated(false);
            if (!Gdx.graphics.isFullscreen() && desktop != null) {
                Gdx.graphics.setFullscreenMode(desktop);
            }
        } else {
            ResolutionOption opt = getSelectedResolution();
            int w = opt.width;
            int h = opt.height;
            if (desktop != null && (w > desktop.width || h > desktop.height)) {
                w = Math.min(w, desktop.width);
                h = Math.min(h, desktop.height);
            }
            Gdx.graphics.setUndecorated(false);
            if (Gdx.graphics.isFullscreen() || Gdx.graphics.getWidth() != w || Gdx.graphics.getHeight() != h) {
                Gdx.graphics.setWindowedMode(w, h);
            }
            if (windowPositioner != null && desktop != null) {
                int cx = Math.max(0, (desktop.width - w) / 2);
                int cy = Math.max(24, (desktop.height - h) / 2);
                windowPositioner.setWindowPosition(cx, cy);
            }
        }
    }

    public ResolutionOption getSelectedResolution() {
        if (availableResolutions.isEmpty()) {
            detectDisplayModes();
        }
        resolutionIndex = clampIndex(resolutionIndex, availableResolutions.size());
        return availableResolutions.get(resolutionIndex);
    }

    public String getResolutionLabel() {
        return getSelectedResolution().getLabel();
    }

    public String getFpsLabel() {
        int limit = FPS_LIMITS[fpsLimitIndex];
        return limit == 0 ? "Unlimited" : (limit + " FPS");
    }

    public String getShadowLabel() {
        return SHADOW_LABELS[shadowDarknessIndex];
    }

    public float getShadowAlpha() {
        return SHADOW_ALPHAS[shadowDarknessIndex];
    }

    public float getPeripheralShadowAlpha() {
        return getShadowAlpha() * 0.47f;
    }

    public float getUiScale() {
        return UI_SCALES[uiScaleIndex];
    }

    public String getUiScaleLabel() {
        return UI_SCALE_LABELS[uiScaleIndex];
    }

    private int findResolutionIndex(int w, int h, int fallback) {
        if (w > 0 && h > 0) {
            for (int i = 0; i < availableResolutions.size(); i++) {
                ResolutionOption opt = availableResolutions.get(i);
                if (opt.width == w && opt.height == h) return i;
            }
        }
        return clampIndex(fallback, availableResolutions.size());
    }

    private int clampIndex(int idx, int len) {
        if (len <= 0) return 0;
        if (idx < 0) return 0;
        if (idx >= len) return len - 1;
        return idx;
    }
}
