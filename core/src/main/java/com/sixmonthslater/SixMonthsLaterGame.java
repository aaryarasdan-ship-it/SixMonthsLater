package com.sixmonthslater;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.Vector3;
import com.sixmonthslater.entity.Car;
import com.sixmonthslater.entity.Player;
import com.sixmonthslater.entity.Zombie;
import com.sixmonthslater.items.ItemType;
import com.sixmonthslater.math.IsoMath;
import com.sixmonthslater.render.HudRenderer;
import com.sixmonthslater.render.InventoryHudRenderer;
import com.sixmonthslater.render.MainMenuRenderer;
import com.sixmonthslater.render.PauseMenuRenderer;
import com.sixmonthslater.render.UiStyle;
import com.sixmonthslater.render.VisionSystem;
import com.sixmonthslater.render.WorldMapRenderer;
import com.sixmonthslater.render.WorldRenderer;
import com.sixmonthslater.render.WorldTextures;
import com.sixmonthslater.save.SaveData;
import com.sixmonthslater.save.SaveManager;
import com.sixmonthslater.settings.VideoSettings;
import com.sixmonthslater.world.GameWorld;
import com.sixmonthslater.world.LootContainer;
import com.sixmonthslater.world.Prop;
import com.sixmonthslater.world.WallSegment;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Main game loop for Six Months Later:
 * - Main Menu with persistent Save Slots & random house spawns on a 256x256 town
 * - 2D isometric world + 3D player (multiple 3D weapons) & 3D zombies
 * - Survival loop: hunger, thirst, bleeding, sinks/taps, lootable containers, inventory
 */
public class SixMonthsLaterGame extends ApplicationAdapter {
    private enum ScreenMode {
        MAIN_MENU,
        PLAYING
    }

    private ScreenMode screenMode = ScreenMode.MAIN_MENU;
    private int currentSaveSlot = 1;
    private float currentSpawnX = 128.5f;
    private float currentSpawnY = 128.5f;

    private OrthographicCamera cam2d;
    private OrthographicCamera cam3d;

    private GameWorld world;
    private Player player;
    private List<Zombie> zombies = new ArrayList<>();

    private WorldTextures textures;
    private UiStyle uiStyle;
    private WorldRenderer worldRenderer;
    private VisionSystem visionSystem;
    private HudRenderer hudRenderer;
    private InventoryHudRenderer inventoryHud;
    private WorldMapRenderer worldMap;
    private VideoSettings videoSettings;
    private SaveManager saveManager;
    private MainMenuRenderer mainMenu;
    private PauseMenuRenderer pauseMenu;

    private final Vector2 camCenter = new Vector2();
    private float targetZoom = 0.85f;
    private float currentZoom = 0.85f;
    private float screenShake = 0f;

    private final Vector2 moveWorldDir = new Vector2();
    private final Vector2 mouseWorld = new Vector2();
    private final Vector3 tmpVec3 = new Vector3();
    private final VideoSettings.WindowPositioner windowPositioner;

    public SixMonthsLaterGame() {
        this(null);
    }

    public SixMonthsLaterGame(VideoSettings.WindowPositioner windowPositioner) {
        this.windowPositioner = windowPositioner;
    }

