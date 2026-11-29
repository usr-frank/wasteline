# WASTELINE

<p align="center"><img src="docs/promo/wasteline-poster.png" alt="WASTELINE promo poster" width="520"></p>

A hardcore survival overhaul for Minecraft: Java Edition 26.1.2 (NeoForge), inspired by DayZ-style games. Wash up on a coast with almost nothing, keep your body alive, scavenge abandoned cities and towns, avoid the infected, and decide what to do about the other survivors. Death is permanent. Built for multiplayer servers; all game logic runs on the server.

> Unofficial fan project. Not affiliated with or endorsed by Mojang Studios or Bohemia Interactive.

**Status:** the original roadmap (phases 0-10) is complete and playtested. Next steps are proposed in the [community roadmap](docs/COMMUNITY_ROADMAP.md).

## Guides

| | |
| --- | --- |
| **[Install the mod](docs/INSTALL.md)** | Set up NeoForge and the mods to play or join a server |
| **[New player guide](docs/PLAYER_GUIDE.md)** | Your first hour: body, medicine, food, loot, cars, bases, radios |
| **[Host a server](docs/HOSTING.md)** | Server install, the Coast world, ports, configuration, admin commands |
| **[Community roadmap](docs/COMMUNITY_ROADMAP.md)** | Proposed next milestones, with good first issues |
| **[Contributing](CONTRIBUTING.md)** | Building, testing and the ground rules |

## Features

- **Your body:** blood, shock, energy, water, stomach and stamina replace hearts and hunger, shown as badges with trend arrows. Carry weight costs stamina; heavy hits knock you out. Death drops everything and you respawn as a new survivor on a random beach. Logging out leaves a killable body for 15 seconds.
- **Medicine:** bleeding wounds (rags, bandages, disinfectant), broken legs (splints, morphine), seven diseases (food poisoning, salmonella, cholera, cold, flu, pneumonia, wound infection), blood types, blood bags and IV transfusions. Diseases are named when you catch them.
- **Climate and gear:** body temperature and wetness; clothing with warmth, waterproofing and condition; fires, campfires and torches warm you. Right-click to wear gloves, vests, belts, backpacks and masks (Curios slots).
- **Food and water:** food goes stale and rots (smoked food keeps longest); rotten food makes you sick. Untreated water carries cholera: boil it or use chlorine; drink from rivers or buckets in a pinch.
- **Scarcity Engine:** a server-side loot economy spawns loot at furniture in buildings by usage (town, medic, police, military...) and tier (further from spawn is better), restocks away from players and despawns what nobody takes.
- **Infected and wildlife:** six kinds of infected that see and hear you; screamers call others; bodies stay and may carry loot. Wolves and bears in the wild.
- **Guns** (with TaCZ Renovated): start with a pistol and six rounds; gunshots draw infected from far away; guns wear and jam.
- **Bases:** build fences and gates from kits, lock them with codes, raise a flag against decay, and raid other bases with sledgehammers and hacksaws (servers can limit raiding to set hours).
- **Hazards:** contaminated zones announced by flares (full NBC kit and gas mask needed); helicopter crashes, police wrecks and convoys with guarded loot.
- **Cars:** most are wrecks; find a battery, spark plug, radiator and wheels, fit them with a right-click, refuel with a jerrycan and drive. A lug wrench takes parts out.
- **The Coast world type:** one long coastline with the sea to the south; a city of apartment blocks, townhouses and a supermarket near spawn; hamlets all along the coast; named towns with sign posts, paved streets and sidewalks, joined by roads; walled military zones inland.
- **No coordinates:** navigate by map, compass and GPS. Handheld radios with channels carry your voice through Simple Voice Chat.

Every gameplay number is in the server config (`config/wasteline-server.toml`) or datapack JSON under `data/wasteline/`.

## Requirements

- Minecraft 26.1.2 with NeoForge 26.1.2.130 or later
- [Curios](https://github.com/TheIllusiveC4/Curios) 15.0.0+26.1.2 (required)
- [TaCZ Renovated](https://github.com/q14433686-arch/TaCZ_Renovated) 1.1.8 R3-hotfix4 for 26.1.2 (recommended: guns, the starting pistol and gun loot; WASTELINE runs without it)
- [Simple Voice Chat](https://modrinth.com/plugin/simple-voice-chat) 2.6.27+ (optional: voice and radios)

## Building and testing

Requires JDK 25.

```sh
./gradlew build              # the jar is in build/libs/
./gradlew runGameTestServer  # all automated in-world tests (CI runs these too)
./gradlew runServer          # dedicated dev server (run-server/)
./gradlew runClient          # dev client (singleplayer)
./gradlew runClientJoin      # dev client that joins the dev server (runClientJoin2 for a second player)
```

Design decisions and their reasons are logged in [docs/DECISIONS.md](docs/DECISIONS.md); the original phased plan is in [docs/ROADMAP.md](docs/ROADMAP.md). Tools that generate textures, the Coast world data and the promo poster are in `tools/`.

## License

- Code: [MIT](LICENSE).
- Build files derived from the NeoForge MDK template: [MIT, NeoForged project](TEMPLATE_LICENSE.txt).
- Gradle wrapper (`gradlew`, `gradle/wrapper/`): Apache 2.0, Gradle Inc.
- Art: the current textures are placeholders generated by `tools/textures/`; the art license will be chosen before the art pass (see the community roadmap).
- Promo screenshots in `docs/promo/` are in-game captures of WASTELINE.

Minecraft is a trademark of Mojang Studios. DayZ is a trademark of Bohemia Interactive. WASTELINE uses no assets, names or code from either.
