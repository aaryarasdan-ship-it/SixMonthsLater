package com.sixmonthslater.entity;

import com.badlogic.gdx.math.MathUtils;

/**
 * Per-body-part injury simulation: tracks Blunt Force Trauma, Scratches, and Bites
 * across Head, Torso, Left Arm, Right Arm, Left Leg, and Right Leg.
 */
public class BodyHealth {
    public enum Part {
        HEAD("Head"),
        TORSO("Torso"),
        LEFT_ARM("Left Arm"),
        RIGHT_ARM("Right Arm"),
        LEFT_LEG("Left Leg"),
        RIGHT_LEG("Right Leg");

        public final String label;
        Part(String label) { this.label = label; }
    }

    public enum WoundType {
        BLUNT("Blunt Force Trauma"),
        SCRATCH("Scratch"),
        BITE("Bite");

        public final String label;
        WoundType(String label) { this.label = label; }
    }

    public static class PartState {
        public float bluntTimer = 0f;          // >0 means bruised from blunt force trauma
        public boolean scratched = false;
        public boolean bitten = false;
        public boolean bleeding = false;
        public boolean bandaged = false;
        public float scratchBleedRemaining = 0f; // caps scratch blood loss at 25% of healthbar
        public float healTimer = 0f;           // time remaining for bandaged scratch/bite to heal

        public void reset() {
            bluntTimer = 0f;
            scratched = false;
            bitten = false;
            bleeding = false;
            bandaged = false;
            scratchBleedRemaining = 0f;
            healTimer = 0f;
        }

        public boolean hasAnyInjury() {
            return bitten || scratched || bluntTimer > 0f;
        }

        public String describe() {
            if (bitten) {
                if (bleeding) return "Bite (Heavy Bleeding!)";
                return bandaged ? "Bite (Bandaged)" : "Bite";
            }
            if (scratched) {
                if (bleeding) return "Scratch (Bleeding)";
                return bandaged ? "Scratch (Bandaged)" : "Scratch (Needs Bandage)";
            }
            if (bluntTimer > 0f) {
                return "Blunt Force Trauma (Bruised)";
            }
            return "Uninjured";
        }
    }

    public static class HitResult {
        public final Part part;
        public final WoundType type;
        public final float immediateShock;

        public HitResult(Part part, WoundType type, float immediateShock) {
            this.part = part;
            this.type = type;
            this.immediateShock = immediateShock;
        }
    }

    public final PartState[] parts = new PartState[Part.values().length];

    public BodyHealth() {
        for (int i = 0; i < parts.length; i++) {
            parts[i] = new PartState();
        }
    }

    public void reset() {
        for (PartState ps : parts) {
            ps.reset();
        }
    }

    public PartState get(Part part) {
        return parts[part.ordinal()];
    }

    /**
     * Rolls a realistic target body part and injury type (Blunt Force Trauma, Scratch, or Bite).
     * Leather Jacket protects Torso & Arms by shifting sharp wounds into Blunt Force Trauma.
     */
    public HitResult applyZombieAttack(boolean hasLeatherJacket, boolean hasDamageResist) {
        Part target = rollTargetPart();
        PartState ps = get(target);

        boolean jacketProtected = hasLeatherJacket
                && (target == Part.TORSO || target == Part.LEFT_ARM || target == Part.RIGHT_ARM);

        float r = MathUtils.random();
        WoundType type;
        if (jacketProtected) {
            if (r < 0.65f) type = WoundType.BLUNT;
            else if (r < 0.92f) type = WoundType.SCRATCH;
            else type = WoundType.BITE;
        } else {
            if (r < 0.40f) type = WoundType.BLUNT;
            else if (r < 0.82f) type = WoundType.SCRATCH;
            else type = WoundType.BITE;
        }

        float shock;
        switch (type) {
            case BITE:
                ps.bitten = true;
                ps.bleeding = true;
                ps.bandaged = false;
                ps.healTimer = 110f;
                shock = 18f;
                break;
            case SCRATCH:
                ps.scratched = true;
                ps.bleeding = true;
                ps.bandaged = false;
                // Cap scratch blood loss at 25% of the healthbar (adjusted if protected/resisted)
                float scratchPool = 25f;
                if (jacketProtected) scratchPool *= 0.72f;
                if (hasDamageResist) scratchPool *= 0.80f;
                ps.scratchBleedRemaining = Math.min(25f, ps.scratchBleedRemaining + scratchPool);
                ps.healTimer = Math.max(ps.healTimer, 45f);
                shock = 0f;
                break;
            case BLUNT:
            default:
                ps.bluntTimer = Math.max(ps.bluntTimer, 35f);
                shock = 7f;
                break;
        }

        if (jacketProtected) shock *= 0.68f;
        if (hasDamageResist) shock *= 0.75f;

        return new HitResult(target, type, shock);
    }

