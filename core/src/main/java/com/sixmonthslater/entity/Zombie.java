package com.sixmonthslater.entity;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.sixmonthslater.math.IsoMath;
import com.sixmonthslater.world.GameWorld;

public class Zombie {
    public enum State {
        IDLE,
        WANDER,
        INVESTIGATE,
        CHASE,
        ATTACK_WINDUP,
        STAGGERED,
        KNOCKED_DOWN,
        DEAD
    }

    public final Vector2 pos = new Vector2();
    public final Vector2 vel = new Vector2();
    public final Vector2 knockbackVel = new Vector2();
    public final Vector2 targetPos = new Vector2();

    public float radius = 0.29f;
    public float facingAngle = 0f;
    public State state = State.IDLE;

    public float health = 100f;
    public float maxHealth = 100f;
    public float speed;

    public float stateTimer = 0f;
    public float animTime = 0f;
    public float hurtFlash = 0f;
    public float attackCooldown = 0f;
    public boolean attackHitApplied = false;

    /** Smoothly blended visibility in [0..1] based on player's line-of-sight cone */
    public float visibilityAlpha = 0f;

    /** 0 = standing, 1 = lying flat on ground (knocked down or dead) */
    public float proneAmount = 0f;

    // Appearance variety
    public final Color skinColor;
    public final Color shirtColor;
    public final Color pantsColor;
    public final Color hairColor;
    public final float heightScale;

    public Zombie(float x, float y, int seed) {
        pos.set(x, y);
        facingAngle = MathUtils.random(0f, MathUtils.PI2);
        speed = MathUtils.random(1.55f, 2.05f);
        animTime = MathUtils.random(0f, 10f);
        stateTimer = MathUtils.random(1.0f, 4.0f);
        heightScale = MathUtils.random(0.94f, 1.07f);

        Color[] skins = {
                new Color(0.58f, 0.65f, 0.54f, 1f),
                new Color(0.62f, 0.64f, 0.56f, 1f),
                new Color(0.52f, 0.59f, 0.51f, 1f),
                new Color(0.65f, 0.61f, 0.55f, 1f)
        };
        Color[] shirts = {
                new Color(0.45f, 0.24f, 0.22f, 1f),
                new Color(0.24f, 0.34f, 0.44f, 1f),
                new Color(0.36f, 0.40f, 0.28f, 1f),
                new Color(0.50f, 0.48f, 0.42f, 1f),
                new Color(0.32f, 0.26f, 0.36f, 1f),
                new Color(0.48f, 0.36f, 0.22f, 1f)
        };
        Color[] pants = {
                new Color(0.20f, 0.24f, 0.32f, 1f),
                new Color(0.26f, 0.24f, 0.20f, 1f),
                new Color(0.18f, 0.19f, 0.21f, 1f),
                new Color(0.32f, 0.29f, 0.24f, 1f)
        };
        Color[] hairs = {
                new Color(0.16f, 0.13f, 0.10f, 1f),
                new Color(0.32f, 0.25f, 0.17f, 1f),
                new Color(0.42f, 0.42f, 0.40f, 1f),
                new Color(0.22f, 0.15f, 0.12f, 1f)
        };

        int s = Math.abs(seed);
        skinColor = skins[s % skins.length];
        shirtColor = shirts[(s * 3 + 1) % shirts.length];
        pantsColor = pants[(s * 7 + 2) % pants.length];
        hairColor = hairs[(s * 5 + 3) % hairs.length];
    }

    public boolean isAlive() {
        return state != State.DEAD;
    }

    public void applyMeleeHit(float damage, float knockbackAngle, float knockbackForce, boolean knockDown, GameWorld world) {
        if (state == State.DEAD) return;
        float finalDmg = (state == State.KNOCKED_DOWN) ? damage * 1.85f : damage;
        health -= finalDmg;
        hurtFlash = 0.22f;

        knockbackVel.set(MathUtils.cos(knockbackAngle) * knockbackForce, MathUtils.sin(knockbackAngle) * knockbackForce);
        world.spawnBloodSplatter(pos.x, pos.y, knockbackAngle, 8);

        if (health <= 0f) {
            health = 0f;
            state = State.DEAD;
            stateTimer = 0f;
            world.spawnBloodSplatter(pos.x, pos.y, knockbackAngle, 14);
        } else if (knockDown || state == State.KNOCKED_DOWN) {
            state = State.KNOCKED_DOWN;
            stateTimer = Math.max(stateTimer, 2.4f);
        } else {
            state = State.STAGGERED;
            stateTimer = 0.42f;
        }
    }

    public void applyShove(float shoveAngle, float knockbackForce, GameWorld world) {
        if (state == State.DEAD) return;
        boolean shouldFall = (state == State.STAGGERED || state == State.KNOCKED_DOWN || MathUtils.random() < 0.72f);
        knockbackVel.set(MathUtils.cos(shoveAngle) * knockbackForce, MathUtils.sin(shoveAngle) * knockbackForce);
        hurtFlash = 0.12f;
        world.spawnDustParticles(pos.x, pos.y, shoveAngle, 6);

        if (shouldFall) {
            state = State.KNOCKED_DOWN;
            stateTimer = 3.2f;
        } else {
            state = State.STAGGERED;
            stateTimer = 0.55f;
        }
    }

