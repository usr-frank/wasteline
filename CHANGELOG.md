# Changelog

## 0.1.0 (2026-11-28): first public release

The first playable release of WASTELINE, a hardcore survival overhaul for Minecraft: Java Edition 26.1.2 (NeoForge). Everything in the original roadmap (phases 0-10) is in, and it has been through two group playtests.

**Requirements:** Minecraft 26.1.2, NeoForge 26.1.2.130+, Curios 15.0.0+26.1.2. Recommended: TaCZ Renovated 1.1.8 R3-hotfix4 (guns). Optional: Simple Voice Chat 2.6.27+ (radios). See [docs/INSTALL.md](docs/INSTALL.md).

### Gameplay
- **Body:** blood, shock, energy, water, stomach and stamina instead of hearts and hunger; carry weight; unconsciousness; permadeath with respawn on a random beach; a killable body stays 15 s after logout.
- **Medicine:** bleeding wounds, broken legs, seven diseases, blood types and transfusions, 14 medical items.
- **Climate and gear:** body heat and wetness, clothing with warmth, waterproofing and condition, Curios slots (right-click to wear), backpacks, repair kits; fires and torches warm you.
- **Food and water:** food decay (smoking preserves it), rotten food and dirty water make you sick, boiling and chlorine tablets, drinking from rivers and buckets.
- **Scarcity Engine:** server-side loot economy by usage and tier, restocking away from players.
- **Infected and wildlife:** six kinds of infected with sight and hearing, screamers, bodies that stay and carry loot; wolves and bears.
- **Guns** (TaCZ): a starting pistol with six rounds, gunshot noise, weapon wear and jams, a cleaning kit.
- **Bases:** fences and gates from kits, code and combination locks, flag territory against decay, raiding with configurable windows.
- **Hazards:** gas zones with flares and the NBC kit; helicopter crashes, police wrecks and convoys.
- **Cars:** parts, fuel, jerrycans, a lug wrench; found wrecks to repair (about 1 in 5 runs).
- **Navigation and radios:** no coordinates; map, compass and GPS; channel radios over Simple Voice Chat.

### The Coast world
- A world type with one long coastline (sea to the south), a city of apartment blocks, townhouses and a supermarket near spawn, coastal hamlets, named towns with sign posts, paved streets with sidewalks, roads between towns, and walled military zones inland.

### For server owners
- Every gameplay number in `config/wasteline-server.toml`; loot, diseases, nutrition, clothing and structures in datapack JSON.
- Admin commands for the loot economy, spawn points, gas zones and events. See [docs/HOSTING.md](docs/HOSTING.md).

### Known limits
- Placeholder art: vanilla models with generated textures; the art license is still to be chosen.
- Not yet checked in game: firing and reloading TaCZ guns with a real keyboard, the radio voice relay with two players, drinking from a bucket, the sneak-to-eat check for rotten food.
- Roads have no bridges, and a road can lead to a town site that didn't generate.

121 automated GameTests pass in CI.
