package com.sixmonthslater.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Disposable;
import com.sixmonthslater.entity.BodyHealth;
import com.sixmonthslater.entity.Car;
import com.sixmonthslater.entity.Player;
import com.sixmonthslater.entity.TimedAction;
import com.sixmonthslater.items.ItemType;
import com.sixmonthslater.math.IsoMath;
import com.sixmonthslater.settings.VideoSettings;
import com.sixmonthslater.world.LootContainer;
import com.sixmonthslater.world.Prop;
import com.sixmonthslater.world.WallSegment;

/**
 * Crisp Retina-quality screen-space HUD with toggleable Anatomical Body Status silhouette ([H]).
 */
public class HudRenderer implements Disposable {
    private final SpriteBatch batch;
    private final GlyphLayout layout = new GlyphLayout();
    private final OrthographicCamera hudCam = new OrthographicCamera();
    private final WorldTextures textures;
    private final UiStyle ui;
    private final VideoSettings settings;

    public boolean showBodyStatus = true;
    public boolean showControls = true;

    private float pulseTime = 0f;

    private final Color panelFill = new Color(0.08f, 0.10f, 0.13f, 0.88f);
    private final Color panelBorder = new Color(0.32f, 0.38f, 0.45f, 0.84f);

    // Silhouette interactive hover zones (purely physical body parts)
    private final Rectangle headZone = new Rectangle();
    private final Rectangle torsoZone = new Rectangle();
    private final Rectangle leftArmZone = new Rectangle();
    private final Rectangle rightArmZone = new Rectangle();
    private final Rectangle leftLegZone = new Rectangle();
    private final Rectangle rightLegZone = new Rectangle();
    private final Vector3 tmpProj = new Vector3();

    public HudRenderer(WorldTextures textures, UiStyle ui, VideoSettings settings) {
        this.textures = textures;
        this.ui = ui;
        this.settings = settings;
        this.batch = new SpriteBatch();
    }

    public void resize(int width, int height) {
        float scale = settings.getUiScale();
        hudCam.setToOrtho(false, width / scale, height / scale);
        hudCam.update();
    }

