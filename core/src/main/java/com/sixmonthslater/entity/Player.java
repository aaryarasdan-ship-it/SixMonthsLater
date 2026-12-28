package com.sixmonthslater.entity;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.sixmonthslater.items.Inventory;
import com.sixmonthslater.items.ItemType;
import com.sixmonthslater.math.IsoMath;

import java.util.ArrayDeque;
import java.util.Queue;

public class Player {
    public enum EncumbranceLevel {
        NONE("", 1.00f, 1.00f, true),
        MILD("Mildly Encumbered", 0.84f, 1.25f, true),
        ENCUMBERED("Encumbered", 0.58f, 1.55f, false),
        SEVERE("Severely Encumbered", 0.28f, 2.00f, false);

        public final String label;
        public final float speedMult;
        public final float staminaDrainMult;
        public final boolean allowsSprint;

        EncumbranceLevel(String label, float speedMult, float staminaDrainMult, boolean allowsSprint) {
            this.label = label;
            this.speedMult = speedMult;
            this.staminaDrainMult = staminaDrainMult;
            this.allowsSprint = allowsSprint;
        }
    }

    public final Vector2 pos = new Vector2(128.5f, 128.5f);
    public final Vector2 vel = new Vector2();
    public float radius = 0.30f;

    /** Facing angle in world (wx, wy) radians: 0 = +wx, PI/2 = +wy */
    public float facingAngle = MathUtils.PI * 0.5f;

    // Core survival stats
    public float health = 100f;
    public float maxHealth = 100f;
    public float stamina = 100f;
    public float maxStamina = 100f;
    public float hunger = 100f;
    public float thirst = 100f;
    public boolean bleeding = false;
    public final BodyHealth bodyHealth = new BodyHealth();
    public final InnerMonologue monologue = new InnerMonologue();

    // Timed action queue (bandaging, consuming, equipping, transferring items)
    public TimedAction currentAction = null;
    private final Queue<TimedAction> actionQueue = new ArrayDeque<>();

    // Temporary survival buffs
    public float adrenalineTimer = 0f;
    public float damageResistTimer = 0f;

    public int zombiesKilled = 0;
    public float timeSurvived = 0f;

    public final Inventory inventory = new Inventory();

    /** Currently driven 3D car (null when on foot) */
    public Car currentCar = null;

    public boolean aiming = false;
    public boolean sneaking = false;
    public boolean sprinting = false;
    public boolean alive = true;

    // Animation & action timers
    public float animTime = 0f;
    public float moveSpeedRatio = 0f;

    // Melee attack state
    public float swingTimer = 0f;
    public float swingDuration = 0.44f;
    public float swingCooldown = 0f;
    public boolean swingHitProcessed = false;

    // Shove state
    public float shoveTimer = 0f;
    public float shoveDuration = 0.30f;
    public float shoveCooldown = 0f;
    public boolean shoveHitProcessed = false;

    // Visual hit flash & feedback
    public float hurtFlash = 0f;
    public float attackArcVisualTimer = 0f;
    public float shoveArcVisualTimer = 0f;
    public float lastActionAngle = 0f;
    public String statusToast = "";
    public float statusToastTimer = 0f;

    // Noise radius emitted this frame (for zombie hearing)
    public float currentNoiseRadius = 0f;

    public void reset(float startX, float startY) {
        pos.set(startX, startY);
        vel.setZero();
        facingAngle = MathUtils.PI * 0.5f;
        health = maxHealth;
        stamina = maxStamina;
        hunger = 100f;
        thirst = 100f;
        bleeding = false;
        bodyHealth.reset();
        monologue.reset();
        cancelActions();
        adrenalineTimer = 0f;
        damageResistTimer = 0f;
        zombiesKilled = 0;
        timeSurvived = 0f;
        inventory.resetStarterKit();
        currentCar = null;
        aiming = false;
        sneaking = false;
        sprinting = false;
        alive = true;
        swingTimer = 0f;
        swingCooldown = 0f;
        shoveTimer = 0f;
        shoveCooldown = 0f;
        hurtFlash = 0f;
        attackArcVisualTimer = 0f;
        shoveArcVisualTimer = 0f;
        currentNoiseRadius = 0f;
        statusToast = "";
        statusToastTimer = 0f;
    }

