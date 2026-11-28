# WASTELINE

A hardcore survival overhaul for Minecraft Java (NeoForge 26.1.2), inspired by DayZ-style games: permadeath, hidden body stats, blood and shock, diseases, clothing warmth and wetness, a server-side loot economy, smarter infected and more. Built for multiplayer servers.

> Unofficial fan project. Not affiliated with or endorsed by Bohemia Interactive or Mojang.

**Status:** Phases 1-2 done: blood, shock, energy, water, stomach and stamina replace hearts and hunger; carry weight; unconsciousness; permadeath with coastal respawn; a killable body stays behind when you log out; bleeding wounds, broken legs, seven diseases, medicine, blood types and transfusions; body heat, wetness, clothing with condition, Curios slots, backpacks, food that rots and water you have to treat. A server-side loot economy (the Scarcity Engine) keeps loot scarce, restocks it away from players and despawns what nobody takes. Six kinds of infected see, hear and search for you; screamers call the horde; wolves and bears roam the forests. With the TaCZ gun mod installed, gunshots draw the infected and worn guns jam. Build fences and gates from kits, lock them with codes, raise a flag to keep your base from decaying, and raid others with sledgehammers and hacksaws. Contaminated areas, announced by flares, demand a full NBC kit; helicopter crashes, police wrecks and convoys bring guarded loot. Find car parts, a lug wrench and fuel to get a car running. Next: the last stretch goal (the coast: maps, compass, radios). Requires Curios. See [docs/ROADMAP.md](docs/ROADMAP.md) for the full plan and [docs/DECISIONS.md](docs/DECISIONS.md) for why things are the way they are.

## Building

Requires JDK 25.

```sh
./gradlew build              # jar in build/libs/
./gradlew runGameTestServer  # automated in-world tests
./gradlew runServer          # dedicated dev server
./gradlew runClient          # dev client
```

## License

- Code: [MIT](LICENSE).
- Build files derived from the NeoForge MDK template: [MIT, NeoForged project](TEMPLATE_LICENSE.txt).
- Gradle wrapper (`gradlew`, `gradle/wrapper/`): Apache 2.0, Gradle Inc.
- Art assets (textures, models, sounds): will be licensed separately before the first art lands.

Minecraft is a trademark of Mojang Studios. DayZ is a trademark of Bohemia Interactive. WASTELINE uses no assets, names or code from either.
