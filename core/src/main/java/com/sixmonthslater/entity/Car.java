package com.sixmonthslater.entity;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.sixmonthslater.world.GameWorld;

import java.util.List;

/**
 * Drivable 3D vehicle with 50 km/h speed limiter, fuel, headlights,
 * wall collision, and zombie impact physics (>=20 km/h kills, <20 km/h knocks down).
 */
public class Car {
    public enum BodyStyle {
        SEDAN("Sedan", 2.35f, 1.12f, 0.42f, 0.34f),
        WAGON("Station Wagon", 2.55f, 1.14f, 0.44f, 0.36f),
        PICKUP("Pickup Truck", 2.58f, 1.18f, 0.48f, 0.38f),
        SUV("SUV", 2.45f, 1.20f, 0.50f, 0.40f);

        public final String displayName;
        public final float length;
        public final float width;
        public final float bodyHeight;
        public final float cabinHeight;

        BodyStyle(String displayName, float length, float width, float bodyHeight, float cabinHeight) {
            this.displayName = displayName;
            this.length = length;
            this.width = width;
            this.bodyHeight = bodyHeight;
            this.cabinHeight = cabinHeight;
        }
    }

    public static final float MAX_FORWARD_KMH = 50.0f;
    public static final float MAX_REVERSE_KMH = -18.0f;
    public static final float KILL_SPEED_KMH = 20.0f;
    /** 1 km/h ≈ 0.185 world tiles/sec (1 tile ≈ 1.5 meters) */
    public static final float KMH_TO_TILES_PER_SEC = 0.185f;

    public final int id;
    public final BodyStyle style;
    public final Color bodyColor;

    public final Vector2 pos = new Vector2();
    /** World heading in radians: 0 = +wx, PI/2 = +wy */
    public float heading = 0f;
    /** Current signed speed in km/h (+ forward, - reverse) */
    public float speedKmh = 0f;
    public float steerAngle = 0f;

    public boolean engineRunning = false;
    public boolean headlightsOn = false;
    public boolean braking = false;
    public float fuel = 80f;      // 0..100
    public float condition = 100f; // 0..100
    public float rpm = 800f;      // 0..6000

    /** Subtle visual suspension pitch/roll for lively 3D driving feel */
    public float pitchTilt = 0f;
    public float rollTilt = 0f;

    private final Vector2 tmpFront = new Vector2();
    private final Vector2 tmpRear = new Vector2();

    public Car(int id, float x, float y, float heading, BodyStyle style, Color bodyColor, float initialFuel) {
        this.id = id;
        this.pos.set(x, y);
        this.heading = heading;
        this.style = style;
        this.bodyColor = new Color(bodyColor);
        this.fuel = MathUtils.clamp(initialFuel, 15f, 100f);
    }

