package com.sixmonthslater.world;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.sixmonthslater.entity.Car;
import com.sixmonthslater.items.ItemType;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Permanent 768x768 organic county map (3x larger than the original 256x256 map):
 * - Fixed layout seed (PERMANENT_MAP_SEED) so geography, roads, and buildings are permanent.
 * - Save-specific lootSeed varies container loot & random spawn house per save.
 * - Organic road network (sweeping highway, branching county roads, cul-de-sacs, dirt lanes),
 *   a central Downtown Commercial core, three separated Residential neighborhoods with greenbelts,
 *   and wide-open Countryside with noise-clustered forests, irregular farmland, barns, and farmhouses.
 */
public class GameWorld {
    public static final int WIDTH = 768;
    public static final int HEIGHT = 768;
    public static final int CHUNK_SIZE = 16;
    public static final int CHUNKS_X = WIDTH / CHUNK_SIZE;
    public static final int CHUNKS_Y = HEIGHT / CHUNK_SIZE;

    public static final long PERMANENT_MAP_SEED = 0x51C006062027L;
    public static final int MAX_BUILDINGS = 4096;

    /** Save-specific seed used ONLY for loot variation and random spawn selection. */
    public final long seed;

    public final TileType[][] tiles = new TileType[WIDTH][HEIGHT];
    public final short[][] buildingIds = new short[WIDTH][HEIGHT];

    public final List<WallSegment> walls = new ArrayList<>();
    public final List<Prop> props = new ArrayList<>();
    public final List<LootContainer> containers = new ArrayList<>();
    public final List<Car> cars = new ArrayList<>();
    public final List<Vector2> residentialSpawns = new ArrayList<>();
    public final List<Vector2> zombieSpawns = new ArrayList<>();

    public final List<BloodDecal> bloodDecals = new ArrayList<>();
    public final List<HitParticle> particles = new ArrayList<>();

    @SuppressWarnings("unchecked")
    public final List<WallSegment>[][] wallChunks = new ArrayList[CHUNKS_X][CHUNKS_Y];
    @SuppressWarnings("unchecked")
    public final List<Prop>[][] propChunks = new ArrayList[CHUNKS_X][CHUNKS_Y];
    @SuppressWarnings("unchecked")
    public final List<LootContainer>[][] containerChunks = new ArrayList[CHUNKS_X][CHUNKS_Y];

    public int peekedBuildingId = 0;

    public final float[] buildingRoofAlpha = new float[MAX_BUILDINGS];
    public final int[] buildingRoofStyle = new int[MAX_BUILDINGS];
    public final int[] buildingStories = new int[MAX_BUILDINGS];
    public final ZoneType[] buildingZone = new ZoneType[MAX_BUILDINGS];

    private final Set<WallSegment> fadedWalls = new HashSet<>();
    private final Set<Integer> fadedRoofs = new HashSet<>();
    private final Set<String> usedBuildingSignatures = new HashSet<>();

    private final Random mapRng = new Random(PERMANENT_MAP_SEED);
    private final Random lootRng;

    private int nextBuildingId = 1;
    private int nextContainerId = 1;

    public GameWorld(long lootSeed) {
        this.seed = lootSeed;
        this.lootRng = new Random(lootSeed);

        for (int cx = 0; cx < CHUNKS_X; cx++) {
            for (int cy = 0; cy < CHUNKS_Y; cy++) {
                wallChunks[cx][cy] = new ArrayList<>();
                propChunks[cx][cy] = new ArrayList<>();
                containerChunks[cx][cy] = new ArrayList<>();
            }
        }
        for (int i = 0; i < MAX_BUILDINGS; i++) {
            buildingRoofAlpha[i] = 1.0f;
            buildingStories[i] = 1;
            buildingZone[i] = ZoneType.COUNTRY;
        }
        buildOrganicPermanentWorld();
    }

    public ZoneType getZoneAt(int x, int y) {
        // Central Downtown Commercial core
        if (x >= 322 && x <= 496 && y >= 332 && y <= 466) {
            return ZoneType.COMMERCIAL;
        }
        // Maple Creek Suburb (West)
        if (x >= 122 && x <= 306 && y >= 328 && y <= 512) {
            return ZoneType.RESIDENTIAL;
        }
        // Oakridge Heights (Northeast)
        if (x >= 442 && x <= 648 && y >= 158 && y <= 322) {
            return ZoneType.RESIDENTIAL;
        }
        // Southbend Village (South)
        if (x >= 338 && x <= 546 && y >= 508 && y <= 662) {
            return ZoneType.RESIDENTIAL;
        }
        return ZoneType.COUNTRY;
    }

    public String getDistrictNameAt(int x, int y) {
        if (x >= 322 && x <= 496 && y >= 332 && y <= 466) return "Downtown Commercial";
        if (x >= 122 && x <= 306 && y >= 328 && y <= 512) return "Maple Creek Suburbs";
        if (x >= 442 && x <= 648 && y >= 158 && y <= 322) return "Oakridge Heights";
        if (x >= 338 && x <= 546 && y >= 508 && y <= 662) return "Southbend Village";
        return "Greenvale Country";
    }

    private void buildOrganicPermanentWorld() {
        // 1. Natural rolling grass/meadow base using smooth value noise
        for (int x = 0; x < WIDTH; x++) {
            for (int y = 0; y < HEIGHT; y++) {
                float n = fbm(x * 0.025f, y * 0.025f);
                tiles[x][y] = (n > 0.54f) ? TileType.GRASS_TALL : TileType.GRASS;
                buildingIds[x][y] = 0;
            }
        }

        // 2. Organic Regional Highway & Branching County Road Network
        // Route 14 (Main Highway): sweeps West -> Downtown Main St -> Northeast
        paintPolylineRoad(new int[][]{
                {0, 442}, {110, 434}, {220, 412}, {330, 396},
                {485, 396}, {590, 354}, {680, 302}, {767, 258}
        }, 3, TileType.HIGHWAY, true, false);

        // Mill Creek County Road: branches North-West from Downtown into Farmland, and South through Southbend
        paintPolylineRoad(new int[][]{
                {148, 0}, {182, 118}, {252, 232}, {356, 336}, {376, 396},
                {418, 466}, {438, 560}, {462, 668}, {505, 767}
        }, 2, TileType.ROAD, true, false);

        // Winding Dirt Country Lanes serving North, West, East, and South rural farmsteads
        paintPolylineRoad(new int[][]{
                {0, 168}, {96, 152}, {198, 166}, {315, 134}, {430, 108}, {560, 86}, {767, 112}
        }, 1, TileType.DIRT_ROAD, false, false);

        paintPolylineRoad(new int[][]{
                {96, 152}, {74, 280}, {88, 436}, {108, 578}, {210, 658}, {360, 688}, {462, 668}
        }, 1, TileType.DIRT_ROAD, false, false);

        paintPolylineRoad(new int[][]{
                {590, 354}, {642, 462}, {668, 580}, {610, 682}, {486, 718}
        }, 1, TileType.DIRT_ROAD, false, false);

        // 3. Build Central Downtown Commercial Core (compact, dense, realistic Main St + side streets)
        buildDowntownCommercial();

        // 4. Build 3 Separated Organic Residential Neighborhoods (with green space between them!)
        buildMapleCreekSuburb();
        buildOakridgeHeights();
        buildSouthbendVillage();

        // 5. Build Countryside Farmland, Barns, Farmhouses & Woodland Cabins in the open rural areas
        buildCountrysideFarmsAndFields();

        // 6. Populate natural noise-clustered forests & groves in open green spaces
        populateOrganicForests();

        // 7. Spawn drivable 3D cars parked naturally across Downtown, Suburbs & Country
        spawnDrivableCars();
    }

