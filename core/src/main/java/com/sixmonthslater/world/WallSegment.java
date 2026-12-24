package com.sixmonthslater.world;

/**
 * Edge-based isometric wall segment sitting on either the North (along +wx at integer wy)
 * or West (along +wy at integer wx) edge of tile (tileX, tileY).
 */
public class WallSegment {
    public enum Orientation {
        /** Runs from (tileX, tileY) to (tileX + 1, tileY) */
        NORTH,
        /** Runs from (tileX, tileY) to (tileX, tileY + 1) */
        WEST
    }

    public enum Kind {
        SOLID,
        WINDOW,
        DOOR
    }

    public enum Style {
        WOOD_SIDING,
        BRICK,
        STOREFRONT,
        INTERIOR,
        FENCE
    }

    public final int tileX;
    public final int tileY;
    public final Orientation orientation;
    public final Kind kind;
    public final Style style;
    public final int buildingId;

    public boolean open = false;
    public boolean peekedFromInside = false;
    public float currentAlpha = 1f;
    public float targetAlpha = 1f;

    public WallSegment(int tileX, int tileY, Orientation orientation, Kind kind, Style style, int buildingId) {
        this.tileX = tileX;
        this.tileY = tileY;
        this.orientation = orientation;
        this.kind = kind;
        this.style = style;
        this.buildingId = buildingId;
    }

    public boolean blocksMovement() {
        if (kind == Kind.DOOR && open) {
            return false;
        }
        return true;
    }

    public boolean blocksVision() {
        if (style == Style.FENCE) {
            return false;
        }
        if (kind == Kind.DOOR && open) {
            return false;
        }
        if (kind == Kind.WINDOW && peekedFromInside) {
            return false;
        }
        return true;
    }

    public float startX() {
        return tileX;
    }

    public float startY() {
        return tileY;
    }

    public float endX() {
        return orientation == Orientation.NORTH ? tileX + 1f : tileX;
    }

    public float endY() {
        return orientation == Orientation.WEST ? tileY + 1f : tileY;
    }

    public float midX() {
        return (startX() + endX()) * 0.5f;
    }

    public float midY() {
        return (startY() + endY()) * 0.5f;
    }

    /**
     * Depth key for isometric sorting.
     * Slight bias so walls on the front edge of a tile sort cleanly in front of entities inside the tile.
     */
    public float depthKey() {
        return midX() + midY();
    }
}