    public void render(Player player, int aliveZombies, int totalZombies,
                       Prop nearbySink, LootContainer nearbyContainer, WallSegment nearbyDoor,
                       Car nearbyCar, OrthographicCamera cam2d) {
        pulseTime += Gdx.graphics.getDeltaTime();

        float w = hudCam.viewportWidth;
        float h = hudCam.viewportHeight;
        float scale = settings.getUiScale();
        float mx = Gdx.input.getX() / scale;
        float my = (Gdx.graphics.getHeight() - Gdx.input.getY()) / scale;

        batch.setProjectionMatrix(hudCam.combined);
        batch.begin();

        // Minimal top-left weapon/vehicle & stance pill
        ui.drawRoundedPanel(batch, 16, h - 78, 224, 62, panelFill, panelBorder);
        if (player.isDriving()) {
            ui.boldFont.setColor(0.62f, 0.88f, 0.96f, 1f);
            ui.boldFont.draw(batch, "Vehicle: " + player.currentCar.style.displayName, 28, h - 28);
            ui.bodyFont.setColor(0.56f, 0.90f, 0.64f, 1f);
            ui.bodyFont.draw(batch, "Status: DRIVING", 28, h - 50);
        } else {
            ItemType eq = player.inventory.equippedWeapon;
            String weaponName = (eq != null) ? eq.displayName : "Bare Hands";
            ui.boldFont.setColor(0.96f, 0.84f, 0.48f, 1f);
            ui.boldFont.draw(batch, "Weapon: " + weaponName, 28, h - 28);

            String stance = !player.alive ? "DEAD"
                    : player.aiming ? "AIMING (RMB)"
                    : player.sprinting ? "SPRINTING"
                    : player.sneaking ? "SNEAKING"
                    : "WALKING";
            Color stanceCol = player.aiming ? new Color(0.98f, 0.84f, 0.36f, 1f)
                    : player.sneaking ? new Color(0.60f, 0.82f, 0.95f, 1f)
                    : new Color(0.84f, 0.86f, 0.88f, 1f);
            ui.bodyFont.setColor(stanceCol);
            ui.bodyFont.draw(batch, "Stance: " + stance, 28, h - 50);
        }

        // Top-right survival clock panel (starts Day 1, 09:00 AM; 1 real sec = 1 in-game min)
        int totalMinutes = 9 * 60 + (int) player.timeSurvived;
        int day = (totalMinutes / (24 * 60)) + 1;
        int minuteOfDay = totalMinutes % (24 * 60);
        int hour24 = minuteOfDay / 60;
        int minute = minuteOfDay % 60;
        String amPm = (hour24 >= 12) ? "PM" : "AM";
        int hour12 = hour24 % 12;
        if (hour12 == 0) hour12 = 12;
        String timeStr = String.format("%02d:%02d %s", hour12, minute, amPm);

        float clockW = settings.showFps ? 274f : 234f;
        ui.drawRoundedPanel(batch, w - clockW - 16f, h - 78f, clockW, 62f, panelFill, panelBorder);
        ui.headingFont.setColor(0.95f, 0.93f, 0.84f, 1f);
        ui.headingFont.draw(batch, timeStr, w - clockW - 2f, h - 24f);
        ui.boldFont.setColor(0.68f, 0.82f, 0.72f, 1f);
        ui.boldFont.draw(batch, "DAY " + day, w - 74f, h - 27f);
        ui.smallFont.setColor(0.64f, 0.70f, 0.76f, 1f);
        String rightSub = (settings.showFps ? ("FPS " + Gdx.graphics.getFramesPerSecond() + " | ") : "") + "[M] Map [H] Body [TAB] Bag";
        ui.smallFont.draw(batch, rightSub, w - clockW - 2f, h - 55f);

        // Anatomical Body Health Indicator (bottom-right, compact, toggleable with [H])
        if (showBodyStatus && player.alive) {
            renderBodyHealthPanel(player, w - 178, 16, 162, 192, mx, my);
        }

        // Timed action progress bar above the player's head
        if (player.alive && player.currentAction != null) {
            TimedAction act = player.currentAction;
            float pIsoX = IsoMath.worldToIsoX(player.pos.x, player.pos.y);
            float pIsoY = IsoMath.worldToIsoY(player.pos.x, player.pos.y) + 74f;
            tmpProj.set(pIsoX, pIsoY, 0f);
            cam2d.project(tmpProj);
            float ux = tmpProj.x / scale;
            float uy = tmpProj.y / scale;

            float bw = 156f;
            float bh = 10f;
            float bx = MathUtils.clamp(ux - bw * 0.5f, 16f, w - bw - 16f);
            float by = MathUtils.clamp(uy + 8f, 60f, h - 54f);

            layout.setText(ui.smallFont, act.label);
            ui.smallFont.setColor(0f, 0f, 0f, 0.78f);
            ui.smallFont.draw(batch, act.label, bx + (bw - layout.width) * 0.5f + 1f, by + bh + 15f);
            ui.smallFont.setColor(0.96f, 0.94f, 0.80f, 1f);
            ui.smallFont.draw(batch, act.label, bx + (bw - layout.width) * 0.5f, by + bh + 16f);

            ui.drawRoundedRect(batch, bx, by, bw, bh,
                    new Color(0.08f, 0.10f, 0.13f, 0.92f), new Color(0.42f, 0.48f, 0.56f, 0.90f));
            float fillW = Math.max(4f, (bw - 2f) * act.getProgress());
            ui.drawRoundedRect(batch, bx + 1f, by + 1f, fillW, bh - 2f,
                    new Color(0.32f, 0.76f, 0.52f, 0.96f), null);
        }

        // Project Zomboid-style Moodles stacked along the right edge below the clock
        if (player.alive) {
            renderMoodles(player, w - 58f, h - 134f, mx, my);
        }

        // Floating status toast
        if (player.statusToastTimer > 0f && player.statusToast != null && !player.statusToast.isEmpty()) {
            layout.setText(ui.boldFont, player.statusToast);
            float tw = layout.width + 32f;
            float alpha = Math.min(1f, player.statusToastTimer * 1.5f);
            float toastY = player.isDriving() ? 136f : 84f;
            ui.drawRoundedPanel(batch, w * 0.5f - tw * 0.5f, toastY, tw, 32,
                    new Color(0.08f, 0.11f, 0.14f, 0.88f * alpha), new Color(0.45f, 0.52f, 0.58f, 0.85f * alpha));
            ui.boldFont.setColor(0.96f, 0.94f, 0.72f, alpha);
            ui.boldFont.draw(batch, player.statusToast, w * 0.5f - layout.width * 0.5f, toastY + 21f);
        }

        // Project Zomboid-style Car Dashboard when driving
        if (player.alive && player.isDriving()) {
            renderCarDashboard(player.currentCar, w * 0.5f, 16f);
        }

        // Contextual interaction prompt (on foot)
        if (player.alive && !player.isDriving()) {
            String prompt = null;
            if (nearbyCar != null) {
                prompt = "[E] Enter " + nearbyCar.style.displayName;
            } else if (nearbySink != null) {
                prompt = "[E] Drink from Sink / Refill Bottle";
            } else if (nearbyDoor != null) {
                prompt = nearbyDoor.open ? "[E] Close Door" : "[E] Open Door";
            } else if (nearbyContainer != null) {
                prompt = "[Click] Search " + nearbyContainer.name + " (" + nearbyContainer.items.size() + ")";
            }
            if (prompt != null) {
                layout.setText(ui.boldFont, prompt);
                float pw = layout.width + 32f;
                ui.drawRoundedPanel(batch, w * 0.5f - pw * 0.5f, 40, pw, 34, panelFill, new Color(0.76f, 0.72f, 0.46f, 0.85f));
                ui.boldFont.setColor(0.98f, 0.93f, 0.68f, 1f);
                ui.boldFont.draw(batch, prompt, w * 0.5f - layout.width * 0.5f, 62);
            }
        }

        // Bottom-left toggleable controls panel ([F1])
        if (showControls) {
            ui.drawRoundedPanel(batch, 16, 16, 336, 184, panelFill, panelBorder);
            ui.boldFont.setColor(0.95f, 0.88f, 0.62f, 1f);
            ui.boldFont.draw(batch, "CONTROLS  [F1]", 28, 186);
            ui.smallFont.setColor(0.84f, 0.88f, 0.92f, 1f);
            ui.smallFont.draw(batch, "WASD           Move / Drive  |  Shift/C  Sprint/Sneak", 28, 164);
            ui.smallFont.draw(batch, "RMB / Ctrl     Hold to Aim (face cursor)", 28, 146);
            ui.smallFont.draw(batch, "Left Click     Melee Attack  /  Click Object to Loot", 28, 128);
            ui.smallFont.draw(batch, "Space          Shove  |  Handbrake (in car)", 28, 110);
            ui.smallFont.draw(batch, "E / L          Car, Door, Sink  |  Headlights", 28, 92);
            ui.smallFont.draw(batch, "H / M          Body Health  |  World Map", 28, 74);
            ui.smallFont.draw(batch, "TAB / I        Inventory (Drag & Drop / Click Use)", 28, 56);
            ui.smallFont.draw(batch, "Scroll / ESC   Zoom  |  Pause & Video Settings", 28, 38);
        }

        // Red hurt vignette flash
        if (player.hurtFlash > 0f) {
            batch.setColor(0.75f, 0.05f, 0.05f, player.hurtFlash * 0.55f);
            batch.draw(textures.whitePixel, 0, 0, w, h);
            batch.setColor(Color.WHITE);
        }

        // Game Over overlay
        if (!player.alive) {
            ui.drawRoundedPanel(batch, w * 0.5f - 210, h * 0.5f - 70, 420, 140,
                    new Color(0.08f, 0.09f, 0.11f, 0.94f), new Color(0.76f, 0.24f, 0.24f, 0.90f));
            drawCentered(ui.headingFont, "YOU DID NOT SURVIVE", w * 0.5f, h * 0.5f + 42, new Color(0.94f, 0.28f, 0.26f, 1f));
            drawCentered(ui.bodyFont, "Zombies Killed: " + player.zombiesKilled, w * 0.5f, h * 0.5f + 4, new Color(0.86f, 0.88f, 0.90f, 1f));
            drawCentered(ui.boldFont, "[R] New Random Spawn    |    [ESC] Menu", w * 0.5f, h * 0.5f - 30, new Color(0.96f, 0.90f, 0.62f, 1f));
        }

        batch.end();
    }