    private void spawnDrivableCars() {
        Color[] palette = {
                new Color(0.22f, 0.34f, 0.48f, 1f), // Steel Blue
                new Color(0.54f, 0.18f, 0.18f, 1f), // Burgundy
                new Color(0.22f, 0.38f, 0.25f, 1f), // Forest Green
                new Color(0.64f, 0.65f, 0.66f, 1f), // Silver
                new Color(0.56f, 0.46f, 0.32f, 1f), // Desert Tan
                new Color(0.24f, 0.25f, 0.27f, 1f), // Charcoal
                new Color(0.76f, 0.75f, 0.70f, 1f)  // Cream White
        };

        // Curated realistic road/parking/driveway spots across every neighborhood & country road
        float[][] spots = {
                // Downtown Commercial avenues & parking lots
                {348, 393, 0f}, {390, 399, MathUtils.PI}, {444, 393, 0f}, {472, 350, MathUtils.PI},
                {358, 446, 0f}, {424, 446, MathUtils.PI}, {480, 418, MathUtils.HALF_PI},
                {338, 368, -MathUtils.HALF_PI}, {408, 424, MathUtils.HALF_PI},
                // Maple Creek Suburbs (West)
                {162, 366, 0f}, {228, 362, MathUtils.PI}, {276, 372, 0f},
                {172, 412, MathUtils.HALF_PI}, {250, 434, -MathUtils.HALF_PI},
                {188, 476, 0f}, {264, 470, MathUtils.PI}, {132, 432, 0f},
                // Oakridge Heights (Northeast)
                {486, 210, 0f}, {562, 200, MathUtils.PI}, {610, 222, 0f},
                {482, 274, 0f}, {554, 270, MathUtils.PI}, {516, 316, MathUtils.HALF_PI},
                {588, 312, -MathUtils.HALF_PI},
                // Southbend Village (South)
                {388, 550, 0f}, {482, 548, MathUtils.PI}, {438, 588, MathUtils.HALF_PI},
                {394, 624, 0f}, {490, 620, MathUtils.PI}, {462, 658, MathUtils.HALF_PI},
                // Greenvale Country (dirt roads & farmsteads)
                {102, 152, 0f}, {228, 162, MathUtils.PI}, {334, 130, 0f}, {480, 98, 0f},
                {614, 96, MathUtils.PI}, {78, 268, MathUtils.HALF_PI}, {182, 250, 0.5f},
                {104, 570, 0.4f}, {204, 654, 0.15f}, {642, 466, MathUtils.HALF_PI},
                {656, 574, -MathUtils.HALF_PI}, {574, 694, MathUtils.PI}
        };

        Car.BodyStyle[] styles = Car.BodyStyle.values();
        int carId = 1;
        for (int i = 0; i < spots.length; i++) {
            float cx = spots[i][0] + 0.5f;
            float cy = spots[i][1] + 0.5f;
            float heading = spots[i][2];
            if (getBuildingIdAt(cx, cy) != 0) continue;

            Car.BodyStyle style = styles[mapRng.nextInt(styles.length)];
            Color col = palette[mapRng.nextInt(palette.length)];
            float fuel = 45f + lootRng.nextFloat() * 52f;
            cars.add(new Car(carId++, cx, cy, heading, style, col, fuel));
        }
    }

    public Car findNearestCar(float px, float py, float maxDist) {
        Car best = null;
        float bestD2 = maxDist * maxDist;
        for (int i = 0; i < cars.size(); i++) {
            Car c = cars.get(i);
            float dx = c.pos.x - px;
            float dy = c.pos.y - py;
            float d2 = dx * dx + dy * dy;
            if (d2 < bestD2) {
                bestD2 = d2;
                best = c;
            }
        }
        return best;
    }

    // ==================== DOWNTOWN COMMERCIAL CORE ====================

    private void buildDowntownCommercial() {
        // Side streets parallel to Main St (Route 14 at y=396) + cross avenues
        paintPolylineRoad(new int[][]{{328, 350}, {490, 350}}, 2, TileType.ROAD, false, true);
        paintPolylineRoad(new int[][]{{328, 446}, {488, 446}}, 2, TileType.ROAD, false, true);
        paintPolylineRoad(new int[][]{{338, 344}, {338, 452}}, 2, TileType.ROAD, false, true);
        paintPolylineRoad(new int[][]{{408, 344}, {408, 452}}, 2, TileType.ROAD, false, true);
        paintPolylineRoad(new int[][]{{480, 344}, {480, 452}}, 2, TileType.ROAD, false, true);

        // Wide downtown sidewalks along Main Street
        fillRectIfNotRoad(328, 390, 488, 392, TileType.SIDEWALK);
        fillRectIfNotRoad(328, 400, 488, 402, TileType.SIDEWALK);

        // Small green Town Square Plaza in the heart of downtown
        fillRect(396, 358, 418, 386, TileType.GRASS);
        fillRect(405, 358, 409, 386, TileType.SIDEWALK);
        fillRect(396, 370, 418, 374, TileType.SIDEWALK);

        // Commercial parking lots & densely packed irregular 1- & 2-story shops
        int[][] shopLots = {
                // North of Main St
                {344, 356, 22, 16}, {369, 356, 20, 15}, {422, 356, 23, 16}, {449, 356, 24, 17},
                {344, 374, 19, 14}, {367, 374, 21, 14}, {422, 375, 22, 14}, {448, 375, 25, 14},
                // South of Main St
                {344, 405, 22, 17}, {370, 405, 24, 16}, {416, 405, 20, 16}, {440, 405, 24, 17},
                {344, 425, 24, 16}, {372, 424, 26, 17}, {416, 424, 22, 17}, {442, 425, 28, 16},
                // Outer commercial strip shops
                {332, 330, 18, 14}, {452, 330, 22, 14}, {352, 452, 22, 14}, {424, 452, 24, 14}
        };

        for (int[] lot : shopLots) {
            // Parking apron under lot before placing building
            fillRectIfNotRoad(lot[0] - 2, lot[1] - 2, lot[0] + lot[2] + 1, lot[1] + lot[3] + 1, TileType.PARKING_LOT);
            tryBuildUniqueBuilding(lot[0], lot[1], lot[2], lot[3], ZoneType.COMMERCIAL, true, false);
        }

        // Wrecked cars along downtown avenues
        int[][] wrecks = {{358, 396}, {434, 394}, {468, 398}, {382, 446}, {444, 350}};
        for (int[] wr : wrecks) {
            addProp(new Prop(Prop.Type.CAR_WRECK, wr[0] + 0.5f, wr[1] + 0.5f, 0.78f, true, false, 0));
        }

        // Highest zombie density in Downtown Commercial (~140 zombies clustered in streets, lots & shops)
        for (int i = 0; i < 135; i++) {
            int zx = 330 + mapRng.nextInt(160);
            int zy = 336 + mapRng.nextInt(126);
            if (buildingIds[zx][zy] == 0) {
                zombieSpawns.add(new Vector2(zx + 0.5f, zy + 0.5f));
            }
        }
    }

    // ==================== 3 ORGANIC RESIDENTIAL NEIGHBORHOODS ====================

    private void buildMapleCreekSuburb() {
        // Staggered curved residential lanes West of Downtown (separated by greenbelt x=306..326)
        paintPolylineRoad(new int[][]{{148, 366}, {218, 362}, {288, 374}}, 1, TileType.ROAD, false, true);
        paintPolylineRoad(new int[][]{{156, 474}, {234, 480}, {290, 462}}, 1, TileType.ROAD, false, true);
        paintPolylineRoad(new int[][]{{172, 366}, {168, 424}, {178, 476}}, 1, TileType.ROAD, false, true);
        paintPolylineRoad(new int[][]{{248, 364}, {252, 420}, {244, 480}}, 1, TileType.ROAD, false, true);

        int[][] houseLots = {
                {134, 344, 12, 11}, {154, 342, 12, 11}, {184, 340, 12, 11}, {210, 342, 12, 11},
                {236, 340, 12, 11}, {264, 346, 12, 11}, {286, 350, 12, 11},
                {136, 382, 12, 11}, {186, 380, 12, 11}, {214, 382, 12, 11}, {266, 386, 12, 11},
                {140, 444, 12, 11}, {188, 442, 12, 11}, {216, 446, 12, 11}, {264, 434, 12, 11},
                {146, 488, 12, 11}, {182, 490, 12, 11}, {220, 492, 12, 11}, {262, 482, 12, 11}
        };
        placeNeighborhoodHouses(houseLots, 42);
    }

    private void buildOakridgeHeights() {
        // Northeast hillside residential pocket along angled lanes off Route 14
        paintPolylineRoad(new int[][]{{474, 212}, {552, 198}, {622, 224}}, 1, TileType.ROAD, false, true);
        paintPolylineRoad(new int[][]{{466, 276}, {544, 268}, {620, 286}}, 1, TileType.ROAD, false, true);
        paintPolylineRoad(new int[][]{{508, 180}, {516, 274}, {524, 354}}, 1, TileType.ROAD, false, true);
        paintPolylineRoad(new int[][]{{590, 206}, {584, 280}, {590, 348}}, 1, TileType.ROAD, false, true);

        int[][] houseLots = {
                {456, 182, 12, 11}, {484, 180, 12, 11}, {528, 174, 12, 11}, {562, 174, 12, 11}, {602, 188, 12, 11},
                {460, 230, 12, 11}, {488, 232, 12, 11}, {532, 226, 12, 11}, {560, 228, 12, 11}, {604, 240, 12, 11},
                {462, 290, 12, 11}, {490, 294, 12, 11}, {534, 290, 12, 11}, {562, 292, 12, 11}, {608, 298, 12, 11}
        };
        placeNeighborhoodHouses(houseLots, 36);
    }

