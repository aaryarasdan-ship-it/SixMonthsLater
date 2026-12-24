package com.sixmonthslater.world;

public class Prop {
    public enum Type {
        TABLE,
        COUNTER,
        SINK,
        CRATE,
        COUCH,
        SHELF,
        TREE,
        BUSH,
        CAR_WRECK
    }

    public final Type type;
    public final float x;
    public final float y;
    public final float radius;
    public final boolean blocksMovement;
    public final boolean blocksVision;
    public final int buildingId;

    public Prop(Type type, float x, float y, float radius, boolean blocksMovement, boolean blocksVision, int buildingId) {
        this.type = type;
        this.x = x;
        this.y = y;
        this.radius = radius;
        this.blocksMovement = blocksMovement;
        this.blocksVision = blocksVision;
        this.buildingId = buildingId;
    }

    public float depthKey() {
        return x + y;
    }
}
