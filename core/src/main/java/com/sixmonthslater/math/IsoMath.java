package com.sixmonthslater.math;

import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.Vector3;

/**
 * Exact 2:1 isometric projection math shared between the 2D isometric world
 * (SpriteBatch) and the 3D orthographic character/zombie renderer (ModelBatch).
 *
 * World ground coordinates are (wx, wy) in tile units.
 * In 3D space: X = wx, Y = height (wz), Z = wy.
 */
public final class IsoMath {
    public static final float TILE_W = 64f;
    public static final float TILE_H = 32f;
    public static final float HALF_TILE_W = TILE_W * 0.5f;
    public static final float HALF_TILE_H = TILE_H * 0.5f;

    /**
     * Exact pixel scale of 1 unit in the 3D orthographic camera so that any 3D point
     * (wx, 0, wy) lands on the exact same pixel as worldToIso(wx, wy).
     */
    public static final float SQRT2 = (float) Math.sqrt(2.0);
    public static final float ORTHO_PIXELS_PER_UNIT = HALF_TILE_W * SQRT2;

    /**
     * Vertical camera offset ratio k = sqrt(2/3) gives a 30-degree elevation angle,
     * which yields an exact 2:1 isometric projection ratio.
     */
    public static final float CAM3D_HEIGHT_RATIO = (float) Math.sqrt(2.0 / 3.0);
    public static final float CAM3D_DIST = 30f;

    /**
     * Screen pixel height of 1.0 vertical world unit (wz = 1).
     */
    public static final float VERTICAL_PIXELS_PER_UNIT = (float) (Math.sqrt(3.0) * 0.5) * ORTHO_PIXELS_PER_UNIT;

    private IsoMath() {}

    public static Vector2 worldToIso(float wx, float wy, Vector2 out) {
        out.x = (wx - wy) * HALF_TILE_W;
        out.y = -(wx + wy) * HALF_TILE_H;
        return out;
    }

    public static float worldToIsoX(float wx, float wy) {
        return (wx - wy) * HALF_TILE_W;
    }

    public static float worldToIsoY(float wx, float wy) {
        return -(wx + wy) * HALF_TILE_H;
    }

    public static Vector2 isoToWorld(float isoX, float isoY, Vector2 out) {
        float a = isoX / HALF_TILE_W;
        float b = -isoY / HALF_TILE_H;
        out.x = (a + b) * 0.5f;
        out.y = (b - a) * 0.5f;
        return out;
    }

    /**
     * Converts screen-space WASD input (right = +X, up = +Y) into normalized world-space movement.
     */
    public static Vector2 screenInputToWorldDir(float screenX, float screenY, Vector2 out) {
        // Screen right (+X) => (+wx, -wy)
        // Screen up (+Y)    => (-wx, -wy)
        out.x = screenX - screenY;
        out.y = -screenX - screenY;
        if (out.len2() > 0.0001f) {
            out.nor();
        }
        return out;
    }

    /**
     * Synchronizes both the 2D isometric camera and the 3D orthographic camera
     * so they frame the exact same world center (cx, cy) at the exact same zoom.
     */
    public static void syncCameras(OrthographicCamera cam2d, OrthographicCamera cam3d,
                                   float centerWx, float centerWy, float zoom,
                                   float viewportW, float viewportH) {
        cam2d.viewportWidth = viewportW;
        cam2d.viewportHeight = viewportH;
        cam2d.zoom = zoom;
        cam2d.position.set(worldToIsoX(centerWx, centerWy), worldToIsoY(centerWx, centerWy), 0f);
        cam2d.update();

        cam3d.viewportWidth = viewportW / ORTHO_PIXELS_PER_UNIT;
        cam3d.viewportHeight = viewportH / ORTHO_PIXELS_PER_UNIT;
        cam3d.zoom = zoom;
        cam3d.near = 0.1f;
        cam3d.far = 200f;
        cam3d.up.set(0f, 1f, 0f);
        cam3d.position.set(centerWx + CAM3D_DIST, CAM3D_DIST * CAM3D_HEIGHT_RATIO, centerWy + CAM3D_DIST);
        cam3d.lookAt(centerWx, 0f, centerWy);
        cam3d.update();
    }

    /**
     * Unprojects screen pixel coordinates (from Gdx.input.getX/Y) onto the world ground plane (wx, wy).
     */
    public static Vector2 screenToWorld(OrthographicCamera cam2d, float screenX, float screenY,
                                        Vector3 tmp3, Vector2 out) {
        tmp3.set(screenX, screenY, 0f);
        cam2d.unproject(tmp3);
        return isoToWorld(tmp3.x, tmp3.y, out);
    }

    /**
     * Isometric depth key for back-to-front painter's sorting.
     * Smaller values are further back (higher on screen); larger values are closer to the camera.
     */
    public static float depthKey(float wx, float wy) {
        return wx + wy;
    }

    /**
     * Shortest signed angular difference from angleA to angleB in radians [-PI, PI].
     */
    public static float angleDiff(float from, float to) {
        float diff = (to - from) % ((float) Math.PI * 2f);
        if (diff > Math.PI) diff -= (float) (Math.PI * 2.0);
        if (diff < -Math.PI) diff += (float) (Math.PI * 2.0);
        return diff;
    }

    /**
     * Smoothly rotates 'current' toward 'target' at up to maxStep radians.
     */
    public static float rotateToward(float current, float target, float maxStep) {
        float diff = angleDiff(current, target);
        if (Math.abs(diff) <= maxStep) {
            return target;
        }
        return current + Math.signum(diff) * maxStep;
    }
}