    private void buildSouthbendVillage() {
        // Quiet Southern neighborhood down Mill Creek Rd, separated from Downtown by green space
        paintPolylineRoad(new int[][]{{360, 548}, {438, 554}, {524, 542}}, 1, TileType.ROAD, false, true);
        paintPolylineRoad(new int[][]{{364, 622}, {452, 628}, {520, 614}}, 1, TileType.ROAD, false, true);
        paintPolylineRoad(new int[][]{{376, 548}, {378, 622}}, 1, TileType.ROAD, false, true);
        paintPolylineRoad(new int[][]{{506, 544}, {508, 616}}, 1, TileType.ROAD, false, true);

        int[][] houseLots = {
                {354, 520, 12, 11}, {388, 522, 12, 11}, {454, 522, 12, 11}, {494, 516, 12, 11},
                {352, 570, 12, 11}, {396, 574, 12, 11}, {460, 572, 12, 11}, {518, 566, 12, 11},
                {360, 636, 12, 11}, {404, 640, 12, 11}, {474, 640, 12, 11}, {516, 632, 12, 11}
        };
        placeNeighborhoodHouses(houseLots, 30);
    }

    private void placeNeighborhoodHouses(int[][] lots, int streetZombieCount) {
        int minX = WIDTH, maxX = 0, minY = HEIGHT, maxY = 0;
        for (int[] lot : lots) {
            minX = Math.min(minX, lot[0]);
            maxX = Math.max(maxX, lot[0] + lot[2]);
            minY = Math.min(minY, lot[1]);
            maxY = Math.max(maxY, lot[1] + lot[3]);
            // Slight jitter so houses don't sit on rigid lines
            int jx = lot[0] + mapRng.nextInt(5) - 2;
            int jy = lot[1] + mapRng.nextInt(5) - 2;
            tryBuildUniqueBuilding(jx, jy, lot[2], lot[3], ZoneType.RESIDENTIAL, false, false);
        }

        // Moderate zombie density scattered through the neighborhood streets & yards
        for (int i = 0; i < streetZombieCount; i++) {
            int zx = MathUtils.clamp(minX + mapRng.nextInt(Math.max(1, maxX - minX)), 10, WIDTH - 10);
            int zy = MathUtils.clamp(minY + mapRng.nextInt(Math.max(1, maxY - minY)), 10, HEIGHT - 10);
            if (buildingIds[zx][zy] == 0) {
                zombieSpawns.add(new Vector2(zx + 0.5f, zy + 0.5f));
            }
        }
    }

    // ==================== COUNTRYSIDE FARMLAND, BARNS & FARMHOUSES ====================

    private void buildCountrysideFarmsAndFields() {
        // Irregular farmland crop fields scattered organically across the countryside
        int[][] farmFields = {
                {28, 36, 58, 42}, {108, 44, 48, 38}, {214, 34, 64, 44}, {310, 42, 54, 48},
                {420, 26, 62, 44}, {550, 28, 72, 40}, {654, 36, 66, 52},
                {24, 196, 54, 46}, {116, 202, 58, 52}, {216, 250, 62, 48},
                {22, 312, 44, 56}, {26, 486, 56, 64}, {118, 548, 54, 44}, {218, 564, 66, 52},
                {648, 376, 62, 54}, {664, 468, 56, 62}, {588, 568, 52, 48}, {240, 680, 64, 46}
        };

        for (int[] f : farmFields) {
            paintOrganicField(f[0], f[1], f[2], f[3]);
            // Partial rustic wooden fence along north edge of some fields
            if (mapRng.nextFloat() < 0.65f) {
                int fy = MathUtils.clamp(f[1], 4, HEIGHT - 4);
                for (int fx = f[0] + 2; fx < f[0] + f[2] - 2; fx++) {
                    if (fx % 12 < 10 && tiles[fx][fy] == TileType.FARMLAND) {
                        addWall(fx, fy, WallSegment.Orientation.NORTH, WallSegment.Kind.SOLID, WallSegment.Style.FENCE, 0);
                    }
                }
            }
        }

        // Isolated Farmsteads (Farmhouse + nearby Red Barn) tucked along country dirt roads
        int[][] farmsteads = {
                {88, 98}, {238, 108}, {346, 114}, {496, 110}, {634, 120},
                {46, 258}, {176, 268}, {284, 214},
                {48, 564}, {174, 624}, {290, 636},
                {608, 434}, {630, 526}, {566, 648}, {688, 630}
        };

        for (int[] fs : farmsteads) {
            tryBuildUniqueBuilding(fs[0], fs[1], 11, 10, ZoneType.COUNTRY, false, false);
            // Companion red barn offset naturally nearby
            int bx = fs[0] + (mapRng.nextBoolean() ? 16 : -16);
            int by = fs[1] + (mapRng.nextBoolean() ? 10 : -12);
            tryBuildUniqueBuilding(bx, by, 12, 10, ZoneType.COUNTRY, false, true);
        }

        // Isolated woodland cabins tucked in quiet forest clearings
        int[][] cabins = {{54, 410}, {326, 280}, {692, 206}, {122, 704}, {692, 702}, {388, 708}};
        for (int[] c : cabins) {
            tryBuildUniqueBuilding(c[0], c[1], 9, 8, ZoneType.COUNTRY, false, false);
        }

        // Very low countryside zombie density (~30 stray zombies across the entire rural expanse)
        for (int i = 0; i < 32; i++) {
            int zx = 24 + mapRng.nextInt(WIDTH - 48);
            int zy = 24 + mapRng.nextInt(HEIGHT - 48);
            if (getZoneAt(zx, zy) == ZoneType.COUNTRY && buildingIds[zx][zy] == 0) {
                zombieSpawns.add(new Vector2(zx + 0.5f, zy + 0.5f));
            }
        }
    }

    private void paintOrganicField(int x0, int y0, int w, int h) {
        int cx = x0 + w / 2;
        int cy = y0 + h / 2;
        for (int x = Math.max(4, x0); x < Math.min(WIDTH - 4, x0 + w); x++) {
            for (int y = Math.max(4, y0); y < Math.min(HEIGHT - 4, y0 + h); y++) {
                if (isRoadTile(tiles[x][y]) || buildingIds[x][y] != 0) continue;
                // Slightly rounded/organic field edges using noise
                float nx = (x - cx) / (w * 0.52f);
                float ny = (y - cy) / (h * 0.52f);
                float edge = Math.max(Math.abs(nx), Math.abs(ny)) + (fbm(x * 0.06f, y * 0.06f) - 0.5f) * 0.16f;
                if (edge < 0.96f) {
                    tiles[x][y] = TileType.FARMLAND;
                }
            }
        }
    }

    private void populateOrganicForests() {
        // Place natural wooded groves wherever multi-octave noise is high and tiles are open grass
        for (int x = 6; x < WIDTH - 6; x += 3) {
            for (int y = 6; y < HEIGHT - 6; y += 3) {
                if (buildingIds[x][y] != 0) continue;
                TileType t = tiles[x][y];
                if (t != TileType.GRASS && t != TileType.GRASS_TALL) continue;

                float forestNoise = fbm(x * 0.018f + 11.3f, y * 0.018f + 5.7f);
                ZoneType z = getZoneAt(x, y);
                float threshold = (z == ZoneType.COUNTRY) ? 0.54f
                        : (z == ZoneType.RESIDENTIAL) ? 0.66f : 0.74f;
                if (forestNoise > threshold && mapRng.nextFloat() < 0.42f) {
                    float px = x + mapRng.nextFloat() * 2.2f;
                    float py = y + mapRng.nextFloat() * 2.2f;
                    int tx = MathUtils.clamp((int) px, 2, WIDTH - 3);
                    int ty = MathUtils.clamp((int) py, 2, HEIGHT - 3);
                    if (buildingIds[tx][ty] == 0 && (tiles[tx][ty] == TileType.GRASS || tiles[tx][ty] == TileType.GRASS_TALL)) {
                        boolean isTree = mapRng.nextFloat() < 0.72f;
                        addProp(new Prop(isTree ? Prop.Type.TREE : Prop.Type.BUSH, px, py, 0.34f, isTree, false, 0));
                    }
                }
            }
        }
    }

    // ==================== POLYLINE ROAD & NOISE HELPERS ====================

