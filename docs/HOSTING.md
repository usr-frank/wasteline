# Hosting a WASTELINE server

WASTELINE is built for dedicated multiplayer servers: all game logic runs on the server, and every gameplay number is configurable.

## Requirements

- **Java 25** (for example [Temurin 25](https://adoptium.net)).
- **Memory:** 6-8 GB for the server is comfortable for a small group (structure generation on The Coast world is heavier than vanilla).
- **Mods on the server:** NeoForge 26.1.2.130+, WASTELINE, Curios, and optionally TaCZ Renovated (guns) and Simple Voice Chat (voice and radios). See [INSTALL.md](INSTALL.md) for download links. Players need the same set.

## 1. Install the server

```sh
mkdir wasteline-server && cd wasteline-server
java -jar neoforge-26.1.2.130-installer.jar --installServer .
```

Download the installer from the official NeoForge maven and check its SHA-256 against the `.sha256` file next to it. The installer creates `run.bat` / `run.sh`, `user_jvm_args.txt` and `libraries/`.

Put the mod jars in `mods/`. Set memory in `user_jvm_args.txt` (one argument per line), for example:

```text
-Xms2G
-Xmx8G
```

Accept the [Minecraft EULA](https://aka.ms/MinecraftEULA) by setting `eula=true` in `eula.txt`, then start with `run.bat` / `./run.sh` (add `nogui` for a headless server). Type `stop` in the console to shut down cleanly.

## 2. `server.properties`

Recommended settings for a WASTELINE server:

```properties
# The intended map: one coastline, sea to the south, a city near spawn, towns and roads inland.
level-type=wasteline\:the_coast
level-name=coast
# Real accounts only:
online-mode=true
pvp=true
difficulty=normal
spawn-protection=0
max-players=20
view-distance=10
simulation-distance=8
# For a private server: set true, then "whitelist add <name>" in the console.
white-list=false
```

`level-type` only applies when a world is created: delete (or move) the world folder to start a fresh Coast world. Creating it takes about 30 seconds (the city and the road network are planned up front). The world also works with any other world type.

## 3. Open the ports

| Port | Protocol | For |
| --- | --- | --- |
| 25565 | TCP | Minecraft |
| 24454 | UDP | Simple Voice Chat (only if installed) |

- **Firewall:** allow both inbound on the server machine.
- **Home hosting:** forward both ports on your router to the server's local address, and give that machine a fixed local address (DHCP reservation). If your router's internet address doesn't match your public address (shown by any "what is my IP" site), your provider may use CGNAT and port forwarding won't work; use a hosting provider or a tunnelling service instead.
- **Check from outside:** a server-status site such as mcsrvstat.us should show your server.
- Never expose the RCON port (25575) to the internet.

## 4. Configure the gameplay

WASTELINE's settings are in `config/wasteline-server.toml` (created on first start; restart after editing). Sections:

| Section | What it controls |
| --- | --- |
| `body`, `stamina` | Blood, shock, energy, water, stomach; drain rates; weight and stamina |
| `lifecycle` | Coastal respawn (`spawnAreas`, beach search), logout body timer |
| `medical` | Wounds, infection chances, diseases, blood types, medicine |
| `climate`, `food` | Temperature, wetness, fire and torch warmth, food decay, water from food, drinking |
| `scarcity` | The loot economy: `lootMultiplier` (default 3), spawn rate, tier rings by distance from spawn |
| `infected` | Spawning by tier, senses, body time, infected loot chance, vanilla hostiles off |
| `gunfire` | Gunshot noise, weapon wear and jams (with TaCZ) |
| `base` | Building, locks, raid windows, decay, flag radius |
| `hazard` | Gas zones and dynamic events (crashes, wrecks, convoys) |
| `vehicles` | Car speed, fuel use, tank size, how many found cars run |
| `navigation` | Hiding coordinates, login messages for minimap mods, radio channels and range |

Loot tables, starter kits, diseases, nutrition, item weights, clothing values and the world's structures are datapack JSON under `data/wasteline/` in the mod jar: override them with a datapack (same paths) without touching the mod.

## 5. Admin commands

| Command | Does |
| --- | --- |
| `/wasteline economy status` | Loot types, items on the ground, spawn points per usage |
| `/wasteline economy reload` / `wipe` | Reload loot data / remove all spawned loot |
| `/wasteline spawnpoint add <usage>` / `remove` / `count` | Manage loot spawn points by hand |
| `/wasteline hazard gas <radius> <seconds>` | Gas where you stand |
| `/wasteline hazard event <heli_crash\|police_wreck\|convoy>` | Start a dynamic event where you stand |
| `/wasteline hazard status` | Active gas zones and events |
| `/locate structure wasteline:spawn_town` (also `town`, `coastal_hamlet`, `military_zone`) | Find generated places |

## Minimaps and coordinates

With `hideCoordinates` (default), the server hides F3 coordinates and the locator bar. Client-side minimap mods can't be blocked by a server alone; many read instructions from chat messages. Put the messages your minimap mod documents in `loginMessages` (raw JSON text components), or use that mod's server-side companion.

## Backups and updates

- **Backup:** stop the server and copy the world folder (`coast/`). Keep a few.
- **Update WASTELINE:** stop the server, replace the jar in `mods/`, start it, and give players the same jar. New config keys are added with their defaults.
- **New world:** stop, move the world folder away, start.

## Performance

Watch the tick time with a profiler such as Spark. Biggest costs: chunk generation on a new Coast world (pre-generate if you can), many players far apart, and the loot engine on very large spawn-point counts (`maxSpawnPoints`).
