package com.sixmonthslater.entity;

/**
 * Represents a Project Zomboid-style timed player action (bandaging, eating, drinking,
 * equipping gear/weapons, transferring items between containers).
 */
public class TimedAction {
    public final String label;
    public final float duration;
    public final Runnable onComplete;
    public float elapsed = 0f;

    public TimedAction(String label, float duration, Runnable onComplete) {
        this.label = label;
        this.duration = Math.max(0.1f, duration);
        this.onComplete = onComplete;
    }

    public float getProgress() {
        return Math.min(1f, elapsed / duration);
    }

    public boolean update(float dt) {
        elapsed += dt;
        if (elapsed >= duration) {
            if (onComplete != null) {
                onComplete.run();
            }
            return true;
        }
        return false;
    }
}
