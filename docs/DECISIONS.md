# Decisions log

Newest first. Each entry: date, decision, reason. Later sessions must not undo these without a new entry.


## 2026-11-28 — Second playtest: fixes, a real city, signs and roads

Owner's list of player feedback, and what was done:

- **Rags don't work.** The rules worked; the use didn't feel like anything. A rag took a 3 s hold with no animation, and did nothing if you weren't bleeding. Now rags, bandages, disinfectant and splints use 1.5 s (splint 3 s) with the brushing animation, say "You are not bleeding: rags and bandages only stop bleeding" (the rag is kept), and the tooltip says "Stops bleeding: hold right-click". Checked live: a bleeding wound was dressed with a rag and one rag used.
- **Sick from cooked food.** Cooking never carries disease, but cooked meat rotted after 1 h (40 min carried), and rotten food poisons 80% of the time with no warning. Now cooked food keeps 3x longer, rotten food can only be eaten while sneaking ("This food is rotten..."), and every new disease is named in chat when it starts ("You feel sick: Food poisoning"), whatever caused it.
- **Can't wear gloves.** Curios clothing (gloves, vest, belt, backpack, glasses, bandana, gas mask) could only be worn through Curios' own slot screen. Right-click now wears it (`gear.QuickWear`), swapping with what's in the slot; sneak + use keeps the item's own action (the gas mask filter). Checked live.
- **Hard to hydrate with food.** Foods outside the nutrition map gave no water. New `waterPerNutrition` (25 per vanilla nutrition point); fruit and vegetables, and soups/stews, give more.
- **Can't drink from a bucket.** Sneak + use a water bucket: 800 water (`bucketDrinkWater`), the same cholera risk as a river, an empty bucket back.
- **Torches should warm.** Torches and lanterns, placed within `fireRadius` or held, count as heat at `torchWarmth` (0.35) of a fire.
- **Infected bodies disappear.** Bodies now stay `infectedBodySeconds` (300) instead of 1 s, without the red tint, and `infectedLootChance` (35%) of them drop one item of their kind's loot usage (police, military, medic, town). Bodies don't count toward the spawn cap.
- **Not enough loot.** Every loot type's nominal/min now scales by `lootMultiplier` (3). The JSON counts were tuned before the coast had dozens of hamlets and towns sharing them.
- **Car parts confusing.** Right-click a car holding a part fits as many as it needs and says what's still missing ("Car Wheel fitted. Still needs: Car Battery, Spark Plug, Radiator"); getting into a car that won't start says the same. Checked live.
- **Bigger buildings at spawn; multi-story buildings.** New parts: **townhouse** (2 floors), **apartment block** (3 floors, two flats per floor), **supermarket** (glass front, aisles of barrels). Floors are 5 blocks apart, with a ladder shaft, windows and furniture on every floor. The spawn town is now a **city** (layout `city`): a 90-120 block main street, a cross street, two back streets 36 blocks to each side, most buildings multi-story, at least 8 buildings (20 or more on flat ground in the GameTest).
- **Towns need signs and names; roads and sidewalks.** Every settlement gets an original two-part name (`world.SettlementNames`, e.g. "Larkford", "Saltwick"). Sign posts stand where the main street begins and ends, and the military gate sign reads "RESTRICTED AREA". The name shows above the hotbar when you walk in (`world.PlaceNames`; checked live). Town and city streets are now **paved**: asphalt with a dashed yellow centre line between raised sidewalks (hamlet lanes stay gravel). Towns always have a cross street.
- **Keeping clear of the spawn city:** towns keep 10 chunks and hamlets 7 chunks away from it (structure-set exclusion zones); on the first try a town landed 112 blocks from it.
- **Roads between towns** (`wasteline:road_network`, `world.RoadPlanner`): every town is joined to its east and south neighbours by an L-shaped paved road. It leaves along one town's main or cross street and enters the other along the matching street, so roads join streets instead of cutting through houses; near towns, off-street tiles are left out. Roads are planned chunk by chunk from the towns structure set's own placement (a road structure candidate in every chunk), so no global map is needed. Known limits: no bridges (roads stop at water), a road can lead to a town site that failed to generate, roads keep 260 blocks clear of 0,0 (the spawn city), and a road can occasionally cross a hamlet or military zone.

**Bug found while testing:** setting a sign's text during world generation crashed the server (the sign has no level yet, and `setText` sends a block update). Sign text is now loaded as block-entity data instead.

**GameTests (+11, 121 total):** wearing (gloves), fitting car parts, bucket drinking, water from food, torch warmth, bodies staying, infected loot and the loot multiplier, the city (size, multi-story share, signs, names), an apartment's three floors and ladder, sign text, and roads (along street lines, none across a town's houses, none over water or at spawn). NeoForge's `FakePlayer` has no Curios slots (they are added at login), so wearing was checked live.


## 2026-11-28 — After the first playtest: a busier coast, cars, a starting pistol

Owner feedback: "the map feels empty at the start". Owner's choices: coastal hamlets **and** a town at spawn; most cars wrecked but about 1 in 5 drivable; the starting pistol comes from **TaCZ, which is now required** on the playtest server and for players.