    /**
     * Draws the reworked physical-damage-only Body Health Indicator:
     * - Unlabeled continuous vertical health bar on the left side of the silhouette
     * - Per-body-part visual injury states (Blunt Force Trauma, Scratch, Bite, Bandaged)
     * - Hover tooltips for each body part (no discrete HP numbers)
     */
    private void renderBodyHealthPanel(Player player, float x, float y, float w, float h, float mx, float my) {
        BodyHealth bh = player.bodyHealth;
        float pulse = 0.5f + 0.5f * MathUtils.sin(pulseTime * 5.6f);
        boolean critical = player.health < 35f || bh.isAnyBleeding() || bh.isAnyBitten();
        Color outerBorder = critical
                ? new Color(0.84f + 0.14f * pulse, 0.20f, 0.20f, 0.92f)
                : (bh.isAnyBruised() || bh.isAnyBandaged() ? new Color(0.76f, 0.58f, 0.28f, 0.88f) : panelBorder);

        ui.drawRoundedPanel(batch, x, y, w, h, panelFill, outerBorder);

        ui.smallFont.setColor(0.90f, 0.92f, 0.90f, 1f);
        ui.smallFont.draw(batch, "HEALTH", x + 12f, y + h - 11f);
        ui.smallFont.setColor(0.58f, 0.64f, 0.70f, 1f);
        ui.smallFont.draw(batch, "[H]", x + w - 26f, y + h - 11f);

        float baseY = y + 34f;
        float barH = 124f;

        // Unlabeled continuous vertical health bar on the left side of the body
        float barX = x + 14f;
        float barW = 8f;
        float hpPct = MathUtils.clamp(player.health / player.maxHealth, 0f, 1f);
        ui.drawRoundedRect(batch, barX, baseY, barW, barH,
                new Color(0.14f, 0.17f, 0.21f, 0.95f), new Color(0.28f, 0.34f, 0.40f, 0.75f));
        if (hpPct > 0.005f) {
            Color barCol = hpPct > 0.65f ? new Color(0.28f, 0.72f, 0.44f, 0.96f)
                    : hpPct > 0.35f ? new Color(0.86f, 0.64f, 0.20f, 0.96f)
                    : new Color(0.86f + 0.12f * pulse, 0.20f, 0.20f, 0.98f);
            float fillH = Math.max(4f, (barH - 2f) * hpPct);
            ui.drawRoundedRect(batch, barX + 1f, baseY + 1f, barW - 2f, fillH, barCol, null);
        }

        // Silhouette centered slightly right of the vertical bar
        float cx = x + 28f + (w - 28f) * 0.5f;
        Color healthyBorder = new Color(0.46f, 0.53f, 0.60f, 0.75f);

        // Legs (Left & Right)
        leftLegZone.set(cx - 15f, baseY, 12f, 46f);
        rightLegZone.set(cx + 3f, baseY, 12f, 46f);
        drawBodyPart(leftLegZone, bh.get(BodyHealth.Part.LEFT_LEG), healthyBorder, pulse);
        drawBodyPart(rightLegZone, bh.get(BodyHealth.Part.RIGHT_LEG), healthyBorder, pulse);

        // Torso
        torsoZone.set(cx - 17f, baseY + 46f, 34f, 48f);
        drawBodyPart(torsoZone, bh.get(BodyHealth.Part.TORSO), healthyBorder, pulse);

        // Arms (Left & Right)
        leftArmZone.set(cx - 30f, baseY + 46f, 11f, 46f);
        rightArmZone.set(cx + 19f, baseY + 46f, 11f, 46f);
        drawBodyPart(leftArmZone, bh.get(BodyHealth.Part.LEFT_ARM), healthyBorder, pulse);
        drawBodyPart(rightArmZone, bh.get(BodyHealth.Part.RIGHT_ARM), healthyBorder, pulse);

        // Head & neck
        BodyHealth.PartState headState = bh.get(BodyHealth.Part.HEAD);
        ui.drawRoundedRect(batch, cx - 5f, baseY + 93f, 10f, 8f, getPartColor(headState, pulse), null);
        headZone.set(cx - 12f, baseY + 100f, 24f, 24f);
        drawBodyPart(headZone, headState, healthyBorder, pulse);

        // Concise injury-only summary line at bottom
        String summary = buildInjurySummary(bh);
        Color sumCol = (bh.isAnyBitten() || bh.isAnyBleeding())
                ? new Color(0.98f, 0.32f, 0.30f, 1f)
                : (bh.isAnyBruised() || bh.isAnyBandaged()
                ? new Color(0.94f, 0.80f, 0.42f, 1f)
                : new Color(0.56f, 0.84f, 0.64f, 1f));
        drawCentered(ui.smallFont, summary, x + w * 0.5f, y + 21f, sumCol);

        // Hover tooltip for the hovered anatomical part (purely injury info, no HP numbers)
        BodyHealth.Part hoveredPart = null;
        if (headZone.contains(mx, my)) hoveredPart = BodyHealth.Part.HEAD;
        else if (torsoZone.contains(mx, my)) hoveredPart = BodyHealth.Part.TORSO;
        else if (leftArmZone.contains(mx, my)) hoveredPart = BodyHealth.Part.LEFT_ARM;
        else if (rightArmZone.contains(mx, my)) hoveredPart = BodyHealth.Part.RIGHT_ARM;
        else if (leftLegZone.contains(mx, my)) hoveredPart = BodyHealth.Part.LEFT_LEG;
        else if (rightLegZone.contains(mx, my)) hoveredPart = BodyHealth.Part.RIGHT_LEG;

        if (hoveredPart != null) {
            String title = hoveredPart.label;
            String detail = bh.get(hoveredPart).describe();
            layout.setText(ui.smallFont, detail);
            float tw = Math.max(150f, layout.width + 26f);
            float th = 46f;
            float tx = x - tw - 10f;
            float ty = MathUtils.clamp(my - th * 0.5f, 16f, hudCam.viewportHeight - th - 16f);
            ui.drawRoundedPanel(batch, tx, ty, tw, th, new Color(0.06f, 0.08f, 0.11f, 0.96f), new Color(0.58f, 0.66f, 0.76f, 0.92f));
            ui.boldFont.setColor(0.95f, 0.90f, 0.66f, 1f);
            ui.boldFont.draw(batch, title, tx + 12f, ty + th - 11f);
            ui.smallFont.setColor(0.88f, 0.90f, 0.94f, 1f);
            ui.smallFont.draw(batch, detail, tx + 12f, ty + 15f);
        }
    }

