# Installing WASTELINE (players)

WASTELINE is a NeoForge mod for **Minecraft: Java Edition 26.1.2**. It is played on servers (or in singleplayer); to join a WASTELINE server you need the same mods as the server, set up once on your computer.

## What you need

| | Version | Where to get it |
| --- | --- | --- |
| Minecraft: Java Edition | 26.1.2 | Your own account and the official launcher |
| NeoForge | 26.1.2.130 or later 26.1.2 builds | [Official installer](https://maven.neoforged.net/releases/net/neoforged/neoforge/26.1.2.130/neoforge-26.1.2.130-installer.jar) (see [neoforged.net](https://neoforged.net)) |
| WASTELINE | the same version as the server | This repository's [Releases](https://github.com/usr-frank/wasteline/releases), from your server's host, or built from source (below) |
| Curios | 15.0.0+26.1.2 | [CurseForge](https://www.curseforge.com/minecraft/mc-mods/curios) or [Modrinth](https://modrinth.com/mod/curios) |
| TaCZ Renovated | 1.1.8 R3-hotfix4 for 26.1.2 | [GitHub releases](https://github.com/q14433686-arch/TaCZ_Renovated/releases) or CurseForge. Needed for guns (the starting pistol and gun loot); WASTELINE runs without it, but every player must match the server. |
| Simple Voice Chat (optional) | 2.6.27+ for NeoForge 26.1.2 | [Modrinth](https://modrinth.com/plugin/simple-voice-chat). Needed only for voice and radios. |

Ask your server host which optional mods their server uses: your mods must match theirs.

## Step by step

1. **Install NeoForge.** Run the NeoForge installer (double-click the `.jar`), pick **Install client**, click **Proceed**. If double-clicking does nothing, install a Java 25 runtime (for example [Temurin](https://adoptium.net)) and try again.
2. **Run the game once.** In the Minecraft Launcher, choose the new **neoforge 26.1.2.x** installation and press Play. Wait for the title screen, then quit. This creates the `mods` folder.
3. **Add the mods.** Open your mods folder:
   - Windows: press `Win + R`, type `%appdata%\.minecraft\mods`, press Enter.
   - macOS: `~/Library/Application Support/minecraft/mods`
   - Linux: `~/.minecraft/mods`

   Copy the WASTELINE, Curios and (if the server uses them) TaCZ and Simple Voice Chat `.jar` files into it.
4. **Start the game again** with the NeoForge installation. With TaCZ installed, a red "Warning while loading mods" screen about `tacz` appears; this is expected: click **Proceed to main menu**. The **Mods** button on the title screen should list WASTELINE and the others.
5. **Join a server**: Multiplayer → Add Server → enter the address your host gave you.

Using a third-party launcher (Prism Launcher, the CurseForge app, ATLauncher)? Create a Minecraft 26.1.2 + NeoForge instance and add the same jars to its `mods` folder.

## Singleplayer

WASTELINE also works in singleplayer: create a world with **World Type: The Coast** for the intended map (one coastline, a city near spawn, towns, roads and military zones inland). Any other world type works too, with towns and military zones still generating.

## Troubleshooting

- **"Incompatible" or "missing mods" when joining:** your WASTELINE version or optional mods differ from the server's. Ask the host for their exact list.
- **The game crashes on start:** check that every jar is for **26.1.2** and NeoForge (not Fabric or Forge). Remove other mods to find a conflict.
- **No voice chat:** press **V** to open Simple Voice Chat's settings and choose your microphone; check the host opened UDP port 24454.
- Still stuck? Open an issue with your `logs/latest.log` (it is in the same folder as `mods`).

## Building from source

Requires JDK 25:

```sh
git clone https://github.com/usr-frank/wasteline.git
cd wasteline
./gradlew build        # the mod jar is written to build/libs/
```