    public void update(float dt, Player player, GameWorld world) {
        if (hurtFlash > 0f) hurtFlash = Math.max(0f, hurtFlash - dt);
        if (attackCooldown > 0f) attackCooldown = Math.max(0f, attackCooldown - dt);

        // Smooth prone interpolation
        float targetProne = (state == State.KNOCKED_DOWN || state == State.DEAD) ? 1f : 0f;
        proneAmount += (targetProne - proneAmount) * Math.min(1f, 8.5f * dt);

        // Decay knockback velocity even when dead/knocked down
        if (knockbackVel.len2() > 0.001f) {
            pos.mulAdd(knockbackVel, dt);
            knockbackVel.scl((float) Math.pow(0.015f, dt));
            world.resolveCollision(pos, radius);
        }

        if (state == State.DEAD) {
            vel.setZero();
            return;
        }

        // Handle stunned / knocked down states
        if (state == State.STAGGERED || state == State.KNOCKED_DOWN) {
            vel.setZero();
            stateTimer -= dt;
            if (stateTimer <= 0f) {
                state = State.CHASE;
                targetPos.set(player.pos);
            }
            return;
        }

        float dx = player.pos.x - pos.x;
        float dy = player.pos.y - pos.y;
        float distToPlayer = (float) Math.sqrt(dx * dx + dy * dy);
        float angleToPlayer = MathUtils.atan2(dy, dx);

        // Sense player by sight or sound
        if (player.alive) {
            boolean canSeePlayer = false;
            if (distToPlayer < 10.5f) {
                float angDiff = Math.abs(IsoMath.angleDiff(facingAngle, angleToPlayer));
                boolean inCone = angDiff < 1.15f || distToPlayer < 2.2f;
                if (inCone && world.hasLineOfSight(pos.x, pos.y, player.pos.x, player.pos.y)) {
                    canSeePlayer = true;
                }
            }
            boolean heardPlayer = distToPlayer < player.currentNoiseRadius;

            if (canSeePlayer) {
                targetPos.set(player.pos);
                if (state != State.ATTACK_WINDUP) {
                    state = State.CHASE;
                }
            } else if (heardPlayer && state != State.CHASE && state != State.ATTACK_WINDUP) {
                targetPos.set(player.pos);
                state = State.INVESTIGATE;
                stateTimer = 4.5f;
            }
        }

        // State machine behavior
        vel.setZero();
        switch (state) {
            case IDLE:
                stateTimer -= dt;
                if (stateTimer <= 0f) {
                    state = State.WANDER;
                    float wa = MathUtils.random(0f, MathUtils.PI2);
                    float wd = MathUtils.random(1.8f, 4.5f);
                    targetPos.set(pos.x + MathUtils.cos(wa) * wd, pos.y + MathUtils.sin(wa) * wd);
                    stateTimer = MathUtils.random(2.5f, 5.0f);
                }
                break;

            case WANDER:
                moveToward(targetPos.x, targetPos.y, speed * 0.42f, dt);
                stateTimer -= dt;
                if (stateTimer <= 0f || pos.dst2(targetPos) < 0.25f) {
                    state = State.IDLE;
                    stateTimer = MathUtils.random(1.5f, 4.0f);
                }
                break;

            case INVESTIGATE:
                moveToward(targetPos.x, targetPos.y, speed * 0.72f, dt);
                stateTimer -= dt;
                if (stateTimer <= 0f || pos.dst2(targetPos) < 0.4f) {
                    state = State.IDLE;
                    stateTimer = MathUtils.random(1.2f, 2.8f);
                }
                break;

            case CHASE:
                if (!player.alive) {
                    state = State.IDLE;
                    stateTimer = 2f;
                    break;
                }
                if (!player.isDriving() && distToPlayer < 0.92f && attackCooldown <= 0f) {
                    state = State.ATTACK_WINDUP;
                    stateTimer = 0.42f;
                    attackHitApplied = false;
                    facingAngle = angleToPlayer;
                    break;
                }
                moveToward(targetPos.x, targetPos.y, speed, dt);
                if (pos.dst2(targetPos) < 0.30f && !world.hasLineOfSight(pos.x, pos.y, player.pos.x, player.pos.y)) {
                    state = State.IDLE;
                    stateTimer = 1.8f;
                }
                break;

            case ATTACK_WINDUP:
                facingAngle = IsoMath.rotateToward(facingAngle, angleToPlayer, 9f * dt);
                stateTimer -= dt;
                if (!attackHitApplied && stateTimer <= 0.14f) {
                    attackHitApplied = true;
                    if (player.alive && !player.isDriving() && distToPlayer < 1.12f) {
                        player.receiveZombieAttack();
                        world.spawnBloodSplatter(player.pos.x, player.pos.y, angleToPlayer, 7);
                    }
                }
                if (stateTimer <= 0f) {
                    attackCooldown = 0.95f;
                    state = State.CHASE;
                }
                break;

            default:
                break;
        }

        if (vel.len2() > 0.001f) {
            pos.mulAdd(vel, dt);
            world.resolveCollision(pos, radius);
            animTime += dt * (vel.len() * 2.8f);
        } else {
            animTime += dt * 0.8f;
        }
    }

    private void moveToward(float tx, float ty, float moveSpd, float dt) {
        float dx = tx - pos.x;
        float dy = ty - pos.y;
        float dist = (float) Math.sqrt(dx * dx + dy * dy);
        if (dist > 0.05f) {
            float desiredAngle = MathUtils.atan2(dy, dx);
            facingAngle = IsoMath.rotateToward(facingAngle, desiredAngle, 6.5f * dt);
            vel.set((dx / dist) * moveSpd, (dy / dist) * moveSpd);
        }
    }

    public float depthKey() {
        return pos.x + pos.y;
    }
}
