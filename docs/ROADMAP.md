# WASTELINE: DayZ-Inspired Survival Mod for Minecraft Java — AI Agent Roadmap

Nov 27, 2026 · @Francis

## Mission and how to use this roadmap

WASTELINE is a DayZ-inspired hardcore survival overhaul for Minecraft Java, built for multiplayer servers. It turns Minecraft into a permadeath sandbox: hidden body stats, blood and shock, diseases, clothing warmth and wetness, a server-side loot economy, smarter infected, gas zones, base building and vehicles.

The mod is built in 11 phases, from project setup to a custom world. Each phase ships a playable, testable build. An AI coding agent should work through this doc top to bottom.

Rules for the AI agent:

1. Work on one phase at a time. Do not start a phase until the previous phase's acceptance criteria pass.
2. Treat the version and API facts in Section 2 as a starting point, not truth. Check every class and method name against the official loader docs for the pinned version before writing code.
3. Keep all game logic on the server. The client only displays what the server sends.
4. Make every number tunable. Rates, thresholds and loot counts live in config or datapack JSON, never hard-coded.
5. Write at least one automated GameTest per feature, and test on a dedicated server, not only singleplayer.
6. Commit after each working task, with a short message naming the phase and task.
7. When unsure, stop and ask the human owner a multiple-choice question rather than guessing.

## Minecraft Java modding in late 2026

Modding changed a lot in 2026: new version numbers, Java 25, and no more code obfuscation. Old tutorials and AI training data from 1.20–1.21 are often wrong for current versions.