**Coastal hamlets** (`wasteline:coastal_hamlet`, layout `hamlet`): a short lane with 3-6 small buildings (houses, a new **shed** with a chest and grindstone, sometimes a corner shop) and usually a car. New structure options:
- `near_ocean`: the site needs an ocean biome within 128 blocks, checked on two rings of the biome source (cheap, no chunks).
- `search`: try sites on a 32-block grid around the candidate and keep the one with the most buildings, so lanes on the shore move inland instead of failing.

Spacing is 8 chunks. Live on a Coast world: from points every 400 blocks along the coast, the nearest hamlet was 130-380 blocks away. Since every respawn is a random beach within `beachSearchRadius`, everyone now starts near shelter.

**Spawn town** (`wasteline:spawn_town`): one town near the world origin. It uses vanilla's `concentric_rings` placement (as strongholds do) with count 1 and distance 1, so the spot is 4±1.25 chunks from 0,0, snapped to a land biome within 112 blocks, then `search` 96 finds the best site nearby. It was 81-164 blocks from the origin on three seeds.

**First fresh playtest world (its origin is a jungle): the spawn town was missing and the nearest hamlet 515 blocks away.** Two causes:
- Minecraft re-checks the biome at the chosen centre. A site centred on a river or rocky shore made the whole settlement fail, so the site search now skips centres whose biome isn't allowed.
- The spawn town and hamlets only allowed temperate biomes. They now use `#wasteline:has_structure/any_land` (every land biome except rivers, oceans and peaks; slope and water rules still apply).

On that seed: spawn town 48 blocks from the origin, hamlets 71-240 blocks from points along the coast. Creating a Coast world now takes about 30 s, because of the one-time ring placement and the 96-block site search.

**Cars in the world**: towns get 2-3 cars, hamlets 0-1, military zones 0-1, parked along road segments (part `CAR`). Each is a real `Car` entity spawned during chunk generation, only by the chunk holding its centre, so it appears once. `carDrivableChance` (0.2) of them have every part and 3-8 L. The rest are wrecks missing 1-3 parts (battery, spark plug, radiator, or wheels) with at most 2 L, and never start as found (`CarRules.found`). Both are decided from the position, so they are stable.

**Starting pistol (TaCZ)**: new starter kits are read from `scarcity/starter_kits_tacz/` only when TaCZ is installed, and replace the plain kits. The default gives 2 rags, an apple, an unloaded **Glock 17** (`tacz:modern_kinetic_gun`, `GunId tacz:glock_17`) and **6 rounds of 9mm** (`tacz:ammo`, `AmmoId tacz:9mm`). Without TaCZ, kits are unchanged.

**TaCZ ids verified** in the TaCZ Renovated 1.1.8 R3-hotfix4 jar (downloaded from the project's GitHub release, SHA-256 matching the release digest). Checked: the default gun pack index and data, and the `GunItemDataAccessor` / `AmmoItemDataAccessor` bytecode. `tacz:glock_17` (9mm), `tacz:m870` (12g), `tacz:ak47` (762x39), `tacz:m4a1` (556x45) all exist. A gun without `GunFireMode` reads as `UNKNOWN`, so every loot gun and the starter pistol now set one (SEMI or AUTO, from the gun's own fire modes). On the dev server, TaCZ loaded with WASTELINE and the compat hooks ("TaCZ found..."), and the TaCZ loot folder raised the loot types from 76 to 85. TaCZ logs warnings about its own gun-smith recipes ("Components not bound yet"); they are TaCZ's, not WASTELINE's.

**GameTests (+3, 110 total)**: hamlet layout (3-6 buildings, nothing built in the sea), cars always sit on a road segment, and found cars (drivable ones run; wrecks never do; most wrecks still have parts to salvage).


## 2026-11-28 — Phase 10 The Coast: the original world (owner chose custom world generation)

**World type "The Coast"** (`wasteline:the_coast`; in Create World → World Type, or `level-type=wasteline:the_coast` in `server.properties`). One long coastline runs east-west through the world centre with the sea to the south and the mainland to the north, so fresh spawns on the coast walk inland. It is vanilla overworld terrain with one change: continentalness comes from `wasteline:coast/continents`, which mixes vanilla's continentalness noise with a new density function type, **`wasteline:coastline`** (Java: `world.Coastline`). That function is -1 inland, 0 on the coast and +1 at sea, across a 512-block band, and the coast wobbles ±160 blocks with two sine waves. The result is clamped at -1.0, because lower values make mushroom islands instead of deep ocean. The rest of the terrain chain (offset, factor, jaggedness, depth, sloped cheese, noise settings) is vanilla's own data, copied and rewired by `tools/worldgen/make_coast_world.sh`. Rerun it after a Minecraft update. Owners can retune the coast in `data/wasteline/worldgen/density_function/coast/continents.json` (coast_z, width, wobble, wavelength). Checked live with `/locate biome`: the nearest ocean is 0 blocks away everywhere south of the coast and 1-3.5 km away deep inland, with a few inland seas; there are no mushroom islands.

