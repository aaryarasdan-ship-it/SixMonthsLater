package com.sixmonthslater.items;

public enum ItemType {
    // Food (weight, hunger, thirst, hp, stamina, stopsBleed, adrenaline, dmgResist)
    CANNED_BEANS("Canned Beans", Category.FOOD, "Restores +38 Hunger", 0.8f, 38f, 4f, 0f, 0f, false, 0f, 0f),
    CHIPS("Bag of Chips", Category.FOOD, "+22 Hunger, -4 Thirst", 0.3f, 22f, -4f, 0f, 0f, false, 0f, 0f),
    APPLE("Fresh Apple", Category.FOOD, "+16 Hunger, +10 Thirst, +2 HP", 0.3f, 16f, 10f, 2f, 0f, false, 0f, 0f),
    GRANOLA_BAR("Granola Bar", Category.FOOD, "+24 Hunger, +10 Stamina", 0.2f, 24f, 0f, 0f, 10f, false, 0f, 0f),
    CANNED_SOUP("Canned Soup", Category.FOOD, "+32 Hunger, +14 Thirst, +4 HP", 0.8f, 32f, 14f, 4f, 0f, false, 0f, 0f),
    BEEF_JERKY("Beef Jerky", Category.FOOD, "+34 Hunger, +15 Stamina, -6 Thirst", 0.3f, 34f, -6f, 0f, 15f, false, 0f, 0f),
    CHOCOLATE_BAR("Chocolate Bar", Category.FOOD, "+18 Hunger, +25 Stamina", 0.2f, 18f, -2f, 0f, 25f, false, 0f, 0f),
    CANNED_PEACHES("Canned Peaches", Category.FOOD, "+26 Hunger, +22 Thirst", 0.8f, 26f, 22f, 2f, 0f, false, 0f, 0f),
    MRE_RATION("MRE Ration Pack", Category.FOOD, "+65 Hunger, +20 Thirst, +10 HP", 1.1f, 65f, 20f, 10f, 20f, false, 0f, 0f),

    // Hydration & Stamina Drinks
    WATER_BOTTLE("Water Bottle", Category.WATER, "+48 Thirst (refillable)", 0.9f, 0f, 48f, 0f, 0f, false, 0f, 0f),
    CANTEEN("Full Canteen", Category.WATER, "+75 Thirst (refillable)", 1.3f, 0f, 75f, 0f, 0f, false, 0f, 0f),
    SODA_CAN("Soda Can", Category.WATER, "+30 Thirst, +6 Hunger, +10 STA", 0.4f, 6f, 30f, 0f, 10f, false, 0f, 0f),
    SPORTS_DRINK("Sports Drink", Category.WATER, "+42 Thirst, +32 Stamina", 0.7f, 0f, 42f, 0f, 32f, false, 0f, 0f),
    ENERGY_DRINK("Energy Drink", Category.WATER, "+28 Thirst, +55 STA, Surge 20s", 0.6f, 0f, 28f, 0f, 55f, false, 20f, 0f),
    EMPTY_BOTTLE("Empty Bottle", Category.MISC, "Refill at any Sink/Tap [E]", 0.2f, 0f, 0f, 0f, 0f, false, 0f, 0f),
    EMPTY_CANTEEN("Empty Canteen", Category.MISC, "Refill at any Sink/Tap [E]", 0.3f, 0f, 0f, 0f, 0f, false, 0f, 0f),

    // Medical
    BANDAGE("Bandage", Category.MEDICAL, "Stops bleeding, +12 HP", 0.2f, 0f, 0f, 12f, 0f, true, 0f, 0f),
    DISINFECTANT("Disinfectant Wipes", Category.MEDICAL, "Stops bleeding, +18 HP, Resist 30s", 0.3f, 0f, 0f, 18f, 0f, true, 0f, 30f),
    PAINKILLERS("Painkillers", Category.MEDICAL, "+20 HP, Damage Resist 25s", 0.2f, 0f, 0f, 20f, 0f, false, 0f, 25f),
    VITAMINS("Vitamins", Category.MEDICAL, "+45 Stamina, Surge 15s", 0.2f, 0f, 0f, 0f, 45f, false, 15f, 0f),
    FIRST_AID_KIT("First Aid Kit", Category.MEDICAL, "Stops bleeding, +50 HP", 1.2f, 0f, 0f, 50f, 0f, true, 0f, 15f),
    ADRENALINE_SHOT("Adrenaline Shot", Category.MEDICAL, "Full Stamina, +15 HP, Surge 25s", 0.3f, 0f, 0f, 15f, 100f, false, 25f, 0f),
    DUCT_TAPE("Duct Tape", Category.MEDICAL, "Makeshift wrap: stops bleed, +6 HP", 0.4f, 0f, 0f, 6f, 0f, true, 0f, 0f),