    public void queueAction(TimedAction action) {
        if (!alive || action == null) return;
        if (currentAction == null) {
            currentAction = action;
        } else {
            actionQueue.add(action);
        }
    }

    public void startActionReplacing(TimedAction action) {
        if (!alive || action == null) return;
        cancelActions();
        currentAction = action;
    }

    public void cancelActions() {
        currentAction = null;
        actionQueue.clear();
    }

    public boolean isBusy() {
        return currentAction != null;
    }

    public void updateActions(float dt) {
        if (!alive) {
            cancelActions();
            return;
        }
        if (currentAction == null && !actionQueue.isEmpty()) {
            currentAction = actionQueue.poll();
        }
        if (currentAction != null) {
            if (currentAction.update(dt)) {
                currentAction = actionQueue.poll();
            }
        }
    }

    public void showToast(String msg) {
        statusToast = msg;
        statusToastTimer = 2.6f;
    }

    public boolean isDriving() {
        return currentCar != null;
    }

    public void enterCar(Car car) {
        if (!alive || car == null) return;
        cancelActions();
        currentCar = car;
        aiming = false;
        sneaking = false;
        sprinting = false;
        if (car.fuel > 0f) {
            car.engineRunning = true;
        }
        pos.set(car.pos);
        facingAngle = car.heading;
        showToast("Driving " + car.style.displayName + " — [W/S] Drive  [A/D] Steer  [L] Lights  [E] Exit");
    }

    public void exitCar(com.sixmonthslater.world.GameWorld world) {
        if (currentCar == null) return;
        Car car = currentCar;
        car.findSafeExitPosition(world, pos);
        car.engineRunning = false;
        car.braking = false;
        currentCar = null;
        vel.setZero();
        showToast("Exited " + car.style.displayName);
    }

    public boolean canSwing() {
        if (isDriving()) return false;
        float cost = (inventory.equippedWeapon != null) ? inventory.equippedWeapon.staminaCost : 6f;
        return alive && swingCooldown <= 0f && shoveTimer <= 0f && stamina >= Math.max(4f, cost * 0.6f);
    }

    public boolean canShove() {
        if (isDriving()) return false;
        return alive && shoveCooldown <= 0f && swingTimer <= 0f && stamina >= 5f;
    }

    public void startSwing() {
        cancelActions();
        ItemType w = inventory.equippedWeapon;
        swingDuration = (w != null) ? w.swingDuration : 0.28f;
        swingCooldown = (w != null) ? w.swingCooldown : 0.34f;
        float cost = (w != null) ? w.staminaCost : 6f;

        swingTimer = swingDuration;
        swingHitProcessed = false;
        stamina = Math.max(0f, stamina - cost);
        lastActionAngle = facingAngle;
        attackArcVisualTimer = 0.22f;
        currentNoiseRadius = Math.max(currentNoiseRadius, 7.5f);
    }

    public void startShove() {
        cancelActions();
        shoveTimer = shoveDuration;
        shoveCooldown = 0.42f;
        shoveHitProcessed = false;
        stamina = Math.max(0f, stamina - 8f);
        lastActionAngle = facingAngle;
        shoveArcVisualTimer = 0.20f;
        currentNoiseRadius = Math.max(currentNoiseRadius, 5.5f);
    }

