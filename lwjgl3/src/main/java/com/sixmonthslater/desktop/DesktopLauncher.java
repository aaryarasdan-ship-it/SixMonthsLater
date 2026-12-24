package com.sixmonthslater.desktop;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Graphics;
import com.sixmonthslater.SixMonthsLaterGame;

public class DesktopLauncher {
    public static void main(String[] args) {
        if (AutoUpdater.checkAndRelaunchIfUpdated()) {
            return;
        }
        if (StartupHelper.startNewJvmIfRequired()) {
            return;
        }
        Lwjgl3ApplicationConfiguration config = new Lwjgl3ApplicationConfiguration();
        config.setTitle("Six Months Later");
        config.setWindowedMode(1280, 720);
        config.useVsync(true);
        config.setForegroundFPS(60);
        // Enable 24-bit depth buffer and 8-bit stencil buffer for 3D entities + vision mask
        config.setBackBufferConfig(8, 8, 8, 8, 24, 8, 2);
        new Lwjgl3Application(new SixMonthsLaterGame((x, y) -> {
            if (Gdx.graphics instanceof Lwjgl3Graphics) {
                ((Lwjgl3Graphics) Gdx.graphics).getWindow().setPosition(x, y);
            }
        }), config);
    }
}
