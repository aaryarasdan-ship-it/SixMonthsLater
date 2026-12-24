package com.sixmonthslater.world;

public class BloodDecal {
    public final float x;
    public final float y;
    public final float scale;
    public final float rotation;
    public final int variant;
    public float alpha;

    public BloodDecal(float x, float y, float scale, float rotation, int variant) {
        this.x = x;
        this.y = y;
        this.scale = scale;
        this.rotation = rotation;
        this.variant = variant;
        this.alpha = 0.85f;
    }
}