    private void drawBodyPart(Rectangle r, BodyHealth.PartState ps, Color defaultBorder, float pulse) {
        Color fill = getPartColor(ps, pulse);
        Color border = ps.bleeding ? new Color(0.98f, 0.30f, 0.28f, 0.95f)
                : ps.bandaged ? new Color(0.84f, 0.88f, 0.84f, 0.90f)
                : defaultBorder;
        ui.drawRoundedRect(batch, r.x, r.y, r.width, r.height, fill, border);

        // Animated blood drop on actively bleeding parts
        if (ps.bleeding) {
            float dropY = r.y + r.height * 0.55f - (pulseTime * 18f % 12f);
            ui.drawRoundedRect(batch, r.x + r.width * 0.5f - 2f, dropY, 4f, 6f,
                    new Color(0.98f, 0.12f, 0.14f, 0.96f), null);
        }
    }

    private Color getPartColor(BodyHealth.PartState ps, float pulse) {
        if (ps.bitten && ps.bleeding) {
            return new Color(0.82f + 0.16f * pulse, 0.10f, 0.14f, 0.98f); // Deep pulsing crimson
        }
        if (ps.scratched && ps.bleeding) {
            return new Color(0.88f + 0.10f * pulse, 0.32f, 0.16f, 0.98f); // Pulsing orange-red
        }
        if (ps.bandaged) {
            return new Color(0.74f, 0.78f, 0.74f, 0.95f); // Clean wrapped bandage
        }
        if (ps.scratched) {
            return new Color(0.76f, 0.44f, 0.22f, 0.96f); // Clotted scratch awaiting bandage
        }
        if (ps.bluntTimer > 0f) {
            return new Color(0.56f, 0.38f, 0.54f, 0.95f); // Bruised blunt trauma purple-plum
        }
        return new Color(0.28f, 0.33f, 0.38f, 0.92f); // Calm uninjured slate
    }