**Towns and military zones** are a new structure type, **`wasteline:settlement`** (`world.Settlement`), with `layout` set to `town` or `military`, so there are no hand-made structure files. `world.SettlementLayout` is a pure planner: it works from a ground-height function, so GameTests can plan on made-up terrain. `world.SettlementPiece` draws each part.
- **Towns:** a gravel main street running east-west, often a cross street, with houses, shops, barns and workshops along both sides, plus at most one clinic and one police station. Doors face the street, a third of the windows are broken, and there are foundations down to the ground.
- **Military zones:** a 36×36 compound with a concrete wall topped with bars, a gate and road on the south side, two barracks, three tents and two watchtowers with ladders.
- **Placement:** heights are worked out while the structure is planned, and `beard_thin` terrain adaptation levels the ground under each part. Sites in water or too steep are skipped: 5 blocks of slope for town buildings, 10 for military ones, and the whole zone must be within 10 blocks.
- **Loot:** the furniture is the loot. Beds, chests, barrels, hay, anvils, brewing stands and cauldrons were already loot points. New loot points are **droppers** (police) and **targets** (military). Loot tiers still come from distance to spawn and the tier zones.
- **Frequency and biomes:** towns appear every ~28 chunks (min 12 apart, at least 5 buildings); military zones every ~56 chunks (min 24, at least 6 buildings). Both are limited to biome tags `#wasteline:has_structure/town` and `#wasteline:has_structure/military_zone`. They also appear in normal worlds. Vanilla villages are unchanged.
- **Infected and trees:** infected are not added to towns via spawn overrides; they would fill every town up to the vanilla monster cap. The existing spawner around players already scales with loot tier. Trees can grow inside towns and compounds because vegetation is placed after structures; that reads as abandoned and stays.

**GameTests (6)**: coastline values, the world data is registered, the town layout on flat ground (20 seeds, no overlaps, at most one clinic and one police station), no building on water or cliffs, the military layout (including bumpy ground and the gate), and a house drawn in the test level has its chest, bed and door.

**Live test**: a new "The Coast" world on the dedicated server had a town 175 blocks from spawn (streets, cross street, levelled ground) and a military zone 650 blocks inland. The first try showed barracks and towers missing on real terrain (slope limit too strict). It was fixed, and a bumpy-ground test was added. The Scarcity Engine registered the new loot points (military 9, town 138) and spawned loot.


## 2026-11-28 — Phase 10 The Coast (navigation and radios)

**No coordinates.** With `hideCoordinates` (default on), the server turns on the vanilla `reduced_debug_info` gamerule (F3 shows no position) and turns off `locator_bar` (no arrows toward other players) every time it starts. Survivors find their way with the vanilla **map** (now in town/police loot), the **field compass** (held: heading in degrees and compass point) and the rarer **GPS receiver** (held: heading plus X/Z). They show as lines above the right-hand badges.

**Minimap mods**: no client-side minimap can be blocked by the server alone. Popular minimaps read server instructions from chat messages, but their codes could not be confirmed from official documentation, so none are hard-coded: `loginMessages` (empty by default) sends raw JSON text components to each player on login; owners paste in whatever their minimap mod documents, or use that mod's own server-side companion.

**Radios through Simple Voice Chat** (optional; API 2.6.27 compile-only from maven.maxhenkel.de, declared `optional` in `neoforge.mods.toml`). The **handheld radio** has a dial (`wasteline:radio_channel`; use it to step off → 1 … `radioChannels` (8) → off). Speaking with a radio that is on **in either hand** sends your voice, as a non-directional sound, to every other survivor in the same dimension within `radioRange` (2000 blocks) who **carries** a radio on the same channel anywhere in their inventory. Normal proximity voice still works on top. The plugin class (`compat.voicechat.WastelineVoicePlugin`, annotated `@ForgeVoicechatPlugin`) is only loaded by Simple Voice Chat itself. It runs on the voice chat's network thread and only reads inventories and positions. No batteries yet.

**The original world** was built afterwards as custom world generation (see the next entry up).

