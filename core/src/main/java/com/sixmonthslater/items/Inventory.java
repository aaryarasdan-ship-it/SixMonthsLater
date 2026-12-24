package com.sixmonthslater.items;

import java.util.ArrayList;
import java.util.List;

/**
 * Project Zomboid-inspired weight/encumbrance inventory.
 * - Starts with NO backpack and an encumbrance limit of 10.0.
 * - Equipped weapons (30% wt) and worn clothing/gear (25% wt) weigh significantly less.
 * - Allows carrying past the soft limit (up to limit + 6.0) with severe movement penalties.
 */
public class Inventory {
    public static final float BASE_ENCUMBRANCE_LIMIT = 10.0f;
    public static final float SCHOOL_PACK_LIMIT = 14.0f;
    public static final float HIKING_PACK_LIMIT = 18.0f;

    public final List<ItemType> items = new ArrayList<>();
    public ItemType equippedWeapon = ItemType.BASEBALL_BAT;

    /** 0 = No Backpack (10.0), 1 = School Backpack (14.0), 2 = Hiking Backpack (18.0) */
    public int backpackTier = 0;
    public boolean hasLeatherJacket = false;
    public boolean hasRunningShoes = false;
    public boolean flashlightOn = false;

    public float getEncumbranceLimit() {
        if (backpackTier >= 2) return HIKING_PACK_LIMIT;
        if (backpackTier == 1) return SCHOOL_PACK_LIMIT;
        return BASE_ENCUMBRANCE_LIMIT;
    }

    /** Hard ceiling so you can become severely encumbered (> limit + 1.0) without infinite hoarding. */
    public float getHardCarryMax() {
        return getEncumbranceLimit() + 6.0f;
    }

    /**
     * Effective encumbrance of a single item in the inventory list.
     * Only the FIRST instance of the equipped weapon receives the 70% equipped weight reduction.
     */
    public float getItemEffectiveWeight(int index) {
        if (index < 0 || index >= items.size()) return 0f;
        ItemType it = items.get(index);
        if (it == equippedWeapon && items.indexOf(equippedWeapon) == index) {
            return it.getEquippedWeight();
        }
        return it.weight;
    }

    public boolean isEquippedWeaponSlot(int index) {
        return index >= 0 && index < items.size()
                && items.get(index) == equippedWeapon
                && items.indexOf(equippedWeapon) == index;
    }

    /** Total current encumbrance including worn clothing/gear (at 25% weight) and all carried items. */
    public float getCurrentEncumbrance() {
        float total = 0f;
        for (int i = 0; i < items.size(); i++) {
            total += getItemEffectiveWeight(i);
        }
        // Worn clothing/gear weigh significantly less (25% of base weight)
        if (hasLeatherJacket) total += ItemType.LEATHER_JACKET.getEquippedWeight();
        if (hasRunningShoes) total += ItemType.RUNNING_SHOES.getEquippedWeight();
        if (backpackTier == 1) total += ItemType.SCHOOL_BACKPACK.getEquippedWeight();
        if (backpackTier >= 2) total += ItemType.HIKING_BACKPACK.getEquippedWeight();
        return total;
    }

    public void resetStarterKit() {
        items.clear();
        equippedWeapon = ItemType.BASEBALL_BAT;
        backpackTier = 0; // Starts with NO backpack (limit 10.0)
        hasLeatherJacket = false;
        hasRunningShoes = false;
        flashlightOn = false;

        items.add(ItemType.BASEBALL_BAT);
        items.add(ItemType.WATER_BOTTLE);
        items.add(ItemType.GRANOLA_BAR);
        items.add(ItemType.BANDAGE);
    }

    public boolean canAdd(ItemType item) {
        return getCurrentEncumbrance() + item.weight <= getHardCarryMax() + 0.01f;
    }

    public boolean add(ItemType item) {
        if (!canAdd(item)) return false;
        items.add(item);
        return true;
    }

    public boolean remove(int index) {
        if (index < 0 || index >= items.size()) return false;
        ItemType removed = items.remove(index);
        if (removed == equippedWeapon && !items.contains(removed)) {
            equippedWeapon = findFallbackWeapon();
        }
        if (removed == ItemType.FLASHLIGHT && !items.contains(ItemType.FLASHLIGHT)) {
            flashlightOn = false;
        }
        return true;
    }

    public int refillEmptyBottles() {
        int refilled = 0;
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i) == ItemType.EMPTY_BOTTLE) {
                items.set(i, ItemType.WATER_BOTTLE);
                refilled++;
            } else if (items.get(i) == ItemType.EMPTY_CANTEEN) {
                items.set(i, ItemType.CANTEEN);
                refilled++;
            }
        }
        return refilled;
    }

    private ItemType findFallbackWeapon() {
        for (ItemType it : items) {
            if (it.isWeapon()) return it;
        }
        return null; // Unarmed
    }
}