    private String buildInjurySummary(BodyHealth bh) {
        if (bh.isAnyBitten() && bh.isAnyBleeding()) return "Bitten! Bleeding";
        if (bh.isAnyBleeding()) return "Bleeding (Scratch)";
        if (bh.isAnyBitten()) return "Bitten (Bandaged)";
        if (bh.isAnyScratched() && !bh.isAnyBandaged()) return "Scratch (Needs Bandage)";
        if (bh.isAnyScratched()) return "Scratch (Bandaged)";
        if (bh.isAnyBruised()) return "Blunt Trauma";
        return "Uninjured";
    }

    private void renderMoodles(Player player, float x, float startY, float mx, float my) {
        float pulse = 0.5f + 0.5f * MathUtils.sin(pulseTime * 5.6f);
        float size = 42f;
        float gap = 50f;
        float cy = startY;

        String hoverTitle = null;
        String hoverDesc = null;
        float hoverY = 0f;

        // 1. Bleeding Moodle
        if (player.bodyHealth.isAnyBleeding()) {
            Color bg = new Color(0.74f + 0.18f * pulse, 0.10f, 0.12f, 0.95f);
            Color ring = new Color(0.98f, 0.34f, 0.34f, 0.96f);
            if (drawMoodle(x, cy, size, bg, ring, ui.iconBleed, mx, my)) {
                hoverTitle = "Bleeding";
                hoverDesc = "Open wound losing blood — apply a bandage [TAB]";
                hoverY = cy;
            }
            cy -= gap;
        }

        // 2. Hunger Moodle
        if (player.hunger < 55f) {
            int sev = player.hunger < 15f ? 3 : player.hunger < 35f ? 2 : 1;
            Color bg = severityBg(sev, pulse);
            Color ring = severityRing(sev);
            if (drawMoodle(x, cy, size, bg, ring, ui.iconHunger, mx, my)) {
                hoverTitle = sev == 3 ? "Starving" : sev == 2 ? "Hungry" : "Peckish";
                hoverDesc = sev == 3 ? "Losing vitality — eat food immediately"
                        : sev == 2 ? "Getting pretty hungry — find food"
                        : "Could use a bite to eat";
                hoverY = cy;
            }
            cy -= gap;
        }

        // 3. Thirst Moodle
        if (player.thirst < 55f) {
            int sev = player.thirst < 15f ? 3 : player.thirst < 35f ? 2 : 1;
            Color bg = severityBg(sev, pulse);
            Color ring = severityRing(sev);
            if (drawMoodle(x, cy, size, bg, ring, ui.iconThirst, mx, my)) {
                hoverTitle = sev == 3 ? "Parched" : sev == 2 ? "Thirsty" : "Slightly Thirsty";
                hoverDesc = sev == 3 ? "Dehydrated — drink water or find a sink [E]"
                        : sev == 2 ? "Mouth feels dry — drink soon"
                        : "Could use a drink of water";
                hoverY = cy;
            }
            cy -= gap;
        }

        // 4. Encumbrance Moodle
        Player.EncumbranceLevel enc = player.getEncumbranceLevel();
        if (enc != Player.EncumbranceLevel.NONE) {
            int sev = (enc == Player.EncumbranceLevel.SEVERE) ? 3
                    : (enc == Player.EncumbranceLevel.ENCUMBERED) ? 2 : 1;
            Color bg = severityBg(sev, pulse);
            Color ring = severityRing(sev);
            if (drawMoodle(x, cy, size, bg, ring, ui.iconWeight, mx, my)) {
                hoverTitle = enc.label;
                hoverDesc = sev == 3 ? "Extremely heavy load — barely able to walk"
                        : sev == 2 ? "Too heavy to sprint — drop items or equip a pack"
                        : "Carrying a bit too much weight";
                hoverY = cy;
            }
            cy -= gap;
        }

        // 5. Exertion / Stamina Moodle
        if (player.stamina < 45f) {
            int sev = player.stamina < 20f ? 2 : 1;
            Color bg = severityBg(sev, pulse);
            Color ring = severityRing(sev);
            if (drawMoodle(x, cy, size, bg, ring, ui.iconExertion, mx, my)) {
                hoverTitle = sev == 2 ? "Exhausted" : "Moderate Exertion";
                hoverDesc = sev == 2 ? "Out of breath — rest or drink stamina boost"
                        : "Starting to get winded";
                hoverY = cy;
            }
            cy -= gap;
        }

        // 6. Positive Buff Moodles (Adrenaline Surge / Damage Resist)
        if (player.adrenalineTimer > 0f) {
            Color bg = new Color(0.16f, 0.56f, 0.44f, 0.94f);
            Color ring = new Color(0.46f, 0.92f, 0.72f, 0.95f);
            if (drawMoodle(x, cy, size, bg, ring, ui.iconBuff, mx, my)) {
                hoverTitle = "Adrenaline Surge";
                hoverDesc = "Boosted speed & stamina recovery (" + (int) Math.ceil(player.adrenalineTimer) + "s)";
                hoverY = cy;
            }
            cy -= gap;
        }
        if (player.damageResistTimer > 0f) {
            Color bg = new Color(0.22f, 0.46f, 0.64f, 0.94f);
            Color ring = new Color(0.56f, 0.80f, 0.96f, 0.95f);
            if (drawMoodle(x, cy, size, bg, ring, ui.iconBuff, mx, my)) {
                hoverTitle = "Pain Resistance";
                hoverDesc = "Reduced incoming trauma (" + (int) Math.ceil(player.damageResistTimer) + "s)";
                hoverY = cy;
            }
        }

        // Hover tooltip beside hovered moodle
        if (hoverTitle != null) {
            layout.setText(ui.smallFont, hoverDesc);
            float tw = Math.max(176f, layout.width + 26f);
            float th = 46f;
            float tx = x - tw - 10f;
            float ty = hoverY + (size - th) * 0.5f;
            ui.drawRoundedPanel(batch, tx, ty, tw, th, new Color(0.06f, 0.08f, 0.11f, 0.96f), new Color(0.58f, 0.66f, 0.76f, 0.92f));
            ui.boldFont.setColor(0.95f, 0.90f, 0.66f, 1f);
            ui.boldFont.draw(batch, hoverTitle, tx + 12f, ty + th - 11f);
            ui.smallFont.setColor(0.88f, 0.90f, 0.94f, 1f);
            ui.smallFont.draw(batch, hoverDesc, tx + 12f, ty + 15f);
        }
    }