    // Survival Gear & Clothing (significantly lower weight when worn/equipped!)
    FLASHLIGHT("Flashlight", Category.GEAR, "Toggle ON/OFF: +3.5 tile vision", 0.5f, 0f, 0f, 0f, 0f, false, 0f, 0f),
    SCHOOL_BACKPACK("School Backpack", Category.GEAR, "Equip: Encumbrance limit 14.0", 1.0f, 0f, 0f, 0f, 0f, false, 0f, 0f),
    HIKING_BACKPACK("Hiking Backpack", Category.GEAR, "Equip: Encumbrance limit 18.0", 1.6f, 0f, 0f, 0f, 0f, false, 0f, 0f),
    LEATHER_JACKET("Leather Jacket", Category.GEAR, "Wear: -35% dmg, less bleed (0.5 wt)", 2.0f, 0f, 0f, 0f, 0f, false, 0f, 0f),
    RUNNING_SHOES("Running Shoes", Category.GEAR, "Wear: +12% speed (0.25 wt)", 1.0f, 0f, 0f, 0f, 0f, false, 0f, 0f),

    // Weapons (weight, damage, range, swingDur, cooldown, staminaCost, knockback, cleaveCount, knockdownChance)
    KITCHEN_KNIFE("Kitchen Knife", 0.6f, 28f, 1.35f, 0.30f, 0.34f, 7f, 3.2f, 1, 0.10f),
    FRYING_PAN("Frying Pan", 1.4f, 30f, 1.50f, 0.40f, 0.45f, 10f, 6.8f, 1, 0.45f),
    LEAD_PIPE("Lead Pipe", 1.8f, 36f, 1.68f, 0.42f, 0.48f, 11f, 6.4f, 2, 0.35f),
    BASEBALL_BAT("Baseball Bat", 2.0f, 38f, 1.75f, 0.44f, 0.50f, 12f, 6.2f, 2, 0.25f),
    CROWBAR("Crowbar", 2.2f, 44f, 1.80f, 0.46f, 0.52f, 13f, 6.6f, 2, 0.30f),
    MACHETE("Machete", 1.6f, 54f, 1.78f, 0.36f, 0.40f, 10f, 5.2f, 2, 0.20f),
    FIRE_AXE("Fire Axe", 3.2f, 62f, 1.92f, 0.56f, 0.62f, 18f, 7.5f, 3, 0.40f),
    SLEDGEHAMMER("Sledgehammer", 5.5f, 78f, 1.96f, 0.68f, 0.76f, 24f, 9.2f, 3, 0.80f);

    public enum Category {
        FOOD, WATER, MEDICAL, GEAR, WEAPON, MISC
    }

    public final String displayName;
    public final Category category;
    public final String description;
    public final float weight;

    // Consumable stats
    public final float hungerRestore;
    public final float thirstRestore;
    public final float healthRestore;
    public final float staminaRestore;
    public final boolean stopsBleeding;
    public final float adrenalineDuration;
    public final float damageResistDuration;

    // Weapon stats
    public final float damage;
    public final float range;
    public final float swingDuration;
    public final float swingCooldown;
    public final float staminaCost;
    public final float knockback;
    public final int cleaveCount;
    public final float knockdownChance;

    ItemType(String displayName, Category category, String description, float weight,
             float hungerRestore, float thirstRestore, float healthRestore, float staminaRestore,
             boolean stopsBleeding, float adrenalineDuration, float damageResistDuration) {
        this.displayName = displayName;
        this.category = category;
        this.description = description;
        this.weight = weight;
        this.hungerRestore = hungerRestore;
        this.thirstRestore = thirstRestore;
        this.healthRestore = healthRestore;
        this.staminaRestore = staminaRestore;
        this.stopsBleeding = stopsBleeding;
        this.adrenalineDuration = adrenalineDuration;
        this.damageResistDuration = damageResistDuration;
        this.damage = 0f;
        this.range = 0f;
        this.swingDuration = 0f;
        this.swingCooldown = 0f;
        this.staminaCost = 0f;
        this.knockback = 0f;
        this.cleaveCount = 0;
        this.knockdownChance = 0f;
    }

    ItemType(String displayName, float weight, float damage, float range, float swingDuration, float swingCooldown,
             float staminaCost, float knockback, int cleaveCount, float knockdownChance) {
        this.displayName = displayName;
        this.category = Category.WEAPON;
        this.description = "DMG " + (int) damage + " | Cleave " + cleaveCount + " | KD " + (int) (knockdownChance * 100) + "%";
        this.weight = weight;
        this.hungerRestore = 0f;
        this.thirstRestore = 0f;
        this.healthRestore = 0f;
        this.staminaRestore = 0f;
        this.stopsBleeding = false;
        this.adrenalineDuration = 0f;
        this.damageResistDuration = 0f;
        this.damage = damage;
        this.range = range;
        this.swingDuration = swingDuration;
        this.swingCooldown = swingCooldown;
        this.staminaCost = staminaCost;
        this.knockback = knockback;
        this.cleaveCount = cleaveCount;
        this.knockdownChance = knockdownChance;
    }

    public boolean isWeapon() {
        return category == Category.WEAPON;
    }

    /** Weight when equipped in hand (weapons) or worn (clothing/gear). */
    public float getEquippedWeight() {
        if (isWeapon()) return weight * 0.30f;
        if (category == Category.GEAR) return weight * 0.25f;
        return weight;
    }
}