    private void paintPolylineRoad(int[][] pts, int halfWidth, TileType roadTile,
                                   boolean centerLine, boolean withSidewalks) {
        for (int i = 0; i < pts.length - 1; i++) {
            int x0 = pts[i][0], y0 = pts[i][1];
            int x1 = pts[i + 1][0], y1 = pts[i + 1][1];
            int dx = x1 - x0;
            int dy = y1 - y0;
            int steps = Math.max(Math.abs(dx), Math.abs(dy));
            if (steps == 0) continue;
            boolean mostlyHoriz = Math.abs(dx) >= Math.abs(dy);

            for (int s = 0; s <= steps; s++) {
                float t = s / (float) steps;
                int cx = Math.round(x0 + dx * t);
                int cy = Math.round(y0 + dy * t);

                int outer = withSidewalks ? (halfWidth + 1) : halfWidth;
                for (int ox = -outer; ox <= outer; ox++) {
                    for (int oy = -outer; oy <= outer; oy++) {
                        int tx = cx + ox;
                        int ty = cy + oy;
                        if (tx < 0 || ty < 0 || tx >= WIDTH || ty >= HEIGHT) continue;
                        if (buildingIds[tx][ty] != 0) continue;

                        boolean isEdge = Math.abs(ox) > halfWidth || Math.abs(oy) > halfWidth;
                        if (isEdge) {
                            if (!isRoadTile(tiles[tx][ty])) {
                                tiles[tx][ty] = TileType.SIDEWALK;
                            }
                        } else {
                            boolean isCenter = centerLine && (ox == 0 && oy == 0) && (s % 4 != 0);
                            if (isCenter) {
                                tiles[tx][ty] = mostlyHoriz ? TileType.ROAD_LINE_X : TileType.ROAD_LINE_Y;
                            } else if (tiles[tx][ty] != TileType.ROAD_LINE_X && tiles[tx][ty] != TileType.ROAD_LINE_Y) {
                                tiles[tx][ty] = roadTile;
                            }
                        }
                    }
                }
            }
        }
    }

    private boolean isRoadTile(TileType t) {
        return t == TileType.ROAD || t == TileType.ROAD_LINE_X || t == TileType.ROAD_LINE_Y
                || t == TileType.HIGHWAY || t == TileType.DIRT_ROAD;
    }

    private void fillRectIfNotRoad(int x1, int y1, int x2, int y2, TileType type) {
        for (int x = Math.max(0, x1); x <= Math.min(WIDTH - 1, x2); x++) {
            for (int y = Math.max(0, y1); y <= Math.min(HEIGHT - 1, y2); y++) {
                if (!isRoadTile(tiles[x][y]) && buildingIds[x][y] == 0) {
                    tiles[x][y] = type;
                }
            }
        }
    }

    private float hash2D(int x, int y) {
        int n = x * 374761393 + y * 668265263 + 1442695041;
        n = (n ^ (n >> 13)) * 1274126177;
        return ((n ^ (n >> 16)) & 0x7fffffff) / (float) 0x7fffffff;
    }

    private float valueNoise(float x, float y) {
        int ix = MathUtils.floor(x);
        int iy = MathUtils.floor(y);
        float fx = x - ix;
        float fy = y - iy;
        fx = fx * fx * (3f - 2f * fx);
        fy = fy * fy * (3f - 2f * fy);
        float a = hash2D(ix, iy);
        float b = hash2D(ix + 1, iy);
        float c = hash2D(ix, iy + 1);
        float d = hash2D(ix + 1, iy + 1);
        return MathUtils.lerp(MathUtils.lerp(a, b, fx), MathUtils.lerp(c, d, fx), fy);
    }

    private float fbm(float x, float y) {
        return valueNoise(x, y) * 0.65f + valueNoise(x * 2.1f, y * 2.1f) * 0.35f;
    }

    // ==================== UNIQUE BUILDING GENERATOR (1 & 2 STORIES) ====================

    private void tryBuildUniqueBuilding(int lotX, int lotY, int maxW, int maxH,
                                        ZoneType zone, boolean isCommercial, boolean isBarn) {
        if (nextBuildingId >= MAX_BUILDINGS) return;
        if (lotX < 6 || lotY < 6 || lotX + maxW >= WIDTH - 6 || lotY + maxH >= HEIGHT - 6) return;

        int minW = isCommercial ? Math.min(maxW, 10) : 7;
        int minH = isCommercial ? Math.min(maxH, 9) : 7;

        int bw = minW + mapRng.nextInt(Math.max(1, maxW - minW + 1));
        int bh = minH + mapRng.nextInt(Math.max(1, maxH - minH + 1));
        int ox = MathUtils.clamp(lotX + mapRng.nextInt(Math.max(1, maxW - bw + 1)), 5, WIDTH - bw - 5);
        int oy = MathUtils.clamp(lotY + mapRng.nextInt(Math.max(1, maxH - bh + 1)), 5, HEIGHT - bh - 5);

        // Verify footprint + 1-tile clearance doesn't overlap roads or existing buildings
        for (int x = ox - 1; x <= ox + bw; x++) {
            for (int y = oy - 1; y <= oy + bh; y++) {
                if (buildingIds[x][y] != 0 || isRoadTile(tiles[x][y])) {
                    return;
                }
            }
        }

        int bId = nextBuildingId++;
        buildingZone[bId] = zone;

        int stories = 1;
        if (!isBarn) {
            float twoStoryChance = isCommercial ? 0.50f : (zone == ZoneType.RESIDENTIAL ? 0.32f : 0.16f);
            if (mapRng.nextFloat() < twoStoryChance) stories = 2;
        }
        buildingStories[bId] = stories;

        int storeKind = mapRng.nextInt(3);
        int shape, cutW, cutH, splitMode, splitX, splitY;
        WallSegment.Style wallStyle;
        TileType mainFloor, room2Floor;
        int roofStyle;
        boolean[][] mask;
        String sig;

        int attempts = 0;
        do {
            attempts++;
            shape = isBarn ? 0 : mapRng.nextInt(6);
            cutW = 2 + mapRng.nextInt(Math.max(1, bw - 5));
            cutH = 2 + mapRng.nextInt(Math.max(1, bh - 5));
            mask = buildFootprintMask(bw, bh, shape, cutW, cutH);

            splitMode = isBarn ? 0 : (1 + mapRng.nextInt(3));
            splitX = 3 + mapRng.nextInt(Math.max(1, bw - 5));
            splitY = 3 + mapRng.nextInt(Math.max(1, bh - 5));

            if (isBarn) {
                wallStyle = WallSegment.Style.BRICK;
                mainFloor = TileType.BARN_FLOOR;
                room2Floor = TileType.BARN_FLOOR;
                roofStyle = 1;
            } else if (isCommercial) {
                wallStyle = (storeKind == 1 && mapRng.nextBoolean()) ? WallSegment.Style.BRICK : WallSegment.Style.STOREFRONT;
                mainFloor = TileType.TILE_FLOOR;
                room2Floor = TileType.WOOD_FLOOR;
                roofStyle = 2;
            } else if (zone == ZoneType.COUNTRY) {
                wallStyle = WallSegment.Style.WOOD_SIDING;
                mainFloor = TileType.WOOD_FLOOR;
                room2Floor = TileType.CARPET_FLOOR;
                roofStyle = mapRng.nextInt(2);
            } else {
                wallStyle = mapRng.nextBoolean() ? WallSegment.Style.WOOD_SIDING : WallSegment.Style.BRICK;
                mainFloor = mapRng.nextBoolean() ? TileType.WOOD_FLOOR : TileType.CARPET_FLOOR;
                room2Floor = (mainFloor == TileType.WOOD_FLOOR) ? TileType.CARPET_FLOOR : TileType.WOOD_FLOOR;
                roofStyle = mapRng.nextInt(2);
            }

            sig = zone.ordinal() + ":" + stories + ":" + (isBarn ? "B" : isCommercial ? ("C" + storeKind) : "H")
                    + ":" + maskSignature(mask) + ":" + splitMode + ":" + splitX + ":" + splitY
                    + ":" + wallStyle.ordinal() + ":" + mainFloor.ordinal() + ":" + roofStyle;
        } while (usedBuildingSignatures.contains(sig) && attempts < 40);
        usedBuildingSignatures.add(sig);

        buildingRoofStyle[bId] = roofStyle;

        List<int[]> insideTiles = new ArrayList<>();
        for (int lx = 0; lx < bw; lx++) {
            for (int ly = 0; ly < bh; ly++) {
                if (!mask[lx][ly]) continue;
                int wx = ox + lx;
                int wy = oy + ly;
                buildingIds[wx][wy] = (short) bId;
                if (isBarn) {
                    tiles[wx][wy] = TileType.BARN_FLOOR;
                } else if (!isCommercial && lx < splitX && ly < splitY) {
                    tiles[wx][wy] = TileType.TILE_FLOOR;
                } else if ((splitMode != 2 && lx >= splitX) || (splitMode == 2 && ly >= splitY)) {
                    tiles[wx][wy] = room2Floor;
                } else {
                    tiles[wx][wy] = mainFloor;
                }
                insideTiles.add(new int[]{wx, wy, lx, ly});
            }
        }

        Set<Long> doorAdjacent = new HashSet<>();
        int doorCount = isCommercial ? (2 + mapRng.nextInt(2)) : (1 + mapRng.nextInt(2));
        int winCount = isBarn ? 2 : isCommercial ? (6 + mapRng.nextInt(6)) : (4 + mapRng.nextInt(4));
        buildExteriorWallsFromMask(ox, oy, bw, bh, mask, bId, wallStyle, doorCount, winCount, doorAdjacent);

        if (splitMode > 0) {
            buildInteriorPartitions(ox, oy, bw, bh, mask, bId, splitMode, splitX, splitY, doorAdjacent);
        }

        LootProfile profile;
        String shelfName;
        if (isBarn) {
            profile = LootProfile.BARN;
            shelfName = "Barn Shelf";
        } else if (isCommercial) {
            profile = (storeKind == 0) ? LootProfile.GROCERY
                    : (storeKind == 1) ? LootProfile.CLINIC
                    : LootProfile.HARDWARE;
            shelfName = (storeKind == 0) ? "Grocery Shelf"
                    : (storeKind == 1) ? "Medical Shelf"
                    : "Hardware Shelf";
        } else {
            profile = LootProfile.HOUSE_SUPPLY;
            shelfName = "House Cabinet";
        }

        placeUniqueInteriorFurniture(insideTiles, doorAdjacent, bId, zone, !isCommercial && !isBarn, isBarn, profile, shelfName);

        if (!isCommercial && !isBarn) {
            int[] spawnTile = pickSafeTile(insideTiles, doorAdjacent);
            if (spawnTile != null) {
                residentialSpawns.add(new Vector2(spawnTile[0] + 0.5f, spawnTile[1] + 0.5f));
            }
        }

        float indoorZombieChance = (zone == ZoneType.COMMERCIAL) ? 0.72f
                : (zone == ZoneType.RESIDENTIAL) ? 0.30f
                : 0.08f;
        if (mapRng.nextFloat() < indoorZombieChance && !insideTiles.isEmpty()) {
            int[] zt = insideTiles.get(mapRng.nextInt(insideTiles.size()));
            zombieSpawns.add(new Vector2(zt[0] + 0.5f, zt[1] + 0.5f));
        }
    }