    private boolean drawMoodle(float x, float y, float size, Color bg, Color ring, com.badlogic.gdx.graphics.Texture icon, float mx, float my) {
        // Drop shadow
        batch.setColor(0f, 0f, 0f, 0.40f);
        batch.draw(ui.moodleCircle, x + 2f, y - 2f, size, size);
        // Colored medallion fill + crisp ring
        batch.setColor(bg);
        batch.draw(ui.moodleCircle, x, y, size, size);
        batch.setColor(ring);
        batch.draw(ui.moodleRing, x, y, size, size);
        // Centered white icon
        float pad = size * 0.18f;
        batch.setColor(0.98f, 0.98f, 0.96f, 0.96f);
        batch.draw(icon, x + pad, y + pad, size - pad * 2f, size - pad * 2f);
        batch.setColor(Color.WHITE);

        return mx >= x && mx <= x + size && my >= y && my <= y + size;
    }

    private Color severityBg(int sev, float pulse) {
        if (sev >= 3) return new Color(0.76f + 0.18f * pulse, 0.14f, 0.14f, 0.96f);
        if (sev == 2) return new Color(0.82f, 0.42f, 0.14f, 0.95f);
        return new Color(0.74f, 0.60f, 0.18f, 0.94f);
    }

    private Color severityRing(int sev) {
        if (sev >= 3) return new Color(0.98f, 0.36f, 0.34f, 0.96f);
        if (sev == 2) return new Color(0.98f, 0.66f, 0.32f, 0.95f);
        return new Color(0.96f, 0.86f, 0.44f, 0.94f);
    }