    public void updateDriving(float dt, float throttle, float steerInput, boolean handbrake,
                              Player driver, GameWorld world, List<Zombie> zombies, float[] shakeOut) {
        if (fuel <= 0f) {
            engineRunning = false;
        }

        braking = handbrake || (throttle < 0f && speedKmh > 1.5f) || (throttle > 0f && speedKmh < -1.5f);

        float targetPitch = 0f;
        if (engineRunning && fuel > 0f) {
            if (handbrake) {
                speedKmh = moveTowardZero(speedKmh, 62f * dt);
                targetPitch = Math.signum(speedKmh) * 3.5f;
            } else if (throttle > 0f) {
                if (speedKmh < -1f) {
                    speedKmh = Math.min(0f, speedKmh + 58f * dt);
                } else {
                    // Smooth acceleration curve up to 50 km/h speed limiter
                    float accel = MathUtils.lerp(28f, 12f, MathUtils.clamp(speedKmh / MAX_FORWARD_KMH, 0f, 1f));
                    speedKmh = Math.min(MAX_FORWARD_KMH, speedKmh + accel * dt);
                    targetPitch = -2.2f;
                }
            } else if (throttle < 0f) {
                if (speedKmh > 1f) {
                    speedKmh = Math.max(0f, speedKmh - 56f * dt);
                    targetPitch = 3.2f;
                } else {
                    speedKmh = Math.max(MAX_REVERSE_KMH, speedKmh - 20f * dt);
                    targetPitch = 1.6f;
                }
            } else {
                // Natural coasting drag
                speedKmh = moveTowardZero(speedKmh, 11f * dt);
            }

            // Fuel consumption proportional to throttle + idle
            float burn = (Math.abs(throttle) > 0.1f ? 0.14f : 0.015f) * dt;
            fuel = Math.max(0f, fuel - burn);
        } else {
            speedKmh = moveTowardZero(speedKmh, 16f * dt);
        }

        // Clamp strictly to speed limiter
        speedKmh = MathUtils.clamp(speedKmh, MAX_REVERSE_KMH, MAX_FORWARD_KMH);

        // Steering scales with speed (realistic turning radius, reversed when backing up)
        steerAngle += (steerInput - steerAngle) * Math.min(1f, 10f * dt);
        float absSpeed = Math.abs(speedKmh);
        if (absSpeed > 0.4f) {
            float speedFactor = MathUtils.clamp(absSpeed / 14f, 0.25f, 1.0f);
            float highSpeedDamp = MathUtils.lerp(1.0f, 0.72f, absSpeed / MAX_FORWARD_KMH);
            float dirSign = speedKmh >= 0f ? 1f : -1f;
            // In our isometric world (+wx down-right, +wy down-left), right turn increases angle in screen?
            // Let's check: facingAngle=0 (+wx) is down-right, facingAngle=PI/2 (+wy) is down-left.
            // So increasing heading rotates CLOCKWISE on screen (turning RIGHT)!
            heading += steerAngle * dirSign * 2.55f * speedFactor * highSpeedDamp * dt;
        }

        // Smooth visual suspension tilt
        pitchTilt += (targetPitch - pitchTilt) * Math.min(1f, 8f * dt);
        float targetRoll = steerAngle * MathUtils.clamp(speedKmh / 35f, -1f, 1f) * 3.8f;
        rollTilt += (targetRoll - rollTilt) * Math.min(1f, 8f * dt);

        // Simulated RPM for tachometer
        float targetRpm = !engineRunning ? 0f
                : (900f + (absSpeed / MAX_FORWARD_KMH) * 4100f + (Math.abs(throttle) > 0.1f ? 650f : 0f));
        rpm += (targetRpm - rpm) * Math.min(1f, 7f * dt);

        // Integrate position
        float worldSpeed = speedKmh * KMH_TO_TILES_PER_SEC;
        float prevX = pos.x;
        float prevY = pos.y;
        pos.x += MathUtils.cos(heading) * worldSpeed * dt;
        pos.y += MathUtils.sin(heading) * worldSpeed * dt;

        // Multi-circle car collision against walls & props
        boolean hitObstacle = resolveCarWorldCollision(world);
        if (hitObstacle && absSpeed > 10f) {
            float impact = MathUtils.clamp(absSpeed / MAX_FORWARD_KMH, 0.2f, 1f);
            condition = Math.max(10f, condition - impact * 4.5f);
            speedKmh *= 0.35f;
            if (shakeOut != null) shakeOut[0] = Math.max(shakeOut[0], 0.18f * impact);
        }

        // Sync driver position & facing with car
        if (driver != null) {
            driver.pos.set(pos);
            driver.facingAngle = heading;
            driver.vel.set((pos.x - prevX) / Math.max(0.001f, dt), (pos.y - prevY) / Math.max(0.001f, dt));
            driver.currentNoiseRadius = engineRunning
                    ? Math.max(driver.currentNoiseRadius, 7.5f + (absSpeed / MAX_FORWARD_KMH) * 14f)
                    : 0f;
        }

        // Zombie impact checks (>=20 km/h kills, <20 km/h knocks down!)
        if (absSpeed > 2.5f && zombies != null) {
            handleZombieImpacts(absSpeed, driver, world, zombies, shakeOut);
        }
    }

    /** Coasting update when nobody is driving the car. */
    public void updateParked(float dt, GameWorld world) {
        braking = false;
        if (Math.abs(speedKmh) > 0.1f) {
            speedKmh = moveTowardZero(speedKmh, 18f * dt);
            float worldSpeed = speedKmh * KMH_TO_TILES_PER_SEC;
            pos.x += MathUtils.cos(heading) * worldSpeed * dt;
            pos.y += MathUtils.sin(heading) * worldSpeed * dt;
            resolveCarWorldCollision(world);
        } else {
            speedKmh = 0f;
        }
        pitchTilt += (0f - pitchTilt) * Math.min(1f, 8f * dt);
        rollTilt += (0f - rollTilt) * Math.min(1f, 8f * dt);
        rpm += ((engineRunning ? 850f : 0f) - rpm) * Math.min(1f, 6f * dt);
    }

    private boolean resolveCarWorldCollision(GameWorld world) {
        float halfLen = style.length * 0.32f;
        float radius = style.width * 0.48f;
        float cos = MathUtils.cos(heading);
        float sin = MathUtils.sin(heading);

        float origX = pos.x;
        float origY = pos.y;

        // Center
        world.resolveCollision(pos, radius);

        // Front bumper
        tmpFront.set(pos.x + cos * halfLen, pos.y + sin * halfLen);
        float fx = tmpFront.x, fy = tmpFront.y;
        world.resolveCollision(tmpFront, radius * 0.92f);
        pos.x += (tmpFront.x - fx);
        pos.y += (tmpFront.y - fy);

        // Rear bumper
        tmpRear.set(pos.x - cos * halfLen, pos.y - sin * halfLen);
        float rx = tmpRear.x, ry = tmpRear.y;
        world.resolveCollision(tmpRear, radius * 0.92f);
        pos.x += (tmpRear.x - rx);
        pos.y += (tmpRear.y - ry);

        float moved2 = (pos.x - origX) * (pos.x - origX) + (pos.y - origY) * (pos.y - origY);
        return moved2 > 0.004f;
    }

