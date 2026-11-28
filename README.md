# WASTELINE

A hardcore survival overhaul for Minecraft Java (NeoForge 26.1.2), inspired by DayZ-style games: permadeath, hidden body stats, blood and shock, diseases, clothing warmth and wetness, a server-side loot economy, smarter infected and more. Built for multiplayer servers.

> Unofficial fan project. Not affiliated with or endorsed by Bohemia Interactive or Mojang.

**Status:** Phase 0 (project setup). See [docs/ROADMAP.md](docs/ROADMAP.md) for the full plan and [docs/DECISIONS.md](docs/DECISIONS.md) for why things are the way they are.

## Building

Requires JDK 25.

```sh
./gradlew build              # jar in build/libs/
./gradlew runGameTestServer  # automated in-world tests
./gradlew runServer          # dedicated dev server
./gradlew runClient          # dev client
```

## License

Code: [MIT](LICENSE). Art assets will be licensed separately.
