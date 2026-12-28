package com.sixmonthslater.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.Disposable;
import com.sixmonthslater.entity.Player;
import com.sixmonthslater.settings.VideoSettings;
import com.sixmonthslater.world.GameWorld;
import com.sixmonthslater.world.TileType;
import com.sixmonthslater.world.ZoneType;

/**
 * Interactive [M] World Map for the permanent 768x768 world:
 * supports mouse-wheel zoom, click-and-drag panning, district labels,
 * color legend, and live player position marker.
 */
public class WorldMapRenderer implements Disposable {
    private final SpriteBatch batch;
    private final GlyphLayout layout = new GlyphLayout();
    private final OrthographicCamera uiCam = new OrthographicCamera();
    private final WorldTextures textures;
    private final UiStyle ui;
    private final VideoSettings settings;

    private Texture mapTexture;
    private boolean open = false;

    // Map viewport pan (in world tile coordinates [0..768]) & zoom (1.0 = fit whole map)
    private float panX = GameWorld.WIDTH * 0.5f;
    private float panY = GameWorld.HEIGHT * 0.5f;
    private float mapZoom = 1.0f;

    private boolean dragging = false;
    private float lastDragUiX, lastDragUiY;
    private float pulseTime = 0f;

    private final Rectangle mapViewRect = new Rectangle();
    private final Rectangle centerBtnRect = new Rectangle();
    private final Rectangle closeBtnRect = new Rectangle();

    public WorldMapRenderer(WorldTextures textures, UiStyle ui, VideoSettings settings) {
        this.textures = textures;
        this.ui = ui;
        this.settings = settings;
        this.batch = new SpriteBatch();
    }

    public boolean isOpen() {
        return open;
    }

    public void toggle(Player player) {
        open = !open;
        if (open && player != null) {
            centerOn(player.pos.x, player.pos.y);
            mapZoom = 1.4f;
        }
        dragging = false;
    }

    public void close() {
        open = false;
        dragging = false;
    }

    public void centerOn(float wx, float wy) {
        panX = MathUtils.clamp(wx, 0f, GameWorld.WIDTH);
        panY = MathUtils.clamp(wy, 0f, GameWorld.HEIGHT);
    }

