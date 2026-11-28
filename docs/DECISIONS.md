# Decisions log

Newest first. Each entry: date, decision, reason. Later sessions must not undo these without a new entry.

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
