# AGENTS.md — WASTELINE context for AI coding agents

Read this file, `docs/DECISIONS.md` and the current phase in `docs/ROADMAP.md` before every task.

## Current phase

**Phase 0 — Setup: complete (2026-11-27).** Next: Phase 1 — Body stats and HUD.

Note: in 26.1 the server config is written to `run/config/wasteline-server.toml` (not `world/serverconfig/`).

## Stack (pinned in `gradle.properties`; never change versions inside a feature task)

| Piece | Version |
| --- | --- |
| Minecraft | 26.1.2 (unobfuscated; official Mojang names) |
| NeoForge | 26.1.2.130 |
| Java | 25 (Temurin) |
| ModDevGradle | 2.0.148 |
| Gradle (wrapper) | 9.2.1 |
| GeckoLib (from Phase 5) | 5.5.3 — `com.geckolib:geckolib-neoforge-26.1.2` |
| Curios (Phase 3) | 15.0.0+26.1.2 |
| Simple Voice Chat API (Phase 10) | 2.6.27 |
| TaCZ Renovated (Phase 6, optional) | 1.1.8 R3-hotfix4, CurseForge only |

Mod ID `wasteline`, base package `com.wasteline`, license MIT (code only).

## Commands

Set `JAVA_HOME` to a JDK 25 first (locally: `C:\Program Files\Eclipse Adoptium\jdk-25.0.5.10002-hotspot`).

- `./gradlew compileJava` — after every file change
- `./gradlew build` — full build, jar in `build/libs/`
- `./gradlew runGameTestServer` — runs all GameTests, exits non-zero on failure. Run before every commit.
- `./gradlew runServer` / `./gradlew runClient` — manual testing (accept the EULA in `runs/server/eula.txt` once)

## Rules

1. One phase at a time; don't start a phase until the previous phase's acceptance criteria pass.
2. **Verify every class and method** in the pinned version before use (decompiled sources in the IDE, or docs.neoforged.net for 26.1). Most training data predates 26.1. If something can't be found, stop and report.
3. Watch for 1.21-era names: `ResourceLocation` → `Identifier`; item NBT → data components; capabilities for player data → data attachments; GUI `render()` → `extractRenderState()`; GameTests are registry-based (test functions + `test_instance` / `test_environment` JSON). Third-party docs are wrong too: e.g. `minecraft:default` is not a test environment *type* — always confirm in `build/moddev/artifacts/minecraft-patched-*-sources.jar`.
4. All game logic on the server. Client classes live only in `com.wasteline.client` and must never be referenced from common code.
5. Every number is tunable: server config (`WastelineConfig`) or datapack JSON under `data/wasteline/`. Bump `CURRENT_CONFIG_VERSION` and migrate when a key changes.
6. At least one GameTest per feature. Test on a dedicated server (`runServer`), not only singleplayer.
7. One task changes at most ~5 files; split bigger work. Ask before adding a dependency.
8. Commit after each working task: `Phase N.M: short description`.
9. Record every design choice in `docs/DECISIONS.md` with date and reason.
10. IP safety: no DayZ names, map/town names, Bohemia assets, or copied code/assets from other mods (see Roadmap → Mod identity).
11. When unsure, stop and ask the owner a multiple-choice question.

## Folder layout

```
src/main/java/com/wasteline/
  WastelineMod.java     entry point
  config/               server config spec
  gametest/             GameTest functions (instances in data/wasteline/test_instance/)
  client/               client-only code (never loaded on servers)
  (added per phase: registry/ body/ disease/ climate/ gear/ food/ scarcity/ infected/
   base/ hazard/ vehicle/ lifecycle/ network/ compat/)
src/main/resources/data/wasteline/
  structure/            GameTest structures (.nbt)
  test_environment/     GameTest environments
  test_instance/        GameTest instances
```

## Adding a GameTest

1. Add a `Consumer<GameTestHelper>` to `WastelineGameTests` (or a per-module class registered the same way) via the `TEST_FUNCTION` deferred register.
2. Add `data/wasteline/test_instance/<name>.json` pointing at the function, an environment and a structure.
3. Call `helper.succeed()` on success; use `helper.assert*` / `helper.fail(...)` otherwise.