    public void buildMapTexture(GameWorld world) {
        if (mapTexture != null) {
            mapTexture.dispose();
            mapTexture = null;
        }
        int w = GameWorld.WIDTH;
        int h = GameWorld.HEIGHT;
        Pixmap pm = new Pixmap(w, h, Pixmap.Format.RGBA8888);

        for (int x = 0; x < w; x++) {
            for (int y = 0; y < h; y++) {
                int bId = world.buildingIds[x][y];
                if (bId > 0) {
                    ZoneType z = world.buildingZone[bId];
                    boolean twoStory = world.buildingStories[bId] >= 2;
                    if (z == ZoneType.COMMERCIAL) {
                        pm.setColor(twoStory ? 0.58f : 0.44f, twoStory ? 0.34f : 0.28f, twoStory ? 0.62f : 0.48f, 1f);
                    } else if (z == ZoneType.RESIDENTIAL) {
                        pm.setColor(twoStory ? 0.36f : 0.28f, twoStory ? 0.56f : 0.44f, twoStory ? 0.72f : 0.58f, 1f);
                    } else {
                        pm.setColor(0.62f, 0.42f, 0.28f, 1f);
                    }
                    pm.drawPixel(x, y);
                    continue;
                }

                TileType t = world.tiles[x][y];
                switch (t) {
                    case HIGHWAY:
                        pm.setColor(0.16f, 0.17f, 0.20f, 1f);
                        break;
                    case ROAD:
                        pm.setColor(0.24f, 0.25f, 0.28f, 1f);
                        break;
                    case ROAD_LINE_X:
                    case ROAD_LINE_Y:
                        pm.setColor(0.76f, 0.64f, 0.22f, 1f);
                        break;
                    case PARKING_LOT:
                        pm.setColor(0.32f, 0.33f, 0.36f, 1f);
                        break;
                    case SIDEWALK:
                    case DRIVEWAY:
                        pm.setColor(0.48f, 0.48f, 0.46f, 1f);
                        break;
                    case DIRT_ROAD:
                    case DIRT:
                        pm.setColor(0.50f, 0.41f, 0.29f, 1f);
                        break;
                    case FARMLAND:
                        pm.setColor((x % 4 < 2) ? 0.48f : 0.40f, (x % 4 < 2) ? 0.42f : 0.36f, 0.22f, 1f);
                        break;
                    case GRASS_TALL:
                        pm.setColor(0.24f, 0.35f, 0.21f, 1f);
                        break;
                    default:
                        pm.setColor(0.28f, 0.39f, 0.24f, 1f);
                        break;
                }
                pm.drawPixel(x, y);
            }
        }

        // Draw wooded groves / trees onto the map so forests & greenbelts read naturally
        pm.setColor(0.14f, 0.25f, 0.13f, 1f);
        for (com.sixmonthslater.world.Prop p : world.props) {
            if (p.type == com.sixmonthslater.world.Prop.Type.TREE) {
                int tx = MathUtils.clamp((int) p.x, 1, w - 2);
                int ty = MathUtils.clamp((int) p.y, 1, h - 2);
                pm.fillCircle(tx, ty, 1);
            }
        }

        mapTexture = new Texture(pm, true);
        mapTexture.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear);
        pm.dispose();
    }

    public void resize(int width, int height) {
        float scale = settings.getUiScale();
        uiCam.setToOrtho(false, width / scale, height / scale);
        uiCam.update();
    }

    private float toUiX(int sx) { return sx / settings.getUiScale(); }
    private float toUiY(int sy) { return (Gdx.graphics.getHeight() - sy) / settings.getUiScale(); }

    public boolean handleScroll(float amountY) {
        if (!open) return false;
        float factor = (amountY < 0) ? 1.18f : (1f / 1.18f);
        mapZoom = MathUtils.clamp(mapZoom * factor, 1.0f, 6.5f);
        return true;
    }

    public boolean handleTouchDown(int screenX, int screenY, Player player) {
        if (!open) return false;
        float ux = toUiX(screenX);
        float uy = toUiY(screenY);
        if (closeBtnRect.contains(ux, uy)) {
            close();
            return true;
        }
        if (centerBtnRect.contains(ux, uy) && player != null) {
            centerOn(player.pos.x, player.pos.y);
            return true;
        }
        if (mapViewRect.contains(ux, uy)) {
            dragging = true;
            lastDragUiX = ux;
            lastDragUiY = uy;
            return true;
        }
        return true;
    }

    public boolean handleTouchDragged(int screenX, int screenY) {
        if (!open || !dragging) return false;
        float ux = toUiX(screenX);
        float uy = toUiY(screenY);
        float dx = ux - lastDragUiX;
        float dy = uy - lastDragUiY;
        lastDragUiX = ux;
        lastDragUiY = uy;

        float tilesPerUiPx = (GameWorld.WIDTH / mapZoom) / Math.max(1f, mapViewRect.width);
        panX = MathUtils.clamp(panX - dx * tilesPerUiPx, 0f, GameWorld.WIDTH);
        // Pixmap y=0 is North (top), UI y increases upward, so dragging up pans South (+y)
        panY = MathUtils.clamp(panY + dy * tilesPerUiPx, 0f, GameWorld.HEIGHT);
        return true;
    }

    public boolean handleTouchUp() {
        if (!open) return false;
        dragging = false;
        return true;
    }

    public void render(Player player, GameWorld world) {
        if (!open || mapTexture == null) return;
        pulseTime += Gdx.graphics.getDeltaTime();

        float w = uiCam.viewportWidth;
        float h = uiCam.viewportHeight;
        float mx = toUiX(Gdx.input.getX());
        float my = toUiY(Gdx.input.getY());

        batch.setProjectionMatrix(uiCam.combined);
        batch.begin();

        // Dim backdrop
        batch.setColor(0.03f, 0.04f, 0.06f, 0.78f);
        batch.draw(textures.whitePixel, 0, 0, w, h);

        float panelSize = Math.min(w - 90f, h - 70f);
        float pw = Math.min(w - 48f, panelSize + 150f);
        float ph = Math.min(h - 44f, panelSize + 88f);
        float px = (w - pw) * 0.5f;
        float py = (h - ph) * 0.5f;

        ui.drawRoundedPanel(batch, px, py, pw, ph, new Color(0.08f, 0.10f, 0.13f, 0.96f), new Color(0.36f, 0.42f, 0.50f, 0.92f));

        // Header
        String districtName = world.getDistrictNameAt((int) player.pos.x, (int) player.pos.y);
        ui.boldFont.setColor(0.95f, 0.91f, 0.72f, 1f);
        ui.boldFont.draw(batch, "WORLD MAP  —  " + districtName.toUpperCase(), px + 18f, py + ph - 16f);

        // Top-right buttons: Center [C] & Close [M]
        closeBtnRect.set(px + pw - 86f, py + ph - 38f, 70f, 26f);
        centerBtnRect.set(px + pw - 190f, py + ph - 38f, 96f, 26f);
        drawSmallBtn(centerBtnRect, "Center [C]", centerBtnRect.contains(mx, my));
        drawSmallBtn(closeBtnRect, "Close", closeBtnRect.contains(mx, my));

        // Square map viewport
        float mapSide = Math.min(pw - 36f, ph - 98f);
        float vx = px + (pw - mapSide) * 0.5f;
        float vy = py + 46f;
        mapViewRect.set(vx, vy, mapSide, mapSide);

        // UV window for zoom & pan
        float halfSpan = (GameWorld.WIDTH * 0.5f) / mapZoom;
        float uMin = MathUtils.clamp((panX - halfSpan) / GameWorld.WIDTH, 0f, 1f - (1f / mapZoom));
        float uMax = uMin + (1f / mapZoom);
        float vMin = MathUtils.clamp((panY - halfSpan) / GameWorld.HEIGHT, 0f, 1f - (1f / mapZoom));
        float vMax = vMin + (1f / mapZoom);

        batch.setColor(Color.WHITE);
        batch.draw(mapTexture, vx, vy, mapSide, mapSide, uMin, vMax, uMax, vMin);

        // Crisp map frame border
        ui.drawRoundedRect(batch, vx, vy, mapSide, mapSide, new Color(0f, 0f, 0f, 0f), new Color(0.45f, 0.52f, 0.60f, 0.90f));

        // Organic district labels projected into map viewport
        drawMapLabel("GREENVALE COUNTRY", 180f, 145f, uMin, uMax, vMin, vMax, vx, vy, mapSide);
        drawMapLabel("OAKRIDGE HEIGHTS", 545f, 240f, uMin, uMax, vMin, vMax, vx, vy, mapSide);
        drawMapLabel("MAPLE CREEK", 215f, 420f, uMin, uMax, vMin, vMax, vx, vy, mapSide);
        drawMapLabel("DOWNTOWN", 408f, 396f, uMin, uMax, vMin, vMax, vx, vy, mapSide);
        drawMapLabel("SOUTHBEND", 440f, 585f, uMin, uMax, vMin, vMax, vx, vy, mapSide);

        // Live drivable cars shown as small cyan markers on the map
        batch.setColor(0.32f, 0.88f, 0.96f, 0.92f);
        for (com.sixmonthslater.entity.Car c : world.cars) {
            float cu = c.pos.x / GameWorld.WIDTH;
            float cv = c.pos.y / GameWorld.HEIGHT;
            if (cu < uMin || cu > uMax || cv < vMin || cv > vMax) continue;
            float cmx = vx + ((cu - uMin) / (uMax - uMin)) * mapSide;
            float cmy = vy + (1f - (cv - vMin) / (vMax - vMin)) * mapSide;
            batch.draw(ui.moodleCircle, cmx - 3f, cmy - 3f, 6f, 6f);
        }
        batch.setColor(Color.WHITE);

        // Live pulsing player marker
        float pu = player.pos.x / GameWorld.WIDTH;
        float pv = player.pos.y / GameWorld.HEIGHT;
        if (pu >= uMin && pu <= uMax && pv >= vMin && pv <= vMax) {
            float pmx = vx + ((pu - uMin) / (uMax - uMin)) * mapSide;
            float pmy = vy + (1f - (pv - vMin) / (vMax - vMin)) * mapSide;
            float pulse = 0.5f + 0.5f * MathUtils.sin(pulseTime * 6f);
            float r = 10f + pulse * 4f;
            batch.setColor(0.98f, 0.28f, 0.24f, 0.45f);
            batch.draw(ui.moodleCircle, pmx - r, pmy - r, r * 2f, r * 2f);
            batch.setColor(0.98f, 0.92f, 0.36f, 1f);
            batch.draw(ui.moodleCircle, pmx - 5.5f, pmy - 5.5f, 11f, 11f);
            batch.setColor(Color.WHITE);
        }

        // Bottom legend bar
        float ly = py + 16f;
        float lx = px + 18f;
        lx = drawLegendSwatch(lx, ly, new Color(0.62f, 0.42f, 0.28f, 1f), "Country");
        lx = drawLegendSwatch(lx, ly, new Color(0.32f, 0.50f, 0.66f, 1f), "Residential");
        lx = drawLegendSwatch(lx, ly, new Color(0.52f, 0.32f, 0.56f, 1f), "Commercial");
        lx = drawLegendSwatch(lx, ly, new Color(0.46f, 0.40f, 0.22f, 1f), "Farmland");
        lx = drawLegendSwatch(lx, ly, new Color(0.32f, 0.88f, 0.96f, 1f), "Cars");
        lx = drawLegendSwatch(lx, ly, new Color(0.98f, 0.92f, 0.36f, 1f), "You");

        String navHint = String.format("Zoom %.1fx  |  Scroll: Zoom  |  Drag: Pan  |  [M] Close", mapZoom);
        layout.setText(ui.smallFont, navHint);
        ui.smallFont.setColor(0.66f, 0.72f, 0.78f, 1f);
        ui.smallFont.draw(batch, navHint, px + pw - layout.width - 18f, ly + 11f);

        batch.setColor(Color.WHITE);
        batch.end();
    }

    private void drawMapLabel(String text, float wx, float wy, float uMin, float uMax, float vMin, float vMax,
                              float vx, float vy, float side) {
        float u = wx / GameWorld.WIDTH;
        float v = wy / GameWorld.HEIGHT;
        if (u < uMin || u > uMax || v < vMin || v > vMax) return;
        float sx = vx + ((u - uMin) / (uMax - uMin)) * side;
        float sy = vy + (1f - (v - vMin) / (vMax - vMin)) * side;
        layout.setText(ui.boldFont, text);
        float tx = MathUtils.clamp(sx - layout.width * 0.5f, vx + 8f, vx + side - layout.width - 8f);
        float ty = MathUtils.clamp(sy, vy + 18f, vy + side - 8f);

        ui.boldFont.setColor(0f, 0f, 0f, 0.80f);
        ui.boldFont.draw(batch, text, tx + 1.5f, ty - 1.5f);
        ui.boldFont.setColor(0.96f, 0.94f, 0.82f, 0.92f);
        ui.boldFont.draw(batch, text, tx, ty);
    }

    private float drawLegendSwatch(float x, float y, Color c, String label) {
        ui.drawRoundedRect(batch, x, y, 12f, 12f, c, new Color(0.8f, 0.8f, 0.8f, 0.5f));
        ui.smallFont.setColor(0.84f, 0.86f, 0.90f, 1f);
        ui.smallFont.draw(batch, label, x + 17f, y + 11f);
        layout.setText(ui.smallFont, label);
        return x + 17f + layout.width + 16f;
    }

    private void drawSmallBtn(Rectangle r, String label, boolean hovered) {
        ui.drawRoundedRect(batch, r.x, r.y, r.width, r.height,
                hovered ? new Color(0.24f, 0.30f, 0.38f, 0.96f) : new Color(0.15f, 0.19f, 0.25f, 0.92f),
                new Color(0.45f, 0.52f, 0.62f, 0.85f));
        layout.setText(ui.smallFont, label);
        ui.smallFont.setColor(Color.WHITE);
        ui.smallFont.draw(batch, label, r.x + (r.width - layout.width) * 0.5f, r.y + r.height * 0.5f + 4f);
    }

    @Override
    public void dispose() {
        if (mapTexture != null) mapTexture.dispose();
        batch.dispose();
    }
}
