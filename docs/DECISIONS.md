# Decisions log

Newest first. Each entry: date, decision, reason. Later sessions must not undo these without a new entry.

## 2026-11-28 — Phase 2 medical and disease

**Wound system: attachment-based, server-side tracking.** Each player has a `wasteline:wounds` attachment (list of active wounds, keyed by body part). When a player takes damage, `BodyEvents.onLivingDamage` rolls for wound creation based on `woundChance` and damage type (cutting, piercing, blunt). Wounds store: location (head, torso, left/right arm/leg), type (cut, puncture, bruise), severity (0–100), infection status, age in ticks. Reason: clean separation from body stats; can be queried and modified by other systems (infection, medicine, bleeding).

**Bleeding model: direct blood loss per tick.** Each wound bleeds per tick based on `bleedRatePerSeverity` and wound type (cuts bleed faster than bruises). Bandaging reduces bleeding to zero instantly but doesn't heal the wound (severity unchanged); once unbandaged, bleeding resumes. Cloth wraps are reusable; gauze is single-use. Reason: simple, predictable, matches DayZ mechanic.

**Infection: tick-based threshold model.** Wounds dirty (infected_ticks > 0) when created by dirty damage types (thorns, mob attacks, specific tool tags). Infection risk increases every tick; at `infectionThreshold` ticks, the wound becomes "infected" (a flag). Infected wounds bleed at `infectedBleedMultiplier` and cost health per tick. Antibiotics halt progression and slowly reduce infection. Reason: gives players time to respond but punishes neglect; infected status is a toggle, not a numeric value, so UI is simple.

**Wound severities and healing.** Wounds start at a base severity based on damage and type. Healing items (bandages, splints, sutures) can be applied directly to a wound using an item interaction (Curios slot integration planned Phase 3). Healing reduces severity at a rate tuned by item type. Scarring: once a wound reaches severity 0, it's removed unless scarring is enabled in config. Reason: gives healing items clear gameplay purpose; scars can track old injuries for future systems (infection history, weakness).

**Fractures: separate from wounds.** Large blunt damage to limbs may cause fractures (checked on registration). Fractured limbs have reduced stamina recovery (`fracturePenalty` stamina/tick) and reduced swing speed for attacks. Splints heal fractures at a configured rate; complete healing removes the fracture flag. Reason: thematically distinct from cuts/punctures; affects different stats; splints are specialized medical items.

**Hypothermia integration (Phase 3 prep).** Illness attachment will track active conditions (hypothermia, food poisoning, infection from wounds, etc.). Each condition has a progression value (0–100). Temperature damage triggers hypothermia progression; warming reduces it. First stage (0–33) adds slowness I; second stage (33–66) adds slowness II + health drain; third stage (66–100) causes unconsciousness like shock. Reason: temperature becomes a resource constraint; hypothermia is recoverable but takes time and medical items (blankets, fires).

**GameTests: 8 new medical tests** cover wound creation (damage type rollover, severity scaling), bandaging (bleeding stops, severity unchanged), infection (threshold, antibiotics), fractures (blunt damage, splint healing), and hypothermia progression. All derive expected values from config. Tests use the `survivor` helper and always clean up in `finally`.

**Not done in Phase 2 (by roadmap):** perma-death or permadeath timers (Phase 11), detailed blood type mechanics (Phase 11), disease vectors and transmission (Phase 7), radiation sickness (Phase 8).

## 2026-11-27 — Phase 1 body stats and HUD