    private Part rollTargetPart() {
        float r = MathUtils.random();
        if (r < 0.24f) return Part.RIGHT_ARM;
        if (r < 0.46f) return Part.LEFT_ARM;
        if (r < 0.72f) return Part.TORSO;
        if (r < 0.83f) return Part.LEFT_LEG;
        if (r < 0.94f) return Part.RIGHT_LEG;
        return Part.HEAD;
    }

    /**
     * Updates ongoing bleeding health drain and natural healing of bruises & bandaged wounds.
     * Returns net health delta for this frame (negative = draining, positive = slow recovery).
     */
    public float update(float dt, boolean wellFedAndHydrated) {
        float healthDelta = 0f;
        boolean anyOpenBleed = false;

        for (PartState ps : parts) {
            if (ps.bluntTimer > 0f) {
                ps.bluntTimer = Math.max(0f, ps.bluntTimer - dt);
                healthDelta -= 0.08f * dt; // Mild lingering soreness from blunt trauma
            }

            if (ps.bitten) {
                if (ps.bleeding) {
                    anyOpenBleed = true;
                    healthDelta -= 2.4f * dt; // Severe blood loss
                } else if (ps.bandaged) {
                    healthDelta -= 0.20f * dt; // Deep bite still weakens you slowly while healing
                    ps.healTimer -= dt;
                    if (ps.healTimer <= 0f) {
                        ps.bitten = false;
                        ps.bandaged = false;
                    }
                }
            } else if (ps.scratched) {
                if (ps.bleeding) {
                    anyOpenBleed = true;
                    float drain = Math.min(ps.scratchBleedRemaining, 1.8f * dt);
                    healthDelta -= drain;
                    ps.scratchBleedRemaining -= drain;
                    if (ps.scratchBleedRemaining <= 0.01f) {
                        ps.scratchBleedRemaining = 0f;
                        ps.bleeding = false; // Clots after draining 25%, stays unhealed until bandaged
                    }
                } else if (ps.bandaged) {
                    ps.healTimer -= dt;
                    if (ps.healTimer <= 0f) {
                        ps.scratched = false;
                        ps.bandaged = false;
                    }
                }
            }
        }

        // Slow natural vitality recovery when not actively bleeding and nourished
        if (!anyOpenBleed && wellFedAndHydrated) {
            healthDelta += 0.45f * dt;
        }
        return healthDelta;
    }

    /**
     * Bandages the most urgent unbandaged bleeding/open wound (Bites prioritized over Scratches).
     * Returns the treated body part name, or null if no open wound needed bandaging.
     */
    public Part bandageMostSevereWound(boolean speedUpHeal) {
        Part best = null;
        int bestPriority = 0;
        for (Part p : Part.values()) {
            PartState ps = get(p);
            int prio = 0;
            if (ps.bitten && ps.bleeding) prio = 4;
            else if (ps.scratched && ps.bleeding) prio = 3;
            else if (ps.bitten && !ps.bandaged) prio = 2;
            else if (ps.scratched && !ps.bandaged) prio = 1;

            if (prio > bestPriority) {
                bestPriority = prio;
                best = p;
            }
        }
        if (best != null) {
            PartState ps = get(best);
            ps.bleeding = false;
            ps.scratchBleedRemaining = 0f;
            ps.bandaged = true;
            if (speedUpHeal) {
                ps.healTimer *= 0.60f;
            }
        }
        return best;
    }

    /** Eases blunt force trauma bruising across all parts (e.g. Painkillers / First Aid Kit). */
    public boolean easeBluntTrauma(float secondsReduced) {
        boolean eased = false;
        for (PartState ps : parts) {
            if (ps.bluntTimer > 0f) {
                ps.bluntTimer = Math.max(0f, ps.bluntTimer - secondsReduced);
                eased = true;
            }
        }
        return eased;
    }

    public boolean isAnyBleeding() {
        for (PartState ps : parts) {
            if (ps.bleeding) return true;
        }
        return false;
    }

    public boolean isAnyBitten() {
        for (PartState ps : parts) {
            if (ps.bitten) return true;
        }
        return false;
    }

    public boolean isAnyScratched() {
        for (PartState ps : parts) {
            if (ps.scratched) return true;
        }
        return false;
    }

    public boolean isAnyBruised() {
        for (PartState ps : parts) {
            if (ps.bluntTimer > 0f) return true;
        }
        return false;
    }

    public boolean isAnyBandaged() {
        for (PartState ps : parts) {
            if (ps.bandaged) return true;
        }
        return false;
    }
}