    public void receiveZombieAttack() {
        if (!alive) return;
        cancelActions();
        BodyHealth.HitResult hit = bodyHealth.applyZombieAttack(inventory.hasLeatherJacket, damageResistTimer > 0f);
        health = Math.max(0f, health - hit.immediateShock);
        bleeding = bodyHealth.isAnyBleeding();
        hurtFlash = (hit.type == BodyHealth.WoundType.BITE) ? 0.50f : 0.34f;

        switch (hit.type) {
            case BITE:
                showToast("Bitten on the " + hit.part.label + "! Heavy bleeding!");
                break;
            case SCRATCH:
                showToast("Scratched on the " + hit.part.label + "! Bleeding!");
                break;
            case BLUNT:
                showToast("Blunt force trauma to the " + hit.part.label);
                break;
        }
        if (health <= 0f) {
            alive = false;
        }
    }

    public void takeDamage(float amount) {
        if (!alive) return;
        float mult = 1.0f;
        if (inventory.hasLeatherJacket) mult *= 0.65f;
        if (damageResistTimer > 0f) mult *= 0.75f;
        health = Math.max(0f, health - amount * mult);
        hurtFlash = 0.35f;
        if (health <= 0f) {
            alive = false;
        }
    }

    public EncumbranceLevel getEncumbranceLevel() {
        float enc = inventory.getCurrentEncumbrance();
        float limit = inventory.getEncumbranceLimit();
        float ratio = enc / limit;
        if (ratio > 1.10f) return EncumbranceLevel.SEVERE;     // > 11.0 on limit 10.0
        if (ratio >= 1.00f) return EncumbranceLevel.ENCUMBERED; // 10.0..11.0 on limit 10.0
        if (ratio >= 0.85f) return EncumbranceLevel.MILD;       // 8.5..<10.0 on limit 10.0
        return EncumbranceLevel.NONE;
    }

    public boolean canSprint() {
        return getEncumbranceLevel().allowsSprint;
    }

    public float getMoveSpeedMultiplier() {
        float m = getEncumbranceLevel().speedMult;
        if (inventory.hasRunningShoes) m *= 1.12f;
        if (adrenalineTimer > 0f) m *= 1.22f;
        return m;
    }

    public float getSprintStaminaMultiplier() {
        float m = getEncumbranceLevel().staminaDrainMult;
        if (inventory.hasRunningShoes) m *= 0.75f;
        if (adrenalineTimer > 0f) m *= 0.60f;
        return m;
    }

    public float getStaminaRegenMultiplier() {
        return adrenalineTimer > 0f ? 1.80f : 1.0f;
    }

    public void updateSurvival(float dt) {
        if (!alive) return;
        timeSurvived += dt;

        // Gentle survival drain (faster while sprinting)
        float exertion = sprinting ? 1.85f : 1.0f;
        hunger = Math.max(0f, hunger - 0.16f * exertion * dt);
        thirst = Math.max(0f, thirst - 0.24f * exertion * dt);

        // Starvation and dehydration drain vitality
        if (hunger <= 0f) {
            health = Math.max(0f, health - 1.2f * dt);
        }
        if (thirst <= 0f) {
            health = Math.max(0f, health - 1.8f * dt);
        }

        // Per-body-part wound bleeding & natural healing
        float bodyDelta = bodyHealth.update(dt, hunger > 35f && thirst > 35f);
        health = MathUtils.clamp(health + bodyDelta, 0f, maxHealth);
        bleeding = bodyHealth.isAnyBleeding();

        if (health <= 0f) {
            alive = false;
        }
    }