    private boolean[][] buildFootprintMask(int bw, int bh, int shape, int cutW, int cutH) {
        boolean[][] mask = new boolean[bw][bh];
        for (int x = 0; x < bw; x++) for (int y = 0; y < bh; y++) mask[x][y] = true;
        switch (shape) {
            case 1:
                for (int x = 0; x < cutW; x++) for (int y = 0; y < cutH; y++) mask[x][y] = false;
                break;
            case 2:
                for (int x = bw - cutW; x < bw; x++) for (int y = 0; y < cutH; y++) mask[x][y] = false;
                break;
            case 3:
                for (int x = 0; x < cutW; x++) for (int y = bh - cutH; y < bh; y++) mask[x][y] = false;
                break;
            case 4:
                for (int x = bw - cutW; x < bw; x++) for (int y = bh - cutH; y < bh; y++) mask[x][y] = false;
                break;
            case 5:
                int sw = Math.max(2, cutW / 2);
                int sh = Math.max(2, cutH / 2);
                for (int x = 0; x < sw; x++) for (int y = 0; y < sh; y++) mask[x][y] = false;
                for (int x = bw - sw; x < bw; x++) for (int y = bh - sh; y < bh; y++) mask[x][y] = false;
                break;
            default:
                break;
        }
        return mask;
    }

    private String maskSignature(boolean[][] mask) {
        StringBuilder sb = new StringBuilder();
        sb.append(mask.length).append('x').append(mask[0].length).append(':');
        for (int x = 0; x < mask.length; x++) {
            int bits = 0;
            for (int y = 0; y < mask[0].length; y++) {
                if (mask[x][y]) bits |= (1 << y);
            }
            sb.append(Integer.toHexString(bits)).append(',');
        }
        return sb.toString();
    }

    private boolean isInsideMask(boolean[][] mask, int lx, int ly) {
        return lx >= 0 && ly >= 0 && lx < mask.length && ly < mask[0].length && mask[lx][ly];
    }

    private void buildExteriorWallsFromMask(int ox, int oy, int bw, int bh, boolean[][] mask,
                                            int bId, WallSegment.Style style, int targetDoors, int targetWindows,
                                            Set<Long> doorAdjacent) {
        List<int[]> edges = new ArrayList<>();
        for (int lx = 0; lx < bw; lx++) {
            for (int ly = 0; ly <= bh; ly++) {
                if (isInsideMask(mask, lx, ly - 1) != isInsideMask(mask, lx, ly)) {
                    edges.add(new int[]{ox + lx, oy + ly, 0});
                }
            }
        }
        for (int lx = 0; lx <= bw; lx++) {
            for (int ly = 0; ly < bh; ly++) {
                if (isInsideMask(mask, lx - 1, ly) != isInsideMask(mask, lx, ly)) {
                    edges.add(new int[]{ox + lx, oy + ly, 1});
                }
            }
        }

        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < edges.size(); i++) order.add(i);
        for (int i = order.size() - 1; i > 0; i--) {
            int j = mapRng.nextInt(i + 1);
            int tmp = order.get(i);
            order.set(i, order.get(j));
            order.set(j, tmp);
        }

        WallSegment.Kind[] kinds = new WallSegment.Kind[edges.size()];
        for (int i = 0; i < kinds.length; i++) kinds[i] = WallSegment.Kind.SOLID;

        int doorsPlaced = 0;
        for (int idx : order) {
            if (doorsPlaced >= targetDoors) break;
            int[] e = edges.get(idx);
            kinds[idx] = WallSegment.Kind.DOOR;
            markDoorAdjacency(e[0], e[1], e[2], doorAdjacent);
            doorsPlaced++;
        }

        int windowsPlaced = 0;
        for (int idx : order) {
            if (windowsPlaced >= targetWindows) break;
            if (kinds[idx] != WallSegment.Kind.SOLID) continue;
            kinds[idx] = WallSegment.Kind.WINDOW;
            windowsPlaced++;
        }