**GameTests (4)**: compass bearings, coordinates hidden, the dial, and who hears a radio (same channel, in range, carried; off radios and pocketed radios don't transmit).

**Live test** on the dedicated server with Simple Voice Chat 2.6.27 (downloaded from Modrinth into `run-server/mods`, SHA-512 checked): the plugin loaded and registered its event; F3 showed no coordinates; GPS showed heading 315° NW and X/Z; turning the dial worked. Not tested: an actual voice relay (it needs two clients with microphones and the voice chat mod); the owner should try it with a friend.


## 2026-11-28 — Phase 9 Road Trip (cars)

**The car is a plain `Entity`** (`vehicle.Car`), not a GeckoLib model: a vanilla `EntityModel` with a chassis, cabin and four wheels that spin with distance driven (`client.CarRenderer`, 256×128 texture generated by `MakeEntityTextures`). Like a boat, the **driver's client moves the car** (`isLocalInstanceAuthoritative`, vanilla vehicle-move packets) and the server owns fuel and parts. Speed rules are pure (`vehicle.CarRules`) and every number is in the `vehicles` config section: top speed 0.55 blocks/tick (≈40 km/h), acceleration, braking, reverse speed, turn rate (steering scales with speed and reverses when backing up), tank 40 L, 0.004 L per block.

**Parts**: sneak + use opens a one-row **parts compartment**. The engine needs a **car battery** and a **spark plug**, the car rolls on **four car wheels**; without a **radiator** it overheats and top speed is halved. Anyone can fit parts, but taking a fitted part out needs a **lug wrench** in the inventory (this is the roadmap's "parts locked with tools": a stripped car takes a tool, not just a click). **Fuel**: use a **jerrycan** (`wasteline:fuel` component, litres; loot cans hold 10 L) on the car to pour. Water deeper than 0.6 blocks (`carFloodDepth`) **stalls the engine**. Passengers: driver plus one; both turn with the car; they get out to the side, not onto the roof.

**Where cars come from**: admins place them (the `Car (admin)` item or `/summon wasteline:car`); they arrive empty, and parts, wrench and fuel are loot (industrial/farm/town). Only creative players can remove a car (its parts drop). Vehicle damage, crashes hurting occupants, filling jerrycans at fuel pumps and car spawn points in the Scarcity Engine are left for later.

**Small boat**: the vanilla boat is the small boat for now (it already rows, floats and carries two). A motorboat on the car code is a later task.

**HUD**: while in a car, a line above the badges shows speed (km/h) and fuel, or "Engine won't start".

**GameTests (8)**: parts needed, speed rules (top speed, no radiator, dead engine, braking, reverse, coasting), steering, compartment and refuelling, fuel burned per block (teleports and pushing an empty car burn nothing), save/load, flooding, and the lug wrench (real menu clicks). NeoForge's `FakePlayer` refuses to ride, so the fuel test seats an armor stand.

**Live test** on the dedicated server: a car with all parts reached 40 km/h, one without a radiator 19 km/h; the server saw it move 27.7 blocks and burn 0.111 L (0.004 L/block); a jerrycan poured 10 L; dismounting put the player beside the car. Not tested live: sneak-dismount and the parts screen (the test harness's synthetic Shift key doesn't register in Minecraft); both are vanilla behaviour or covered by GameTests.


## 2026-11-28 — Phase 8 Fallout (gas zones and dynamic events)

**Gas zones** are circles in the overworld (`hazard.GasRules.Zone`): static ones from `data/<ns>/wasteline/hazard/gas_zones/*.json` (arrays of `{x, z, radius}`, none by default), dynamic ones saved in `wasteline:gas_zones`. A dynamic zone appears every ~hour (random 0.5-1.5× `dynamicGasInterval`) at a random spot within `eventSearchRadius` of world spawn: first 2 minutes of **green flares** (firework rockets fired over the centre every 5 s, visible from afar), then 15 minutes of gas, then it clears. Zones are synced to clients (`GasZonesSync`), which draw green dust fog around the player inside active gas and a HUD line: "CONTAMINATED AREA", "Contaminated area nearby", or "Flares overhead: a contaminated area is forming nearby".

**Exposure**: each second in active gas, a survivor wearing the full **NBC kit** — hood, jacket, pants, boots (armor slots), gloves (Curios `hands`) and a **gas mask** (Curios `face`) with filter life left — is safe while the filter wears (0.4 of 100 per second ≈ 4 minutes per filter). Anyone else loses 12 blood/s and has a 15%/s chance of **gas poisoning** (new disease: nausea and vomiting, then weakness and health loss; cured by the **antidote autoinjector**). Fit a filter by using a gas filter with the mask in the other hand; the mask tooltip shows filter life. Hazmat infected are unaffected (mobs don't take gas damage).

**Dynamic events** (`wasteline:dynamic_events`): every ~30 minutes, if fewer than 3 are active, a **helicopter crash**, **police wreck** or **convoy** is built from blocks at a random spot within 1500 blocks of spawn and at least 96 blocks from every player. Each has a lit **signal campfire** over a hay bale (tall smoke), 4-7 loot items drawn from the Scarcity Engine's loot types of the matching usage (military or police), and 3-5 infected guards (soldiers or police officers). After 40 minutes it is cleared away — its blocks, leftover loot and guards — but only once no player is within 96 blocks. Layouts are simple block shapes for now (art pass later).

**Admin commands**: `/wasteline hazard gas <radius> <seconds>` (gas where you stand, no warning), `/wasteline hazard event <heli_crash|police_wreck|convoy>` (event where you stand), `/wasteline hazard status`.

**Items**: NBC hood/jacket/pants/boots/gloves, gas mask (with a `wasteline:filter_life` component), gas filter, antidote; all in the Scarcity Engine (military/medic/police, tier 2-4).

**Live test**: a gas zone created on the dedicated server showed the fog and the HUD warning, and the player's blood dropped; a helicopter crash with guards and loot was built.

**Test stability**: two earlier GameTests (gunshot noise, loud actions) placed infected 12-19 blocks from the test origin, which can fall in chunks that aren't loaded as the test grid grows; they now stay within a few blocks.

## 2026-11-28 — Phase 7 Holdfast (base building)

**Staged building from kits.** A fence kit or gate kit places a bare frame (two posts). With a **hammer** in hand and **planks** (any `#minecraft:planks`) plus **nails** in the inventory, each use builds the next stage (4 planks + 6 nails per stage; config); stage 3 is finished. Sneak with the hammer to take one stage down (half the planks back). Finished panels have a 1.5-block collision height, like vanilla fences, so they can't be jumped. The blocks are unbreakable by hand or tools (strength −1, blast resistance 1200): only dismantling, raid tools and decay remove them. **Watchtowers are deferred** (multi-block structures); fences, gates and a flagpole cover the roadmap's criteria.

**Gates and locks.** A finished gate opens and closes on use. Using a **combination lock** (3 digits) or **code lock** (4 digits) on a closed finished gate opens a small code screen to set the code (`client.LockScreen`, server→client `OpenLockScreen` payload registered with NeoForge's `RegisterClientPayloadHandlersEvent` so servers never load screen classes). A locked gate asks for the code; the server checks it (`LockCode` payload, distance-checked). Three wrong codes in a row freeze the lock for 30 s, during which even the right code fails (config: `lockMaxAttempts`, `lockFreezeSeconds`). Sneak + right code removes the lock and returns it. The lock lives in a `GateBlockEntity` (code, digits, failed count, freeze time). Code locks don't need a battery yet (simplified from the genre).

**Flag territory and decay** (`wasteline:base_ledger` SavedData, overworld). Every placed fence, gate and flagpole, and every chest, trapped chest and barrel a player places, is tracked with a "last touched" time (building, opening, using). Raising a **flag** on a flagpole (and later re-raising it with an empty hand) protects everything within 48 blocks for 5 days. Outside a protected territory, base parts vanish after 3 days untouched and storage after 3 days unopened — **with its contents** (genre-typical; set `storageLifetimeSeconds` to 0 to disable). A flagpole itself lasts its protection time plus the part lifetime. Decay is checked a few entries per tick (16), loaded chunks only.

**Raiding.** The **sledgehammer** (hold 6 s while looking at a fence or gate) takes one build stage down; the **hacksaw** (hold 10 s on a locked gate) cuts the lock off. Each successful use wears the tool. An optional raid schedule (`raidWindows`, e.g. `SAT 18-23`, `ALL 22-2`, server local time) limits when raid tools work; empty = always. Explosives aren't a raid tool yet (base parts resist explosions).

**Loot**: nails, hammers, kits, flags, locks and raid tools join the Scarcity Engine (`scarcity/items/base.json`); code locks only at police/military tier 3+.

**Art**: block models (posts + planks per stage, open gate, flagpole with or without flag), blockstates and textures are generated by `tools/textures/MakeBaseAssets.java`.

**Live test** on the dedicated server: the code screen opened from a code lock, the code was set from keyboard input, three wrong codes froze the lock, and the right code was refused while frozen. Keyboard and mouse input for these tests is posted straight to the Minecraft window (no focus needed); Minecraft's F2 screenshot captures the result.

## 2026-11-28 — Phase 6 gunfire (TaCZ compat)

**No compile-time or bundled TaCZ dependency.** TaCZ Renovated is an unofficial port published only on CurseForge and GitHub; the agent did not download or run it. Instead, its public source (github.com/q14433686-arch/TaCZ_Renovated, branch `26.1.2`) was read to confirm the API, and `compat/tacz/TaczCompat` subscribes to its events by class name at runtime, only when `ModList.isLoaded("tacz")`:
- `com.tacz.guns.api.event.common.GunShootEvent` — one per trigger pull, `ICancellableEvent`, posted on `NeoForge.EVENT_BUS` with `LogicalSide.SERVER` in `LivingEntityShoot.shootInternal`;
- `com.tacz.guns.api.event.common.GunFireEvent` — one per round fired, posted on the same bus in `ModernKineticGunScriptAPI.runShootCycle`;
- getters used: `getShooter()` (LivingEntity) and `getGunItemStack()` (ItemStack).
If the classes are missing (a different TaCZ fork), compat logs an error and stays off; WASTELINE keeps working.

**Gunshots** (`compat/tacz/Gunfire`, gun-mod agnostic): every round fired alerts infected within `gunshotNoise` (80 blocks) through the same `Infected.alertNear` as other noises. Suppressors are not detected yet (that would need TaCZ's attachment API).

**Weapon condition**: TaCZ guns have no vanilla durability, so WASTELINE keeps condition in its own `wasteline:condition` component: each shot has a 3% chance to cost 1 point; a trigger pull jams by condition state (pristine 0%, worn 1%, damaged 3%, badly damaged 8%, ruined 100%) — the shot is cancelled with a click. A new **weapon cleaning kit** repairs anything in the `wasteline:guns` item tag (which lists `tacz:modern_kinetic_gun` as an optional entry) by 25 up to 100.

**Gun loot**: TaCZ guns and ammo join the Scarcity Engine from `data/wasteline/wasteline/scarcity/items_tacz/`, a folder that is read only when TaCZ is installed (its items don't exist otherwise). Guns are `tacz:modern_kinetic_gun` with `minecraft:custom_data` `{"GunId": ...}`, ammo `tacz:ammo` with `{"AmmoId": ...}` (keys confirmed in TaCZ's `GunItemDataAccessor` / `AmmoItemDataAccessor`). **Not verified**: the specific gun/ammo ids of TaCZ's default gun pack (`tacz:glock_17`, `tacz:m870`, `tacz:ak47`, `tacz:m4a1`, `tacz:9mm`, `tacz:12g`, `tacz:762x39`, `tacz:556x45`) — check them in-game with TaCZ installed and fix the JSON if needed. Pistols and shotguns are police/hunting tier 2+, rifles military tier 3-4.

**Acceptance**: "runs normally without TaCZ" passes (the whole test suite runs without it, and a test checks no TaCZ loot loads). "With TaCZ, gunshots draw infected" is covered by a GameTest of the shot rule, but has **not** been checked with TaCZ actually installed — that needs an owner playtest (install TaCZ Renovated 1.1.8 R3-hotfix4 for 26.1.2 next to WASTELINE, fire near an infected).

## 2026-11-28 — Phase 5 infected and wildlife

**Models: vanilla humanoid (zombie) and polar-bear models with WASTELINE's own textures, not GeckoLib yet.** The roadmap asks for original GeckoLib models. Hand-writing animated GeckoLib geometry now would produce throwaway art ahead of the "more realistic" art pass, so infected render with the vanilla zombie model and generated 64×64 textures (`tools/textures/MakeEntityTextures.java`; no Mojang textures are copied), and the bear with the polar bear model and a brown coat. GeckoLib 5.5.3 stays pinned for when real models exist. **Owner: overrule this if you want GeckoLib now.**

**Six infected types** (`wasteline:infected_civilian|police|soldier|armored|screamer|hazmat`), all built on the vanilla `Zombie` class but with its own AI: no sunburn, no drowning conversion, no babies, no equipment or loot pickup, no reinforcements, can't break or open doors and can't climb ladders (`onClimbable` is false). Stats per type are the `wasteline:infected_stats` entity-type data map (health, armor, damage, speed, sight multiplier). They drop nothing. Their melee hits use `mob_attack`, which already opens bleeding wounds (Phase 2).

**Sight**: a survivor is noticed inside a 120° cone within 24 blocks × the type's sight multiplier, ×0.4 against a crouching survivor (held sneak counts at once, not only after the pose changes), ×0.6 at night, and only with line of sight. Once chasing, the cone no longer matters but line of sight does; after 4 s without seeing the target the infected gives up and searches the last-seen spot for 15 s. So crouching and breaking line of sight loses a chaser.

**Hearing**: NeoForge's `VanillaGameEvent` reports every vanilla game event. Events caused by a survivor (and all explosions) alert every infected within the event's noise radius, which comes from the `wasteline:noise` game-event data map (block break 16, block place 10, doors 8, projectile shot 20, explosion 64, goat horn 48, eating 5...). Footsteps are special: silent when crouching, 5 blocks walking, 14 sprinting (sampled every 10 ticks). Alerted infected walk to the spot and search around it. Phase 6 gunshots will feed the same `Infected.alertNear`.

**Screamer**: when it spots a survivor it screams (ghast scream, low pitch) and sends every infected within 32 blocks toward the survivor; 15 s cooldown.

**Spawning**: every 5 s per survivor in the overworld, if fewer infected than the tier's cap are within 64 blocks (tier 1: 5 … tier 4: 12; tier from the Scarcity Engine), one infected spawns on standable ground 24-48 blocks away. The type is weighted by tier (`infectedWeights`; no soldiers or armored at tier 1). Vanilla monsters' natural, chunk-generation and patrol spawns are cancelled in the overworld (`disableVanillaHostiles`).

**Wildlife**: wild (untamed) wolves get a hunt-players target goal; at night in forests and taigas a pack of 3-5 wolves can appear (4%/min). Brown bears (polar bear body, 40 HP, 7 damage) hunt survivors and can appear in forests and taigas (3%/min, one per 96 blocks).

**HUD fix**: vanilla air bubbles were drawn over the Food badge underwater; they are now lifted above the badges.

**Live test**: on the dedicated server, summoned soldier/police/hazmat infected and a bear rendered with their textures, and the soldier closed in on the player. Minecraft's own F2 screenshot (sent to the window) is the reliable way to capture the client when its window is covered.

## 2026-11-28 — Phase 4 Scarcity Engine

**Loot economy as datapack JSON, reloadable**: `data/<ns>/wasteline/scarcity/items/*.json` are arrays of loot types in the roadmap's format (`item`, `nominal`, `min`, `lifetime_seconds`, `restock_seconds`, `usage`, `tiers`, `quantity_min/max`). Loaded by reload listeners, so `/reload` or `/wasteline economy reload` applies changes without a restart. Items are read as `ItemStackTemplate`, because in 26.1 a full `ItemStack` cannot be decoded while reload listeners run (item components aren't bound yet). Each type's key is its item id (`_2`, `_3` for repeats). 48 default types cover medical, clothing, tools and food.

**Spawn points** (`wasteline:spawn_points` SavedData, overworld) are positions with usages: town, medic, industrial, farm, hunting, police, military. They are discovered automatically in newly generated chunks one block above marker blocks from the `wasteline:loot_point` block data map (beds/crafting tables/chests → town, brewing stands/cauldrons → medic, anvils/smithing tables → industrial, composters/hay → farm, fletching tables → hunting); only chunk sections whose palette contains a marker are scanned. Admins add or remove points with `/wasteline spawnpoint add <usage,...>` / `remove [radius]`. Vanilla worlds have no police or military markers; those points come from admins now and from the custom world later (Phase 10). Chunks explored before Phase 4 get no automatic points.

**Tiers**: JSON zones (`wasteline/scarcity/zones/*.json`: tier, x, z, radius; highest matching wins) override distance rings around world spawn from config (`800:1, 2000:2, 4000:3`, beyond = 4). None of the default zones are defined; the rings give a coast-to-inland feel on vanilla maps.

**Ledger** (`wasteline:loot_ledger` SavedData) records every item the engine put on the ground (entity, type, position, despawn time) and when each type was last restocked; counts per type come from it. Loot is a normal item entity with unlimited vanilla lifetime and a `wasteline:loot` attachment; the engine despawns it after `lifetime_seconds`. Picked-up loot leaves the count, so the type restocks. Loot whose time ran out in an unloaded chunk is removed from the books at once and refuses to rejoin the world when its chunk loads.

**Per-tick work, spread out**: each server tick checks up to 64 ledger entries (despawn or pickup) and makes up to 8 spawn-point checks, round-robin across types. A type is due when it is below `min` (immediately) or below `nominal` and its restock timer has run; it spawns up to 4 per cycle. A spot must be in an entity-ticking chunk, free, of a matching usage and tier, and at least `exclusionRadius` (48) blocks from every non-spectator player. Measured: ~0.015 ms per tick with 2,000 points and 60 types (budget: 2 ms). A live test found that a type with no possible spot could hog the budget; the engine now always moves on to the next type.

**Starter kit**: `wasteline/scarcity/starter_kits/*.json` (one picked at random; default: 2 rags and an apple), given on first login and on every respawn.

**Admin commands** (permission 2): `/wasteline economy status|reload|wipe`, `/wasteline spawnpoint add|remove|count`.

**Dev tooling**: the dev server has RCON enabled on 127.0.0.1 (random password in the git-ignored `run-server/server.properties`); `tools/dev/Rcon.java` sends console commands for scripted play tests.

## 2026-11-28 — Phase 3 climate, clothing and items

**Curios 15.0.0+26.1.2 is now a required dependency** (maven.theillusivec4.top; the sources jar matched its published SHA-512). Players get six Curios slots from `data/wasteline/curios/entities/survivor.json`: Curios' own `hands`, `body` (vest), `belt`, `back` (backpack) plus two new WASTELINE slots, `eyes` and `face`. Items qualify through the `curios:<slot>` item tags. Hats, jackets, pants and boots use the vanilla armor slots (`equippable` component, no armor value).

**Clothing stats are a data map** (`wasteline:clothing`): `insulation` (share of "fully dressed" warmth), `waterproof` (share of rain kept out) and `cargo` (backpack slots). Vanilla leather armor is warm-ish; metal armor barely. First values are guesses to tune in playtests.

**Item condition**: 0-100, five states — Pristine (70+), Worn (50+), Damaged (30+), Badly damaged (1+), Ruined (0). Items with vanilla durability use durability; other items use the `wasteline:condition` component. Insulation multipliers by state: 100/90/80/50/0%. Taking damage wears one random worn clothing piece (`clothingWearPerDamage`).

**Wetness**: per clothing piece (`wasteline:wetness` component, removed when dry so dry items stack) plus skin wetness. Levels Dry/Damp/Wet/Soaked/Drenched with insulation multipliers 100/90/50/10/−15%. Rain wets each piece by `rainWetRate × (1 − its waterproof)`, swimming soaks everything, and things dry slowly, much faster by a fire. Skin gets rain only past the best waterproofing on the head or torso.

**Body heat** (`wasteline:climate` attachment, −1 freezing … 0 comfortable … 1 hot): air temperature from biome temperature (×25 − 5 °C), altitude, night, rain, shelter (no sky), water and the nearest heat source within 4 blocks (fire, lava, magma, lit campfire/furnace/smoker); felt temperature adds clothing insulation (×25 °C) and subtracts wet skin. Heat drifts toward that at 0.02/s. Cold burns extra energy and gives a chance of catching a cold (8%/min, double when freezing); freezing also hurts slowly (vanilla freeze damage); hot burns extra water. This replaces Phase 2's temporary "wet → cold" trigger (`wetColdChancePerMinute` was removed; config version stays 1 since no key changed meaning).

**Repair kits** are a data map (`wasteline:repair_kit`): sewing kit (clothing, +30, up to Worn 70), duct tape (anything, +20, up to 70), whetstone (blades, +25, up to 100). Hold use with the kit while the item is in the other hand; the kit loses one use.

**Backpacks** keep items in the vanilla `container` component and open (key **B**) only while worn in the Curios `back` slot, through a client-to-server request that carries no data. The menu closes if the bag is taken off, and the open bag can never be moved into itself. Carry weight now includes worn Curios items and everything inside backpacks.

**Food decay**: `wasteline:perishable` data map (kind raw/cooked/rotten, shelf life). Food gets a freshness stamp (`wasteline:food_state`, rounded to the minute so stacks still merge) the first time it's seen in an inventory; carried food ages 1.5× faster (inventory scans every 5 s add the extra age); past its shelf life it turns rotten (25% nutrition, 80% food poisoning chance). Food taken out of a **smoker** becomes *dried* and keeps 4× longer. *Burned* exists as a state but nothing produces it yet (vanilla has no over-cooking).

**Water safety**: water bottles are untreated unless they carry `wasteline:water_safe`. Boil them in a furnace, smoker or on a campfire (recipes use NeoForge's `components` ingredient to match only water bottles), or use chlorine tablets with the bottle in the other hand. Only untreated water rolls cholera. Sneak + use an empty hand on water to drink straight from it (250 water, 10% cholera per sip). Wells are left for the world phases.

**HUD**: a body-heat badge (Freezing/Cold/Comfortable/Warm/Hot + trend arrows) and a skin-wetness note. Tooltips show condition, warmth, waterproofing, cargo, wetness, food state and freshness, and water safety.

**GameTest player**: tests now use NeoForge's `FakePlayer` (with invulnerability switched off) instead of a player with an embedded connection, because Curios syncs slot data at login and the fake connection has no negotiated channels. FakePlayers are never in the player list, so no login events, coastal teleport or logout body.

## 2026-11-28 — Phase 2 medical and disease

**Agent PR #1 reworked before merge.** The sub-agent's first version passed CI but did not meet Phase 2: disease JSON was never loaded (a SavedData with a null codec stood in for a registry), every wound counted as "infected" after one tick, bandaged wounds never healed, wounds came only from falls, there were no fractures, no medical items and no blood types, three attachments were synced every tick, and the tests only added and removed list entries. It was rebuilt on the same branch as described below. Lesson for agents: tests must go through the real data path (load the JSON, use the item's data map), not construct the objects they check.

**One `wasteline:medical` player attachment** holds blood type, wounds, fracture, medications, diseases and painkiller time. Saved, owner-synced, never copied on death. Synced right after a meaningful change and otherwise once a second (counters like stage time don't force a sync).

**Diseases are a datapack registry** (`wasteline:disease`, JSON in `data/<ns>/wasteline/disease/`), server-side only. A disease has stages (duration, mob-effect symptoms, energy/water/health drain per second, vomit chance per minute), `cured_by` medications with `recovery_seconds` of treatment needed, and after the last stage either `progresses_to` another disease, `recovers_naturally`, or stays. Optional `contagion` (radius, chance per minute) spreads to nearby survivors. Server owners can add or retune diseases without code.

**First disease set** (numbers are first guesses, all in JSON): cholera (unsafe water, tetracycline), salmonella (raw meat, charcoal, wears off), food poisoning (rotten food, charcoal, wears off), cold → flu → pneumonia (untreated colds get worse, all contagious, tetracycline), wound infection (dirty wounds, tetracycline). There is no separate DayZ research table in the repo, so the values follow general DayZ behaviour and are meant to be tuned in playtests.

**Triggers.** Food and drink exposures are a data map (`wasteline:disease_exposure`): vanilla water bottles 15% cholera (until Phase 3 adds safe water), raw chicken 30% salmonella, rotten flesh 60% food poisoning, etc. Colds come from being in rain or water (`wetColdChancePerMinute`) as a stand-in until Phase 3 body temperature. Wounds roll infection each second by dressing: open 5%/min, rag 8%/min, bandage 1%/min, disinfected never. Multivitamins multiply all catch chances by 0.4.

**Wounds and fractures.** Hits from `#wasteline:causes_wounds` damage (mob/player attacks, projectiles, explosions, cactus, berry bushes) open a wound with chance `0.15 + 0.08 × damage` (max 8 wounds). Each open wound bleeds 4 blood/s. Dressed wounds stop bleeding and close after 300 s. Falls of 4.5+ blocks can break a leg (`0.25` per extra block): -40% speed and no sprinting, -15% once splinted; a splinted leg heals in 600 s; morphine masks the penalty.

**Medical items** are plain items with a use time (`consumable` component); what they do is the `wasteline:medical_use` data map, so it's tunable. Use on yourself by holding use, or on another survivor by using it on them. Items: rag, bandage, disinfectant spray, splint, morphine and epinephrine autoinjectors, tetracycline, charcoal, multivitamins, blood test kit, empty/filled blood bag, saline bag, IV kit. If there's nothing to treat, the item is given back. The data map is synced to clients so using an item on someone doesn't also start "eating" it.

**Blood.** Every new survivor gets a random ABO/Rh type (weights in config, real-world-like). A blood test kit reveals it. An empty blood bag draws 500 blood into a bag labelled with the donor's type; a transfusion (needs an IV kit, which is used up) gives 500 blood if compatible, otherwise a hemolytic reaction (−800 blood, +60 shock). Saline (+300 blood, +600 water) also needs an IV kit. A bag with no type (e.g. from /give) counts as O+.

**HUD.** Condition notes above the badges: "Bleeding xN", "Broken leg"/"Splinted leg", "Sick" (once a disease is past its first stage).

**Item art** is generated placeholder pixel art (`tools/textures/MakeItemTextures.java`, 16×16, shaded), to be replaced by the realistic art pass.

**Config version stays 1.** The PR bumped it to 2, but only new keys were added; nothing needs migrating.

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