    private void handleZombieImpacts(float absSpeedKmh, Player driver, GameWorld world,
                                     List<Zombie> zombies, float[] shakeOut) {
        float cos = MathUtils.cos(heading);
        float sin = MathUtils.sin(heading);
        float halfLen = style.length * 0.38f;
        float hitRadius = style.width * 0.56f;
        float moveAngle = speedKmh >= 0f ? heading : (heading + MathUtils.PI);

        for (Zombie z : zombies) {
            if (!z.isAlive()) continue;
            // Fast bounding reject
            float dx = z.pos.x - pos.x;
            float dy = z.pos.y - pos.y;
            if (dx * dx + dy * dy > 4.5f) continue;

            // Test against front, center, and rear hit circles
            boolean hit = circleHit(z.pos.x, z.pos.y, z.radius, pos.x, pos.y, hitRadius)
                    || circleHit(z.pos.x, z.pos.y, z.radius, pos.x + cos * halfLen, pos.y + sin * halfLen, hitRadius)
                    || circleHit(z.pos.x, z.pos.y, z.radius, pos.x - cos * halfLen, pos.y - sin * halfLen, hitRadius);

            if (!hit) continue;

            if (absSpeedKmh >= KILL_SPEED_KMH) {
                // >= 20 km/h: Run over and KILL zombie!
                boolean wasAlive = z.isAlive();
                float launchForce = 7.5f + (absSpeedKmh / MAX_FORWARD_KMH) * 6.5f;
                z.applyMeleeHit(999f, moveAngle + MathUtils.random(-0.25f, 0.25f), launchForce, true, world);
                if (wasAlive && !z.isAlive() && driver != null) {
                    driver.zombiesKilled++;
                }
                speedKmh *= 0.91f;
                condition = Math.max(10f, condition - 0.8f);
                if (shakeOut != null) shakeOut[0] = Math.max(shakeOut[0], 0.16f);
            } else {
                // < 20 km/h: Only knock zombie over (no kill)
                if (z.state != Zombie.State.KNOCKED_DOWN) {
                    float pushAngle = MathUtils.atan2(z.pos.y - pos.y, z.pos.x - pos.x);
                    z.knockbackVel.set(MathUtils.cos(pushAngle) * 5.8f, MathUtils.sin(pushAngle) * 5.8f);
                    z.state = Zombie.State.KNOCKED_DOWN;
                    z.stateTimer = 3.4f;
                    z.hurtFlash = 0.16f;
                    world.spawnDustParticles(z.pos.x, z.pos.y, pushAngle, 5);
                    speedKmh *= 0.84f;
                    if (shakeOut != null) shakeOut[0] = Math.max(shakeOut[0], 0.08f);
                } else {
                    // Gently nudge already-knocked-down zombie out of the bumper path
                    float pushAngle = MathUtils.atan2(z.pos.y - pos.y, z.pos.x - pos.x);
                    z.pos.x += MathUtils.cos(pushAngle) * 0.08f;
                    z.pos.y += MathUtils.sin(pushAngle) * 0.08f;
                }
            }
        }
    }

    private boolean circleHit(float ax, float ay, float ar, float bx, float by, float br) {
        float dx = ax - bx;
        float dy = ay - by;
        float r = ar + br;
        return dx * dx + dy * dy <= r * r;
    }

    public Vector2 findSafeExitPosition(GameWorld world, Vector2 out) {
        // Try left (driver) side first, then right side, then rear
        float leftAngle = heading - MathUtils.HALF_PI;
        float rightAngle = heading + MathUtils.HALF_PI;
        float dist = style.width * 0.5f + 0.62f;

        float[][] candidates = {
                {pos.x + MathUtils.cos(leftAngle) * dist, pos.y + MathUtils.sin(leftAngle) * dist},
                {pos.x + MathUtils.cos(rightAngle) * dist, pos.y + MathUtils.sin(rightAngle) * dist},
                {pos.x - MathUtils.cos(heading) * (style.length * 0.5f + 0.65f), pos.y - MathUtils.sin(heading) * (style.length * 0.5f + 0.65f)}
        };
        for (float[] c : candidates) {
            if (world.hasLineOfSight(pos.x, pos.y, c[0], c[1])) {
                out.set(c[0], c[1]);
                world.resolveCollision(out, 0.30f);
                return out;
            }
        }
        out.set(candidates[0][0], candidates[0][1]);
        world.resolveCollision(out, 0.30f);
        return out;
    }

    public String getGearLabel() {
        if (!engineRunning) return "P";
        if (speedKmh < -0.5f) return "R";
        if (Math.abs(speedKmh) < 0.5f) return "N";
        if (speedKmh < 18f) return "1";
        if (speedKmh < 35f) return "2";
        return "3";
    }

    private float moveTowardZero(float val, float step) {
        if (Math.abs(val) <= step) return 0f;
        return val - Math.signum(val) * step;
    }

    public float depthKey() {
        return pos.x + pos.y;
    }
}
