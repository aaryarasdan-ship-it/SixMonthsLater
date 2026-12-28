package com.sixmonthslater.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.MathUtils;
import com.sixmonthslater.entity.Player;
import com.sixmonthslater.math.IsoMath;
import com.sixmonthslater.settings.VideoSettings;
import com.sixmonthslater.world.GameWorld;

/**
 * Computes a raycast 2D line-of-sight cone:
 * - 200 degrees total (+-100 deg from facing), with NO 360-degree circle behind the player.
 * - 140 degrees focused center (+-70 deg): full brightness and full vision range.
 * - 30 degrees peripheral on each side (70..100 deg): slightly softer tint and shorter range.
 * - Solid walls, closed doors, and windows block the vision cone; walking up close to a
 *   window reveals the interior of that building.
 */
public class VisionSystem {
    public static final float FOCUSED_RANGE = 15.5f;
    public static final float PERIPHERAL_RANGE = 10.5f;

    public static final float FOCUSED_HALF_RAD = 70f * MathUtils.degreesToRadians;  // 140 deg focused
    public static final float TOTAL_HALF_RAD = 100f * MathUtils.degreesToRadians;   // 200 deg total (30 deg peripheral each side)

    private static final int FOCUSED_RAYS = 96;
    private static final int TOTAL_RAYS = 136;

    private final float[] focusedIsoX = new float[FOCUSED_RAYS];
    private final float[] focusedIsoY = new float[FOCUSED_RAYS];
    private final float[] totalIsoX = new float[TOTAL_RAYS];
    private final float[] totalIsoY = new float[TOTAL_RAYS];

    private float originIsoX;
    private float originIsoY;
    private float originWx;
    private float originWy;

    public void update(Player player, GameWorld world) {
        float px = player.pos.x;
        float py = player.pos.y;
        originWx = px;
        originWy = py;
        originIsoX = IsoMath.worldToIsoX(px, py);
        originIsoY = IsoMath.worldToIsoY(px, py);

        float flashBonus = player.inventory.flashlightOn ? 3.5f : 0f;
        if (player.isDriving() && player.currentCar.headlightsOn) {
            flashBonus = Math.max(flashBonus, 6.0f);
        }
        float focusedRange = FOCUSED_RANGE + flashBonus;

        // 1. Cast 200-degree total cone (focused + 30 deg peripheral on each side)
        for (int i = 0; i < TOTAL_RAYS; i++) {
            float frac = i / (float) (TOTAL_RAYS - 1);
            float relAngle = MathUtils.lerp(-TOTAL_HALF_RAD, TOTAL_HALF_RAD, frac);
            float angle = player.facingAngle + relAngle;
            float maxDist = getRangeForOffset(Math.abs(relAngle), flashBonus);

            float tx = px + MathUtils.cos(angle) * maxDist;
            float ty = py + MathUtils.sin(angle) * maxDist;
            float hitT = world.raycastVision(px, py, tx, ty);

            float finalDist = Math.min(maxDist, hitT * maxDist + 0.08f);
            float hx = px + MathUtils.cos(angle) * finalDist;
            float hy = py + MathUtils.sin(angle) * finalDist;

            totalIsoX[i] = IsoMath.worldToIsoX(hx, hy);
            totalIsoY[i] = IsoMath.worldToIsoY(hx, hy);
        }

        // 2. Cast 140-degree focused center cone
        for (int i = 0; i < FOCUSED_RAYS; i++) {
            float frac = i / (float) (FOCUSED_RAYS - 1);
            float relAngle = MathUtils.lerp(-FOCUSED_HALF_RAD, FOCUSED_HALF_RAD, frac);
            float angle = player.facingAngle + relAngle;

            float tx = px + MathUtils.cos(angle) * focusedRange;
            float ty = py + MathUtils.sin(angle) * focusedRange;
            float hitT = world.raycastVision(px, py, tx, ty);

            float finalDist = Math.min(focusedRange, hitT * focusedRange + 0.08f);
            float hx = px + MathUtils.cos(angle) * finalDist;
            float hy = py + MathUtils.sin(angle) * finalDist;

            focusedIsoX[i] = IsoMath.worldToIsoX(hx, hy);
            focusedIsoY[i] = IsoMath.worldToIsoY(hx, hy);
        }
    }

