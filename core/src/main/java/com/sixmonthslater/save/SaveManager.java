package com.sixmonthslater.save;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.Json;
import com.badlogic.gdx.utils.JsonWriter;
import com.sixmonthslater.entity.Player;
import com.sixmonthslater.items.ItemType;
import com.sixmonthslater.world.GameWorld;
import com.sixmonthslater.world.LootContainer;
import com.sixmonthslater.world.WallSegment;

import java.util.ArrayList;
import java.util.Map;

/**
 * Reads and writes JSON save slots to ~/.sixmonthslater/saves/ (macOS/Linux)
 * or %USERPROFILE%\.sixmonthslater\saves\ (Windows) so saves work cleanly even
 * when running from a packaged .app bundle.
 */
public class SaveManager {
    public static final int MAX_SLOTS = 4;
    private static final String SAVE_DIR = ".sixmonthslater/saves";
    private final Json json;

    public SaveManager() {
        json = new Json();
        json.setOutputType(JsonWriter.OutputType.json);
    }

    private FileHandle getSlotFile(int slot) {
        return Gdx.files.external(SAVE_DIR + "/save_" + slot + ".json");
    }

    public SaveData loadSlot(int slot) {
        FileHandle fh = getSlotFile(slot);
        if (!fh.exists()) return null;
        try {
            return json.fromJson(SaveData.class, fh.readString("UTF-8"));
        } catch (Exception e) {
            return null;
        }
    }

    public SaveData[] loadAllSlots() {
        SaveData[] all = new SaveData[MAX_SLOTS];
        for (int i = 0; i < MAX_SLOTS; i++) {
            all[i] = loadSlot(i + 1);
        }
        return all;
    }

    public void deleteSlot(int slot) {
        FileHandle fh = getSlotFile(slot);
        if (fh.exists()) {
            fh.delete();
        }
    }

    public int findNextFreeSlot() {
        for (int i = 1; i <= MAX_SLOTS; i++) {
            if (!getSlotFile(i).exists()) return i;
        }
        return 1;
    }

    public void saveGame(int slot, GameWorld world, Player player, float spawnX, float spawnY) {
        SaveData data = new SaveData();
        data.slot = slot;
        data.saveName = "Survivor #" + slot;
        data.worldSeed = world.seed;
        data.spawnX = spawnX;
        data.spawnY = spawnY;
        data.playerX = player.pos.x;
        data.playerY = player.pos.y;
        data.facingAngle = player.facingAngle;
        data.health = player.health;
        data.stamina = player.stamina;
        data.hunger = player.hunger;
        data.thirst = player.thirst;
        data.bleeding = player.bleeding;
        data.zombiesKilled = player.zombiesKilled;
        data.timeSurvived = player.timeSurvived;
        data.equippedWeapon = (player.inventory.equippedWeapon != null) ? player.inventory.equippedWeapon.name() : "";
        data.backpackTier = player.inventory.backpackTier;
        data.hasLeatherJacket = player.inventory.hasLeatherJacket;
        data.hasRunningShoes = player.inventory.hasRunningShoes;
        data.flashlightOn = player.inventory.flashlightOn;

        int nParts = player.bodyHealth.parts.length;
        data.partBlunt = new float[nParts];
        data.partScratched = new boolean[nParts];
        data.partBitten = new boolean[nParts];
        data.partBleeding = new boolean[nParts];
        data.partBandaged = new boolean[nParts];
        data.partScratchBleed = new float[nParts];
        data.partHealTimer = new float[nParts];
        for (int i = 0; i < nParts; i++) {
            data.partBlunt[i] = player.bodyHealth.parts[i].bluntTimer;
            data.partScratched[i] = player.bodyHealth.parts[i].scratched;
            data.partBitten[i] = player.bodyHealth.parts[i].bitten;
            data.partBleeding[i] = player.bodyHealth.parts[i].bleeding;
            data.partBandaged[i] = player.bodyHealth.parts[i].bandaged;
            data.partScratchBleed[i] = player.bodyHealth.parts[i].scratchBleedRemaining;
            data.partHealTimer[i] = player.bodyHealth.parts[i].healTimer;
        }

        for (ItemType item : player.inventory.items) {
            data.inventory.add(item.name());
        }

        for (LootContainer c : world.containers) {
            if (c.searched) {
                ArrayList<String> list = new ArrayList<>();
                for (ItemType it : c.items) {
                    list.add(it.name());
                }
                data.modifiedContainers.put(String.valueOf(c.id), list);
            }
        }

        for (int i = 0; i < world.walls.size(); i++) {
            WallSegment w = world.walls.get(i);
            if (w.kind == WallSegment.Kind.DOOR && w.open) {
                data.openDoors.add(i);
            }
        }

        FileHandle dir = Gdx.files.external(SAVE_DIR);
        if (!dir.exists()) {
            dir.mkdirs();
        }
        getSlotFile(slot).writeString(json.prettyPrint(data), false, "UTF-8");
    }