    /**
     * Starts a timed action to use, consume, bandage with, or equip an item in inventory.
     */
    public void useInventoryItem(int index) {
        if (!alive || index < 0 || index >= inventory.items.size()) return;
        final ItemType item = inventory.items.get(index);

        if (item == ItemType.EMPTY_BOTTLE || item == ItemType.EMPTY_CANTEEN) {
            showToast("Walk up to a Sink/Tap and press [E] to refill.");
            return;
        }

        if (item.isWeapon()) {
            startActionReplacing(new TimedAction("Equipping " + item.displayName + "...", 0.55f, () -> {
                if (inventory.items.contains(item)) {
                    inventory.equippedWeapon = item;
                    showToast("Equipped " + item.displayName);
                }
            }));
            return;
        }

        if (item.category == ItemType.Category.GEAR) {
            if (item == ItemType.FLASHLIGHT) {
                startActionReplacing(new TimedAction("Toggling Flashlight...", 0.25f, () -> {
                    if (inventory.items.contains(ItemType.FLASHLIGHT)) {
                        inventory.flashlightOn = !inventory.flashlightOn;
                        showToast("Flashlight " + (inventory.flashlightOn ? "ON (+vision range)" : "OFF"));
                    }
                }));
                return;
            }
            if (item == ItemType.SCHOOL_BACKPACK && inventory.backpackTier >= 1) {
                showToast("Already wearing a backpack!");
                return;
            }
            if (item == ItemType.HIKING_BACKPACK && inventory.backpackTier >= 2) {
                showToast("Already wearing Hiking Backpack!");
                return;
            }
            if (item == ItemType.LEATHER_JACKET && inventory.hasLeatherJacket) {
                showToast("Already wearing Leather Jacket!");
                return;
            }
            if (item == ItemType.RUNNING_SHOES && inventory.hasRunningShoes) {
                showToast("Already wearing Running Shoes!");
                return;
            }

            startActionReplacing(new TimedAction("Putting on " + item.displayName + "...", 1.8f, () -> {
                int idx = inventory.items.indexOf(item);
                if (idx < 0) return;
                switch (item) {
                    case SCHOOL_BACKPACK:
                        inventory.backpackTier = 1;
                        inventory.remove(idx);
                        showToast("Equipped School Backpack! (Limit 14.0)");
                        break;
                    case HIKING_BACKPACK:
                        inventory.backpackTier = 2;
                        inventory.remove(idx);
                        showToast("Equipped Hiking Backpack! (Limit 18.0)");
                        break;
                    case LEATHER_JACKET:
                        inventory.hasLeatherJacket = true;
                        inventory.remove(idx);
                        showToast("Equipped Leather Jacket!");
                        break;
                    case RUNNING_SHOES:
                        inventory.hasRunningShoes = true;
                        inventory.remove(idx);
                        showToast("Equipped Running Shoes!");
                        break;
                    default:
                        break;
                }
            }));
            return;
        }

        if (item.category == ItemType.Category.FOOD
                || item.category == ItemType.Category.WATER
                || item.category == ItemType.Category.MEDICAL) {
            float dur;
            String verb;
            if (item.category == ItemType.Category.MEDICAL) {
                if (item == ItemType.FIRST_AID_KIT) {
                    dur = 3.2f;
                    verb = "Applying First Aid...";
                } else if (item.stopsBleeding) {
                    dur = 2.3f;
                    verb = "Applying " + item.displayName + "...";
                } else {
                    dur = 1.2f;
                    verb = "Taking " + item.displayName + "...";
                }
            } else if (item.category == ItemType.Category.WATER) {
                dur = 1.6f;
                verb = "Drinking " + item.displayName + "...";
            } else {
                dur = (item == ItemType.MRE_RATION) ? 2.8f
                        : (item == ItemType.GRANOLA_BAR || item == ItemType.CHOCOLATE_BAR || item == ItemType.APPLE) ? 1.4f
                        : 2.1f;
                verb = "Eating " + item.displayName + "...";
            }

            startActionReplacing(new TimedAction(verb, dur, () -> {
                int idx = inventory.items.indexOf(item);
                if (idx < 0) return;
                if (item.hungerRestore != 0f) hunger = MathUtils.clamp(hunger + item.hungerRestore, 0f, 100f);
                if (item.thirstRestore != 0f) thirst = MathUtils.clamp(thirst + item.thirstRestore, 0f, 100f);
                if (item.healthRestore != 0f) health = MathUtils.clamp(health + item.healthRestore, 0f, maxHealth);
                if (item.staminaRestore != 0f) stamina = MathUtils.clamp(stamina + item.staminaRestore, 0f, maxStamina);

                BodyHealth.Part bandagedPart = null;
                if (item.stopsBleeding) {
                    boolean speedHeal = (item == ItemType.DISINFECTANT || item == ItemType.FIRST_AID_KIT);
                    bandagedPart = bodyHealth.bandageMostSevereWound(speedHeal);
                    bleeding = bodyHealth.isAnyBleeding();
                }
                if (item == ItemType.PAINKILLERS || item == ItemType.FIRST_AID_KIT) {
                    bodyHealth.easeBluntTrauma(40f);
                }
                if (item.adrenalineDuration > 0f) {
                    adrenalineTimer = Math.max(adrenalineTimer, item.adrenalineDuration);
                }
                if (item.damageResistDuration > 0f) {
                    damageResistTimer = Math.max(damageResistTimer, item.damageResistDuration);
                }

                if (item == ItemType.WATER_BOTTLE) {
                    inventory.items.set(idx, ItemType.EMPTY_BOTTLE);
                    showToast("Drank Water Bottle (now empty)");
                } else if (item == ItemType.CANTEEN) {
                    inventory.items.set(idx, ItemType.EMPTY_CANTEEN);
                    showToast("Drank Full Canteen (now empty)");
                } else {
                    inventory.remove(idx);
                    if (bandagedPart != null) {
                        showToast("Bandaged " + bandagedPart.label + " with " + item.displayName);
                    } else {
                        showToast("Used " + item.displayName);
                    }
                }
            }));
        }
    }

