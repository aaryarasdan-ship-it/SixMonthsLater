package com.sixmonthslater.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g3d.ModelBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Disposable;
import com.sixmonthslater.entity.Car;
import com.sixmonthslater.entity.Player;
import com.sixmonthslater.entity.Zombie;
import com.sixmonthslater.math.IsoMath;
import com.sixmonthslater.settings.VideoSettings;
import com.sixmonthslater.world.BloodDecal;
import com.sixmonthslater.world.GameWorld;
import com.sixmonthslater.world.HitParticle;
import com.sixmonthslater.world.Prop;
import com.sixmonthslater.world.WallSegment;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Coordinates the hybrid 2D isometric world + 3D character/zombie rendering pipeline
 * with back-to-front painter's depth interleaving and daytime vision cone shading.
 */
public class WorldRenderer implements Disposable {
    private static class RenderItem {
        enum Kind { WALL, PROP, PLAYER, ZOMBIE, CAR }
        Kind kind;
        float depth;
        WallSegment wall;
        Prop prop;
        Player player;
        Zombie zombie;
        Car car;
    }

    private final SpriteBatch spriteBatch;
    private final ModelBatch modelBatch;
    private final ShapeRenderer shapeRenderer;
    private final WorldTextures textures;
    private final Humanoid3DRenderer humanoid3D;
    private final Car3DRenderer car3D;
    private final List<RenderItem> renderList = new ArrayList<>(512);
    private final Comparator<RenderItem> depthComparator = (a, b) -> Float.compare(a.depth, b.depth);
    private final Vector2 tmpCorner = new Vector2();

    public WorldRenderer(WorldTextures textures) {
        this.textures = textures;
        this.spriteBatch = new SpriteBatch();
        this.modelBatch = new ModelBatch();
        this.shapeRenderer = new ShapeRenderer();
        this.humanoid3D = new Humanoid3DRenderer();
        this.car3D = new Car3DRenderer();
    }

