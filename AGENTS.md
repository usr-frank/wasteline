# AGENTS.md — WASTELINE context for AI coding agents

Read this file, `docs/DECISIONS.md` and the current phase in `docs/ROADMAP.md` before every task.

## Current phase

**All phases 0-10 complete (2026-11-28) and playtested twice.** Next work is proposed in `docs/COMMUNITY_ROADMAP.md`; still unchecked in game: TaCZ firing/reloading with a real keyboard, the radio voice relay with two players, bucket drinking and the sneak-to-eat check. Phase 9 (Road Trip) complete 2026-11-28. Phase 8 (Fallout) complete 2026-11-28. Phase 7 (Holdfast) complete 2026-11-28. Phase 6 (gunfire) is built; one criterion awaits an owner playtest with TaCZ installed.

Phase 0 (setup) and Phase 1 (body stats, HUD) complete 2026-11-27. Phase 2 (medical) complete 2026-11-28. Phase 3 (climate, clothing) complete 2026-11-28. Phase 4 (Scarcity Engine) complete 2026-11-28. Phase 5 (infected) complete 2026-11-28. Phase 6 (gunfire) built 2026-11-28.

Note: in 26.1 the server config is written to `<game dir>/config/wasteline-server.toml` (not `world/serverconfig/`).

## Stack (pinned in `gradle.properties`; never change versions inside a feature task)

| Piece | Version |
| --- | --- |
| Minecraft | 26.1.2 (unobfuscated; official Mojang names) |
| NeoForge | 26.1.2.130 |
| Java | 25 (Temurin) |
| ModDevGradle | 2.0.148 |
| Gradle (wrapper) | 9.2.1 |
| GeckoLib (pinned, not used yet: see DECISIONS Phase 5) | 5.5.3 — `com.geckolib:geckolib-neoforge-26.1.2` |
| Curios (required since Phase 3) | 15.0.0+26.1.2 |
| Simple Voice Chat API (optional, radios) | 2.6.27 (compileOnly, maven.maxhenkel.de) |
| TaCZ Renovated (runtime bridge only; required for the starting pistol and gun loot) | 1.1.8 R3-hotfix4 (CurseForge, or the GitHub release of q14433686-arch/TaCZ_Renovated) |

Mod ID `wasteline`, base package `com.wasteline`, license MIT (code only).

## Commands

Set `JAVA_HOME` to a JDK 25 first (locally: `C:\Program Files\Eclipse Adoptium\jdk-25.0.5.10002-hotspot`).