    /**
     * Renders a Project Zomboid-inspired vehicle instrument dashboard centered at the bottom.
     */
    private void renderCarDashboard(Car car, float centerX, float bottomY) {
        float dashW = 472f;
        float dashH = 112f;
        float x = centerX - dashW * 0.5f;
        float y = bottomY;

        // Dark charcoal automotive console bezel
        ui.drawRoundedPanel(batch, x, y, dashW, dashH,
                new Color(0.06f, 0.07f, 0.09f, 0.94f), new Color(0.34f, 0.39f, 0.46f, 0.90f));

        // 1. Left Analog Dial: Tachometer (0..6000 RPM)
        float rpmCx = x + 64f;
        float rpmCy = y + 58f;
        float rpmRadius = 40f;
        float rpmFrac = MathUtils.clamp(car.rpm / 6000f, 0f, 1f);
        drawAnalogDial(rpmCx, rpmCy, rpmRadius, rpmFrac, 6, 5, -1,
                "RPM", String.format("%.1f", car.rpm / 1000f), new Color(0.88f, 0.52f, 0.24f, 1f));

        // 2. Center Analog Dial: Speedometer (0..60 km/h, 20 km/h kill mark, 50 km/h limiter)
        float spdCx = x + 174f;
        float spdCy = y + 58f;
        float spdRadius = 45f;
        float absKmh = Math.abs(car.speedKmh);
        float spdFrac = MathUtils.clamp(absKmh / 60f, 0f, 1f);
        drawAnalogDial(spdCx, spdCy, spdRadius, spdFrac, 6, 5, 2,
                "KM/H", String.valueOf(Math.round(absKmh)),
                absKmh >= Car.KILL_SPEED_KMH ? new Color(0.98f, 0.36f, 0.26f, 1f) : new Color(0.95f, 0.92f, 0.72f, 1f));

        // Gear badge tucked at the bottom of the speedometer
        String gear = car.getGearLabel();
        Color gearBg = "R".equals(gear) ? new Color(0.55f, 0.20f, 0.18f, 0.96f)
                : "P".equals(gear) ? new Color(0.24f, 0.26f, 0.30f, 0.96f)
                : new Color(0.16f, 0.38f, 0.28f, 0.96f);
        ui.drawRoundedRect(batch, spdCx - 13f, y + 8f, 26f, 18f, gearBg, new Color(0.54f, 0.60f, 0.66f, 0.85f));
        drawCentered(ui.smallFont, gear, spdCx, y + 21f, new Color(0.96f, 0.96f, 0.94f, 1f));

        // 3. Right Instrument Cluster: Vehicle Title, Fuel Bar, Status Lamps, Controls Hint
        float rx = x + 236f;
        float rw = dashW - 250f;

        // Vehicle name + limiter tag
        ui.boldFont.setColor(0.92f, 0.94f, 0.96f, 1f);
        ui.boldFont.draw(batch, car.style.displayName.toUpperCase(), rx, y + dashH - 14f);
        ui.smallFont.setColor(0.62f, 0.68f, 0.74f, 1f);
        ui.smallFont.draw(batch, "LIMIT 50", rx + rw - 54f, y + dashH - 15f);

        // Fuel gauge bar (E — F)
        float fuelY = y + 66f;
        float fuelPct = MathUtils.clamp(car.fuel / 100f, 0f, 1f);
        ui.smallFont.setColor(0.86f, 0.42f, 0.32f, 1f);
        ui.smallFont.draw(batch, "E", rx, fuelY + 11f);
        ui.smallFont.setColor(0.56f, 0.86f, 0.62f, 1f);
        ui.smallFont.draw(batch, "F", rx + rw - 8f, fuelY + 11f);

        float barX = rx + 14f;
        float barW = rw - 28f;
        ui.drawRoundedRect(batch, barX, fuelY, barW, 11f,
                new Color(0.13f, 0.16f, 0.20f, 0.96f), new Color(0.36f, 0.42f, 0.48f, 0.85f));
        if (fuelPct > 0.01f) {
            Color fuelCol = fuelPct < 0.15f ? new Color(0.92f, 0.24f, 0.22f, 0.96f)
                    : fuelPct < 0.35f ? new Color(0.92f, 0.66f, 0.22f, 0.96f)
                    : new Color(0.34f, 0.76f, 0.48f, 0.96f);
            ui.drawRoundedRect(batch, barX + 1f, fuelY + 1f, Math.max(4f, (barW - 2f) * fuelPct), 9f, fuelCol, null);
        }

        // Three PZ-style dashboard warning/status lamps: ENG, LIGHTS, BRAKE
        float lampY = y + 34f;
        float lampW = (rw - 12f) / 3f;
        drawDashLamp(rx, lampY, lampW, 22f, "ENG",
                car.engineRunning, new Color(0.20f, 0.66f, 0.36f, 0.95f), new Color(0.68f, 0.20f, 0.18f, 0.85f));
        drawDashLamp(rx + lampW + 6f, lampY, lampW, 22f, "LIGHTS",
                car.headlightsOn, new Color(0.34f, 0.74f, 0.92f, 0.96f), new Color(0.16f, 0.19f, 0.24f, 0.92f));
        drawDashLamp(rx + (lampW + 6f) * 2f, lampY, lampW, 22f, "BRAKE",
                car.braking, new Color(0.90f, 0.22f, 0.20f, 0.96f), new Color(0.16f, 0.19f, 0.24f, 0.92f));

        // Compact driving controls hint along bottom right
        ui.smallFont.setColor(0.62f, 0.68f, 0.75f, 1f);
        ui.smallFont.draw(batch, "[L] Lights   [Space] Brake   [E] Exit", rx, y + 21f);
    }