    public void render(GameWorld world, Player player, List<Zombie> zombies,
                       VisionSystem vision, VideoSettings settings, OrthographicCamera cam2d, OrthographicCamera cam3d,
                       float mouseWorldX, float mouseWorldY) {
        // Compute visible world tile bounds from the 4 corners of cam2d
        float halfW = cam2d.viewportWidth * cam2d.zoom * 0.5f + 96f;
        float halfH = cam2d.viewportHeight * cam2d.zoom * 0.5f + 128f;
        float minIsoX = cam2d.position.x - halfW;
        float maxIsoX = cam2d.position.x + halfW;
        float minIsoY = cam2d.position.y - halfH;
        float maxIsoY = cam2d.position.y + halfH;

        float minWx = Float.MAX_VALUE, maxWx = -Float.MAX_VALUE;
        float minWy = Float.MAX_VALUE, maxWy = -Float.MAX_VALUE;
        float[][] corners = {{minIsoX, minIsoY}, {maxIsoX, minIsoY}, {minIsoX, maxIsoY}, {maxIsoX, maxIsoY}};
        for (float[] c : corners) {
            IsoMath.isoToWorld(c[0], c[1], tmpCorner);
            if (tmpCorner.x < minWx) minWx = tmpCorner.x;
            if (tmpCorner.x > maxWx) maxWx = tmpCorner.x;
            if (tmpCorner.y < minWy) minWy = tmpCorner.y;
            if (tmpCorner.y > maxWy) maxWy = tmpCorner.y;
        }
        int minTileX = MathUtils.clamp((int) Math.floor(minWx) - 3, 0, GameWorld.WIDTH - 1);
        int maxTileX = MathUtils.clamp((int) Math.ceil(maxWx) + 3, 0, GameWorld.WIDTH - 1);
        int minTileY = MathUtils.clamp((int) Math.floor(minWy) - 3, 0, GameWorld.HEIGHT - 1);
        int maxTileY = MathUtils.clamp((int) Math.ceil(maxWy) + 3, 0, GameWorld.HEIGHT - 1);

        // PASS 1: Viewport-Culled 2D Isometric Ground Tiles, Blood Decals, Contact Shadows
        spriteBatch.setProjectionMatrix(cam2d.combined);
        spriteBatch.begin();

        for (int x = minTileX; x <= maxTileX; x++) {
            for (int y = minTileY; y <= maxTileY; y++) {
                float isoX = IsoMath.worldToIsoX(x, y);
                float isoY = IsoMath.worldToIsoY(x, y);
                Texture tileTex = textures.groundTiles.get(world.tiles[x][y]);
                spriteBatch.setColor(Color.WHITE);
                spriteBatch.draw(tileTex, isoX - IsoMath.HALF_TILE_W, isoY - IsoMath.TILE_H, IsoMath.TILE_W, IsoMath.TILE_H);
            }
        }

        // Blood splatters on ground (culled)
        for (BloodDecal decal : world.bloodDecals) {
            if (decal.x < minTileX || decal.x > maxTileX || decal.y < minTileY || decal.y > maxTileY) continue;
            float isoX = IsoMath.worldToIsoX(decal.x, decal.y);
            float isoY = IsoMath.worldToIsoY(decal.x, decal.y);
            Texture bt = textures.bloodTextures[decal.variant];
            float w = bt.getWidth() * decal.scale;
            float h = bt.getHeight() * decal.scale;
            spriteBatch.setColor(1f, 1f, 1f, decal.alpha);
            spriteBatch.draw(bt, isoX - w * 0.5f, isoY - h * 0.5f, w, h);
        }

        // Ground contact shadows under entities & 3D cars
        if (!player.isDriving()) {
            drawEntityShadow(player.pos.x, player.pos.y, 1.0f, 1.0f);
        }
        for (Car c : world.cars) {
            if (c.pos.x >= minTileX - 2 && c.pos.x <= maxTileX + 2
                    && c.pos.y >= minTileY - 2 && c.pos.y <= maxTileY + 2) {
                drawEntityShadow(c.pos.x, c.pos.y, 2.35f, 0.85f);
            }
        }
        for (Zombie z : zombies) {
            if (z.visibilityAlpha > 0.02f
                    && z.pos.x >= minTileX && z.pos.x <= maxTileX
                    && z.pos.y >= minTileY && z.pos.y <= maxTileY) {
                float s = z.proneAmount > 0.5f ? 1.35f : 0.95f;
                drawEntityShadow(z.pos.x, z.pos.y, s, z.visibilityAlpha);
            }
        }
        spriteBatch.setColor(Color.WHITE);
        spriteBatch.end();

        // Aiming ground indicator (only visible when aiming!)
        if (player.aiming && player.alive) {
            renderAimIndicator(player, mouseWorldX, mouseWorldY, cam2d);
        }

        // PASS 2: Depth-Sorted Interleaving of Visible 2D Walls/Props and 3D Characters/Zombies
        buildRenderList(world, player, zombies, minTileX, maxTileX, minTileY, maxTileY);

        boolean batch2DOpen = false;
        boolean batch3DOpen = false;

        for (int i = 0; i < renderList.size(); i++) {
            RenderItem item = renderList.get(i);
            boolean is3D = (item.kind == RenderItem.Kind.PLAYER
                    || item.kind == RenderItem.Kind.ZOMBIE
                    || item.kind == RenderItem.Kind.CAR);

            if (is3D) {
                if (batch2DOpen) {
                    spriteBatch.end();
                    batch2DOpen = false;
                }
                if (!batch3DOpen) {
                    Gdx.gl.glClear(GL20.GL_DEPTH_BUFFER_BIT);
                    modelBatch.begin(cam3d);
                    batch3DOpen = true;
                }
                if (item.kind == RenderItem.Kind.PLAYER) {
                    humanoid3D.renderPlayer(modelBatch, item.player);
                } else if (item.kind == RenderItem.Kind.ZOMBIE) {
                    humanoid3D.renderZombie(modelBatch, item.zombie);
                } else {
                    car3D.renderCar(modelBatch, item.car);
                }
            } else {
                if (batch3DOpen) {
                    modelBatch.end();
                    batch3DOpen = false;
                }
                if (!batch2DOpen) {
                    spriteBatch.setProjectionMatrix(cam2d.combined);
                    spriteBatch.begin();
                    batch2DOpen = true;
                }
                if (item.kind == RenderItem.Kind.WALL) {
                    drawWall(item.wall, world);
                } else if (item.kind == RenderItem.Kind.PROP) {
                    drawProp(item.prop);
                }
            }
        }

        if (batch3DOpen) modelBatch.end();
        if (batch2DOpen) spriteBatch.end();

        // PASS 2.5: Building Roofs (elevated for 2-story buildings; fade when inside or peeking)
        spriteBatch.setProjectionMatrix(cam2d.combined);
        spriteBatch.begin();
        for (int x = minTileX; x <= maxTileX; x++) {
            for (int y = minTileY; y <= maxTileY; y++) {
                int bId = world.buildingIds[x][y];
                if (bId <= 0 || bId >= world.buildingRoofAlpha.length) continue;
                float rAlpha = world.buildingRoofAlpha[bId];
                if (rAlpha <= 0.01f) continue;

                int stories = world.buildingStories[bId];
                float isoX = IsoMath.worldToIsoX(x, y);
                float isoY = IsoMath.worldToIsoY(x, y) + WorldTextures.WALL_HEIGHT_PX * stories;
                int style = world.buildingRoofStyle[bId];
                Texture roofTex = textures.roofTextures[style % textures.roofTextures.length];
                spriteBatch.setColor(1f, 1f, 1f, rAlpha);
                spriteBatch.draw(roofTex, isoX - IsoMath.HALF_TILE_W, isoY - IsoMath.TILE_H, IsoMath.TILE_W, IsoMath.TILE_H);
            }
        }
        spriteBatch.setColor(Color.WHITE);
        spriteBatch.end();

        // PASS 3: Combat Arcs & Hit Particles
        renderCombatVisuals(world, player, cam2d);

        // PASS 4: Daytime Vision Cone / Fog-of-War Shadow
        vision.renderDaytimeShadow(shapeRenderer, cam2d, world, settings);
    }

