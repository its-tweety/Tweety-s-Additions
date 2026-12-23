# AGENTS.md — Tweety's Additions

Context and engineering guide for AI coding agents working on **Tweety's Additions** (`tweetys_additions`).

---

## 1. Project Overview & Environment

**Tweety's Additions** is a modular Minecraft mod that serves as a container for small, self-contained quality-of-life features and optional mod addons.

- **Mod ID:** `tweetys_additions`
- **Base Package:** `com.tweetysadditions`
- **Platform:** Minecraft `1.21.1` / NeoForge `21.1.268` (`net.neoforged.moddev` `2.0.150`)
- **Java Toolchain:** Java `21` (auto-provisioned via Gradle Foojay; Gradle wrapper `9.2.1`)
- **Optional Integrations:** MineColonies `1.1.1420-1.21.1` (resolved from official LDTTeam Maven, `type="optional"` in `neoforge.mods.toml`)
- **Deployment Model:** Required on both client and server (registers custom items/models/renderers). Dedicated servers must NEVER load client-only classes.

---

## 2. Repository Structure & Modular Architecture

```text
src/main/java/com/tweetysadditions/
├── TweetysAdditionsMod.java         # @Mod entry point; wires config & feature modules
├── config/
│   └── TweetysConfig.java           # Unified ModConfig.Type.SERVER TOML (lazy SpecHolder)
├── i18n/
│   ├── Language.java                # Server-side language enum (EN default, IT optional)
│   └── Messages.java                # Server-side command chat strings
└── feature/
    ├── laserpointer/                # Always-on feature: item, raycast, client beam renderer
    └── movingcompany/               # Optional MineColonies feature: Hungarian housing optimizer

src/main/resources/
├── META-INF/neoforge.mods.toml      # Mod metadata, logoFile, required/optional dependencies
├── tweetys_additions_logo.png       # 512x512 crisp pixel-art mod icon (logoBlur=false)
├── assets/tweetys_additions/        # Client lang (en_us, it_it), item models, textures
└── data/tweetys_additions/          # Recipes & recipe unlock advancements

src/test/java/com/tweetysadditions/  # Pure JUnit 5 unit tests (no Minecraft runtime boot)
```

### Mandatory Isolation Rules
1. **One package per feature:** Every new feature goes under `com.tweetysadditions.feature.<feature_name>/` with a single `<Feature>Module.java` bootstrap class registered in `TweetysAdditionsMod`.
2. **Client-only isolation:** Keep all rendering, `Minecraft.getInstance()`, `RenderLevelStageEvent`, `RenderType`, etc. inside a dedicated `<Feature>Client.java` / `<Feature>Renderer.java`. Invoke `<Feature>Client.init(...)` **only** behind `if (FMLEnvironment.dist == Dist.CLIENT)` so dedicated servers never load client classes.
3. **Optional mod isolation:** Any feature depending on another mod (e.g., MineColonies) MUST be declared `type="optional"` in `neoforge.mods.toml` and bootstrapped **only** inside `if (ModList.get().isLoaded("<modid>"))`. Never reference optional-mod classes directly in `TweetysAdditionsMod` or `TweetysConfig`.
4. **Config testability:** Keep `ModConfigSpec` inside `TweetysConfig.SpecHolder` (Initialization-on-Demand Holder) and expose pure static helpers/parsers so JUnit tests run in milliseconds without loading NeoForge runtime classes.

---

## 3. Build, Test & Run Commands

| Task | Command | Notes |
| :--- | :--- | :--- |
| Compile, test & package JAR | `./gradlew test build` | Primary verification gate; output JAR at `build/libs/tweetys_additions-<version>.jar` |
| Run unit tests only | `./gradlew test` | Runs JUnit 5 tests (`build/test-results/test/`) |
| Package JAR only | `./gradlew jar` | Fast repackage after resource/asset changes |
| Launch dev server | `./gradlew runServer` | Uses `run/server` working directory |

