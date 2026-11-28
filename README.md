# WASTELINE

A hardcore survival overhaul for Minecraft Java (NeoForge 26.1.2), inspired by DayZ-style games: permadeath, hidden body stats, blood and shock, diseases, clothing warmth and wetness, a server-side loot economy, smarter infected and more. Built for multiplayer servers.

> Unofficial fan project. Not affiliated with or endorsed by Bohemia Interactive or Mojang.

**Status:** Phases 0-10 are done, including "The Coast" world type with generated towns and military zones. See [docs/ROADMAP.md](docs/ROADMAP.md) for the full plan and [docs/DECISIONS.md](docs/DECISIONS.md) for why things are the way they are.

## Features

- **Body:** blood, shock, energy, water, stomach and stamina replace hearts and hunger. Carry weight slows stamina; too much shock knocks you out. Death is permanent: you drop everything and respawn as a fresh survivor on the coast. When you log out, a killable body stays behind for 15 seconds.
- **Medical:** bleeding wounds, broken legs, seven diseases, medicine, blood types and transfusions.
- **Climate and gear:** body heat and wetness, clothing with insulation and condition, Curios slots, backpacks, repair kits. Food rots and water has to be boiled or treated.
- **Scarcity Engine:** a server-side loot economy keeps loot scarce, restocks it away from players and despawns what nobody takes.
- **Infected and wildlife:** six kinds of infected see, hear and search for you; screamers call the horde; wolves and bears roam the forests.
- **Gunfire:** with the TaCZ gun mod installed, gunshots draw the infected and worn guns jam.
- **Holdfast:** build fences and gates from kits, lock them with codes, and raise a flag to keep your base from decaying. Raid other bases with sledgehammers and hacksaws.
- **Fallout:** contaminated areas, announced by flares, demand a full NBC kit. Helicopter crashes, police wrecks and convoys bring guarded loot.
- **Road Trip:** find a battery, spark plug, radiator, four wheels and fuel to get a car running. Fitted parts need a lug wrench to remove.
- **The Coast:** a "The Coast" world type (one long coastline, sea to the south, mainland to the north) with a city of apartment blocks near spawn, named towns with signs, paved streets with sidewalks and roads between them, small hamlets all along the coast, cars on the roads (most need repairs), generated towns (houses, shops, barns, workshops, a clinic, a police station) and walled military zones, all furnished with loot points. No coordinates on screen (F3 position and the locator bar are hidden); find your way with a map, a field compass (heading) or a GPS (heading and position). Handheld radios with channels carry your voice to other radios on the same channel, through Simple Voice Chat. Server owners can send `loginMessages` to configure minimap mods.

Every gameplay number is in the server config (`config/wasteline-server.toml`) or in datapack JSON under `data/wasteline/`.

## Requirements

- Minecraft 26.1.2 with NeoForge 26.1.2.130 or later
- [Curios](https://github.com/TheIllusiveC4/Curios) 15.0.0+26.1.2 (required)
- TaCZ Renovated 1.1.8 R3-hotfix4 for 26.1.2 (guns: the starting pistol and gun loot; WASTELINE still runs without it)
- Optional: Simple Voice Chat 2.6.27+ (radios)

## Building

Requires JDK 25.

```sh
./gradlew build              # jar in build/libs/
./gradlew runGameTestServer  # automated in-world tests
./gradlew runServer          # dedicated dev server
./gradlew runClient          # dev client
./gradlew runClientJoin      # dev client that joins the dev server (runClientJoin2 for a second player)
```

## License

- Code: [MIT](LICENSE).
- Build files derived from the NeoForge MDK template: [MIT, NeoForged project](TEMPLATE_LICENSE.txt).
- Gradle wrapper (`gradlew`, `gradle/wrapper/`): Apache 2.0, Gradle Inc.
- Art assets (textures, models, sounds): will be licensed separately before the first art lands.

Minecraft is a trademark of Mojang Studios. DayZ is a trademark of Bohemia Interactive. WASTELINE uses no assets, names or code from either.
