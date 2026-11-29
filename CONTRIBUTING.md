# Contributing to WASTELINE

Thanks for helping! Bug reports, balance feedback, translations, art and code are all welcome. See [docs/COMMUNITY_ROADMAP.md](docs/COMMUNITY_ROADMAP.md) for ideas, including items marked **good first issue**.

## Reporting bugs and feedback

Open an issue with:
- what you did and what happened (screenshots help, F2 in game),
- your WASTELINE, NeoForge and other mod versions,
- for crashes or errors, your `logs/latest.log` (and the crash report if there is one).

## Setting up

- JDK 25 (Temurin recommended). Clone the repo and run `./gradlew build`.
- Useful tasks: `runClient` (singleplayer), `runServer` + `runClientJoin` / `runClientJoin2` (a dedicated server and up to two dev clients), `runGameTestServer` (all automated tests).
- Minecraft 26.1.2 is unobfuscated and uses official Mojang names. Most tutorials predate 26.1: always check classes and methods in the decompiled sources (`build/moddev/artifacts/minecraft-patched-*-sources.jar`) or the NeoForge docs for 26.1.

## Ground rules

These keep the mod consistent. [AGENTS.md](AGENTS.md) has the full list.

1. **All game logic runs on the server.** Client-only code lives in `com.wasteline.client` and is never referenced from common code.
2. **Every gameplay number is configurable**: in the server config (`WastelineConfig`) or in datapack JSON under `data/wasteline/`.
3. **Test it.** At least one GameTest per feature; `./gradlew runGameTestServer` must pass before you open a pull request. Prefer testing pure rule classes (`*Rules`, planners) with values derived from the config. Check multiplayer behaviour on a dedicated server, not only singleplayer.
4. **Record design choices** in [docs/DECISIONS.md](docs/DECISIONS.md) with the date and the reason.
5. **Keep changes small**: one topic per pull request; ask before adding a dependency.
6. **Original content only.** No names, maps, assets or code from DayZ, Bohemia Interactive or other mods. Vanilla Minecraft data may be adapted where needed (as `tools/worldgen/make_coast_world.sh` does).

## Pull requests

- Branch from `main`, keep commits focused, and describe what changed and how you tested it.
- CI builds the mod and runs every GameTest; it must be green.
- Code is MIT licensed; by contributing you agree your contribution is too. Art licensing is still being decided (see the roadmap); talk to the maintainers before contributing art.
