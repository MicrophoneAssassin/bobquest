# Installing Bobquest

Bobquest needs **Minecraft Java Edition 1.21.1** and **NeoForge 21.1.268 or newer** (a 21.1 version). Versions after 0.1.0 also need Iron's Spells 'n Spellbooks, which adds the magic, and the four small mods it uses. Everything else on this page is optional.

## Downloads

Versions for other Minecraft releases won't work, so use the links below: they go straight to the right version.

**Needed**

| Download | File |
|---|---|
| [NeoForge 21.1.268](https://maven.neoforged.net/releases/net/neoforged/neoforge/21.1.268/neoforge-21.1.268-installer.jar) | `neoforge-21.1.268-installer.jar` |
| [Bobquest](https://github.com/MicrophoneAssassin/bobquest/releases) (newest release at the top, under **Assets**) | `bobquest-<version>.jar` |
| [Iron's Spells 'n Spellbooks 1.21.1-3.16.4](https://modrinth.com/mod/irons-spells-n-spellbooks/version/Gzh2DpBL) | `irons_spellbooks-1.21.1-3.16.4.jar` |
| [Iron's Lib 1.21.1-2.1.1](https://modrinth.com/mod/irons-lib/version/LCz9eJnc) | `irons_lib-1.21.1-2.1.1.jar` |
| [GeckoLib 4.7.5.1](https://modrinth.com/mod/geckolib/version/QEqpUJ1G) | `geckolib-neoforge-1.21.1-4.7.5.1.jar` |
| [Curios API 9.5.1](https://modrinth.com/mod/curios/version/yohfFbgD) | `curios-neoforge-9.5.1+1.21.1.jar` |
| [playerAnimator 2.0.1](https://modrinth.com/mod/playeranimator/version/q60QWuOK) | `player-animation-lib-forge-2.0.1+1.21.1.jar` |

**Recommended: more places to explore**

| Download | File | Adds |
|---|---|---|
| [YUNG's Better Dungeons 5.1.4](https://modrinth.com/mod/yungs-better-dungeons/version/D6aZn0Em) | `YungsBetterDungeons-1.21.1-NeoForge-5.1.4.jar` | Big underground dungeons |
| [YUNG's API 5.1.9](https://modrinth.com/mod/yungs-api/version/2prKITKh) | `YungsApi-1.21.1-NeoForge-5.1.9.jar` | Nothing by itself; YUNG's Better Dungeons needs it |
| [Structory 1.3.14](https://modrinth.com/mod/structory/version/MXU49bpN) | `Structory_1.21.x_v1.3.14.jar` | Ruins, graveyards and camps |
| [Structory: Towers 1.0.15](https://modrinth.com/mod/structory-towers/version/lefqbuOP) | `Structory_Towers_1.21.x_v1.0.15.jar` | Towers |

**Optional: maps**

| Download | File | Adds |
|---|---|---|
| [JourneyMap 6.0.11](https://modrinth.com/mod/journeymap/version/qolm27Hq) | `journeymap-neoforge-1.21.1-6.0.11.jar` | An in-game map (M) with your discovered places, towns and waystones |
| [squaremap 1.3.2](https://modrinth.com/plugin/squaremap/version/z5esjXfR) | `squaremap-neoforge-mc1.21.1-1.3.2.jar` | A web map of the server |

## Who needs what

| Mod | Single player | Joining a server | The server |
|---|---|---|---|
| Bobquest | Yes | Yes | Yes |
| Iron's Spells, Iron's Lib, GeckoLib, Curios and playerAnimator | Yes | Yes | Yes |
| YUNG's Better Dungeons and YUNG's API | Optional | No | Optional |
| Structory and Structory: Towers | Optional | No | Optional |
| JourneyMap | Optional | Optional | No |
| squaremap | No | No | Optional |

Everyone on a server needs the same versions of Bobquest and the magic mods as the server.

## Playing (Windows)

1. Install [Java 21](https://adoptium.net/temurin/releases/?version=21) if you don't have it. The NeoForge installer needs it to run.
2. Run Minecraft 1.21.1 once from the normal launcher, then close the game and the launcher.
3. Double-click the NeoForge installer, choose **Install client** and press the button to go ahead.
4. Press Win+R, type `%APPDATA%\.minecraft` and press Enter. Make a folder called `mods` there if there isn't one.
5. Put the Bobquest jar, the five magic mods and any other mods you picked in `mods`. Don't unzip them.
6. Open the launcher, pick the **NeoForge** profile next to the Play button and press Play.

To check that it worked, join a world and press **K**: the skills screen should open.

On a Mac the folder is `~/Library/Application Support/minecraft`, and on Linux it's `~/.minecraft`. The other steps are the same.

## Running a server

1. Install [Java 21](https://adoptium.net/temurin/releases/?version=21) on the server.
2. Put the NeoForge installer in an empty folder, open a terminal there and run:

   ```
   java -jar neoforge-21.1.268-installer.jar --installServer
   ```

3. Start it once with `run.bat` (Windows) or `run.sh` (Mac and Linux). It stops and asks you to accept [Minecraft's EULA](https://aka.ms/MinecraftEULA): read it, then set `eula=true` in `eula.txt`.
4. Put the mods the server needs in its `mods` folder.
5. Start it again.

## Updating

1. Back up your world.
2. Delete the old Bobquest jar from `mods` and put the new one in. Two versions at once will stop the game from starting.
3. Do the same on the server and for every player.

New places, from Bobquest or the other mods, only show up in parts of the world nobody has visited yet.

## If something goes wrong

- **The game says a mod is missing or needs another version:** check that the files match the ones above. The usual causes are one of the five magic mods missing, YUNG's Better Dungeons without YUNG's API, or a file made for another Minecraft version.
- **You can't join the server:** your Bobquest version probably isn't the server's.
- **K does nothing:** check that you started the **NeoForge** profile, and that no other mod uses the same key (Options > Controls > Key Binds).