- `./gradlew compileJava` — after every file change
- `./gradlew build` — full build, jar in `build/libs/`
- `./gradlew runGameTestServer` — runs all GameTests, exits non-zero on failure. Run before every commit.
- `./gradlew runServer` — dedicated server in `run-server/` (offline mode, 127.0.0.1 only; EULA accepted by the owner)
- `./gradlew runClientJoin` / `runClientJoin2` — dev clients "Dev" and "Survivor2" that join that server directly (two-player tests)
- `./gradlew runClient` — plain dev client (singleplayer), game dir `run/`
- `java tools/dev/Rcon.java "<command>" ...` — send console commands to the running dev server (RCON, password in run-server/server.properties)
- `java tools/textures/MakeItemTextures.java` — regenerate placeholder item textures
- `bash tools/worldgen/make_coast_world.sh` — rebuild the coast world terrain data from vanilla (after a Minecraft update)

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
  config/               server config spec (all gameplay numbers)
  registry/             worldgen (WastelineWorldgen), blocks (WastelineBlocks), entities (WastelineEntities), attachments (body, medical, logout_body), items + creative tab,
                        data maps (nutrition, item_weight, medical_use, disease_exposure)
  body/                 BodyState (attachment), BodyParams (config snapshot), BodyRules
                        (metabolism, shock, death), FoodRules, StaminaRules, BodyEvents (wiring)
  lifecycle/            CoastalSpawn, LifecycleEvents (drops, bed spawn, respawn),
                        LogoutBodies + LogoutBodyLedger (logout body)
  climate/              ClimateState (attachment), ClimateRules (pure), ClimateEvents
  gear/                 ItemCondition, Wetness, Wardrobe (worn clothing incl. Curios), Backpacks, GearEvents (repair)
  food/                 FoodState (component), FoodDecay (pure), FoodEvents (decay scan, smoker, chlorine, drinking)
  infected/             Infected (entity + sight/search goals), Senses (pure), InfectedKind, BrownBear,
                        InfectedEvents (hearing, spawning, vanilla hostiles off, wolves)
  scarcity/             ScarcityData (JSON reload listeners), SpawnPoints + LootLedger (SavedData),
                        ScarcityEngine (pure per-tick work), ScarcityEvents (world adapter, discovery), ScarcityCommands
  compat/tacz/          TaczCompat (runtime event bridge, no compile dependency), Gunfire (noise, wear, jams)
  base/                 BasePartBlock (fence), GateBlock + GateBlockEntity (lock), FlagpoleBlock, BaseLedger
                        (decay SavedData), LockRules (pure: codes, raid windows), BaseEvents
  world/                Coastline (density function), Settlement (structure: cities, towns, hamlets, military zones), SettlementLayout (pure planner),
                        SettlementPiece (buildings, streets, signs), SettlementNames, PlaceNames (name on entering), RoadNetwork + RoadPlanner (roads between towns)
  gear/QuickWear        right-click to wear Curios clothing
  navigation/           NavRules (pure: bearings, radio dial), RadioItem, NavigationEvents (no coordinates, login messages, radio reach)
  compat/voicechat/     WastelineVoicePlugin (Simple Voice Chat plugin, radios; loaded only by that mod)
  vehicle/              Car (entity: driving, parts compartment, fuel), CarRules (pure), CarItem (admin placer)
  hazard/               GasRules (pure), GasZones (SavedData + JSON), HazardEvents (exposure, flares, sync),
                        DynamicEvents (crash/wreck/convoy), HazardCommands
  network/              WastelinePayloads (client-to-server requests carry no data)
  medical/              MedicalState (attachment), Disease (datapack registry), MedicalRules (pure),
                        MedicalEvents (wiring), BloodType, MedicalParams
  gametest/             GameTests, registered in code
  client/               client-only code: WastelineClient, BodyHud (never loaded on servers)
  (added per phase: disease/ climate/ gear/ food/ scarcity/ infected/ base/ hazard/
   vehicle/ network/ compat/)
src/main/resources/data/
  wasteline/data_maps/item/   nutrition, item_weight, medical_use, disease_exposure (server owners can override)
  wasteline/data_maps/item/   also clothing, perishable, repair_kit
  wasteline/curios/          extra slots (eyes, face) and the player slot list; curios/tags/item/ = which items fit
  wasteline/recipe/          boiling water
  wasteline/wasteline/scarcity/ items/ (loot types), zones/, starter_kits/
  wasteline/data_maps/entity_type/ infected_stats; data_maps/game_event/ noise (how far events are heard)
  wasteline/data_maps/block/ loot_point (marker blocks that become spawn points)
  wasteline/wasteline/disease/ disease definitions (datapack registry wasteline:disease)
  wasteline/damage_type/      blood_loss, killed_while_away, sickness
  wasteline/tags/damage_type/ causes_wounds (hits that can open a wound)
  wasteline/tags/damage_type/ no_body_effect (damage that costs no blood/shock)
  minecraft/tags/damage_type/ our damage types added to the bypass_* tags
  wasteline/structure/        GameTest structures (.nbt)
```

## Adding a GameTest

1. Write a `static void name(GameTestHelper helper)` in a test class under `gametest/` and register it with `WastelineGameTests.test("name", Class::name)` (see `BodyGameTests.registerAll()`). The test instance (shared empty structure and environment) is created in code.
2. Prefer pure rule methods (`BodyRules.metabolize`, `StaminaRules.applyTick`, `FoodRules.consume`) with `BodyEvents.params()`; derive expected values from params, not literals.
3. When a real player is needed, use `BodyGameTests.survivor(helper)` (a NeoForge FakePlayer, damageable, never in the player list) and always `remove(player)` in `finally` (it avoids leaving a logout body).
4. Call `helper.succeed()` on success; use `helper.assertTrue/assertFalse` otherwise.
