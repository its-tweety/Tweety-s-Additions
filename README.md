# Tweety's Additions

A modular collection of small quality-of-life features and mod addons for **Minecraft 1.21.1 / NeoForge** (`mod_id`: `tweetys_additions`).

> **Note:** Because Tweety's Additions adds custom items (such as the Laser Pointer) and client-side rendering, the mod must be installed on **both client and server** in multiplayer (and works out of the box in singleplayer / LAN). MineColonies is an **optional** dependency.

---

## Included Features

### 1. Laser Pointer (`tweetys_additions:laser_pointer`)
- **Crafting (Shapeless):** `Spyglass` + `Redstone Dust` + `Glowstone Dust`.
- **Usage:** Hold **Right-Click** to project a bright, glowing red laser beam and an impact laser dot onto distant blocks or entities (default range: `128` blocks, configurable up to `256`).
- **Multiplayer-ready:** Visible to both the user (first-person & third-person) and nearby players without extra network packets.
- Available in the **Tools & Utilities** creative tab.

### 2. MineColonies Moving Company *(auto-enabled when MineColonies is installed)*
Globally optimizes MineColonies citizen housing assignments on manual command using exact *Minimum Cost Bipartite Matching* (Hungarian algorithm), placing workers as close as possible to their workplaces.
- **Commands:** `/movingcompany` (alias `/mcmc`):
  - `/movingcompany preview` — dry-run simulation for the colony you are standing in (Owner / Officer / OP).
  - `/movingcompany apply` — applies the optimization if the colony is in `Manual` housing mode; stops with a warning if set to `Automatic`.
  - `/movingcompany apply forceManual` — switches the colony housing mode to `Manual`, sets **all non-`LOCKED` residences** to `Manual` mode, and applies the optimization.
  - `/movingcompany preview <colonyId>` / `/movingcompany apply <colonyId> [forceManual]` — OP / console overloads.
- **Rules & Priorities:**
  - Exact 3D Euclidean distance weighted by job role (`3.0` Courier/Miner/Quarrier/Forester, `2.0` Builder/Farmer/Fisher/Waiter, `1.0` default/Researcher/Chef/Baker/crafters, `0.5` School pupils, `0.0` unemployed/non-school children).
  - Couriers target their assigned **Warehouse** (fallback to Courier's Hut).
  - Respects `HiringMode.LOCKED` houses and excludes Guards, work-at-home trainees, and Tavern visitors.
  - Overcapacity guarantees beds to higher-weight workers first.

---

## Server TOML Configuration
Generated per world at `world/serverconfig/tweetys_additions-server.toml` (or `saves/<world>/serverconfig/` in singleplayer):
- `[general]`
  - `language` — `EN` (default, English) or `IT` (Italian) for server command output.
- `[laser_pointer]`
  - `maxRange` — maximum laser beam distance in blocks (`16.0`–`256.0`, default `128.0`).
- `[moving_company]`
  - `defaultWorkerWeight`, `pupilWeight`, `jobWeights` — role weight tuning for housing optimization.

---

## Building
Requires Java 21 toolchain (auto-provisioned via Gradle Foojay). Official MineColonies `1.1.1420-1.21.1` is resolved from the LDTTeam Maven:
```bash
./gradlew test build
```
Output JAR: `build/libs/tweetys_additions-1.0.0.jar`.
