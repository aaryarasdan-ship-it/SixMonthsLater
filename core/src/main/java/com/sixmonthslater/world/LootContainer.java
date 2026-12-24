package com.sixmonthslater.world;

import com.sixmonthslater.items.ItemType;

import java.util.ArrayList;
import java.util.List;

/**
 * A searchable container placed in the world (counter, shelf, crate, cabinet).
 */
public class LootContainer {
    public final int id;
    public final String name;
    public final float x;
    public final float y;
    public final List<ItemType> items = new ArrayList<>();
    public boolean searched = false;

    public LootContainer(int id, String name, float x, float y) {
        this.id = id;
        this.name = name;
        this.x = x;
        this.y = y;
    }
}