> **macOS note:** Avoid `./gradlew clean` if Finder/Spotlight creates `.DS_Store` files inside `build/moddev`; instead remove `build/libs build/classes build/resources build/test-results` when you need a fresh compile without wiping the cached Minecraft artifacts.

---

## 4. Development Workflow & Git Discipline

Follow a simple, predictable Git workflow:

### Branching
- Keep `main` always green and releasable (builds cleanly with 0 compiler warnings and all tests passing).
- **Never develop new features directly on `main`.** Create a focused branch per feature or fix:
  - `feat/<short-name>` — new mod feature or enhancement (e.g., `feat/laser-pointer`, `feat/waystone-compass`)
  - `fix/<short-name>` — bug fix (e.g., `fix/laser-wall-clipping`)
  - `refactor/<short-name>` — internal cleanup with no behavior change
  - `docs/<short-name>` — documentation updates only
- Merge back into `main` once verified (prefer fast-forward or squash/clean merge) and delete merged feature branches.

### Atomic Commits
- Make **small, atomic commits**: each commit should represent a single logical change that compiles and passes tests on its own.
- Do **not** mix unrelated changes (e.g., feature implementation + unrelated formatting + dependency bumps) in the same commit.
- Use concise **Conventional Commit** messages in English:
  - `feat(laser-pointer): add shapeless recipe and 3D red beam renderer`
  - `fix(moving-company): respect LOCKED residences during forceManual`
  - `test(config): add validation tests for laser maxRange`
  - `docs: add AGENTS.md development workflow guide`
  - `chore: update .gitignore for logs and IDE directories`
- Never commit generated or local files (`build/`, `.gradle/`, `run/`, `logs/`, `.vscode/`, `.idea/`, `libs/*.jar`, `.DS_Store`).

### Adding a New Feature (Standard Checklist)
1. Branch from up-to-date `main`: `git checkout -b feat/<feature-name>`.
2. Create `com.tweetysadditions.feature.<feature_name>/` with `<Feature>Module.java` (and `<Feature>Client.java` if client-side rendering/UI is needed).
3. Wire the module in `TweetysAdditionsMod` (guard with `ModList.get().isLoaded(...)` if optional, and `FMLEnvironment.dist == Dist.CLIENT` for client hooks).
4. Add any new TOML settings in a dedicated section of `TweetysConfig` (`builder.push("<feature_name>")`) with sane defaults and bounds.
5. Add client translations in **both** `assets/tweetys_additions/lang/en_us.json` and `it_it.json` (and server strings in `Messages.java` if server chat output is added).
6. Keep non-Minecraft logic (math, algorithms, parsers, solvers) in pure Java classes and cover them with JUnit 5 unit tests under `src/test/java/com/tweetysadditions/`.
7. Update `README.md` with crafting/usage/config details for the new feature.
8. Run `./gradlew test build` and verify **0 compiler warnings** (`-Xlint:unchecked`, `-Xlint:deprecation`) and **100% passing tests** before committing.

---

## 5. Coding & Asset Conventions

- **Java 21:** Use `record`, pattern matching, and `final` parameters/locals cleanly; keep classes focused and concise.
- **Zero warnings:** `build.gradle` enables `-Xlint:unchecked` and `-Xlint:deprecation`. Fix warnings rather than suppressing them unless forced by an upstream API.
- **No background tick spam:** Prefer vanilla synced state (e.g., `startUsingItem`) or on-demand commands over server tick handlers and custom network packets whenever possible.
- **Minecraft 1.21.1 resource paths:** Use singular data folders (`data/tweetys_additions/recipe/`, `data/tweetys_additions/advancement/`, `data/tweetys_additions/loot_table/`).
- **Textures & Icons:** Prefer clean, crisp handmade pixel art (16×16 for items/blocks, 32×32 upscaled nearest-neighbor to 512×512 PNG for mod logos) with flat Minecraft-compatible palettes.
