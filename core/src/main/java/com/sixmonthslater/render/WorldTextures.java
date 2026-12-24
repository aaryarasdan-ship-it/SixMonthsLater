package com.sixmonthslater.render;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.utils.Disposable;
import com.sixmonthslater.world.Prop;
import com.sixmonthslater.world.TileType;
import com.sixmonthslater.world.WallSegment;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * Procedurally generates crisp 2D isometric textures for ground tiles, walls,
 * doors, windows, props, shadows, and blood splatters.
 */
public class WorldTextures implements Disposable {
    public static final int WALL_TEX_W = 34;
    public static final int WALL_TEX_H = 82;
    public static final int WALL_HEIGHT_PX = 62;
    public static final int FENCE_HEIGHT_PX = 28;

    public final Map<TileType, Texture> groundTiles = new EnumMap<>(TileType.class);
    public final Map<String, Texture> wallTextures = new HashMap<>();
    public final Map<Prop.Type, Texture> propTextures = new EnumMap<>(Prop.Type.class);
    public final Texture[] roofTextures = new Texture[3];
    public final Texture[] bloodTextures = new Texture[3];
    public final Texture shadowCircle;
    public final Texture whitePixel;

    public WorldTextures() {
        whitePixel = createWhitePixel();
        shadowCircle = createShadowCircle();
        generateGroundTiles();
        generateRoofTextures();
        generateWallTextures();
        generatePropTextures();
        for (int i = 0; i < 3; i++) {
            bloodTextures[i] = createBloodDecal(i);
        }
    }

    private Texture createWhitePixel() {
        Pixmap pm = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        pm.setColor(Color.WHITE);
        pm.fill();
        Texture tex = new Texture(pm);
        pm.dispose();
        return tex;
    }