| Fact | Detail | Source |
| --- | --- | --- |
| Version numbering | Year-based since 26.1: all 2026 updates start with 26 | [TechSpot](https://www.techspot.com/news/111417-minecraft-java-edition-finally-moving-opengl-multi-threaded.html) |
| Current release | 26.3 "Wilderness Bound", released 15 September 2026; 26.4 in pre-releases since 24 November | [Supercraft](https://supercraft.host/blog/minecraft-java-26-3-servers/) |
| Java | Java 25 required since 26.1 | [Minecraft.net](https://www.minecraft.net/tr-tr/article/minecraft-26-1-snapshot-1) |
| Obfuscation | Removed from 26.1 onward. 1.21.11 was the last obfuscated version. Mappings like Yarn and Parchment are no longer needed | [NeoForged blog](https://neoforged.net/news/2025-retrospection/) |
| Renames | `ResourceLocation` is now `Identifier`. GUI rendering was rewritten (for example `Screen.render()` became `extractRenderState()`) | [Release notes example](https://github.com/imndllnuri/easy-sort/releases/tag/v1.3.0) |
| Build tools | NeoForge: ModDevGradle 2.x. Fabric: Loom 1.16+, which no longer remaps. Gradle 9.1 or newer | [NeoForged 26.1 blog](https://neoforged.net/news/26.1release) |
| NeoForge versions | Four parts, matching Minecraft: 26.1.0.10-beta means Minecraft 26.1, NeoForge build 10 | [NeoForged 26.1 blog](https://neoforged.net/news/26.1release) |
| Multi-loader | Architectury lagged behind the unobfuscated build model; projects moved to each loader's own tooling | [Release notes example](https://github.com/imndllnuri/easy-sort/releases/tag/v1.3.0) |

The core building blocks an agent will use:

- **Registries:** every item, block, entity, sound and effect is registered with a deferred register.
- **Data components:** per-item-stack data such as condition, wetness or magazine contents. They replaced item NBT.
- **Data attachments:** per-player, per-entity, per-chunk or per-level data, saved automatically. NeoForge attachments can sync to the client from the builder, and can be copied on death. [NeoForge docs](https://docs.neoforged.net/docs/1.21.11/datastorage/attachments)
- **SavedData:** world-wide state, such as the loot economy ledger.
- **Networking:** custom payloads for anything attachments do not sync.
- **Events and mixins:** events first; mixins only when no event exists.
- **Datapacks:** loot tables, recipes, tags, worldgen and the mod's own JSON configs. Server owners can change them without code.
- **GameTest:** automated in-world tests that run on a server.

## Loader and version decision

Build on **NeoForge for Minecraft 26.1.2**, with Java 25, ModDevGradle 2.x and Gradle 9.1+. Plan a port to 26.4 once the key dependencies support it.

Why NeoForge over Fabric:

- **Built-in tools for heavy server logic.** Data attachments with built-in client sync and copy-on-death, a config system, and an event bus covering most of what this mod needs. Fabric offers similar pieces, but spread across Fabric API and extra libraries.
- **The content ecosystem.** Large content and overhaul mods have largely moved to NeoForge. NeoForge 1.21 alone passed 16,000 mods. [NeoForged blog](https://neoforged.net/news/2025-retrospection/)
- **The mods worth integrating are there.** A NeoForge port of the TaCZ gun mod exists for 26.1.2 and 26.2. [TaCZ Renovated](https://www.curseforge.com/minecraft/mc-mods/unofficial-tacz-renovated) Simple Voice Chat ships NeoForge builds for 26.1.x and 26.2. [Modrinth](https://modrinth.com/plugin/simple-voice-chat/version/picJqKsC)
- **Fabric's main edge is speed of updates and lightweight mods.** That matters less for a big overhaul that depends on other mods anyway.

Why 26.1.2 rather than 26.3:

- The NeoForge team expected 26.1 to become the next long-term modding version, replacing 1.21.1. [NeoForged 26.1 blog](https://neoforged.net/news/26.1release)
- Key dependencies are most active there. Simple Voice Chat's newest NeoForge build targets 26.1.x, and its latest found build is for 26.2, not 26.3.
- Some maintainers call 26.2 too new to be their primary target. [Legendary Survival Overhaul port](https://moddex.gg/mod/legendary-survival-overhaul-unofficial-port)

Phase 0 must re-check this. If every required dependency has a stable build for a newer version, the agent may move up and record why.

No multi-loader at launch. Ship one reliable NeoForge release, then consider a Fabric port only if players ask for it.

## Mod identity and IP safety

The working name is **WASTELINE** (mod ID `wasteline`). Other candidates: *Last Coast*, *Fallow*, *Bleakline*. Check each against Modrinth and CurseForge before choosing.

The mod is inspired by DayZ's ideas. It copies none of its property. Game mechanics are generally fine to reuse; names, art and sounds are not.

- **Never use:** the DayZ name or logo in the mod name, Bohemia Interactive assets, map names (Chernarus, Livonia, Sakhal, Nasdara), town names, item names that are DayZ-specific, or ripped models, textures and sounds.
- **Rename everything.** For example: "PO-X" becomes "Agent Grey", the "Central Economy" becomes the "Scarcity Engine", and "NWAF" becomes an original airfield.
- **Describe it honestly** as "a hardcore survival overhaul inspired by DayZ-style games". Do not suggest it is official.
- **Respect other mods' licenses.** TaCZ code is GPL-3.0 and its default gun pack assets are CC BY-NC-ND 4.0. Depend on it as a separate mod; never copy its code or assets into WASTELINE. [Mod listing](https://www.modpackindex.com/mod/174860/unofficialtacz-renovated)
- **Choose a license early.** MIT or LGPL-3.0 for code, and a separate license for art. Write it in `LICENSE` in Phase 0.

I am not a lawyer. Have the name and description checked before public launch if the project grows.

## The puzzle: DayZ systems mapped to Minecraft

Every DayZ system has a Minecraft home. Most are built from attachments, data components and events; only guns, voice and some art come from other mods.

| DayZ system | Minecraft approach | Key tech | Build or integrate | Difficulty | Phase |
| --- | --- | --- | --- | --- | --- |
| Health, Blood (0–5,000), Shock, unconsciousness | Hide vanilla hearts. Store Blood and Shock per player; at 0 Health the player dies. Unconscious = frozen movement, black screen, timer | Player attachment, custom HUD layer, tick event | Build | Medium | 1 |
| Energy, Water, stomach volume | Replace the vanilla hunger bar with Energy and Water (0–5,000) and a 2 L stomach that causes vomiting when overfilled | Player attachment, food data components | Build | Medium | 1 |
| Stamina and carry weight | Stamina bar; every item gets a weight; max stamina drops above 6 kg | Item weight data map, attribute modifiers | Build | Medium | 1 |
| Bleeding, fractures, bandages, splints | Wound list per player; each wound drains Blood until bandaged. Falls can break legs (slowness, no sprint) | Player attachment, damage events, custom items | Build | Medium | 2 |
| Diseases and medicines | Disease objects with stages, timers, symptoms and cures (tetracycline, charcoal, vitamins) | Disease registry, JSON definitions, sounds, mob effects for symptoms | Build | High | 2 |
| Blood types, transfusion, saline | Random type per new character; blood bags carry a type; wrong type causes a hemolytic reaction | Data components on blood bag items | Build | Low | 2 |
| Temperature and heat comfort | Body heat from biome, altitude, time, weather, shelter, fires and clothing insulation | Tick event, biome temperature, block scan near player | Build (not Tough As Nails) | High | 3 |
| Clothing slots, insulation, wetness | Extra slots for vest, belt, gloves, backpack, eyes, face. Each piece has insulation, cargo size and wetness | Curios or Accessories library for slots; data components for wetness | Integrate slot library, build logic | High | 3 |
| Item condition (Pristine to Ruined) and repair kits | Every relevant item carries a condition from 0 to 100% shown as one of 5 states | Data component, tooltip event, repair recipes | Build | Low | 3 |
| Food states and decay | Raw, cooked, dried, burned, rotten; decay faster in the inventory | Data component with timestamps, campfire and furnace hooks | Build | Medium | 3 |
| Water safety | Water from ponds and rivers is unsafe; wells and purified bottles are safe | Bottle data component, block-interaction event | Build | Low | 3 |
| Loot economy and tiers | Server keeps a target count per item; spawns loot in tagged spawn points by tier zone; despawns untouched items; never respawns near players | SavedData ledger, datapack JSON, chunk scan, loot tables | Build | Very high | 4 |
| Fresh spawn on the coast | Respawn at random coastal points with starter kit; no bed respawn | Respawn event, config list of spawn areas | Build | Low | 4 |
| Infected AI | Custom zombie types: hear sounds, see players, search last known position, cannot open doors | Custom entities, AI goals, vibration/sound system, GeckoLib animations | Build | High | 5 |
| Wildlife: wolves, bears | Tune vanilla wolves into hostile packs; add a bear | Spawn rules, AI goals | Build | Medium | 5 |
| Firearms, magazines, attachments | Use TaCZ (NeoForge port) as an optional dependency; hook gunshot noise into infected hearing and guns into item condition | Compat module, TaCZ events and API | Integrate | Medium | 6 |
| Base building, flag territory, locks | Kit-based fences, gates, watchtowers; flagpole refreshes decay in a radius; combination and code locks | Multi-stage blocks with block entities, SavedData for territories | Build | High | 7 |
| Gas zones and NBC gear | Area hazard with particle fog; drains Blood unless all 6 NBC pieces and a filter are worn | Level attachment for zone list, particles, filter durability | Build | Medium | 8 |
| Dynamic events: heli crash, police wreck, convoy | Timed structure placement with loot and guard mobs, visible smoke | Structure templates, scheduler in SavedData | Build | Medium | 8 |
| Vehicles with parts | Car entity with part slots (battery, spark plug, radiator, wheels, fuel) | Custom entity, menu, GeckoLib model | Build (stretch goal) | Very high | 9 |
| No minimap; map, compass, GPS | Disable minimap mods server-side; custom map item that shows position only with compass or GPS | Item logic, server rules | Build | Low | 10 |
| Custom world (original "Chernarus-like" region) | Hand-built map loaded as a world, or a world preset with coast, towns and military zones | Structure sets, jigsaw, world presets | Build | Very high | 10 |
| Permadeath and logout timer | On death: drop everything, new random spawn. On logout: body stays in the world for 15 seconds | Death and logout events | Build | Medium | 1 |
| Proximity voice chat | Simple Voice Chat as recommended companion; radios optional | Simple Voice Chat API | Integrate | Low | 10 |

## Architecture

WASTELINE is one NeoForge mod split into eight server-side modules that share one data layer. Every rule runs on the server; the client draws synced values and sends player actions.

&#91;embedded content: WASTELINE architecture · client, 8 server modules, shared data, optional compat\]

Optional compat modules load only when the other mod is installed, so WASTELINE runs without them.

Folder layout:

```
src/main/java/com/wasteline/
  WastelineMod.java          entry point
  registry/                  items, blocks, entities, sounds, attachments, data components
  body/                      blood, shock, energy, water, stamina, wounds, medicine
  disease/                   disease engine and stages
  climate/                   body heat, wetness, insulation
  gear/                      clothing slots, item condition, weight
  food/                      food states, decay, cooking, water safety
  scarcity/                  loot ledger, spawn points, tier zones
  infected/                  infected and animal entities, AI goals, senses
  base/                      kits, fences, gates, flags, locks
  hazard/                    gas zones, dynamic events
  vehicle/                   vehicles and parts (stretch)
  lifecycle/                 spawn, death, logout timer
  network/                   custom payloads
  compat/tacz/, compat/voicechat/   optional integrations
  client/                    HUD, screens, renderers (never loaded on servers)
src/main/resources/data/wasteline/
  scarcity/items/*.json      one file per item group
  scarcity/zones/*.json      tier zones and spawn areas
  diseases/*.json            disease definitions
```

Data model:

- **Player attachments** hold the body state, synced only to the owning player. Never copied on death: death means a fresh survivor.
- **Item data components** hold condition (0–100), wetness (0–100), food state and timestamps, magazine contents, and blood type on blood bags.
- **World SavedData** holds the loot ledger, active gas zones, flag territories and the event schedule.
- **Server config** holds rates and thresholds. **Datapack JSON** holds loot, diseases and zones, so server owners can tune without code.

Example Scarcity Engine entry, the WASTELINE version of DayZ's types.xml:

```json
{
  "item": "wasteline:tetracycline",
  "nominal": 40,
  "min": 20,
  "lifetime_seconds": 7200,
  "restock_seconds": 1800,
  "usage": ["medic", "town"],
  "tiers": [1, 2, 3],
  "quantity": { "min": 1, "max": 4 }
}
```

## Build vs integrate: existing mods

Integrate only where another mod is mature and separate from WASTELINE's core loop. Build everything that touches the body, clothing and loot, because those systems must talk to each other.

| Mod | What it gives | Versions found (Nov 2026) | Decision |
| --- | --- | --- | --- |
| [TaCZ Renovated](https://www.curseforge.com/minecraft/mc-mods/unofficial-tacz-renovated) (unofficial port) | Guns, attachments, ammo, data-driven gun packs; verified in dedicated-server play | NeoForge 26.2, 26.1.2 | Optional dependency in Phase 6. GPL-3.0: depend on it, never copy code |
| [TaCZ Reforged](https://www.curseforge.com/minecraft/mc-mods/tacz-reforged) (unofficial port) | Same mod, all four loaders | 26.2 | Fallback if Renovated stops updating |
| [Simple Voice Chat](https://modrinth.com/plugin/simple-voice-chat/version/picJqKsC) | Proximity voice, groups, server-side config | NeoForge 26.1.x, 26.2 | Recommended companion; integrate radios later |
| GeckoLib | Animated models for infected, animals, vehicles | 5.5.1 for NeoForge 26.2, per [this changelog](https://www.curseforge.com/minecraft/mc-mods/just-enough-guns-for-neoforge/files/8287081) | Required dependency from Phase 5. Verify the 26.1.2 build in Phase 0 |
| Curios or Accessories | Extra equipment slots (vest, belt, gloves, backpack) | Not verified for 26.1.2 | Phase 0 check. If neither exists, build custom slots |
| [Tough As Nails](https://modrinth.com/mod/tough-as-nails/version/UEvvcLc2) | Temperature and thirst | Fabric, Forge, NeoForge 26.1.2 and 26.2 | Do not integrate. Study it, then mark it incompatible: it overlaps Phase 1 and 3 |
| [Legendary Survival Overhaul](https://moddex.gg/mod/legendary-survival-overhaul-unofficial-port) | Temperature, thirst, limb health | Unofficial NeoForge ports; All Rights Reserved | Do not integrate; reference only |
| Lootr | Per-player loot chests | Not checked | Do not use: per-player loot breaks shared scarcity |
| Minimap mods (Xaero's, JourneyMap) | Minimaps | Not checked | Detect and disable on the server where the mod supports it; document in the server guide |
| Vehicle mods | Cars, boats | Not checked for 26.1.2 | Build simple vehicles in Phase 9; check integration options first |

## Phased roadmap

The phases below are complete. What comes next is proposed in [COMMUNITY_ROADMAP.md](COMMUNITY_ROADMAP.md).

Phases 0–5 build the core loop and end with a public alpha. Phases 6–8 are named updates toward 1.0; phases 9–10 are stretch goals.

&#91;embedded content: WASTELINE roadmap · 11 phases in 4 stages, 3 gates\]

Sizes are relative: S, M, L, XL. Each phase's acceptance criteria are checkboxes; tick them as they pass.

### Phase 0 — Setup (S)

Goal: an empty mod that builds, starts on a server and passes one test.

- Confirm the stack: NeoForge 26.1.2.x, GeckoLib, Curios or Accessories, TaCZ Renovated, Simple Voice Chat. Record versions in `gradle.properties` and the reasons in `docs/DECISIONS.md`.
- Create the project from the NeoForge mod template with ModDevGradle and Java 25. Mod ID `wasteline`.
- Add `LICENSE`, `AGENTS.md`, `docs/DECISIONS.md`, and a GitHub repo with an automated build and test run.

* [x] `./gradlew build` passes in CI
* [x] `runClient` and `runServer` start with the mod loaded
* [x] One empty GameTest passes

### Phase 1 — Body stats and HUD (M)

Goal: the vanilla hunger bar is gone; the player lives by Blood, Shock, Energy and Water.

- Player attachment for Blood (0–5,000), Shock (0–100), Energy and Water (0–5,000, start 600), stomach (2 L) and stamina.
- Hide vanilla hearts and hunger; draw custom badges with trend arrows.
- Health regenerates only when Energy and Water are high. Shock at 100 causes unconsciousness.
- Item weights; max stamina drops 1.75 per kg above 6 kg.
- Lifecycle: death drops everything and respawns a fresh survivor at a random coastal point; beds do not set spawn; on logout the body stays in the world for 15 seconds.

* [x] Stats survive a server restart
* [x] HUD matches server values within 1 second
* [x] GameTests: drain rates, regeneration, death at 0 Health, stamina weight penalty

### Phase 2 — Medical and disease (L)

Goal: wounds, illness and medicine work as in the DayZ research.

- Wounds from damage; each drains Blood until bandaged. Rags, bandages, disinfectant.
- Fractures from falls; splint; morphine and epinephrine.
- Disease engine reading JSON: stages, symptoms, cures, contagion. First set: cholera, salmonella, food poisoning, cold → flu → pneumonia, wound infection.
- Medicines: tetracycline, charcoal, multivitamins.
- Blood types, blood test kit, blood bags with IV kit, saline.

* [x] Every disease can be caught and cured as in the research table
* [x] Wrong blood type causes a hemolytic reaction
* [x] One GameTest per disease and per medicine

### Phase 3 — Climate, clothing and items (L)

Goal: staying warm and dry decides survival.

- Item condition component with 5 states and repair kits.
- Extra clothing slots; clothing items with insulation, cargo size and maximum wetness.
- Wetness from rain and swimming; drying near fire. Insulation multipliers: condition 100/90/80/50/0%; wetness 90/50/10/−15%.
- Body heat from biome, altitude, time, weather, shelter and fires; long cold leads to the cold disease.
- Food states and decay; water safety, chlorine tablets and boiling.

* [x] GameTest: a Soaked jacket gives 10% of its insulation
* [x] A naked player in night rain catches a cold
* [x] Raw meat rots on schedule; dried meat lasts longer

### Phase 4 — Scarcity Engine (XL)

Goal: loot spawns by tier, stays scarce and never respawns under a player's nose.

- Spawn points in buildings and structures, tagged by usage (town, medic, police, military).
- Tier zones and coastal spawn areas in JSON; starter kit.
- Ledger in SavedData with nominal, min, lifetime and restock; spawning and cleanup spread across ticks.
- No spawning within a configured distance of any player.
- Admin commands: economy status and reload.

* [x] Item counts move toward nominal within the restock window
* [x] No loot spawns inside the player exclusion radius
* [x] Under 2 ms average tick time with 2,000 spawn points

### Phase 5 — Infected and wildlife (L)

Goal: infected hunt by sight and sound, and can be evaded.

- Infected types: civilian, police, soldier, armored, screamer, gas-resistant.
- Senses: sight cone, hearing through Minecraft's game-event and vibration system, search of the last known position. No doors, no ladders.
- Melee hits can cause bleeding. Spawns near players by zone.
- Wolf packs and a bear. Original GeckoLib models.

* [x] Crouching and breaking line of sight loses a chasing infected
* [x] A screamer pulls infected within a configured radius
* [x] Loud actions draw infected from the configured distance

### Phase 6 — Gunfire (M)

- Compat module for TaCZ: guns and ammo enter the Scarcity Engine as military-tier loot; gunshots create noise that infected hear; weapon condition where TaCZ allows it.

* [x] The mod runs normally without TaCZ installed
* [ ] With TaCZ, gunshots draw infected (rule tested; needs an owner playtest with TaCZ installed)

### Phase 7 — Holdfast (L)

- Fence and watchtower kits built in stages; gates with combination locks and battery code locks; flagpole territory that refreshes decay; storage lifetime; raid tools and an optional raid schedule.

* [x] An unmaintained base decays after the configured time
* [x] Code lock freezes for 30 seconds after 3 wrong codes

### Phase 8 — Fallout (M)

- Static and dynamic gas zones with a flare warning; 6-piece protective suit and filters that wear out; gas poisoning and antidote.
- Dynamic events: helicopter crash, police wreck, convoy, each with smoke, loot and guards.

* [x] An unprotected player loses Blood in gas; the full kit protects until the filter is ruined
* [x] Events appear, despawn and never spawn next to players

### Phase 9 — Road Trip (XL, stretch)

- Car entity with battery, spark plug, radiator, wheels and fuel; parts can be locked with tools; a small boat.

* [x] Cars drive, need parts and fuel, and save (done 2026-11-28; the small boat is the vanilla boat for now)

### Phase 10 — The Coast (XL, stretch)

- Server rules against minimaps; map, compass and GPS items; an original world with coast, towns and military zones; radios through Simple Voice Chat.

* [x] No coordinates; map, compass and GPS; radios through Simple Voice Chat (built 2026-11-28; voice relay needs a two-player playtest)
* [x] An original world with coast, towns and military zones (custom world generation: "The Coast" world type, towns and military zones; 2026-11-28)

## Agent prompt templates and guardrails

The biggest risk in AI-built mods is invented or outdated API names. Most training data predates 26.1, so the agent must check the real classes before writing code.

Guardrails:

1. **Pin versions in one place.** `gradle.properties` holds the Minecraft, NeoForge, GeckoLib and dependency versions. Never change them inside a feature task.
2. **Verify before use.** Before using any class or method, find it in the decompiled sources (the IDE can open them, and the game code is unobfuscated) or in the NeoForge docs for the pinned version. If it cannot be found, stop and report.
3. **Watch for 1.21-era names.** `ResourceLocation` is now `Identifier`. GUI rendering changed. Item NBT is now data components. Capabilities for player data are now attachments.
4. **Compile after every file.** Run `./gradlew compileJava` after each change, and `./gradlew runGameTestServer` before each commit.
5. **Server first.** Client classes live under a `client` package and are never loaded on a dedicated server. Test with `runServer` every phase.
6. **Small tasks.** One task changes at most about 5 files. Bigger work is split.
7. **Keep a decisions log.** `docs/DECISIONS.md` records every choice with the date and reason, so later sessions do not undo it.
8. **Keep a context file.** `AGENTS.md` (or `CLAUDE.md`) at the repo root summarises the stack, rules above, folder layout and current phase. Update it at the end of each phase.

Task prompt template (copy one per task):

```markdown
# Task: <Phase N.M — short name>

## Context
- Repo: wasteline, NeoForge <pinned version>, Minecraft <pinned version>, Java 25
- Read first: AGENTS.md, docs/DECISIONS.md, the files listed below
- Related files: <paths>

## Goal
<One sentence: what the player will notice when this works>

## Requirements
- <Behaviour 1, with numbers taken from config, not hard-coded>
- <Behaviour 2>
- Server-authoritative; client only renders synced data

## Out of scope
- <Things not to touch>

## Acceptance criteria
- [ ] ./gradlew build passes
- [ ] GameTest <name> passes: <what it checks>
- [ ] Manual check on dedicated server: <steps>

## Rules
- Verify every API in the pinned version before use; report anything missing
- Change at most ~5 files; ask before adding a dependency
- Update docs/DECISIONS.md if you made a design choice
```

Phase review prompt (run at the end of each phase):

```markdown
Review Phase <N> of WASTELINE against the roadmap's acceptance criteria.
List: criteria met, criteria not met, bugs found, hard-coded values that should be config,
client-only code reachable from the server, and missing GameTests. Do not write new features.
```

## Testing, performance and release quality

Every phase ends with three kinds of test: automated GameTests, a dedicated-server play test, and a performance check with 20 or more simulated players.

- **GameTests** cover rules with clear numbers. Examples: an unbandaged wound drains Blood at the configured rate; drinking pond water rolls cholera at the configured chance; a Soaked jacket gives 10% of its insulation.
- **Unit tests** cover pure logic with no world, such as disease stage timing and loot ledger maths.
- **Dedicated-server play test:** two real clients on a local `runServer`. Check that nothing crashes, the HUD matches server values, and stats survive a restart.
- **Performance:** profile with the Spark mod. Budgets per server tick: player stats under 0.5 ms for 20 players; loot engine under 2 ms average, run in slices across ticks, never in one burst.
- **Save safety:** test upgrading a world from the previous WASTELINE version before each release. Keep a config version number and migrate old configs.
- **Release checklist:** changelog written, version bumped, `./gradlew build` clean, server and client tested, config defaults reviewed, known issues listed.

## Launch plan

Launch publicly after Phase 5, when the core loop is fun: spawn on the coast, find gear, get sick, fight infected, die. Later phases ship as big named updates, which keeps the community coming back.

1. **Closed playtest (after Phase 3).** 10–30 players on one test server, recruited from a Discord. Collect feedback with a short form after each session.
2. **Alpha launch (after Phase 5).** Publish on Modrinth and CurseForge with a clear "alpha" label, a server-setup guide and a recommended companion list (Simple Voice Chat, TaCZ port).
3. **Reddit launch post.** Post to r/feedthebeast and r/Minecraft with a 60–90 second trailer. Lead with three moments players remember: bleeding out while bandaging under a tree; a screamer pulling a horde onto you; walking into the gas without a filter.
4. **Showcase server.** Run one public server for the first month so people can try it without setup.
5. **Content creators.** Send early builds to small and mid-size survival YouTubers a week before launch.
6. **Feedback loop.** Public issue tracker, a Discord with bug and suggestion channels, and a public roadmap that mirrors the phases in this doc.
7. **Named updates.** Phase 6 "Gunfire", Phase 7 "Holdfast", Phase 8 "Fallout", Phase 9 "Road Trip", Phase 10 "The Coast".

## Risks, open questions and sources

The biggest risks are scope, outdated AI knowledge and dependencies that stop updating. Each has a fallback.

| Risk | Fallback |
| --- | --- |
| Scope: phases 9–10 are very large | Ship 1–8 as "complete"; vehicles and custom world are stretch goals |
| Agent uses pre-26.1 APIs | Guardrails in Section "Agent prompt templates"; compile after every file |
| TaCZ port is unofficial and could stop updating | Keep guns in a separate compat module; switch to TaCZ Reforged or build simple native guns |
| Loot engine hurts server performance | Spread work across ticks; cap spawns per tick in config; profile with Spark |
| Too punishing for new players | Every rate in config; ship "Hardcore" and "Survivor" presets |
| Name or asset complaints | Original names and art only (Section "Mod identity") |

Open questions to settle in Phase 0:

- Does a Curios or Accessories build exist for NeoForge 26.1.2?
- Does GeckoLib have a stable 26.1.2 build?
- Which art style: vanilla-like textures or more realistic?

Sources (opened or searched on 27 November 2026; DayZ facts come from the earlier DayZ 1.30 research):

- [Supercraft: Minecraft Java 26.3 on servers](https://supercraft.host/blog/minecraft-java-26-3-servers/)
- [TechSpot: version numbering and Vulkan](https://www.techspot.com/news/111417-minecraft-java-edition-finally-moving-opengl-multi-threaded.html)
- [Minecraft.net: 26.1 Snapshot 1](https://www.minecraft.net/tr-tr/article/minecraft-26-1-snapshot-1)
- [Minecraft Wiki: 26.1 development versions](https://minecraft.wiki/w/Java_Edition_26.1/Development_versions)
- [NeoForged: 2025 retrospective](https://neoforged.net/news/2025-retrospection/)
- [NeoForged: NeoForge for Minecraft 26.1](https://neoforged.net/news/26.1release)
- [NeoForge docs: data attachments](https://docs.neoforged.net/docs/1.21.11/datastorage/attachments)
- [Example 26.1.2 port notes](https://github.com/imndllnuri/easy-sort/releases/tag/v1.3.0)
- [TaCZ Renovated](https://www.curseforge.com/minecraft/mc-mods/unofficial-tacz-renovated) and [TaCZ Reforged](https://www.curseforge.com/minecraft/mc-mods/tacz-reforged)
- [Simple Voice Chat on Modrinth](https://modrinth.com/plugin/simple-voice-chat/version/picJqKsC)
- [Tough As Nails 26.2 port](https://modrinth.com/mod/tough-as-nails/version/UEvvcLc2)
- [Legendary Survival Overhaul unofficial port](https://moddex.gg/mod/legendary-survival-overhaul-unofficial-port)
- [Iced Fox Studios: Fabric vs NeoForge 2026](https://www.icedfoxstudios.com/tutorials/fabric-vs-neoforge-minecraft-modding-2026/)
