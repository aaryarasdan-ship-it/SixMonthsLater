# Six Months Later

A standalone desktop survival game heavily inspired by Project Zomboid, built in **Java + libGDX (LWJGL 3)** with a hybrid **2D isometric permanent 768×768 world** and **3D characters, weapons, and zombies**.

## Features
- **Permanent 768×768 County World:** Greenvale Country (farmland, dirt roads, barns, farmhouses), Maple Creek / Oakridge Heights / Southbend Suburbs, and a central Downtown Commercial core with 1- and 2-story buildings.
- **Interactive World Map (`M`):** Zoomable, pannable topographical map with live player location.
- **Project Zomboid-Style Combat & Aiming:** Rotate to mouse only while aiming (`RMB` / `Ctrl`), 200° vision cone (140° focused + 30° peripheral), window peeking, melee weapons (Bat, Crowbar, Fire Axe, Machete, Sledgehammer, etc.), and shoving (`Space`).
- **Per-Limb Injury System (`H`):** Blunt Force Trauma, Scratches (bleed 25% then clot until bandaged), and Bites with an anatomical body health silhouette and unlabeled vertical healthbar.
- **Survival, Encumbrance & Timed Actions:** Hunger, thirst, moodles, drinking/refilling from sinks (`E`), click-to-loot containers, drag-and-drop inventory (`TAB`), encumbrance limits (start with no backpack), and timed actions.
- **Built-In Auto-Updater:** Automatically downloads new `SixMonthsLater.jar` releases from GitHub Releases on launch while keeping saves intact in `~/.sixmonthslater/saves/`.

## Running from Source
```bash
# macOS / Linux
./gradlew :lwjgl3:run

# Windows
gradlew.bat :lwjgl3:run
```

## Packaging Standalone App
```bash
./gradlew :lwjgl3:packageApp
```