    private void drawEntityShadow(float wx, float wy, float scale, float alpha) {
        float isoX = IsoMath.worldToIsoX(wx, wy);
        float isoY = IsoMath.worldToIsoY(wx, wy);
        float w = 36f * scale;
        float h = 18f * scale;
        spriteBatch.setColor(1f, 1f, 1f, alpha);
        spriteBatch.draw(textures.shadowCircle, isoX - w * 0.5f, isoY - h * 0.5f, w, h);
    }

    private void drawWall(WallSegment wall, GameWorld world) {
        Texture tex = textures.getWallTexture(wall);
        if (tex == null) return;
        float isoX = IsoMath.worldToIsoX(wall.tileX, wall.tileY);
        float isoY = IsoMath.worldToIsoY(wall.tileX, wall.tileY);
        float drawX = (wall.orientation == WallSegment.Orientation.NORTH)
                ? (isoX - 1f) : (isoX - IsoMath.HALF_TILE_W - 1f);

        spriteBatch.setColor(1f, 1f, 1f, wall.currentAlpha);
        spriteBatch.draw(tex, drawX, isoY - IsoMath.HALF_TILE_H, WorldTextures.WALL_TEX_W, WorldTextures.WALL_TEX_H);

        // Render second-story exterior facade on 2-story buildings (fades out with roof)
        if (wall.buildingId > 0 && wall.buildingId < world.buildingStories.length
                && wall.style != WallSegment.Style.INTERIOR && wall.style != WallSegment.Style.FENCE
                && world.buildingStories[wall.buildingId] >= 2) {
            float upperAlpha = world.buildingRoofAlpha[wall.buildingId];
            if (upperAlpha > 0.01f) {
                Texture upperTex = textures.getUpperStoryWallTexture(wall);
                if (upperTex != null) {
                    spriteBatch.setColor(0.95f, 0.95f, 0.97f, upperAlpha);
                    spriteBatch.draw(upperTex, drawX, isoY - IsoMath.HALF_TILE_H + WorldTextures.WALL_HEIGHT_PX,
                            WorldTextures.WALL_TEX_W, WorldTextures.WALL_TEX_H);
                }
            }
        }
        spriteBatch.setColor(Color.WHITE);
    }