    public void applySaveToWorldAndPlayer(SaveData data, GameWorld world, Player player) {
        player.reset(data.playerX, data.playerY);
        player.facingAngle = data.facingAngle;
        player.health = data.health;
        player.stamina = data.stamina;
        player.hunger = data.hunger;
        player.thirst = data.thirst;
        player.bleeding = data.bleeding;
        player.zombiesKilled = data.zombiesKilled;
        player.timeSurvived = data.timeSurvived;

        player.inventory.items.clear();
        player.inventory.backpackTier = data.backpackTier;
        player.inventory.hasLeatherJacket = data.hasLeatherJacket;
        player.inventory.hasRunningShoes = data.hasRunningShoes;
        player.inventory.flashlightOn = data.flashlightOn;

        if (data.partBlunt != null && data.partBlunt.length == player.bodyHealth.parts.length) {
            for (int i = 0; i < data.partBlunt.length; i++) {
                player.bodyHealth.parts[i].bluntTimer = data.partBlunt[i];
                player.bodyHealth.parts[i].scratched = data.partScratched[i];
                player.bodyHealth.parts[i].bitten = data.partBitten[i];
                player.bodyHealth.parts[i].bleeding = data.partBleeding[i];
                player.bodyHealth.parts[i].bandaged = data.partBandaged[i];
                if (data.partScratchBleed != null && i < data.partScratchBleed.length) {
                    player.bodyHealth.parts[i].scratchBleedRemaining = data.partScratchBleed[i];
                }
                player.bodyHealth.parts[i].healTimer = data.partHealTimer[i];
            }
            player.bleeding = player.bodyHealth.isAnyBleeding();
        }
        if (data.inventory != null) {
            for (String name : data.inventory) {
                try {
                    player.inventory.items.add(ItemType.valueOf(name));
                } catch (Exception ignored) {}
            }
        }
        if (data.equippedWeapon != null && !data.equippedWeapon.isEmpty()) {
            try {
                player.inventory.equippedWeapon = ItemType.valueOf(data.equippedWeapon);
            } catch (Exception e) {
                player.inventory.equippedWeapon = null;
            }
        } else {
            player.inventory.equippedWeapon = null;
        }

        if (data.modifiedContainers != null) {
            for (LootContainer c : world.containers) {
                ArrayList<String> savedItems = data.modifiedContainers.get(String.valueOf(c.id));
                if (savedItems != null) {
                    c.searched = true;
                    c.items.clear();
                    for (String name : savedItems) {
                        try {
                            c.items.add(ItemType.valueOf(name));
                        } catch (Exception ignored) {}
                    }
                }
            }
        }

        if (data.openDoors != null) {
            for (Integer idx : data.openDoors) {
                if (idx >= 0 && idx < world.walls.size()) {
                    WallSegment w = world.walls.get(idx);
                    if (w.kind == WallSegment.Kind.DOOR) {
                        w.open = true;
                    }
                }
            }
        }
    }
}