    private float getRangeForOffset(float absRelAngle, float flashBonus) {
        if (absRelAngle <= FOCUSED_HALF_RAD) {
            return FOCUSED_RANGE + flashBonus;
        }
        if (absRelAngle > TOTAL_HALF_RAD) {
            return 0f;
        }
        float pRange = PERIPHERAL_RANGE + flashBonus * 0.45f;
        float t = (absRelAngle - FOCUSED_HALF_RAD) / (TOTAL_HALF_RAD - FOCUSED_HALF_RAD);
        return MathUtils.lerp(pRange, pRange * 0.65f, t);
    }

    /**
     * Returns true if the world point (wx, wy) is inside the 200-degree vision cone
     * (without wall occlusion) OR inside a building currently being peeked through a window.
     */
    public boolean canSeePoint(Player player, GameWorld world, float wx, float wy) {
        if (world.peekedBuildingId != 0 && world.getBuildingIdAt(wx, wy) == world.peekedBuildingId) {
            return true;
        }

        float dx = wx - player.pos.x;
        float dy = wy - player.pos.y;
        float dist2 = dx * dx + dy * dy;
        float angle = MathUtils.atan2(dy, dx);
        float absDiff = Math.abs(IsoMath.angleDiff(player.facingAngle, angle));
        if (absDiff > TOTAL_HALF_RAD) {
            return false;
        }
        float flashBonus = player.inventory.flashlightOn ? 3.5f : 0f;
        if (player.isDriving() && player.currentCar.headlightsOn) {
            flashBonus = Math.max(flashBonus, 6.0f);
        }
        float maxRange = getRangeForOffset(absDiff, flashBonus);
        if (dist2 > maxRange * maxRange) {
            return false;
        }
        return world.hasLineOfSight(player.pos.x, player.pos.y, wx, wy);
    }

    /**
     * Renders two-tier daytime shading using the stencil buffer:
     * - Stencil 2 (140 deg focused cone + peeked building interior): crystal clear (0% shadow)
     * - Stencil 1 (30 deg peripheral wedges on each side): soft peripheral tint (16% shadow)
     * - Stencil 0 (outside 200 deg cone / behind walls): subtle daytime shadow (34% shadow)
     */
    public void renderDaytimeShadow(ShapeRenderer shapeRenderer, OrthographicCamera cam2d, GameWorld world, VideoSettings settings) {
        Gdx.gl.glEnable(GL20.GL_STENCIL_TEST);
        Gdx.gl.glStencilMask(0xFF);
        Gdx.gl.glClearStencil(0);
        Gdx.gl.glClear(GL20.GL_STENCIL_BUFFER_BIT);

        Gdx.gl.glColorMask(false, false, false, false);
        Gdx.gl.glDepthMask(false);

        shapeRenderer.setProjectionMatrix(cam2d.combined);

        // Step 1: Write 1 for the full 200-degree vision cone (includes both 30-deg peripheral flanks)
        Gdx.gl.glStencilFunc(GL20.GL_ALWAYS, 1, 0xFF);
        Gdx.gl.glStencilOp(GL20.GL_KEEP, GL20.GL_KEEP, GL20.GL_REPLACE);

        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);
        shapeRenderer.setColor(1f, 1f, 1f, 1f);
        for (int i = 0; i < TOTAL_RAYS - 1; i++) {
            shapeRenderer.triangle(
                    originIsoX, originIsoY,
                    totalIsoX[i], totalIsoY[i],
                    totalIsoX[i + 1], totalIsoY[i + 1]);
        }
        shapeRenderer.end();