    private void drawProp(Prop prop) {
        Texture tex = textures.propTextures.get(prop.type);
        if (tex == null) return;
        float isoX = IsoMath.worldToIsoX(prop.x, prop.y);
        float isoY = IsoMath.worldToIsoY(prop.x, prop.y);
        spriteBatch.setColor(Color.WHITE);
        spriteBatch.draw(tex, isoX - tex.getWidth() * 0.5f, isoY - 12f);
    }

    private void buildRenderList(GameWorld world, Player player, List<Zombie> zombies,
                                 int minTileX, int maxTileX, int minTileY, int maxTileY) {
        renderList.clear();

        int minCx = world.chunkX(minTileX);
        int maxCx = world.chunkX(maxTileX);
        int minCy = world.chunkY(minTileY);
        int maxCy = world.chunkY(maxTileY);

        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int cy = minCy; cy <= maxCy; cy++) {
                List<WallSegment> wb = world.wallChunks[cx][cy];
                for (int i = 0; i < wb.size(); i++) {
                    WallSegment w = wb.get(i);
                    if (w.tileX < minTileX || w.tileX > maxTileX || w.tileY < minTileY || w.tileY > maxTileY) continue;
                    RenderItem item = new RenderItem();
                    item.kind = RenderItem.Kind.WALL;
                    item.wall = w;
                    item.depth = w.depthKey();
                    renderList.add(item);
                }

                List<Prop> pb = world.propChunks[cx][cy];
                for (int i = 0; i < pb.size(); i++) {
                    Prop p = pb.get(i);
                    if (p.x < minTileX || p.x > maxTileX || p.y < minTileY || p.y > maxTileY) continue;
                    RenderItem item = new RenderItem();
                    item.kind = RenderItem.Kind.PROP;
                    item.prop = p;
                    item.depth = p.depthKey();
                    renderList.add(item);
                }
            }
        }

        if (!player.isDriving()) {
            RenderItem pItem = new RenderItem();
            pItem.kind = RenderItem.Kind.PLAYER;
            pItem.player = player;
            pItem.depth = player.depthKey();
            renderList.add(pItem);
        }

        for (Car c : world.cars) {
            if (c.pos.x < minTileX - 2 || c.pos.x > maxTileX + 2 || c.pos.y < minTileY - 2 || c.pos.y > maxTileY + 2) continue;
            RenderItem cItem = new RenderItem();
            cItem.kind = RenderItem.Kind.CAR;
            cItem.car = c;
            cItem.depth = c.depthKey();
            renderList.add(cItem);
        }

        for (Zombie z : zombies) {
            if (z.visibilityAlpha <= 0.02f) continue;
            if (z.pos.x < minTileX || z.pos.x > maxTileX || z.pos.y < minTileY || z.pos.y > maxTileY) continue;
            RenderItem zItem = new RenderItem();
            zItem.kind = RenderItem.Kind.ZOMBIE;
            zItem.zombie = z;
            zItem.depth = z.depthKey() - z.proneAmount * 0.35f;
            renderList.add(zItem);
        }

        renderList.sort(depthComparator);
    }

    private void renderAimIndicator(Player player, float mouseWorldX, float mouseWorldY, OrthographicCamera cam2d) {
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        shapeRenderer.setProjectionMatrix(cam2d.combined);

        float pIsoX = IsoMath.worldToIsoX(player.pos.x, player.pos.y);
        float pIsoY = IsoMath.worldToIsoY(player.pos.x, player.pos.y);
        float mIsoX = IsoMath.worldToIsoX(mouseWorldX, mouseWorldY);
        float mIsoY = IsoMath.worldToIsoY(mouseWorldX, mouseWorldY);

        // Subtle aim line and isometric reticle on ground
        shapeRenderer.begin(ShapeRenderer.ShapeType.Line);
        shapeRenderer.setColor(0.95f, 0.90f, 0.55f, 0.40f);
        shapeRenderer.line(pIsoX, pIsoY, mIsoX, mIsoY);

        // Isometric ground circle under cursor
        shapeRenderer.setColor(0.98f, 0.85f, 0.35f, 0.72f);
        int segs = 20;
        for (int i = 0; i < segs; i++) {
            float a1 = (i / (float) segs) * MathUtils.PI2;
            float a2 = ((i + 1) / (float) segs) * MathUtils.PI2;
            shapeRenderer.line(
                    mIsoX + MathUtils.cos(a1) * 14f, mIsoY + MathUtils.sin(a1) * 7f,
                    mIsoX + MathUtils.cos(a2) * 14f, mIsoY + MathUtils.sin(a2) * 7f);
        }
        shapeRenderer.end();
    }

    private void renderCombatVisuals(GameWorld world, Player player, OrthographicCamera cam2d) {
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        shapeRenderer.setProjectionMatrix(cam2d.combined);

        // Melee swing arc feedback
        if (player.attackArcVisualTimer > 0f) {
            float alpha = (player.attackArcVisualTimer / 0.22f) * 0.42f;
            drawWorldArc(player.pos.x, player.pos.y, player.lastActionAngle, 1.55f, 0.90f,
                    new Color(0.98f, 0.92f, 0.72f, alpha));
        }

        // Shove shockwave arc feedback
        if (player.shoveArcVisualTimer > 0f) {
            float progress = 1f - (player.shoveArcVisualTimer / 0.20f);
            float alpha = (1f - progress) * 0.48f;
            drawWorldArc(player.pos.x, player.pos.y, player.lastActionAngle, 0.65f + progress * 0.95f, 1.05f,
                    new Color(0.75f, 0.88f, 0.98f, alpha));
        }

        // Hit / blood / dust particles
        if (!world.particles.isEmpty()) {
            shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);
            for (HitParticle p : world.particles) {
                float isoX = IsoMath.worldToIsoX(p.x, p.y);
                float isoY = IsoMath.worldToIsoY(p.x, p.y) + p.z * IsoMath.VERTICAL_PIXELS_PER_UNIT;
                float a = MathUtils.clamp(p.life / p.maxLife, 0f, 1f);
                if (p.isBlood) {
                    shapeRenderer.setColor(0.65f, 0.06f, 0.06f, a);
                } else {
                    shapeRenderer.setColor(0.82f, 0.80f, 0.74f, a * 0.8f);
                }
                shapeRenderer.circle(isoX, isoY, p.size * 0.5f, 8);
            }
            shapeRenderer.end();
        }
    }

    private void drawWorldArc(float cx, float cy, float centerAngle, float radius, float halfSpan, Color color) {
        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);
        shapeRenderer.setColor(color);
        int steps = 12;
        float ox = IsoMath.worldToIsoX(cx, cy);
        float oy = IsoMath.worldToIsoY(cx, cy) + 18f;
        for (int i = 0; i < steps; i++) {
            float a1 = centerAngle - halfSpan + (i / (float) steps) * (halfSpan * 2f);
            float a2 = centerAngle - halfSpan + ((i + 1) / (float) steps) * (halfSpan * 2f);
            float x1 = IsoMath.worldToIsoX(cx + MathUtils.cos(a1) * radius, cy + MathUtils.sin(a1) * radius);
            float y1 = IsoMath.worldToIsoY(cx + MathUtils.cos(a1) * radius, cy + MathUtils.sin(a1) * radius) + 18f;
            float x2 = IsoMath.worldToIsoX(cx + MathUtils.cos(a2) * radius, cy + MathUtils.sin(a2) * radius);
            float y2 = IsoMath.worldToIsoY(cx + MathUtils.cos(a2) * radius, cy + MathUtils.sin(a2) * radius) + 18f;
            shapeRenderer.triangle(ox, oy, x1, y1, x2, y2);
        }
        shapeRenderer.end();
    }

    @Override
    public void dispose() {
        spriteBatch.dispose();
        modelBatch.dispose();
        shapeRenderer.dispose();
        humanoid3D.dispose();
        car3D.dispose();
    }
}