    @Override
    public void create() {
        cam2d = new OrthographicCamera();
        cam3d = new OrthographicCamera();

        textures = new WorldTextures();
        uiStyle = new UiStyle();
        worldRenderer = new WorldRenderer(textures);
        visionSystem = new VisionSystem();
        saveManager = new SaveManager();

        videoSettings = new VideoSettings();
        videoSettings.setWindowPositioner(windowPositioner);
        videoSettings.load();
        videoSettings.applyDisplaySettings();

        hudRenderer = new HudRenderer(textures, uiStyle, videoSettings);
        inventoryHud = new InventoryHudRenderer(uiStyle, videoSettings);
        worldMap = new WorldMapRenderer(textures, uiStyle, videoSettings);

        pauseMenu = new PauseMenuRenderer(textures, uiStyle, videoSettings, new PauseMenuRenderer.MenuCallbacks() {
            @Override
            public void onSaveGame() {
                if (screenMode == ScreenMode.PLAYING && world != null && player != null && player.alive) {
                    saveManager.saveGame(currentSaveSlot, world, player, currentSpawnX, currentSpawnY);
                    player.showToast("Saved to Slot " + currentSaveSlot);
                }
            }

            @Override
            public void onReturnToMainMenu() {
                inventoryHud.closeAll();
                worldMap.close();
                screenMode = ScreenMode.MAIN_MENU;
                mainMenu.showTitle();
            }

            @Override
            public void onUiScaleChanged() {
                resizeUi(Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
            }

            @Override
            public void onQuitGame() {
                if (screenMode == ScreenMode.PLAYING && world != null && player != null && player.alive) {
                    saveManager.saveGame(currentSaveSlot, world, player, currentSpawnX, currentSpawnY);
                }
                Gdx.app.exit();
            }
        });

        mainMenu = new MainMenuRenderer(textures, uiStyle, videoSettings, saveManager, new MainMenuRenderer.Callbacks() {
            @Override
            public void onStartNewSave(int slot) {
                startNewSave(slot);
            }

            @Override
            public void onLoadSave(SaveData data) {
                loadExistingSave(data);
            }

            @Override
            public void onDeleteSave(int slot) {
                saveManager.deleteSlot(slot);
            }

            @Override
            public void onOpenVideoSettings() {
                pauseMenu.openVideoSettingsStandalone();
            }

            @Override
            public void onQuit() {
                Gdx.app.exit();
            }
        });

        Gdx.input.setInputProcessor(new InputAdapter() {
            @Override
            public boolean scrolled(float amountX, float amountY) {
                if (screenMode != ScreenMode.PLAYING || pauseMenu.isOpen()) return true;
                if (worldMap.isOpen()) {
                    return worldMap.handleScroll(amountY);
                }
                if (inventoryHud.isOpen() && inventoryHud.handleScroll(Gdx.input.getX(), Gdx.input.getY(), amountY)) {
                    return true;
                }
                targetZoom = MathUtils.clamp(targetZoom + amountY * 0.08f, 0.48f, 1.55f);
                return true;
            }

            @Override
            public boolean keyDown(int keycode) {
                if (screenMode == ScreenMode.MAIN_MENU) {
                    if (keycode == Input.Keys.ESCAPE) {
                        if (pauseMenu.isOpen()) {
                            pauseMenu.handleEscape();
                        } else {
                            mainMenu.handleEscape();
                        }
                        return true;
                    }
                    return false;
                }

                // PLAYING mode
                if (keycode == Input.Keys.ESCAPE) {
                    if (!pauseMenu.isOpen() && worldMap.isOpen()) {
                        worldMap.close();
                    } else if (!pauseMenu.isOpen() && inventoryHud.isOpen()) {
                        inventoryHud.closeAll();
                    } else {
                        pauseMenu.handleEscape();
                    }
                    return true;
                }
                if (pauseMenu.isOpen()) {
                    return true;
                }
                if (keycode == Input.Keys.M && player.alive) {
                    worldMap.toggle(player);
                    return true;
                }
                if (worldMap.isOpen()) {
                    if (keycode == Input.Keys.C) {
                        worldMap.centerOn(player.pos.x, player.pos.y);
                    }
                    return true;
                }
                if (keycode == Input.Keys.TAB || keycode == Input.Keys.I) {
                    if (player.alive) inventoryHud.toggleInventory();
                    return true;
                }
                if (keycode == Input.Keys.F && inventoryHud.openContainer != null) {
                    inventoryHud.takeAllFromOpenContainer(player);
                    return true;
                }
                if (keycode == Input.Keys.H) {
                    hudRenderer.showBodyStatus = !hudRenderer.showBodyStatus;
                    return true;
                }
                if (keycode == Input.Keys.F1) {
                    hudRenderer.showControls = !hudRenderer.showControls;
                    return true;
                }
                if (keycode == Input.Keys.C && player.alive && !player.isDriving()) {
                    player.sneaking = !player.sneaking;
                    return true;
                }
                if (keycode == Input.Keys.L && player.alive && player.isDriving()) {
                    player.currentCar.headlightsOn = !player.currentCar.headlightsOn;
                    player.showToast(player.currentCar.headlightsOn ? "Headlights ON" : "Headlights OFF");
                    return true;
                }
                if (keycode == Input.Keys.V && player.alive && player.isDriving()) {
                    if (player.currentCar.fuel <= 0f) {
                        player.currentCar.engineRunning = false;
                        player.showToast("Out of fuel!");
                    } else {
                        player.currentCar.engineRunning = !player.currentCar.engineRunning;
                        player.showToast(player.currentCar.engineRunning ? "Engine Started" : "Engine Shut Off");
                    }
                    return true;
                }
                if (keycode == Input.Keys.E && player.alive) {
                    if (player.isDriving()) {
                        player.exitCar(world);
                    } else {
                        handleContextualInteract();
                    }
                    return true;
                }
                if (keycode == Input.Keys.SPACE && player.canShove()) {
                    player.startShove();
                    return true;
                }
                if (keycode == Input.Keys.R && !player.alive) {
                    startNewSave(currentSaveSlot);
                    return true;
                }
                return false;
            }

            @Override
            public boolean touchDown(int screenX, int screenY, int pointer, int button) {
                if (pauseMenu.isOpen()) {
                    if (button == Input.Buttons.LEFT) {
                        return pauseMenu.handleClick(screenX, screenY);
                    }
                    return true;
                }
                if (screenMode == ScreenMode.MAIN_MENU) {
                    if (button == Input.Buttons.LEFT) {
                        return mainMenu.handleClick(screenX, screenY);
                    }
                    return true;
                }
                if (worldMap.isOpen()) {
                    if (button == Input.Buttons.LEFT) {
                        return worldMap.handleTouchDown(screenX, screenY, player);
                    }
                    return true;
                }
                if (inventoryHud.isOpen() && inventoryHud.isPointInsidePanels(screenX, screenY)) {
                    if (button == Input.Buttons.LEFT) {
                        inventoryHud.handleTouchDown(screenX, screenY, player);
                    }
                    return true;
                }
                if (button == Input.Buttons.LEFT && player.alive && !player.aiming && !player.isDriving()) {
                    // Click on a lootable container object in the world to search/loot it
                    tmpVec3.set(screenX, screenY, 0f);
                    cam2d.unproject(tmpVec3);
                    Vector2 clickWorld = IsoMath.isoToWorld(tmpVec3.x, tmpVec3.y, new Vector2());
                    LootContainer clicked = world.findContainerAtIsoPoint(tmpVec3.x, tmpVec3.y, clickWorld.x, clickWorld.y, 34f);
                    if (clicked != null) {
                        float dx = clicked.x - player.pos.x;
                        float dy = clicked.y - player.pos.y;
                        if (dx * dx + dy * dy <= 2.65f * 2.65f) {
                            if (inventoryHud.openContainer == clicked) {
                                inventoryHud.closeAll();
                            } else {
                                inventoryHud.openLoot(clicked);
                            }
                        } else {
                            player.showToast("Move closer to search " + clicked.name);
                        }
                        return true;
                    }
                }
                if (button == Input.Buttons.LEFT && player.canSwing()) {
                    player.startSwing();
                    return true;
                }
                return false;
            }

            @Override
            public boolean touchDragged(int screenX, int screenY, int pointer) {
                if (screenMode == ScreenMode.PLAYING && !pauseMenu.isOpen() && worldMap.isOpen()) {
                    return worldMap.handleTouchDragged(screenX, screenY);
                }
                if (screenMode == ScreenMode.PLAYING && !pauseMenu.isOpen() && inventoryHud.isOpen()) {
                    return inventoryHud.handleTouchDragged(screenX, screenY);
                }
                return false;
            }

            @Override
            public boolean touchUp(int screenX, int screenY, int pointer, int button) {
                if (screenMode == ScreenMode.PLAYING && !pauseMenu.isOpen() && worldMap.isOpen() && button == Input.Buttons.LEFT) {
                    return worldMap.handleTouchUp();
                }
                if (screenMode == ScreenMode.PLAYING && !pauseMenu.isOpen() && inventoryHud.isOpen() && button == Input.Buttons.LEFT) {
                    return inventoryHud.handleTouchUp(screenX, screenY, player);
                }
                return false;
            }
        });
    }

    private void startNewSave(int slot) {
        currentSaveSlot = slot;
        long worldSeed = System.nanoTime() ^ (slot * 0x9E3779B97F4A7C15L);
        world = new GameWorld(worldSeed);
        player = new Player();

        Vector2 spawn = world.pickRandomSpawn(new Random(worldSeed ^ 0x51A7L));
        currentSpawnX = spawn.x;
        currentSpawnY = spawn.y;
        player.reset(spawn.x, spawn.y);
        camCenter.set(player.pos);
        inventoryHud.closeAll();
        pauseMenu.close();

        spawnZombiesFromWorld(spawn.x, spawn.y, worldSeed);
        worldMap.buildMapTexture(world);
        worldMap.close();
        saveManager.saveGame(currentSaveSlot, world, player, currentSpawnX, currentSpawnY);
        player.showToast("Spawned in " + world.getDistrictNameAt((int) spawn.x, (int) spawn.y) + " — press [M] for Map");

        screenMode = ScreenMode.PLAYING;
        IsoMath.syncCameras(cam2d, cam3d, camCenter.x, camCenter.y, currentZoom, Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
    }

    private void loadExistingSave(SaveData data) {
        currentSaveSlot = data.slot;
        currentSpawnX = data.spawnX;
        currentSpawnY = data.spawnY;

        world = new GameWorld(data.worldSeed);
        player = new Player();
        saveManager.applySaveToWorldAndPlayer(data, world, player);
        camCenter.set(player.pos);
        inventoryHud.closeAll();
        pauseMenu.close();

        spawnZombiesFromWorld(data.playerX, data.playerY, data.worldSeed);
        worldMap.buildMapTexture(world);
        worldMap.close();
        player.showToast("Loaded " + data.saveName);

        screenMode = ScreenMode.PLAYING;
        IsoMath.syncCameras(cam2d, cam3d, camCenter.x, camCenter.y, currentZoom, Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
    }

    private void spawnZombiesFromWorld(float safeX, float safeY, long seed) {
        zombies = new ArrayList<>();
        Random zRng = new Random(seed ^ 0x20B1EL);
        int idx = 0;
        for (Vector2 sp : world.zombieSpawns) {
            // Keep a safe buffer around the player's spawn house
            float dx = sp.x - safeX;
            float dy = sp.y - safeY;
            if (dx * dx + dy * dy < 16f * 16f) continue;
            if (zombies.size() >= 520) break;
            zombies.add(new Zombie(sp.x, sp.y, 100 + idx * 31 + zRng.nextInt(19)));
            idx++;
        }
    }

    private void handleContextualInteract() {
        // Priority 1: Enter nearby drivable Car
        Car nearbyCar = world.findNearestCar(player.pos.x, player.pos.y, 2.6f);
        if (nearbyCar != null) {
            inventoryHud.closeAll();
            player.enterCar(nearbyCar);
            return;
        }
        // Priority 2: Drink from nearby Sink/Tap
        Prop sink = world.findNearestSink(player.pos.x, player.pos.y, 1.85f);
        if (sink != null) {
            player.drinkFromSink();
            return;
        }
        // Priority 3: Open/Close nearby Door (Containers are looted by clicking them directly!)
        WallSegment door = world.findNearestDoor(player.pos.x, player.pos.y, 1.85f);
        if (door != null) {
            door.open = !door.open;
            player.currentNoiseRadius = Math.max(player.currentNoiseRadius, 5.5f);
        }
    }

    private void resizeUi(int width, int height) {
        if (width <= 0 || height <= 0) return;
        hudRenderer.resize(width, height);
        inventoryHud.resize(width, height);
        worldMap.resize(width, height);
        mainMenu.resize(width, height);
        pauseMenu.resize(width, height);
    }

    @Override
    public void resize(int width, int height) {
        if (width <= 0 || height <= 0) return;
        resizeUi(width, height);
        if (screenMode == ScreenMode.PLAYING) {
            IsoMath.syncCameras(cam2d, cam3d, camCenter.x, camCenter.y, currentZoom, width, height);
        }
    }

    @Override
    public void render() {
        float dt = Math.min(Gdx.graphics.getDeltaTime(), 0.05f);

        Gdx.gl.glClearColor(0.08f, 0.10f, 0.09f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT | GL20.GL_DEPTH_BUFFER_BIT | GL20.GL_STENCIL_BUFFER_BIT);

        if (screenMode == ScreenMode.MAIN_MENU) {
            mainMenu.render();
            pauseMenu.render(dt);
            return;
        }

        if (!pauseMenu.isOpen()) {
            update(dt);
        }

        worldRenderer.render(world, player, zombies, visionSystem, videoSettings, cam2d, cam3d, mouseWorld.x, mouseWorld.y);

        int aliveCount = 0;
        for (Zombie z : zombies) {
            if (z.isAlive()) aliveCount++;
        }
        Prop nearbySink = player.isDriving() ? null : world.findNearestSink(player.pos.x, player.pos.y, 1.85f);
        LootContainer nearbyContainer = player.isDriving() ? null : world.findNearestContainer(player.pos.x, player.pos.y, 1.95f);
        WallSegment nearbyDoor = player.isDriving() ? null : world.findNearestDoor(player.pos.x, player.pos.y, 1.85f);
        Car nearbyCar = player.isDriving() ? null : world.findNearestCar(player.pos.x, player.pos.y, 2.6f);

        hudRenderer.render(player, aliveCount, zombies.size(), nearbySink, nearbyContainer, nearbyDoor, nearbyCar, cam2d);
        inventoryHud.render(player);
        worldMap.render(player, world);
        pauseMenu.render(dt);
    }

    private void update(float dt) {
        int w = Gdx.graphics.getWidth();
        int h = Gdx.graphics.getHeight();

        IsoMath.screenToWorld(cam2d, Gdx.input.getX(), Gdx.input.getY(), tmpVec3, mouseWorld);

        updatePlayer(dt);
        processCombatHits();
        updateZombies(dt);
        world.updateWallCutaways(player.pos.x, player.pos.y, player.facingAngle, dt);
        world.updateEffects(dt);

        visionSystem.update(player, world);
        for (Zombie z : zombies) {
            float dx = z.pos.x - player.pos.x;
            float dy = z.pos.y - player.pos.y;
            if (dx * dx + dy * dy > 24f * 24f) {
                z.visibilityAlpha = 0f;
                continue;
            }
            boolean visible = visionSystem.canSeePoint(player, world, z.pos.x, z.pos.y);
            float targetVis = visible ? 1f : 0f;
            float blendSpeed = visible ? 14f : 8f;
            z.visibilityAlpha += (targetVis - z.visibilityAlpha) * Math.min(1f, blendSpeed * dt);
        }

        currentZoom += (targetZoom - currentZoom) * Math.min(1f, 10f * dt);
        float lookAheadX = 0f;
        float lookAheadY = 0f;
        if (player.isDriving() && player.alive) {
            float aheadDist = MathUtils.clamp(player.currentCar.speedKmh / Car.MAX_FORWARD_KMH, -0.35f, 1f) * 4.8f;
            lookAheadX = MathUtils.cos(player.currentCar.heading) * aheadDist;
            lookAheadY = MathUtils.sin(player.currentCar.heading) * aheadDist;
        } else if (player.aiming && player.alive) {
            float dx = MathUtils.clamp(mouseWorld.x - player.pos.x, -5f, 5f);
            float dy = MathUtils.clamp(mouseWorld.y - player.pos.y, -5f, 5f);
            lookAheadX = dx * 0.22f;
            lookAheadY = dy * 0.22f;
        }
        camCenter.x += ((player.pos.x + lookAheadX) - camCenter.x) * Math.min(1f, 7.5f * dt);
        camCenter.y += ((player.pos.y + lookAheadY) - camCenter.y) * Math.min(1f, 7.5f * dt);

        float shakeX = 0f, shakeY = 0f;
        if (screenShake > 0f) {
            screenShake = Math.max(0f, screenShake - dt);
            if (videoSettings.screenShake) {
                float mag = screenShake * 0.45f;
                shakeX = MathUtils.random(-mag, mag);
                shakeY = MathUtils.random(-mag, mag);
            }
        }

        IsoMath.syncCameras(cam2d, cam3d, camCenter.x + shakeX, camCenter.y + shakeY, currentZoom, w, h);
    }

    private void updatePlayer(float dt) {
        player.updateTimers(dt);
        player.updateSurvival(dt);
        player.currentNoiseRadius = 0f;

        if (!player.alive) {
            player.vel.setZero();
            player.moveSpeedRatio = 0f;
            for (Car c : world.cars) c.updateParked(dt, world);
            return;
        }

        // Driving mode
        if (player.isDriving()) {
            player.aiming = false;
            player.sprinting = false;
            player.sneaking = false;
            player.moveSpeedRatio = 0f;
            player.updateActions(dt);

            // Stamina slowly recovers while seated in a vehicle
            player.stamina = Math.min(player.maxStamina, player.stamina + 14f * player.getStaminaRegenMultiplier() * dt);

            float throttle = 0f;
            if (Gdx.input.isKeyPressed(Input.Keys.W)) throttle += 1f;
            if (Gdx.input.isKeyPressed(Input.Keys.S)) throttle -= 1f;
            float steer = 0f;
            if (Gdx.input.isKeyPressed(Input.Keys.A)) steer -= 1f;
            if (Gdx.input.isKeyPressed(Input.Keys.D)) steer += 1f;
            boolean handbrake = Gdx.input.isKeyPressed(Input.Keys.SPACE);

            float[] carShake = {0f};
            player.currentCar.updateDriving(dt, throttle, steer, handbrake, player, world, zombies, carShake);
            if (carShake[0] > 0f) {
                screenShake = Math.max(screenShake, carShake[0]);
            }

            for (Car c : world.cars) {
                if (c != player.currentCar) c.updateParked(dt, world);
            }
            return;
        }

        // Update parked cars while on foot
        for (Car c : world.cars) {
            c.updateParked(dt, world);
        }

        player.aiming = Gdx.input.isButtonPressed(Input.Buttons.RIGHT)
                || Gdx.input.isKeyPressed(Input.Keys.CONTROL_LEFT);

        float sx = 0f, sy = 0f;
        if (Gdx.input.isKeyPressed(Input.Keys.W)) sy += 1f;
        if (Gdx.input.isKeyPressed(Input.Keys.S)) sy -= 1f;
        if (Gdx.input.isKeyPressed(Input.Keys.D)) sx += 1f;
        if (Gdx.input.isKeyPressed(Input.Keys.A)) sx -= 1f;

        boolean isMoving = (sx != 0f || sy != 0f);
        if (isMoving) {
            // Walking cancels any in-progress timed action (bandaging, eating, looting, etc.)
            if (player.isBusy()) {
                player.cancelActions();
            }
            IsoMath.screenInputToWorldDir(sx, sy, moveWorldDir);
        } else {
            moveWorldDir.setZero();
        }
        player.updateActions(dt);

        boolean wantsSprint = Gdx.input.isKeyPressed(Input.Keys.SHIFT_LEFT)
                && isMoving && !player.aiming && player.canSprint() && player.stamina > 2f;
        if (wantsSprint) {
            player.sneaking = false;
            player.sprinting = true;
        } else {
            player.sprinting = false;
        }

        float moveSpeed;
        if (player.aiming) {
            moveSpeed = 2.05f;
            if (isMoving) player.currentNoiseRadius = Math.max(player.currentNoiseRadius, 2.5f);
        } else if (player.sprinting) {
            moveSpeed = 5.15f;
            player.stamina = Math.max(0f, player.stamina - 18f * player.getSprintStaminaMultiplier() * dt);
            player.currentNoiseRadius = Math.max(player.currentNoiseRadius, 9.0f);
        } else if (player.sneaking) {
            moveSpeed = 1.85f;
            if (isMoving) player.currentNoiseRadius = Math.max(player.currentNoiseRadius, 1.3f);
        } else {
            moveSpeed = 3.25f;
            if (isMoving) player.currentNoiseRadius = Math.max(player.currentNoiseRadius, 3.6f);
        }

        moveSpeed *= player.getMoveSpeedMultiplier();

        if (player.swingTimer > 0f || player.shoveTimer > 0f) {
            moveSpeed *= 0.55f;
        }

        if (!player.sprinting && player.swingTimer <= 0f && player.shoveTimer <= 0f) {
            float regen = (isMoving ? 9.5f : 17.5f) * player.getStaminaRegenMultiplier();
            player.stamina = Math.min(player.maxStamina, player.stamina + regen * dt);
        }

        player.vel.set(moveWorldDir).scl(moveSpeed);
        player.pos.mulAdd(player.vel, dt);
        world.resolveCollision(player.pos, player.radius);

        player.updateFacing(dt, moveWorldDir, isMoving, mouseWorld.x, mouseWorld.y);

        player.moveSpeedRatio = isMoving ? MathUtils.clamp(moveSpeed / 3.5f, 0.35f, 1.5f) : 0f;
        if (isMoving) {
            player.animTime += dt * (moveSpeed * 2.65f);
        }
    }

    private void processCombatHits() {
        // Melee weapon hit
        if (player.swingTimer > 0f && !player.swingHitProcessed && player.swingTimer <= player.swingDuration * 0.68f) {
            player.swingHitProcessed = true;
            ItemType w = player.inventory.equippedWeapon;
            float dmg = (w != null) ? w.damage : 15f;
            float range = (w != null) ? w.range : 1.25f;
            float knockback = (w != null) ? w.knockback : 4.2f;
            int maxCleave = (w != null) ? w.cleaveCount : 1;
            float kdChance = (w != null) ? w.knockdownChance : 0.15f;

            float maxHalfAngle = 0.95f;
            int hitCount = 0;

            for (Zombie z : zombies) {
                if (!z.isAlive()) continue;
                float dx = z.pos.x - player.pos.x;
                float dy = z.pos.y - player.pos.y;
                float dist = (float) Math.sqrt(dx * dx + dy * dy);
                if (dist > range + z.radius) continue;

                float angleToZ = MathUtils.atan2(dy, dx);
                if (Math.abs(IsoMath.angleDiff(player.facingAngle, angleToZ)) <= maxHalfAngle || dist < 0.7f) {
                    if (world.hasLineOfSight(player.pos.x, player.pos.y, z.pos.x, z.pos.y)) {
                        boolean wasAlive = z.isAlive();
                        boolean knockDown = MathUtils.random() < kdChance;
                        z.applyMeleeHit(dmg, angleToZ, knockback, knockDown, world);
                        if (wasAlive && !z.isAlive()) {
                            player.zombiesKilled++;
                        }
                        hitCount++;
                        if (hitCount >= maxCleave) break;
                    }
                }
            }
            if (hitCount > 0) {
                screenShake = Math.max(screenShake, 0.14f);
            }
        }

        // Shove hit
        if (player.shoveTimer > 0f && !player.shoveHitProcessed && player.shoveTimer <= player.shoveDuration * 0.78f) {
            player.shoveHitProcessed = true;
            float range = 1.58f;
            float maxHalfAngle = 1.05f;
            int shovedCount = 0;

            for (Zombie z : zombies) {
                if (!z.isAlive()) continue;
                float dx = z.pos.x - player.pos.x;
                float dy = z.pos.y - player.pos.y;
                float dist = (float) Math.sqrt(dx * dx + dy * dy);
                if (dist > range + z.radius) continue;

                float angleToZ = MathUtils.atan2(dy, dx);
                if (Math.abs(IsoMath.angleDiff(player.facingAngle, angleToZ)) <= maxHalfAngle || dist < 0.75f) {
                    if (world.hasLineOfSight(player.pos.x, player.pos.y, z.pos.x, z.pos.y)) {
                        z.applyShove(angleToZ, 7.6f, world);
                        shovedCount++;
                    }
                }
            }
            if (shovedCount > 0) {
                screenShake = Math.max(screenShake, 0.10f);
            }
        }
    }

    private void updateZombies(float dt) {
        float activeDist2 = 36f * 36f;
        List<Zombie> active = new ArrayList<>();
        for (Zombie z : zombies) {
            float dx = z.pos.x - player.pos.x;
            float dy = z.pos.y - player.pos.y;
            if (dx * dx + dy * dy <= activeDist2) {
                z.update(dt, player, world);
                if (z.isAlive()) active.add(z);
            }
        }

        // Soft separation only among active nearby zombies
        for (int i = 0; i < active.size(); i++) {
            Zombie a = active.get(i);
            for (int j = i + 1; j < active.size(); j++) {
                Zombie b = active.get(j);
                float dx = b.pos.x - a.pos.x;
                float dy = b.pos.y - a.pos.y;
                float minDist = a.radius + b.radius;
                float d2 = dx * dx + dy * dy;
                if (d2 < minDist * minDist && d2 > 0.0001f) {
                    float d = (float) Math.sqrt(d2);
                    float push = (minDist - d) * 0.5f;
                    float nx = dx / d;
                    float ny = dy / d;
                    a.pos.x -= nx * push;
                    a.pos.y -= ny * push;
                    b.pos.x += nx * push;
                    b.pos.y += ny * push;
                }
            }
        }
    }

    @Override
    public void dispose() {
        worldRenderer.dispose();
        hudRenderer.dispose();
        inventoryHud.dispose();
        worldMap.dispose();
        mainMenu.dispose();
        pauseMenu.dispose();
        uiStyle.dispose();
        textures.dispose();
    }
}
