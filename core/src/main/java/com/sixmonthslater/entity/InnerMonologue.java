package com.sixmonthslater.entity;

import com.badlogic.gdx.math.MathUtils;

/**
 * Generates grounded, natural first-person inner thoughts for Hunger, Thirst,
 * and Encumbrance states—triggering on state transitions and gentle periodic reminders.
 */
public class InnerMonologue {
    private static final String[] HUNGER_MILD = {
            "Could really go for a bite to eat.",
            "My stomach's starting to rumble.",
            "Should probably grab something to eat soon."
    };
    private static final String[] HUNGER_MOD = {
            "I'm getting pretty hungry.",
            "Haven't eaten in a while... need to find some food.",
            "My stomach feels completely empty."
    };
    private static final String[] HUNGER_SEVERE = {
            "I'm starving. I really need to eat something soon.",
            "Feeling lightheaded... I need food.",
            "I can't keep going like this without eating."
    };

    private static final String[] THIRST_MILD = {
            "Could use a drink of water.",
            "My mouth's getting a little dry.",
            "Should grab a drink when I get a chance."
    };
    private static final String[] THIRST_MOD = {
            "I'm really thirsty.",
            "My throat feels super dry... need to find a tap or a bottle.",
            "I could really use some water right now."
    };
    private static final String[] THIRST_SEVERE = {
            "My mouth is completely parched. I need water.",
            "I'm seriously dehydrated... gotta find a sink.",
            "Need water soon, I'm starting to feel awful."
    };

    private static final String[] ENC_MILD = {
            "This stuff's starting to feel a bit heavy.",
            "Carrying quite a bit right now.",
            "Might want to drop a few things I don't need."
    };
    private static final String[] ENC_MOD = {
            "Ugh, this load is really weighing me down.",
            "I'm carrying way too much to run.",
            "My shoulders are aching from all this weight."
    };
    private static final String[] ENC_SEVERE = {
            "This is way too heavy... I can barely move.",
            "I have to drop something, I'm practically crawling.",
            "No way I can carry all this for long."
    };

    public String currentThought = "";
    public float displayTimer = 0f;
    public float displayDuration = 4.8f;
    /** 1 = mild, 2 = moderate, 3 = severe */
    public int currentUrgency = 1;

    private int lastHungerTier = 0;
    private int lastThirstTier = 0;
    private int lastEncTier = 0;
    private float reminderCooldown = 8f;
    private String lastLineShown = "";

    public void reset() {
        currentThought = "";
        displayTimer = 0f;
        currentUrgency = 1;
        lastHungerTier = 0;
        lastThirstTier = 0;
        lastEncTier = 0;
        reminderCooldown = 8f;
        lastLineShown = "";
    }

    public void update(float dt, Player player) {
        if (!player.alive) {
            displayTimer = 0f;
            return;
        }

        if (displayTimer > 0f) {
            displayTimer = Math.max(0f, displayTimer - dt);
        }
        if (reminderCooldown > 0f) {
            reminderCooldown = Math.max(0f, reminderCooldown - dt);
        }

        int hungerTier = hungerTier(player.hunger);
        int thirstTier = thirstTier(player.thirst);
        int encTier = encTier(player.getEncumbranceLevel());

        // Immediate natural reaction when crossing into a worse tier
        if (encTier > lastEncTier) {
            say(pickLine(encTier == 3 ? ENC_SEVERE : encTier == 2 ? ENC_MOD : ENC_MILD), encTier);
        } else if (thirstTier > lastThirstTier) {
            say(pickLine(thirstTier == 3 ? THIRST_SEVERE : thirstTier == 2 ? THIRST_MOD : THIRST_MILD), thirstTier);
        } else if (hungerTier > lastHungerTier) {
            say(pickLine(hungerTier == 3 ? HUNGER_SEVERE : hungerTier == 2 ? HUNGER_MOD : HUNGER_MILD), hungerTier);
        }

        lastHungerTier = hungerTier;
        lastThirstTier = thirstTier;
        lastEncTier = encTier;

        // Periodic reminder while any state remains active and no thought is currently visible
        int worstTier = Math.max(encTier, Math.max(thirstTier, hungerTier));
        if (worstTier > 0 && displayTimer <= 0f && reminderCooldown <= 0f) {
            if (thirstTier >= hungerTier && thirstTier >= encTier) {
                say(pickLine(thirstTier == 3 ? THIRST_SEVERE : thirstTier == 2 ? THIRST_MOD : THIRST_MILD), thirstTier);
            } else if (hungerTier >= encTier) {
                say(pickLine(hungerTier == 3 ? HUNGER_SEVERE : hungerTier == 2 ? HUNGER_MOD : HUNGER_MILD), hungerTier);
            } else {
                say(pickLine(encTier == 3 ? ENC_SEVERE : encTier == 2 ? ENC_MOD : ENC_MILD), encTier);
            }
            reminderCooldown = (worstTier == 3) ? MathUtils.random(12f, 16f)
                    : (worstTier == 2) ? MathUtils.random(17f, 23f)
                    : MathUtils.random(22f, 30f);
        }
    }

    private void say(String line, int urgency) {
        currentThought = "\"" + line + "\"";
        lastLineShown = line;
        currentUrgency = urgency;
        displayDuration = 4.8f;
        displayTimer = displayDuration;
        reminderCooldown = Math.max(reminderCooldown, 11f);
    }

    private String pickLine(String[] pool) {
        if (pool.length == 1) return pool[0];
        String choice = pool[MathUtils.random(pool.length - 1)];
        if (choice.equals(lastLineShown)) {
            choice = pool[(MathUtils.random(pool.length - 1) + 1) % pool.length];
        }
        return choice;
    }

    private int hungerTier(float hunger) {
        if (hunger < 15f) return 3;
        if (hunger < 35f) return 2;
        if (hunger < 55f) return 1;
        return 0;
    }

    private int thirstTier(float thirst) {
        if (thirst < 15f) return 3;
        if (thirst < 35f) return 2;
        if (thirst < 55f) return 1;
        return 0;
    }

    private int encTier(Player.EncumbranceLevel level) {
        switch (level) {
            case SEVERE: return 3;
            case ENCUMBERED: return 2;
            case MILD: return 1;
            default: return 0;
        }
    }

    /** Smooth fade-in and fade-out alpha in [0..1]. */
    public float getAlpha() {
        if (displayTimer <= 0f || currentThought.isEmpty()) return 0f;
        float elapsed = displayDuration - displayTimer;
        if (elapsed < 0.45f) {
            return elapsed / 0.45f;
        }
        if (displayTimer < 0.9f) {
            return displayTimer / 0.9f;
        }
        return 1f;
    }
}