    private Texture createShadowCircle() {
        int w = 48, h = 24;
        Pixmap pm = new Pixmap(w, h, Pixmap.Format.RGBA8888);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                float nx = (x - w * 0.5f) / (w * 0.45f);
                float ny = (y - h * 0.5f) / (h * 0.45f);
                float d = (float) Math.sqrt(nx * nx + ny * ny);
                if (d < 1f) {
                    float alpha = (1f - d * d) * 0.42f;
                    pm.setColor(0.05f, 0.07f, 0.10f, alpha);
                    pm.drawPixel(x, y);
                }
            }
        }
        Texture tex = new Texture(pm);
        tex.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        pm.dispose();
        return tex;
    }

    private void generateGroundTiles() {
        groundTiles.put(TileType.GRASS, createIsoDiamondTile(new Color(0.36f, 0.48f, 0.28f, 1f), 0.055f, 11, false, false, false));
        groundTiles.put(TileType.GRASS_TALL, createIsoDiamondTile(new Color(0.31f, 0.44f, 0.24f, 1f), 0.075f, 22, false, false, false));
        groundTiles.put(TileType.FARMLAND, createFarmlandTile());
        groundTiles.put(TileType.DIRT, createIsoDiamondTile(new Color(0.45f, 0.37f, 0.27f, 1f), 0.06f, 33, false, false, false));
        groundTiles.put(TileType.DIRT_ROAD, createIsoDiamondTile(new Color(0.52f, 0.43f, 0.31f, 1f), 0.05f, 39, false, false, false));
        groundTiles.put(TileType.ROAD, createIsoDiamondTile(new Color(0.24f, 0.25f, 0.27f, 1f), 0.03f, 44, false, false, false));
        groundTiles.put(TileType.ROAD_LINE_X, createIsoDiamondTile(new Color(0.24f, 0.25f, 0.27f, 1f), 0.03f, 45, true, false, false));
        groundTiles.put(TileType.ROAD_LINE_Y, createIsoDiamondTile(new Color(0.24f, 0.25f, 0.27f, 1f), 0.03f, 46, false, true, false));
        groundTiles.put(TileType.HIGHWAY, createIsoDiamondTile(new Color(0.19f, 0.20f, 0.22f, 1f), 0.025f, 48, false, false, false));
        groundTiles.put(TileType.PARKING_LOT, createIsoDiamondTile(new Color(0.29f, 0.30f, 0.32f, 1f), 0.035f, 51, false, false, true));
        groundTiles.put(TileType.SIDEWALK, createIsoDiamondTile(new Color(0.62f, 0.61f, 0.57f, 1f), 0.03f, 55, false, false, true));
        groundTiles.put(TileType.DRIVEWAY, createIsoDiamondTile(new Color(0.42f, 0.42f, 0.41f, 1f), 0.04f, 66, false, false, false));
        groundTiles.put(TileType.WOOD_FLOOR, createWoodFloorTile());
        groundTiles.put(TileType.TILE_FLOOR, createCheckeredFloorTile());
        groundTiles.put(TileType.CARPET_FLOOR, createIsoDiamondTile(new Color(0.50f, 0.46f, 0.40f, 1f), 0.035f, 88, false, false, true));
        groundTiles.put(TileType.BARN_FLOOR, createIsoDiamondTile(new Color(0.44f, 0.34f, 0.22f, 1f), 0.06f, 94, false, false, false));
    }

    private Texture createFarmlandTile() {
        int w = 64, h = 32;
        Pixmap pm = new Pixmap(w, h, Pixmap.Format.RGBA8888);
        Random r = new Random(137);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if (!insideIsoDiamond(x, y, w, h)) continue;
                float dx = (x - w * 0.5f) / 32f;
                float dy = (y - h * 0.5f) / 16f;
                float u = (dx + dy) * 0.5f;
                float furrow = (u + 1f) * 5f;
                boolean ridge = (furrow - Math.floor(furrow)) < 0.48f;
                float n = (r.nextFloat() - 0.5f) * 0.05f;
                if (ridge) {
                    // Earthy plowed soil with subtle green crop sprouts
                    boolean crop = r.nextFloat() < 0.22f;
                    pm.setColor(clamp((crop ? 0.30f : 0.42f) + n), clamp((crop ? 0.44f : 0.33f) + n), clamp((crop ? 0.20f : 0.21f) + n), 1f);
                } else {
                    pm.setColor(clamp(0.32f + n), clamp(0.25f + n), clamp(0.16f + n), 1f);
                }
                pm.drawPixel(x, y);
            }
        }
        Texture tex = new Texture(pm);
        tex.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
        pm.dispose();
        return tex;
    }

    private void generateRoofTextures() {
        // 0 = dark slate house shingles, 1 = warm brown shingles, 2 = flat commercial tar/gravel roof
        roofTextures[0] = createRoofDiamond(new Color(0.24f, 0.27f, 0.31f, 1f), true, 201);
        roofTextures[1] = createRoofDiamond(new Color(0.36f, 0.26f, 0.21f, 1f), true, 202);
        roofTextures[2] = createRoofDiamond(new Color(0.33f, 0.34f, 0.33f, 1f), false, 203);
    }

    private Texture createRoofDiamond(Color base, boolean shingles, int seed) {
        int w = 64, h = 32;
        Pixmap pm = new Pixmap(w, h, Pixmap.Format.RGBA8888);
        Random r = new Random(seed);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if (!insideIsoDiamond(x, y, w, h)) continue;
                float n = (r.nextFloat() - 0.5f) * 0.055f;
                float shade = 1.0f;
                if (shingles) {
                    float dx = (x - w * 0.5f) / 32f;
                    float dy = (y - h * 0.5f) / 16f;
                    float u = (dx + dy) * 0.5f;
                    float v = (dy - dx) * 0.5f;
                    int row = (int) Math.floor((u + 1f) * 5f);
                    boolean seam = Math.abs(((u + 1f) * 5f) - Math.round((u + 1f) * 5f)) < 0.10f;
                    boolean tab = Math.abs((((v + 1f) * 4f + (row % 2) * 0.5f)) - Math.round(((v + 1f) * 4f + (row % 2) * 0.5f))) < 0.07f;
                    if (seam || tab) shade *= 0.80f;
                } else {
                    float nx = Math.abs((x + 0.5f) - w * 0.5f) / (w * 0.5f);
                    float ny = Math.abs((y + 0.5f) - h * 0.5f) / (h * 0.5f);
                    if (nx + ny > 0.88f) shade *= 0.84f;
                }
                pm.setColor(clamp((base.r + n) * shade), clamp((base.g + n) * shade), clamp((base.b + n) * shade), 1f);
                pm.drawPixel(x, y);
            }
        }
        Texture tex = new Texture(pm);
        tex.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
        pm.dispose();
        return tex;
    }

    private boolean insideIsoDiamond(int x, int y, int w, int h) {
        float nx = Math.abs((x + 0.5f) - w * 0.5f) / (w * 0.5f);
        float ny = Math.abs((y + 0.5f) - h * 0.5f) / (h * 0.5f);
        return (nx + ny) <= 1.02f;
    }

    private Texture createIsoDiamondTile(Color base, float noiseAmp, int seed,
                                         boolean yellowLineX, boolean yellowLineY, boolean borderGrid) {
        int w = 64, h = 32;
        Pixmap pm = new Pixmap(w, h, Pixmap.Format.RGBA8888);
        Random r = new Random(seed);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if (!insideIsoDiamond(x, y, w, h)) continue;
                float n = (r.nextFloat() - 0.5f) * 2f * noiseAmp;
                float cr = clamp(base.r + n);
                float cg = clamp(base.g + n);
                float cb = clamp(base.b + n);

                // Subtle edge bevel for sidewalks / tiles
                if (borderGrid) {
                    float nx = Math.abs((x + 0.5f) - w * 0.5f) / (w * 0.5f);
                    float ny = Math.abs((y + 0.5f) - h * 0.5f) / (h * 0.5f);
                    if (nx + ny > 0.90f) {
                        cr *= 0.88f;
                        cg *= 0.88f;
                        cb *= 0.88f;
                    }
                }

                // Dashed yellow road stripes along +wx or +wy axis
                if (yellowLineX || yellowLineY) {
                    float dx = (x - w * 0.5f) / 32f;
                    float dy = (y - h * 0.5f) / 16f;
                    float u = (dx + dy) * 0.5f;
                    float v = (dy - dx) * 0.5f;
                    if (yellowLineX && Math.abs(v) < 0.09f && Math.abs(u) < 0.42f) {
                        cr = 0.82f; cg = 0.68f; cb = 0.22f;
                    }
                    if (yellowLineY && Math.abs(u) < 0.09f && Math.abs(v) < 0.42f) {
                        cr = 0.82f; cg = 0.68f; cb = 0.22f;
                    }
                }

                pm.setColor(cr, cg, cb, 1f);
                pm.drawPixel(x, y);
            }
        }
        Texture tex = new Texture(pm);
        tex.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
        pm.dispose();
        return tex;
    }

    private Texture createWoodFloorTile() {
        int w = 64, h = 32;
        Pixmap pm = new Pixmap(w, h, Pixmap.Format.RGBA8888);
        Random r = new Random(77);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if (!insideIsoDiamond(x, y, w, h)) continue;
                float dx = (x - w * 0.5f) / 32f;
                float dy = (y - h * 0.5f) / 16f;
                float v = (dy - dx) * 0.5f;
                int plank = (int) Math.floor((v + 1f) * 6f);
                float shade = ((plank & 1) == 0 ? 0.03f : -0.03f) + (r.nextFloat() - 0.5f) * 0.04f;
                boolean seam = Math.abs(((v + 1f) * 6f) - Math.round((v + 1f) * 6f)) < 0.07f;
                float mult = seam ? 0.78f : 1f;
                pm.setColor(clamp((0.56f + shade) * mult), clamp((0.41f + shade) * mult), clamp((0.26f + shade) * mult), 1f);
                pm.drawPixel(x, y);
            }
        }
        Texture tex = new Texture(pm);
        tex.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
        pm.dispose();
        return tex;
    }

    private Texture createCheckeredFloorTile() {
        int w = 64, h = 32;
        Pixmap pm = new Pixmap(w, h, Pixmap.Format.RGBA8888);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if (!insideIsoDiamond(x, y, w, h)) continue;
                float dx = (x - w * 0.5f) / 32f;
                float dy = (y - h * 0.5f) / 16f;
                float u = (dx + dy) * 0.5f;
                float v = (dy - dx) * 0.5f;
                int cu = (int) Math.floor((u + 1f) * 2f);
                int cv = (int) Math.floor((v + 1f) * 2f);
                boolean light = ((cu + cv) & 1) == 0;
                float c = light ? 0.78f : 0.66f;
                pm.setColor(c, c * 0.99f, c * 0.95f, 1f);
                pm.drawPixel(x, y);
            }
        }
        Texture tex = new Texture(pm);
        tex.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
        pm.dispose();
        return tex;
    }

    private void generateWallTextures() {
        for (WallSegment.Orientation orient : WallSegment.Orientation.values()) {
            for (WallSegment.Style style : WallSegment.Style.values()) {
                for (WallSegment.Kind kind : WallSegment.Kind.values()) {
                    if (kind == WallSegment.Kind.DOOR) {
                        wallTextures.put(wallKey(orient, style, kind, false), createWallTexture(orient, style, kind, false));
                        wallTextures.put(wallKey(orient, style, kind, true), createWallTexture(orient, style, kind, true));
                    } else {
                        wallTextures.put(wallKey(orient, style, kind, false), createWallTexture(orient, style, kind, false));
                    }
                }
            }
        }
    }

    public Texture getWallTexture(WallSegment wall) {
        return wallTextures.get(wallKey(wall.orientation, wall.style, wall.kind, wall.open));
    }

    /** Second-story facade texture: turns ground-floor doors into upper-story windows. */
    public Texture getUpperStoryWallTexture(WallSegment wall) {
        WallSegment.Kind upperKind = (wall.kind == WallSegment.Kind.DOOR) ? WallSegment.Kind.WINDOW : wall.kind;
        return wallTextures.get(wallKey(wall.orientation, wall.style, upperKind, false));
    }

    private String wallKey(WallSegment.Orientation o, WallSegment.Style s, WallSegment.Kind k, boolean open) {
        return o.name() + "_" + s.name() + "_" + k.name() + "_" + (open ? "O" : "C");
    }

    /**
     * Generates a 34x82 isometric wall sprite.
     * Note: Pixmap y=0 is TOP of image, y=H-1 is BOTTOM.
     * When drawn in libGDX SpriteBatch:
     *   - NORTH wall runs from (0, 16) down-right to (32, 0) in SpriteBatch y-up coords
     *     => in Pixmap y-down coords, bottom edge runs from (1, H-17) down-right to (33, H-1).
     *   - WEST wall runs from (32, 16) down-left to (0, 0) in SpriteBatch y-up coords
     *     => in Pixmap y-down coords, bottom edge runs from (33, H-17) down-left to (1, H-1).
     */
    private Texture createWallTexture(WallSegment.Orientation orient, WallSegment.Style style,
                                      WallSegment.Kind kind, boolean open) {
        int w = WALL_TEX_W;
        int h = WALL_TEX_H;
        Pixmap pm = new Pixmap(w, h, Pixmap.Format.RGBA8888);

        int wallH = (style == WallSegment.Style.FENCE) ? FENCE_HEIGHT_PX : WALL_HEIGHT_PX;
        // Directional shading: NORTH walls are slightly brighter than WEST walls
        float sideShade = (orient == WallSegment.Orientation.NORTH) ? 1.0f : 0.80f;

        Color base = getWallBaseColor(style);
        Random r = new Random(orient.ordinal() * 131 + style.ordinal() * 37 + kind.ordinal() * 17);

        for (int ix = 0; ix < 32; ix++) {
            float u = ix / 31f; // 0..1 along wall length
            int px = ix + 1;

            // Bottom edge in pixmap y-down coordinates
            int bottomY = (orient == WallSegment.Orientation.NORTH)
                    ? (h - 17 + (int) Math.round(u * 16f))
                    : (h - 1 - (int) Math.round(u * 16f));

            for (int iz = 0; iz < wallH; iz++) {
                float v = iz / (float) wallH; // 0 = bottom, 1 = top
                int py = bottomY - iz;
                if (py < 0 || py >= h) continue;

                // Fence slats
                if (style == WallSegment.Style.FENCE) {
                    boolean gap = (ix % 6 == 0) && (v < 0.80f && v > 0.12f);
                    if (gap) continue;
                }

                // Doorway / Open door cutout
                if (kind == WallSegment.Kind.DOOR) {
                    boolean inDoorOpening = (u > 0.16f && u < 0.84f && v < 0.78f);
                    if (inDoorOpening) {
                        if (open) {
                            // Draw thin doorframe jambs only
                            if (u < 0.22f || u > 0.78f || v > 0.73f) {
                                pm.setColor(0.35f * sideShade, 0.25f * sideShade, 0.17f * sideShade, 1f);
                                pm.drawPixel(px, py);
                            }
                            continue;
                        } else {
                            // Closed wooden door with frame & knob
                            boolean frame = (u < 0.22f || u > 0.78f || v > 0.73f);
                            boolean knob = (Math.abs(u - 0.70f) < 0.06f && Math.abs(v - 0.38f) < 0.045f);
                            if (knob) {
                                pm.setColor(0.86f, 0.74f, 0.28f, 1f);
                            } else if (frame) {
                                pm.setColor(0.32f * sideShade, 0.22f * sideShade, 0.15f * sideShade, 1f);
                            } else {
                                float panel = (u > 0.30f && u < 0.70f && ((v > 0.10f && v < 0.34f) || (v > 0.44f && v < 0.66f))) ? 0.90f : 1.0f;
                                pm.setColor(0.50f * sideShade * panel, 0.33f * sideShade * panel, 0.20f * sideShade * panel, 1f);
                            }
                            pm.drawPixel(px, py);
                            continue;
                        }
                    }
                }

                // Window opening with translucent glass & sill
                if (kind == WallSegment.Kind.WINDOW) {
                    boolean inWin = (u > 0.18f && u < 0.82f && v > 0.28f && v < 0.74f);
                    if (inWin) {
                        boolean frame = (u < 0.24f || u > 0.76f || v < 0.33f || v > 0.69f || Math.abs(u - 0.50f) < 0.03f || Math.abs(v - 0.51f) < 0.03f);
                        if (frame) {
                            pm.setColor(0.86f * sideShade, 0.86f * sideShade, 0.82f * sideShade, 1f);
                        } else {
                            pm.setColor(0.58f, 0.76f, 0.86f, 0.42f);
                        }
                        pm.drawPixel(px, py);
                        continue;
                    }
                }

                // Wall material pattern
                float pattern = 1f + (r.nextFloat() - 0.5f) * 0.06f;
                if (style == WallSegment.Style.WOOD_SIDING) {
                    if (iz % 6 == 0) pattern *= 0.82f;
                } else if (style == WallSegment.Style.BRICK) {
                    int row = iz / 5;
                    boolean mortarH = (iz % 5 == 0);
                    boolean mortarV = ((ix + (row % 2) * 5) % 10 == 0);
                    if (mortarH || mortarV) pattern *= 0.72f;
                } else if (style == WallSegment.Style.STOREFRONT) {
                    if (v > 0.82f) {
                        // Storefront awning trim
                        pm.setColor(0.20f * sideShade, 0.45f * sideShade, 0.52f * sideShade, 1f);
                        pm.drawPixel(px, py);
                        continue;
                    }
                }

                // Top cap & baseboard trim
                if (iz >= wallH - 2) {
                    pattern *= 1.16f;
                } else if (iz <= 2) {
                    pattern *= 0.78f;
                }

                pm.setColor(
                        clamp(base.r * sideShade * pattern),
                        clamp(base.g * sideShade * pattern),
                        clamp(base.b * sideShade * pattern),
                        1f);
                pm.drawPixel(px, py);
            }
        }

        Texture tex = new Texture(pm);
        tex.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
        pm.dispose();
        return tex;
    }

    private Color getWallBaseColor(WallSegment.Style style) {
        switch (style) {
            case WOOD_SIDING: return new Color(0.76f, 0.73f, 0.64f, 1f);
            case BRICK: return new Color(0.64f, 0.34f, 0.27f, 1f);
            case STOREFRONT: return new Color(0.74f, 0.76f, 0.74f, 1f);
            case INTERIOR: return new Color(0.80f, 0.77f, 0.70f, 1f);
            case FENCE: return new Color(0.55f, 0.42f, 0.28f, 1f);
            default: return Color.GRAY;
        }
    }

    private void generatePropTextures() {
        propTextures.put(Prop.Type.TABLE, createBoxProp(44, 42, 18, new Color(0.56f, 0.39f, 0.24f, 1f), true));
        propTextures.put(Prop.Type.COUNTER, createBoxProp(46, 46, 22, new Color(0.72f, 0.70f, 0.65f, 1f), false));
        propTextures.put(Prop.Type.SINK, createSinkProp());
        propTextures.put(Prop.Type.CRATE, createBoxProp(38, 40, 20, new Color(0.60f, 0.45f, 0.26f, 1f), false));
        propTextures.put(Prop.Type.COUCH, createBoxProp(52, 44, 18, new Color(0.32f, 0.42f, 0.48f, 1f), false));
        propTextures.put(Prop.Type.SHELF, createBoxProp(44, 56, 34, new Color(0.46f, 0.36f, 0.26f, 1f), false));
        propTextures.put(Prop.Type.CAR_WRECK, createCarProp());
        propTextures.put(Prop.Type.TREE, createTreeProp());
        propTextures.put(Prop.Type.BUSH, createBushProp());
    }

    private Texture createSinkProp() {
        int w = 46, h = 48;
        int boxH = 22;
        Pixmap pm = new Pixmap(w, h, Pixmap.Format.RGBA8888);
        int cx = w / 2;
        int baseBottom = h - 6;
        int rx = w / 2 - 4;
        int ry = rx / 2;
        int topCenterY = baseBottom - ry - boxH;
        Color base = new Color(0.76f, 0.78f, 0.76f, 1f);

        // Countertop diamond
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                float dx = (x - cx) / (float) rx;
                float dy = (y - topCenterY) / (float) ry;
                if (Math.abs(dx) + Math.abs(dy) <= 1.0f) {
                    boolean inBasin = Math.abs(dx) < 0.48f && Math.abs(dy) < 0.48f;
                    if (inBasin) {
                        pm.setColor(0.35f, 0.56f, 0.72f, 1f); // Water-tinted metal sink basin
                    } else {
                        pm.setColor(clamp(base.r * 1.1f), clamp(base.g * 1.1f), clamp(base.b * 1.1f), 1f);
                    }
                    pm.drawPixel(x, y);
                }
            }
        }
        // Cabinet sides
        for (int x = cx - rx; x <= cx + rx; x++) {
            float t = Math.abs(x - cx) / (float) rx;
            int edgeY = topCenterY + (int) Math.round((1f - t) * ry);
            float shade = (x < cx) ? 0.80f : 0.65f;
            for (int dz = 1; dz <= boxH; dz++) {
                int py = edgeY + dz;
                if (py >= 0 && py < h) {
                    pm.setColor(clamp(base.r * shade), clamp(base.g * shade), clamp(base.b * shade), 1f);
                    pm.drawPixel(x, py);
                }
            }
        }
        // Chrome faucet arching over the basin
        pm.setColor(0.84f, 0.88f, 0.92f, 1f);
        pm.fillRectangle(cx - 2, topCenterY - 9, 3, 7);
        pm.fillRectangle(cx - 2, topCenterY - 9, 7, 2);
        pm.setColor(0.45f, 0.78f, 0.96f, 1f);
        pm.drawPixel(cx + 4, topCenterY - 6);

        Texture tex = new Texture(pm);
        tex.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
        pm.dispose();
        return tex;
    }

    private Texture createBoxProp(int w, int h, int boxH, Color base, boolean legs) {
        Pixmap pm = new Pixmap(w, h, Pixmap.Format.RGBA8888);
        int cx = w / 2;
        int baseBottom = h - 6;
        int rx = w / 2 - 4;
        int ry = rx / 2;

        // Top diamond face
        int topCenterY = baseBottom - ry - boxH;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                float dx = (x - cx) / (float) rx;
                float dy = (y - topCenterY) / (float) ry;
                if (Math.abs(dx) + Math.abs(dy) <= 1.0f) {
                    pm.setColor(clamp(base.r * 1.12f), clamp(base.g * 1.12f), clamp(base.b * 1.12f), 1f);
                    pm.drawPixel(x, y);
                }
            }
        }

        // Left & right side faces
        int bodyH = legs ? 6 : boxH;
        for (int x = cx - rx; x <= cx + rx; x++) {
            float t = Math.abs(x - cx) / (float) rx;
            int edgeY = topCenterY + (int) Math.round((1f - t) * ry);
            float shade = (x < cx) ? 0.82f : 0.66f;
            for (int dz = 1; dz <= bodyH; dz++) {
                int py = edgeY + dz;
                if (py >= 0 && py < h) {
                    pm.setColor(clamp(base.r * shade), clamp(base.g * shade), clamp(base.b * shade), 1f);
                    pm.drawPixel(x, py);
                }
            }
        }

        if (legs) {
            pm.setColor(base.r * 0.55f, base.g * 0.55f, base.b * 0.55f, 1f);
            pm.fillRectangle(cx - rx + 2, topCenterY + 5, 3, boxH - 4);
            pm.fillRectangle(cx + rx - 4, topCenterY + 5, 3, boxH - 4);
            pm.fillRectangle(cx - 1, topCenterY + ry + 3, 3, boxH - 4);
        }

        Texture tex = new Texture(pm);
        tex.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
        pm.dispose();
        return tex;
    }

    private Texture createCarProp() {
        int w = 96, h = 64;
        Pixmap pm = new Pixmap(w, h, Pixmap.Format.RGBA8888);
        // Simple isometric sedan silhouette
        Color body = new Color(0.32f, 0.42f, 0.50f, 1f);
        Color roof = new Color(0.40f, 0.50f, 0.58f, 1f);
        Color glass = new Color(0.22f, 0.28f, 0.34f, 1f);

        // Shadow
        pm.setColor(0f, 0f, 0f, 0.35f);
        pm.fillCircle(w / 2, h - 18, 28);

        // Lower chassis
        pm.setColor(body);
        pm.fillRectangle(18, 28, 60, 18);
        // Wheels
        pm.setColor(0.12f, 0.12f, 0.13f, 1f);
        pm.fillCircle(30, 46, 7);
        pm.fillCircle(66, 46, 7);
        // Cabin & windows
        pm.setColor(roof);
        pm.fillRectangle(28, 16, 40, 14);
        pm.setColor(glass);
        pm.fillRectangle(32, 19, 14, 9);
        pm.fillRectangle(50, 19, 14, 9);
        // Headlight & taillight
        pm.setColor(0.85f, 0.82f, 0.55f, 1f);
        pm.fillRectangle(74, 32, 4, 5);
        pm.setColor(0.75f, 0.18f, 0.16f, 1f);
        pm.fillRectangle(18, 32, 4, 5);

        Texture tex = new Texture(pm);
        tex.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
        pm.dispose();
        return tex;
    }

    private Texture createTreeProp() {
        int w = 72, h = 104;
        Pixmap pm = new Pixmap(w, h, Pixmap.Format.RGBA8888);
        int cx = w / 2;
        // Trunk
        pm.setColor(0.38f, 0.26f, 0.17f, 1f);
        pm.fillRectangle(cx - 5, h - 36, 10, 30);
        pm.setColor(0.28f, 0.19f, 0.12f, 1f);
        pm.fillRectangle(cx + 1, h - 36, 4, 30);

        // Layered leafy canopy
        pm.setColor(0.18f, 0.34f, 0.16f, 1f);
        pm.fillCircle(cx, 48, 26);
        pm.fillCircle(cx - 14, 54, 17);
        pm.fillCircle(cx + 14, 54, 17);
        pm.setColor(0.25f, 0.44f, 0.21f, 1f);
        pm.fillCircle(cx - 4, 38, 22);
        pm.fillCircle(cx + 10, 44, 16);
        pm.setColor(0.32f, 0.52f, 0.25f, 1f);
        pm.fillCircle(cx - 7, 31, 14);

        Texture tex = new Texture(pm);
        tex.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
        pm.dispose();
        return tex;
    }

    private Texture createBushProp() {
        int w = 44, h = 34;
        Pixmap pm = new Pixmap(w, h, Pixmap.Format.RGBA8888);
        pm.setColor(0.18f, 0.34f, 0.16f, 1f);
        pm.fillCircle(22, 20, 12);
        pm.fillCircle(13, 22, 9);
        pm.fillCircle(31, 22, 9);
        pm.setColor(0.26f, 0.44f, 0.21f, 1f);
        pm.fillCircle(20, 16, 9);
        Texture tex = new Texture(pm);
        tex.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
        pm.dispose();
        return tex;
    }

    private Texture createBloodDecal(int variant) {
        int w = 36, h = 22;
        Pixmap pm = new Pixmap(w, h, Pixmap.Format.RGBA8888);
        Random r = new Random(900 + variant * 53);
        pm.setColor(0.46f, 0.04f, 0.04f, 0.85f);
        pm.fillCircle(18, 11, 6 + variant);
        for (int i = 0; i < 8; i++) {
            int bx = 18 + r.nextInt(18) - 9;
            int by = 11 + r.nextInt(10) - 5;
            pm.fillCircle(bx, by, 1 + r.nextInt(3));
        }
        Texture tex = new Texture(pm);
        tex.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        pm.dispose();
        return tex;
    }

    private float clamp(float v) {
        return Math.max(0f, Math.min(1f, v));
    }

    @Override
    public void dispose() {
        whitePixel.dispose();
        shadowCircle.dispose();
        for (Texture t : groundTiles.values()) t.dispose();
        for (Texture t : roofTextures) if (t != null) t.dispose();
        for (Texture t : wallTextures.values()) t.dispose();
        for (Texture t : propTextures.values()) t.dispose();
        for (Texture t : bloodTextures) t.dispose();
    }
}
