package com.sixmonthslater.save;

import java.util.ArrayList;
import java.util.HashMap;

/**
 * Serializable save state for a single survivor run.
 */
public class SaveData {
    public static final int CURRENT_SAVE_VERSION = 1;

    public int saveVersion = CURRENT_SAVE_VERSION;
    public int slot = 1;
    public String saveName = "Save 1";
    public long worldSeed;

    public float spawnX;
    public float spawnY;
    public float playerX;
    public float playerY;
    public float facingAngle;

    public float health = 100f;
    public float stamina = 100f;
    public float hunger = 100f;
    public float thirst = 100f;
    public boolean bleeding = false;
    public int zombiesKilled = 0;
    public float timeSurvived = 0f;

    public String equippedWeapon = "BASEBALL_BAT";
    public int backpackTier = 0;
    public boolean hasLeatherJacket = false;
    public boolean hasRunningShoes = false;
    public boolean flashlightOn = false;
    public ArrayList<String> inventory = new ArrayList<>();

    // Per-body-part injury state (indexed by BodyHealth.Part ordinal)
    public float[] partBlunt;
    public boolean[] partScratched;
    public boolean[] partBitten;
    public boolean[] partBleeding;
    public boolean[] partBandaged;
    public float[] partScratchBleed;
    public float[] partHealTimer;

    /** For containers that have been modified/searched: containerId -> remaining item names */
    public HashMap<String, ArrayList<String>> modifiedContainers = new HashMap<>();
    /** Indices into GameWorld.walls for doors currently open */
    public ArrayList<Integer> openDoors = new ArrayList<>();
}