    public void drinkFromSink() {
        startActionReplacing(new TimedAction("Drinking from Sink...", 1.8f, () -> {
            thirst = 100f;
            int refilled = inventory.refillEmptyBottles();
            if (refilled > 0) {
                showToast("Drank from sink & refilled " + refilled + " bottle(s)!");
            } else {
                showToast("Drank fresh water from sink.");
            }
        }));
    }

    public void updateTimers(float dt) {
        if (swingTimer > 0f) swingTimer = Math.max(0f, swingTimer - dt);
        if (swingCooldown > 0f) swingCooldown = Math.max(0f, swingCooldown - dt);
        if (shoveTimer > 0f) shoveTimer = Math.max(0f, shoveTimer - dt);
        if (shoveCooldown > 0f) shoveCooldown = Math.max(0f, shoveCooldown - dt);
        if (hurtFlash > 0f) hurtFlash = Math.max(0f, hurtFlash - dt);
        if (attackArcVisualTimer > 0f) attackArcVisualTimer = Math.max(0f, attackArcVisualTimer - dt);
        if (shoveArcVisualTimer > 0f) shoveArcVisualTimer = Math.max(0f, shoveArcVisualTimer - dt);
        if (statusToastTimer > 0f) statusToastTimer = Math.max(0f, statusToastTimer - dt);
        if (adrenalineTimer > 0f) adrenalineTimer = Math.max(0f, adrenalineTimer - dt);
        if (damageResistTimer > 0f) damageResistTimer = Math.max(0f, damageResistTimer - dt);
    }

    public void updateFacing(float dt, Vector2 moveDir, boolean isMoving, float mouseWorldX, float mouseWorldY) {
        if (!alive) return;
        if (aiming) {
            float targetAngle = MathUtils.atan2(mouseWorldY - pos.y, mouseWorldX - pos.x);
            facingAngle = IsoMath.rotateToward(facingAngle, targetAngle, 13.5f * dt);
        } else if (isMoving) {
            float targetAngle = MathUtils.atan2(moveDir.y, moveDir.x);
            facingAngle = IsoMath.rotateToward(facingAngle, targetAngle, 11.5f * dt);
        }
    }

    public float depthKey() {
        return pos.x + pos.y;
    }
}