    private void drawAnalogDial(float cx, float cy, float radius, float fraction,
                                int majorTicks, int redlineTick, int warnTick,
                                String unitLabel, String readout, Color needleCol) {
        // Dial background disc & metallic ring
        float dia = radius * 2f;
        batch.setColor(0.09f, 0.11f, 0.14f, 0.98f);
        batch.draw(ui.moodleCircle, cx - radius, cy - radius, dia, dia);
        batch.setColor(0.42f, 0.48f, 0.56f, 0.90f);
        batch.draw(ui.moodleRing, cx - radius, cy - radius, dia, dia);

        // Sweep from 225 deg (bottom-left) clockwise to -45 deg (bottom-right) = 270 deg span
        float startDeg = 225f;
        float spanDeg = 270f;

        // Tick marks around the arc
        for (int i = 0; i <= majorTicks; i++) {
            float t = i / (float) majorTicks;
            float deg = startDeg - t * spanDeg;
            float rad = deg * MathUtils.degreesToRadians;
            boolean isRed = redlineTick >= 0 && i >= redlineTick;
            boolean isWarn = warnTick >= 0 && i == warnTick;

            Color tickCol = isRed ? new Color(0.95f, 0.26f, 0.24f, 0.98f)
                    : isWarn ? new Color(0.96f, 0.72f, 0.24f, 0.96f)
                    : new Color(0.76f, 0.80f, 0.86f, 0.88f);
            float tickLen = (isRed || isWarn) ? 8.5f : 6.5f;
            float tickW = (isRed || isWarn) ? 2.4f : 1.8f;
            float innerR = radius - 3.5f - tickLen;
            float tx = cx + MathUtils.cos(rad) * innerR;
            float ty = cy + MathUtils.sin(rad) * innerR;

            batch.setColor(tickCol);
            batch.draw(textures.whitePixel,
                    tx, ty - tickW * 0.5f,
                    0f, tickW * 0.5f,
                    tickLen, tickW,
                    1f, 1f, deg,
                    0, 0, 1, 1, false, false);
        }

        // Rotating needle
        float needleDeg = startDeg - MathUtils.clamp(fraction, 0f, 1f) * spanDeg;
        float needleLen = radius - 10f;
        float needleW = 2.6f;
        batch.setColor(needleCol);
        batch.draw(textures.whitePixel,
                cx, cy - needleW * 0.5f,
                0f, needleW * 0.5f,
                needleLen, needleW,
                1f, 1f, needleDeg,
                0, 0, 1, 1, false, false);

        // Center hub cap
        batch.setColor(0.24f, 0.28f, 0.34f, 1f);
        batch.draw(ui.moodleCircle, cx - 5f, cy - 5f, 10f, 10f);
        batch.setColor(Color.WHITE);

        // Digital readout & unit label
        drawCentered(ui.boldFont, readout, cx, cy - 11f, new Color(0.96f, 0.96f, 0.94f, 1f));
        drawCentered(ui.smallFont, unitLabel, cx, cy + 16f, new Color(0.60f, 0.66f, 0.74f, 1f));
    }

    private void drawDashLamp(float x, float y, float w, float h, String label,
                              boolean active, Color activeCol, Color inactiveCol) {
        Color bg = active ? activeCol : inactiveCol;
        Color border = active ? new Color(0.94f, 0.96f, 0.98f, 0.85f) : new Color(0.32f, 0.36f, 0.42f, 0.72f);
        ui.drawRoundedRect(batch, x, y, w, h, bg, border);
        Color txtCol = active ? new Color(0.98f, 0.98f, 0.98f, 1f) : new Color(0.52f, 0.56f, 0.62f, 0.85f);
        drawCentered(ui.smallFont, label, x + w * 0.5f, y + 15f, txtCol);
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