        // Step 2: Write 2 for the 140-degree focused center cone (and peeked building interior)
        Gdx.gl.glStencilFunc(GL20.GL_ALWAYS, 2, 0xFF);
        Gdx.gl.glStencilOp(GL20.GL_KEEP, GL20.GL_KEEP, GL20.GL_REPLACE);

        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);
        shapeRenderer.setColor(1f, 1f, 1f, 1f);
        for (int i = 0; i < FOCUSED_RAYS - 1; i++) {
            shapeRenderer.triangle(
                    originIsoX, originIsoY,
                    focusedIsoX[i], focusedIsoY[i],
                    focusedIsoX[i + 1], focusedIsoY[i + 1]);
        }

        // If peeking through a window, reveal every floor tile of that building (bounded around player)
        if (world.peekedBuildingId != 0) {
            int bId = world.peekedBuildingId;
            int minX = MathUtils.clamp((int) originWx - 24, 0, GameWorld.WIDTH - 1);
            int maxX = MathUtils.clamp((int) originWx + 24, 0, GameWorld.WIDTH - 1);
            int minY = MathUtils.clamp((int) originWy - 24, 0, GameWorld.HEIGHT - 1);
            int maxY = MathUtils.clamp((int) originWy + 24, 0, GameWorld.HEIGHT - 1);
            for (int x = minX; x <= maxX; x++) {
                for (int y = minY; y <= maxY; y++) {
                    if (world.buildingIds[x][y] == bId) {
                        float topX = IsoMath.worldToIsoX(x, y);
                        float topY = IsoMath.worldToIsoY(x, y);
                        float rightX = topX + IsoMath.HALF_TILE_W;
                        float rightY = topY - IsoMath.HALF_TILE_H;
                        float leftX = topX - IsoMath.HALF_TILE_W;
                        float leftY = topY - IsoMath.HALF_TILE_H;
                        float botX = topX;
                        float botY = topY - IsoMath.TILE_H;
                        shapeRenderer.triangle(topX, topY, rightX, rightY, botX, botY);
                        shapeRenderer.triangle(topX, topY, botX, botY, leftX, leftY);
                    }
                }
            }
        }
        shapeRenderer.end();

        // Step 3: Draw subtle daytime overlays based on stencil tier
        Gdx.gl.glColorMask(true, true, true, true);
        Gdx.gl.glStencilMask(0x00);
        Gdx.gl.glStencilOp(GL20.GL_KEEP, GL20.GL_KEEP, GL20.GL_KEEP);
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);

        float halfW = cam2d.viewportWidth * cam2d.zoom * 0.6f;
        float halfH = cam2d.viewportHeight * cam2d.zoom * 0.6f;
        float rx = cam2d.position.x - halfW;
        float ry = cam2d.position.y - halfH;
        float rw = halfW * 2f;
        float rh = halfH * 2f;

        // Peripheral bands (stencil == 1): light tint
        Gdx.gl.glStencilFunc(GL20.GL_EQUAL, 1, 0xFF);
        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);
        shapeRenderer.setColor(0.07f, 0.10f, 0.15f, settings.getPeripheralShadowAlpha());
        shapeRenderer.rect(rx, ry, rw, rh);
        shapeRenderer.end();

        // Outside vision (stencil == 0): subtle daytime shadow
        Gdx.gl.glStencilFunc(GL20.GL_EQUAL, 0, 0xFF);
        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);
        shapeRenderer.setColor(0.07f, 0.10f, 0.15f, settings.getShadowAlpha());
        shapeRenderer.rect(rx, ry, rw, rh);
        shapeRenderer.end();

        Gdx.gl.glStencilMask(0xFF);
        Gdx.gl.glDisable(GL20.GL_STENCIL_TEST);
        Gdx.gl.glDepthMask(true);
    }
}