**Health = vanilla health** (owner's choice). Shown as a badge, hearts hidden. Blood (0–5000, death below 2500) and Shock (0–100, knockout at 100) are new stats on top. Reason: every mob, weapon and other mod (TaCZ) already damages vanilla health. Damage costs `bloodPerDamage` blood and adds `shockPerDamage` shock, after armor.

**Vanilla hunger pinned, not removed.** Food level is held at 17 with saturation 0 every tick: below vanilla regeneration (18+), above starvation (0), above the sprint minimum (>6). Health regenerates only through WASTELINE (`healthRegen` when energy and water ≥ `healthRegenMinStat`). Reason: least invasive; no mixins.

**Vanilla food converted through a data map** (owner's choice): `data/<ns>/data_maps/item/nutrition.json` gives energy, water and stomach volume per item; unlisted foods get `nutrition × energyPerNutrition` energy and `nutrition × volumePerNutrition` ml. Drinks (potions, milk) are listed explicitly. Energy and water are absorbed at once; the stomach volume digests over time and overfilling causes vomiting.

**Item weights through a data map** (`item_weight.json`, grams, tags allowed); unlisted items weigh `defaultItemGrams` (100 g). Max stamina drops `penaltyPerKg` (1.75) per kg above `freeCarryKg` (6). Exhaustion (stamina 0) blocks sprinting until stamina recovers to `sprintResumeStamina`; the client stops its own sprint from the synced flag because sprinting is client-driven.

**Unconsciousness** freezes movement and jumping with transient attribute modifiers (re-applied on login), cancels interactions and attacks on both sides, and blacks out the screen. Wake when the minimum time has passed and shock ≤ `shockWake`, or at the maximum time.

**HUD is DayZ-style:** four status badges (colour level + up to three trend arrows, no numbers), a stamina bar shown only when not full, a grey overlay as blood drops, black screen when unconscious. Rates for the arrows are computed on the server per sync. Vanilla armor bar hidden (it overlapped; armor is visible in the inventory). HUD arrow thresholds are client display constants in `BodyHud`, not gameplay config.

**Coastal spawn: config areas, else random beach** (owner's choice). `lifecycle.spawnAreas` ("x,z,radius"); when empty, sample random points within `beachSearchRadius` of world spawn and keep the first whose biome is `#minecraft:is_beach` and whose surface is dry. Biome sampling uses the biome source (no chunk generation); only the chosen chunk loads. Falls back to vanilla spawn if nothing is found. Applies to brand-new survivors (uninitialised body at login) and every respawn; beds/anchors no longer set spawn (`/spawnpoint` is "forced" and still works).

**Logout body = vanilla `minecraft:mannequin`** (owner chose the full player-looking body). Reason: 26.1's mannequin already renders a player skin from a profile, so no custom entity or renderer was needed. It carries a `wasteline:logout_body` attachment (owner, expiry). It holds **no items** (no duplication risk): if it is killed, the owner is recorded in the `wasteline:logout_bodies` SavedData and dies on next login, dropping everything where they stood. Logging back in within the window removes the body. Bodies never drop loot themselves.

**GameTests are registered in code** (`RegisterGameTestsEvent`) instead of JSON, so they don't ship as datapack data. Expected values are derived from the live config. Body rules are split into a pure `BodyRules.metabolize()` step so most tests run without a player; the two death tests use a real `ServerPlayer` that joins as creative (to skip the coastal teleport) and is then switched to survival, with `connection.markClientLoaded()` (players are invulnerable until their client loads).

**Dev runs:** the dedicated server runs in `run-server/` (offline mode, bound to 127.0.0.1 only) so dev clients can join it: `runClientJoin` (Dev) and `runClientJoin2` (Survivor2). Dev clients have the accessibility onboarding screen disabled in `options.txt`, otherwise quick-join stalls.

**Not done in Phase 1 (by roadmap):** starter kit (Phase 4), bleeding wounds and blood types (Phase 2), temperature (Phase 3). Performance budget (< 0.5 ms for 20 players) not yet profiled with Spark.

## 2026-11-27 — Phase 0 setup

**Loader and version: NeoForge 26.1.2.130 for Minecraft 26.1.2.**
Reason: the roadmap's choice still holds after re-checking. 26.1.2.130 is a stable build (non-beta since 26.1.2.71). Newer lines exist (26.2.0.95, 26.3.0.118, both stable), but 26.1 is NeoForge's expected long-term modding version and Simple Voice Chat's 26.1.2 NeoForge build is the one confirmed for our stack. Revisit when planning the 26.4 port.

**Build tooling: ModDevGradle 2.0.148, Gradle wrapper 9.2.1, Java 25 (Temurin 25.0.5.1).**
Reason: matches the official MDK (github.com/NeoForgeMDKs/MDK-26.1.2-ModDevGradle, commit 95a7be0). MDG 2.0.149 exists but the MDK is tested with 2.0.148.

**Dependencies (versions pinned in `gradle.properties`, wired in when their phase starts):**
- GeckoLib 5.5.3 (`com.geckolib:geckolib-neoforge-26.1.2`, cloudsmith maven). Required from Phase 5. Note the Maven group changed from `software.bernie.geckolib` to `com.geckolib`.
- Curios 15.0.0+26.1.2 (maven.theillusivec4.top) for clothing slots in Phase 3. Accessories was rejected: it has no 26.x build at all.
- Simple Voice Chat 2.6.27 / API 2.6.27 (maven.maxhenkel.de). Recommended companion; the 26.1.2 NeoForge build is tagged beta.
- TaCZ Renovated 1.1.8 R3-hotfix4 for 26.1.2 (CurseForge only, GPL-3.0). Optional compat in Phase 6. Fallback: TaCZ Reforged 1.1.8 (also has 26.1.2). Needs CurseMaven project/file IDs when Phase 6 starts.

**Tough As Nails declared `incompatible` in `neoforge.mods.toml`.**
Reason: overlaps Phase 1 (thirst) and Phase 3 (temperature). Mod ID `toughasnails` assumed; verify before release.

**Name: WASTELINE, mod ID `wasteline`.**
Reason: `wasteline` is free on Modrinth and CurseForge (checked 2026-11-27). Of the alternatives, "Fallow" is taken on Modrinth; "Last Coast" and "Bleakline" are free.

**License: MIT for code.** Art gets a separate license (to be chosen before the first art lands; recorded in `ASSETS-LICENSE`).

**Art style: more realistic** (owner's choice). Higher-resolution textures and detailed GeckoLib models rather than vanilla-like 16×16. Expect more art effort from Phase 3 onward.

**Repository: public, https://github.com/usr-frank/wasteline.** Commits use the GitHub noreply address.

**Config: one SERVER config (`wasteline-server.toml`, per world) with a `configVersion` key.**
Reason: the roadmap wants server-authoritative, tunable rules and a config version for migrations. Client-only display settings will get a separate CLIENT config when the HUD lands.

**GameTests live in the main source set (`com.wasteline.gametest`) with test instances as datapack JSON.**
Reason: NeoForge 26.1 uses registry-based test functions plus `test_instance` / `test_environment` JSON; tests only run when the GameTest system is enabled (dev runs, `runGameTestServer`). Revisit if shipping test instances in the release jar causes clutter in `/test`.
Verified in 26.1.2 sources (docs were wrong): there is no `minecraft:default` environment *type*; the valid types are `all_of`, `game_rules`, `clock_time`, `timeline_attributes`, `weather`, `function`. `wasteline:default` is an empty `all_of`. The MDK's `neoforge.enabledGameTestNamespaces` system property is no longer read by NeoForge 26.1 (`GameTestHooks` only checks `neoforge.enableGameTest`), so it was removed from `build.gradle`. Test structures are generated NBT files (DataVersion 4790 = 26.1.2).