        for (int i = 0; i < edges.size(); i++) {
            int[] e = edges.get(i);
            WallSegment.Orientation o = (e[2] == 0) ? WallSegment.Orientation.NORTH : WallSegment.Orientation.WEST;
            addWall(e[0], e[1], o, kinds[i], style, bId);
        }
    }

    private void buildInteriorPartitions(int ox, int oy, int bw, int bh, boolean[][] mask,
                                         int bId, int splitMode, int splitX, int splitY, Set<Long> doorAdjacent) {
        if (splitMode == 1 || splitMode == 3) {
            List<Integer> ys = new ArrayList<>();
            for (int ly = 0; ly < bh; ly++) {
                if (isInsideMask(mask, splitX - 1, ly) && isInsideMask(mask, splitX, ly)) ys.add(ly);
            }
            if (ys.size() >= 2) {
                int doorLy = ys.get(mapRng.nextInt(ys.size()));
                for (int ly : ys) {
                    WallSegment.Kind k = (ly == doorLy) ? WallSegment.Kind.DOOR : WallSegment.Kind.SOLID;
                    addWall(ox + splitX, oy + ly, WallSegment.Orientation.WEST, k, WallSegment.Style.INTERIOR, bId);
                    if (k == WallSegment.Kind.DOOR) markDoorAdjacency(ox + splitX, oy + ly, 1, doorAdjacent);
                }
            }
        }
        if (splitMode == 2 || splitMode == 3) {
            List<Integer> xs = new ArrayList<>();
            for (int lx = 0; lx < bw; lx++) {
                if (isInsideMask(mask, lx, splitY - 1) && isInsideMask(mask, lx, splitY)) xs.add(lx);
            }
            if (xs.size() >= 2) {
                int doorLx = xs.get(mapRng.nextInt(xs.size()));
                for (int lx : xs) {
                    WallSegment.Kind k = (lx == doorLx) ? WallSegment.Kind.DOOR : WallSegment.Kind.SOLID;
                    addWall(ox + lx, oy + splitY, WallSegment.Orientation.NORTH, k, WallSegment.Style.INTERIOR, bId);
                    if (k == WallSegment.Kind.DOOR) markDoorAdjacency(ox + lx, oy + splitY, 0, doorAdjacent);
                }
            }
        }
    }

    private void markDoorAdjacency(int wx, int wy, int orient, Set<Long> doorAdjacent) {
        doorAdjacent.add(tileKey(wx, wy));
        if (orient == 0) doorAdjacent.add(tileKey(wx, wy - 1));
        else doorAdjacent.add(tileKey(wx - 1, wy));
    }

    private long tileKey(int x, int y) {
        return (((long) x) << 16) | (y & 0xFFFFL);
    }

    private void placeUniqueInteriorFurniture(List<int[]> insideTiles, Set<Long> blocked, int bId,
                                              ZoneType zone, boolean isHouse, boolean isBarn,
                                              LootProfile primaryProfile, String shelfName) {
        List<int[]> candidates = new ArrayList<>();
        for (int[] t : insideTiles) {
            if (!blocked.contains(tileKey(t[0], t[1]))) candidates.add(t);
        }
        for (int i = candidates.size() - 1; i > 0; i--) {
            int j = mapRng.nextInt(i + 1);
            int[] tmp = candidates.get(i);
            candidates.set(i, candidates.get(j));
            candidates.set(j, tmp);
        }

        int cursor = 0;
        if (!isBarn && cursor < candidates.size()) {
            int[] t = candidates.get(cursor++);
            addProp(new Prop(Prop.Type.SINK, t[0] + 0.5f, t[1] + 0.5f, 0.38f, true, false, bId));
            blocked.add(tileKey(t[0], t[1]));
        }

        int count = isBarn ? (3 + mapRng.nextInt(3))
                : isHouse ? (4 + mapRng.nextInt(3))
                : (7 + mapRng.nextInt(5));

        for (int k = 0; k < count && cursor < candidates.size(); k++) {
            int[] t = candidates.get(cursor++);
            boolean tooClose = false;
            int pcx = chunkX(t[0] + 0.5f);
            int pcy = chunkY(t[1] + 0.5f);
            for (Prop existing : propChunks[pcx][pcy]) {
                float dx = existing.x - (t[0] + 0.5f);
                float dy = existing.y - (t[1] + 0.5f);
                if (dx * dx + dy * dy < 1.55f * 1.55f) {
                    tooClose = true;
                    break;
                }
            }
            if (tooClose) continue;

            if (isBarn) {
                addLootProp(Prop.Type.CRATE, "Farm Crate", t[0] + 0.5f, t[1] + 0.5f, 0.38f, bId, zone, LootProfile.BARN);
            } else if (isHouse) {
                int r = k % 5;
                if (r == 0) addLootProp(Prop.Type.COUNTER, "Kitchen Counter", t[0] + 0.5f, t[1] + 0.5f, 0.40f, bId, zone, LootProfile.KITCHEN);
                else if (r == 1) addLootProp(Prop.Type.TABLE, "Dining Table", t[0] + 0.5f, t[1] + 0.5f, 0.42f, bId, zone, LootProfile.KITCHEN);
                else if (r == 2) addLootProp(Prop.Type.SHELF, shelfName, t[0] + 0.5f, t[1] + 0.5f, 0.38f, bId, zone, LootProfile.HOUSE_SUPPLY);
                else if (r == 3) addProp(new Prop(Prop.Type.COUCH, t[0] + 0.5f, t[1] + 0.5f, 0.44f, true, false, bId));
                else addLootProp(Prop.Type.CRATE, "Storage Box", t[0] + 0.5f, t[1] + 0.5f, 0.38f, bId, zone, LootProfile.HOUSE_SUPPLY);
            } else {
                int r = k % 4;
                if (r == 0) addLootProp(Prop.Type.COUNTER, "Checkout Counter", t[0] + 0.5f, t[1] + 0.5f, 0.42f, bId, zone, primaryProfile);
                else if (r == 1 || r == 2) addLootProp(Prop.Type.SHELF, shelfName, t[0] + 0.5f, t[1] + 0.5f, 0.40f, bId, zone, primaryProfile);
                else addLootProp(Prop.Type.CRATE, "Supply Crate", t[0] + 0.5f, t[1] + 0.5f, 0.38f, bId, zone, LootProfile.HARDWARE);
            }
            blocked.add(tileKey(t[0], t[1]));
        }
    }

    private int[] pickSafeTile(List<int[]> insideTiles, Set<Long> blocked) {
        for (int[] t : insideTiles) {
            if (!blocked.contains(tileKey(t[0], t[1]))) return t;
        }
        return insideTiles.isEmpty() ? null : insideTiles.get(0);
    }

    // ==================== ZONED LOOT TABLES (PER-SAVE LOOT RNG) ====================

    private enum LootProfile { KITCHEN, HOUSE_SUPPLY, BARN, GROCERY, CLINIC, HARDWARE }

    private void addLootProp(Prop.Type type, String containerName, float x, float y, float radius,
                             int bId, ZoneType zone, LootProfile profile) {
        addProp(new Prop(type, x, y, radius, true, false, bId));
        LootContainer c = new LootContainer(nextContainerId++, containerName, x, y);
        populateLoot(c, zone, profile);
        containers.add(c);
        containerChunks[chunkX(x)][chunkY(y)].add(c);
    }

    private void populateLoot(LootContainer c, ZoneType zone, LootProfile profile) {
        int maxCount = (zone == ZoneType.COMMERCIAL) ? 4 : 3;
        int count = lootRng.nextInt(maxCount);
        if (count == 0 && lootRng.nextFloat() < (zone == ZoneType.COMMERCIAL ? 0.72f : 0.52f)) count = 1;
        for (int i = 0; i < count; i++) c.items.add(rollItem(zone, profile));
    }

    private ItemType rollItem(ZoneType zone, LootProfile profile) {
        float topEndChance = (zone == ZoneType.COMMERCIAL) ? 0.36f
                : (zone == ZoneType.RESIDENTIAL) ? 0.14f : 0.03f;
        if (lootRng.nextFloat() < topEndChance) return rollTopEndItem(profile);

        float r = lootRng.nextFloat();
        if (zone == ZoneType.COUNTRY) {
            if (profile == LootProfile.BARN) {
                if (r < 0.25f) return ItemType.DUCT_TAPE;
                if (r < 0.45f) return ItemType.LEAD_PIPE;
                if (r < 0.62f) return ItemType.CANTEEN;
                if (r < 0.80f) return ItemType.CANNED_BEANS;
                return ItemType.BASEBALL_BAT;
            }
            if (r < 0.20f) return ItemType.CANNED_BEANS;
            if (r < 0.36f) return ItemType.CANNED_PEACHES;
            if (r < 0.52f) return ItemType.APPLE;
            if (r < 0.68f) return ItemType.WATER_BOTTLE;
            if (r < 0.78f) return ItemType.CANTEEN;
            if (r < 0.86f) return ItemType.BANDAGE;
            if (r < 0.93f) return ItemType.KITCHEN_KNIFE;
            return ItemType.FRYING_PAN;
        }

        if (zone == ZoneType.RESIDENTIAL) {
            if (profile == LootProfile.KITCHEN) {
                if (r < 0.18f) return ItemType.CANNED_SOUP;
                if (r < 0.34f) return ItemType.CANNED_BEANS;
                if (r < 0.48f) return ItemType.WATER_BOTTLE;
                if (r < 0.60f) return ItemType.CHIPS;
                if (r < 0.72f) return ItemType.GRANOLA_BAR;
                if (r < 0.82f) return ItemType.CHOCOLATE_BAR;
                if (r < 0.91f) return ItemType.KITCHEN_KNIFE;
                return ItemType.FRYING_PAN;
            }
            if (r < 0.20f) return ItemType.BANDAGE;
            if (r < 0.35f) return ItemType.PAINKILLERS;
            if (r < 0.48f) return ItemType.DISINFECTANT;
            if (r < 0.60f) return ItemType.VITAMINS;
            if (r < 0.72f) return ItemType.WATER_BOTTLE;
            if (r < 0.82f) return ItemType.BEEF_JERKY;
            if (r < 0.91f) return ItemType.SCHOOL_BACKPACK;
            return ItemType.BASEBALL_BAT;
        }

        switch (profile) {
            case CLINIC:
                if (r < 0.30f) return ItemType.BANDAGE;
                if (r < 0.54f) return ItemType.DISINFECTANT;
                if (r < 0.76f) return ItemType.PAINKILLERS;
                return ItemType.VITAMINS;
            case HARDWARE:
                if (r < 0.25f) return ItemType.LEAD_PIPE;
                if (r < 0.50f) return ItemType.BASEBALL_BAT;
                if (r < 0.75f) return ItemType.DUCT_TAPE;
                return ItemType.FLASHLIGHT;
            case GROCERY:
            default:
                if (r < 0.20f) return ItemType.BEEF_JERKY;
                if (r < 0.38f) return ItemType.CANNED_PEACHES;
                if (r < 0.56f) return ItemType.SPORTS_DRINK;
                if (r < 0.74f) return ItemType.ENERGY_DRINK;
                if (r < 0.88f) return ItemType.CHOCOLATE_BAR;
                return ItemType.SODA_CAN;
        }
    }

    private ItemType rollTopEndItem(LootProfile profile) {
        float r = lootRng.nextFloat();
        if (profile == LootProfile.CLINIC) {
            return (r < 0.50f) ? ItemType.FIRST_AID_KIT : ItemType.ADRENALINE_SHOT;
        }
        if (profile == LootProfile.HARDWARE) {
            if (r < 0.26f) return ItemType.CROWBAR;
            if (r < 0.52f) return ItemType.FIRE_AXE;
            if (r < 0.76f) return ItemType.MACHETE;
            return ItemType.SLEDGEHAMMER;
        }
        if (r < 0.14f) return ItemType.HIKING_BACKPACK;
        if (r < 0.28f) return ItemType.LEATHER_JACKET;
        if (r < 0.40f) return ItemType.RUNNING_SHOES;
        if (r < 0.52f) return ItemType.FLASHLIGHT;
        if (r < 0.64f) return ItemType.MRE_RATION;
        if (r < 0.76f) return ItemType.FIRST_AID_KIT;
        if (r < 0.86f) return ItemType.CROWBAR;
        if (r < 0.94f) return ItemType.MACHETE;
        return ItemType.FIRE_AXE;
    }

    private void fillRect(int x1, int y1, int x2, int y2, TileType type) {
        for (int x = Math.max(0, x1); x <= Math.min(WIDTH - 1, x2); x++) {
            for (int y = Math.max(0, y1); y <= Math.min(HEIGHT - 1, y2); y++) {
                tiles[x][y] = type;
            }
        }
    }

    private void addWall(int tx, int ty, WallSegment.Orientation orientation,
                         WallSegment.Kind kind, WallSegment.Style style, int buildingId) {
        WallSegment w = new WallSegment(tx, ty, orientation, kind, style, buildingId);
        walls.add(w);
        wallChunks[chunkX(w.midX())][chunkY(w.midY())].add(w);
    }

    private void addProp(Prop p) {
        props.add(p);
        propChunks[chunkX(p.x)][chunkY(p.y)].add(p);
    }

    public int chunkX(float wx) {
        return MathUtils.clamp((int) (wx / CHUNK_SIZE), 0, CHUNKS_X - 1);
    }

    public int chunkY(float wy) {
        return MathUtils.clamp((int) (wy / CHUNK_SIZE), 0, CHUNKS_Y - 1);
    }

    public Vector2 pickRandomSpawn(Random spawnRng) {
        if (residentialSpawns.isEmpty()) return new Vector2(220.5f, 412.5f);
        return new Vector2(residentialSpawns.get(spawnRng.nextInt(residentialSpawns.size())));
    }

    public int getBuildingIdAt(float wx, float wy) {
        int tx = MathUtils.floor(wx);
        int ty = MathUtils.floor(wy);
        if (tx < 0 || ty < 0 || tx >= WIDTH || ty >= HEIGHT) return 0;
        return buildingIds[tx][ty];
    }

    public void updateWallCutaways(float playerX, float playerY, float playerFacingAngle, float dt) {
        int playerBuilding = getBuildingIdAt(playerX, playerY);
        float playerDepth = playerX + playerY;

        int pcx = chunkX(playerX);
        int pcy = chunkY(playerY);

        peekedBuildingId = 0;
        float windowPeekDist2 = 1.65f * 1.65f;
        float bestOutsideDist2 = windowPeekDist2;

        for (int cx = Math.max(0, pcx - 1); cx <= Math.min(CHUNKS_X - 1, pcx + 1); cx++) {
            for (int cy = Math.max(0, pcy - 1); cy <= Math.min(CHUNKS_Y - 1, pcy + 1); cy++) {
                List<WallSegment> bucket = wallChunks[cx][cy];
                for (int i = 0; i < bucket.size(); i++) {
                    WallSegment wall = bucket.get(i);
                    wall.peekedFromInside = false;
                    if (wall.kind != WallSegment.Kind.WINDOW || wall.buildingId == 0) continue;

                    float dx = wall.midX() - playerX;
                    float dy = wall.midY() - playerY;
                    float dist2 = dx * dx + dy * dy;
                    if (dist2 < windowPeekDist2) {
                        float angleToWindow = MathUtils.atan2(dy, dx);
                        float diff = Math.abs(com.sixmonthslater.math.IsoMath.angleDiff(playerFacingAngle, angleToWindow));
                        if (diff <= 100f * MathUtils.degreesToRadians) {
                            if (wall.buildingId == playerBuilding) {
                                wall.peekedFromInside = true;
                            } else if (dist2 < bestOutsideDist2) {
                                bestOutsideDist2 = dist2;
                                peekedBuildingId = wall.buildingId;
                            }
                        }
                    }
                }
            }
        }

        for (WallSegment w : fadedWalls) w.targetAlpha = 1.0f;

        for (int cx = Math.max(0, pcx - 1); cx <= Math.min(CHUNKS_X - 1, pcx + 1); cx++) {
            for (int cy = Math.max(0, pcy - 1); cy <= Math.min(CHUNKS_Y - 1, pcy + 1); cy++) {
                List<WallSegment> bucket = wallChunks[cx][cy];
                for (int i = 0; i < bucket.size(); i++) {
                    WallSegment wall = bucket.get(i);
                    if (wall.style == WallSegment.Style.FENCE) continue;

                    boolean fade = false;
                    float wDepth = wall.depthKey();

                    if (playerBuilding != 0 && wall.buildingId == playerBuilding && wDepth > playerDepth - 0.45f) {
                        fade = true;
                    }
                    if (!fade && peekedBuildingId != 0 && wall.buildingId == peekedBuildingId && isFrontExteriorWall(wall)) {
                        fade = true;
                    }
                    if (!fade && wDepth > playerDepth - 0.1f) {
                        float dx = wall.midX() - playerX;
                        float dy = wall.midY() - playerY;
                        float dist2 = dx * dx + dy * dy;
                        if (dist2 < 10.5f && dx > -0.65f && dy > -0.65f) fade = true;
                    }

                    if (fade) {
                        wall.targetAlpha = 0.20f;
                        fadedWalls.add(wall);
                    }
                }
            }
        }

        float speed = Math.min(1f, 7.5f * dt);
        Iterator<WallSegment> it = fadedWalls.iterator();
        while (it.hasNext()) {
            WallSegment w = it.next();
            w.currentAlpha += (w.targetAlpha - w.currentAlpha) * speed;
            if (w.targetAlpha >= 0.99f && w.currentAlpha >= 0.99f) {
                w.currentAlpha = 1f;
                it.remove();
            }
        }

        if (playerBuilding > 0 && playerBuilding < buildingRoofAlpha.length) fadedRoofs.add(playerBuilding);
        if (peekedBuildingId > 0 && peekedBuildingId < buildingRoofAlpha.length) fadedRoofs.add(peekedBuildingId);

        float roofSpeed = Math.min(1f, 9.0f * dt);
        Iterator<Integer> rit = fadedRoofs.iterator();
        while (rit.hasNext()) {
            int bId = rit.next();
            float target = (bId == playerBuilding || bId == peekedBuildingId) ? 0f : 1f;
            buildingRoofAlpha[bId] += (target - buildingRoofAlpha[bId]) * roofSpeed;
            if (target >= 0.99f && buildingRoofAlpha[bId] >= 0.99f) {
                buildingRoofAlpha[bId] = 1f;
                rit.remove();
            } else if (target <= 0.01f && buildingRoofAlpha[bId] <= 0.01f) {
                buildingRoofAlpha[bId] = 0f;
            }
        }
    }

    private boolean isFrontExteriorWall(WallSegment wall) {
        if (wall.orientation == WallSegment.Orientation.NORTH) {
            int insideY = wall.tileY - 1;
            int outsideY = wall.tileY;
            boolean inside = insideY >= 0 && insideY < HEIGHT && wall.tileX >= 0 && wall.tileX < WIDTH
                    && buildingIds[wall.tileX][insideY] == wall.buildingId;
            boolean outside = outsideY < 0 || outsideY >= HEIGHT || wall.tileX < 0 || wall.tileX >= WIDTH
                    || buildingIds[wall.tileX][outsideY] != wall.buildingId;
            return inside && outside;
        } else {
            int insideX = wall.tileX - 1;
            int outsideX = wall.tileX;
            boolean inside = insideX >= 0 && insideX < WIDTH && wall.tileY >= 0 && wall.tileY < HEIGHT
                    && buildingIds[insideX][wall.tileY] == wall.buildingId;
            boolean outside = outsideX < 0 || outsideX >= WIDTH || wall.tileY < 0 || wall.tileY >= HEIGHT
                    || buildingIds[outsideX][wall.tileY] != wall.buildingId;
            return inside && outside;
        }
    }

    public void resolveCollision(Vector2 pos, float radius) {
        pos.x = MathUtils.clamp(pos.x, 1.2f, WIDTH - 1.2f);
        pos.y = MathUtils.clamp(pos.y, 1.2f, HEIGHT - 1.2f);

        int pcx = chunkX(pos.x);
        int pcy = chunkY(pos.y);

        for (int iter = 0; iter < 2; iter++) {
            for (int cx = Math.max(0, pcx - 1); cx <= Math.min(CHUNKS_X - 1, pcx + 1); cx++) {
                for (int cy = Math.max(0, pcy - 1); cy <= Math.min(CHUNKS_Y - 1, pcy + 1); cy++) {
                    List<WallSegment> wb = wallChunks[cx][cy];
                    for (int i = 0; i < wb.size(); i++) {
                        WallSegment wall = wb.get(i);
                        if (!wall.blocksMovement()) continue;
                        pushOutOfSegment(pos, radius, wall.startX(), wall.startY(), wall.endX(), wall.endY());
                    }
                    List<Prop> pb = propChunks[cx][cy];
                    for (int i = 0; i < pb.size(); i++) {
                        Prop prop = pb.get(i);
                        if (!prop.blocksMovement) continue;
                        float dx = pos.x - prop.x;
                        float dy = pos.y - prop.y;
                        float minDist = radius + prop.radius;
                        float dist2 = dx * dx + dy * dy;
                        if (dist2 < minDist * minDist && dist2 > 0.00001f) {
                            float dist = (float) Math.sqrt(dist2);
                            float push = minDist - dist;
                            pos.x += (dx / dist) * push;
                            pos.y += (dy / dist) * push;
                        }
                    }
                }
            }
        }
    }

    private void pushOutOfSegment(Vector2 pos, float radius, float ax, float ay, float bx, float by) {
        float abx = bx - ax;
        float aby = by - ay;
        float apx = pos.x - ax;
        float apy = pos.y - ay;
        float abLen2 = abx * abx + aby * aby;
        float t = MathUtils.clamp((apx * abx + apy * aby) / abLen2, 0f, 1f);
        float cx = ax + abx * t;
        float cy = ay + aby * t;
        float dx = pos.x - cx;
        float dy = pos.y - cy;
        float dist2 = dx * dx + dy * dy;
        float wallThick = radius + 0.07f;
        if (dist2 < wallThick * wallThick) {
            if (dist2 < 0.000001f) {
                pos.x += 0.02f;
                pos.y += 0.02f;
            } else {
                float dist = (float) Math.sqrt(dist2);
                float push = wallThick - dist;
                pos.x += (dx / dist) * push;
                pos.y += (dy / dist) * push;
            }
        }
    }

    public float raycastVision(float x0, float y0, float x1, float y1) {
        float closestT = 1.0f;
        float rdx = x1 - x0;
        float rdy = y1 - y0;

        int minCx = chunkX(Math.min(x0, x1) - 1f);
        int maxCx = chunkX(Math.max(x0, x1) + 1f);
        int minCy = chunkY(Math.min(y0, y1) - 1f);
        int maxCy = chunkY(Math.max(y0, y1) + 1f);

        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int cy = minCy; cy <= maxCy; cy++) {
                List<WallSegment> wb = wallChunks[cx][cy];
                for (int i = 0; i < wb.size(); i++) {
                    WallSegment wall = wb.get(i);
                    if (!wall.blocksVision()) continue;
                    float ax = wall.startX();
                    float ay = wall.startY();
                    float sdx = wall.endX() - ax;
                    float sdy = wall.endY() - ay;

                    float denom = rdx * sdy - rdy * sdx;
                    if (Math.abs(denom) < 1e-6f) continue;

                    float qpx = ax - x0;
                    float qpy = ay - y0;
                    float t = (qpx * sdy - qpy * sdx) / denom;
                    if (t < 0f || t >= closestT) continue;

                    float u = (qpx * rdy - qpy * rdx) / denom;
                    if (u >= -0.001f && u <= 1.001f) closestT = t;
                }
            }
        }
        return closestT;
    }

    public boolean hasLineOfSight(float x0, float y0, float x1, float y1) {
        return raycastVision(x0, y0, x1, y1) >= 0.995f;
    }

    public WallSegment findNearestDoor(float px, float py, float maxDist) {
        WallSegment best = null;
        float bestDist2 = maxDist * maxDist;
        int pcx = chunkX(px);
        int pcy = chunkY(py);
        for (int cx = Math.max(0, pcx - 1); cx <= Math.min(CHUNKS_X - 1, pcx + 1); cx++) {
            for (int cy = Math.max(0, pcy - 1); cy <= Math.min(CHUNKS_Y - 1, pcy + 1); cy++) {
                for (WallSegment wall : wallChunks[cx][cy]) {
                    if (wall.kind != WallSegment.Kind.DOOR) continue;
                    float dx = wall.midX() - px;
                    float dy = wall.midY() - py;
                    float d2 = dx * dx + dy * dy;
                    if (d2 < bestDist2) {
                        bestDist2 = d2;
                        best = wall;
                    }
                }
            }
        }
        return best;
    }

    public Prop findNearestSink(float px, float py, float maxDist) {
        Prop best = null;
        float bestDist2 = maxDist * maxDist;
        int pcx = chunkX(px);
        int pcy = chunkY(py);
        for (int cx = Math.max(0, pcx - 1); cx <= Math.min(CHUNKS_X - 1, pcx + 1); cx++) {
            for (int cy = Math.max(0, pcy - 1); cy <= Math.min(CHUNKS_Y - 1, pcy + 1); cy++) {
                for (Prop prop : propChunks[cx][cy]) {
                    if (prop.type != Prop.Type.SINK) continue;
                    float dx = prop.x - px;
                    float dy = prop.y - py;
                    float d2 = dx * dx + dy * dy;
                    if (d2 < bestDist2) {
                        bestDist2 = d2;
                        best = prop;
                    }
                }
            }
        }
        return best;
    }

    public LootContainer findNearestContainer(float px, float py, float maxDist) {
        LootContainer best = null;
        float bestDist2 = maxDist * maxDist;
        int pcx = chunkX(px);
        int pcy = chunkY(py);
        for (int cx = Math.max(0, pcx - 1); cx <= Math.min(CHUNKS_X - 1, pcx + 1); cx++) {
            for (int cy = Math.max(0, pcy - 1); cy <= Math.min(CHUNKS_Y - 1, pcy + 1); cy++) {
                for (LootContainer c : containerChunks[cx][cy]) {
                    float dx = c.x - px;
                    float dy = c.y - py;
                    float d2 = dx * dx + dy * dy;
                    if (d2 < bestDist2) {
                        bestDist2 = d2;
                        best = c;
                    }
                }
            }
        }
        return best;
    }

    public LootContainer findContainerAtIsoPoint(float isoX, float isoY, float approxWx, float approxWy, float maxIsoRadius) {
        LootContainer best = null;
        float bestD2 = maxIsoRadius * maxIsoRadius;
        int pcx = chunkX(approxWx);
        int pcy = chunkY(approxWy);
        for (int cx = Math.max(0, pcx - 1); cx <= Math.min(CHUNKS_X - 1, pcx + 1); cx++) {
            for (int cy = Math.max(0, pcy - 1); cy <= Math.min(CHUNKS_Y - 1, pcy + 1); cy++) {
                for (LootContainer c : containerChunks[cx][cy]) {
                    float cIsoX = com.sixmonthslater.math.IsoMath.worldToIsoX(c.x, c.y);
                    float cIsoY = com.sixmonthslater.math.IsoMath.worldToIsoY(c.x, c.y) + 12f;
                    float dx = isoX - cIsoX;
                    float dy = isoY - cIsoY;
                    float d2 = dx * dx + dy * dy;
                    if (d2 < bestD2) {
                        bestD2 = d2;
                        best = c;
                    }
                }
            }
        }
        return best;
    }

    public void spawnBloodSplatter(float x, float y, float dirAngle, int particleCount) {
        if (bloodDecals.size() > 220) bloodDecals.remove(0);
        float offsetDist = MathUtils.random(0.1f, 0.55f);
        float bx = x + MathUtils.cos(dirAngle) * offsetDist + MathUtils.random(-0.18f, 0.18f);
        float by = y + MathUtils.sin(dirAngle) * offsetDist + MathUtils.random(-0.18f, 0.18f);
        bloodDecals.add(new BloodDecal(bx, by, MathUtils.random(0.65f, 1.25f), MathUtils.random(0f, 360f), MathUtils.random(0, 2)));

        for (int i = 0; i < particleCount; i++) {
            float a = dirAngle + MathUtils.random(-0.75f, 0.75f);
            float spd = MathUtils.random(1.2f, 4.2f);
            particles.add(new HitParticle(
                    x, y, MathUtils.random(0.65f, 1.15f),
                    MathUtils.cos(a) * spd, MathUtils.sin(a) * spd, MathUtils.random(1.2f, 3.4f),
                    MathUtils.random(0.28f, 0.55f), MathUtils.random(2.5f, 5.2f), true));
        }
    }

    public void spawnDustParticles(float x, float y, float dirAngle, int count) {
        for (int i = 0; i < count; i++) {
            float a = dirAngle + MathUtils.random(-0.9f, 0.9f);
            float spd = MathUtils.random(0.8f, 2.5f);
            particles.add(new HitParticle(
                    x, y, MathUtils.random(0.35f, 0.95f),
                    MathUtils.cos(a) * spd, MathUtils.sin(a) * spd, MathUtils.random(0.6f, 2.0f),
                    MathUtils.random(0.20f, 0.40f), MathUtils.random(2.5f, 4.5f), false));
        }
    }

    public void updateEffects(float dt) {
        Iterator<HitParticle> it = particles.iterator();
        while (it.hasNext()) {
            if (!it.next().update(dt)) it.remove();
        }
    }
}
