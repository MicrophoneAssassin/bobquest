# Installing Bobquest

Bobquest needs **Minecraft Java Edition 1.21.1** and **NeoForge 21.1.268 or newer** (a 21.1 version). Version 0.1.1 and later also need five magic mods: Iron's Spells 'n Spellbooks and the four small mods it uses. Everything else on this page is optional.

Version 0.1.0 doesn't need the magic mods. Already have it? Go to [Updating from 0.1.0](#updating-from-010).

## The easy way: the modpack

The modpack sets up NeoForge, Bobquest, the magic mods, all the exploration mods on this page, the mob mods, Modern Minecarts, the horse, cart, ship, furniture and cosmetic armor mods and JourneyMap for you. Packs from 0.1.4 on also have the new landscapes, food, trinkets, wildlife and hired companions, and packs from 0.1.6 on have the handy mods and Easy NPC: Core. The 0.1.1 pack came before Dungeons and Taverns and Towns and Towers were added; they're in every pack after it. Modern Minecarts, the mob mods and the horse, cart, ship, furniture and cosmetic armor mods are in packs from 0.1.3 on.

1. Install the [Modrinth App](https://modrinth.com/app) or [Prism Launcher](https://prismlauncher.org/), and sign in with your Minecraft account.
2. Download `Bobquest-<version>.mrpack` from the [newest release](https://github.com/MicrophoneAssassin/bobquest/releases), under **Assets**. Don't unzip it.
3. In the launcher, add a new instance and import that file.
4. Start the instance.

The pack gets its own game folder, so worlds you already have don't show up in it. To bring one along, copy its folder from `saves` in the old game folder to `saves` in the new one. The same goes for updating: import the new pack, then copy your worlds over.

To join a server, its Bobquest, magic mods and, with packs from 0.1.3 on, all the mods those added have to be the same versions as the pack's. The server itself still needs the files below; see [Running a server](#running-a-server).

Installing by hand instead? Read on.

## Downloads

Versions for other Minecraft releases won't work, so use the links below: they go straight to the right version.

**Needed**

| Download | File |
|---|---|
| [NeoForge 21.1.268](https://maven.neoforged.net/releases/net/neoforged/neoforge/21.1.268/neoforge-21.1.268-installer.jar) | `neoforge-21.1.268-installer.jar` |
| [Bobquest](https://github.com/MicrophoneAssassin/bobquest/releases) (newest release at the top, under **Assets**) | `bobquest-<version>.jar` |
| [Iron's Spells 'n Spellbooks 1.21.1-3.16.4](https://modrinth.com/mod/irons-spells-n-spellbooks/version/Gzh2DpBL) | `irons_spellbooks-1.21.1-3.16.4.jar` |
| [Iron's Lib 1.21.1-2.1.1](https://modrinth.com/mod/irons-lib/version/LCz9eJnc) | `irons_lib-1.21.1-2.1.1.jar` |
| [GeckoLib 4.9.6](https://modrinth.com/mod/geckolib/version/k7D9pAsm) | `geckolib-neoforge-1.21.1-4.9.6.jar` |
| [Curios API 9.5.1](https://modrinth.com/mod/curios/version/yohfFbgD) | `curios-neoforge-9.5.1+1.21.1.jar` |
| [playerAnimator 2.0.1](https://modrinth.com/mod/playeranimator/version/q60QWuOK) | `player-animation-lib-forge-2.0.1+1.21.1.jar` |

**Recommended: more places to explore**

| Download | File | Adds |
|---|---|---|
| [YUNG's Better Dungeons 5.1.4](https://modrinth.com/mod/yungs-better-dungeons/version/D6aZn0Em) | `YungsBetterDungeons-1.21.1-NeoForge-5.1.4.jar` | Big underground dungeons |
| [YUNG's API 5.1.9](https://modrinth.com/mod/yungs-api/version/2prKITKh) | `YungsApi-1.21.1-NeoForge-5.1.9.jar` | Nothing by itself; YUNG's Better Dungeons needs it |
| [Structory 1.3.14](https://modrinth.com/mod/structory/version/MXU49bpN) | `Structory_1.21.x_v1.3.14.jar` | Ruins, graveyards and camps |
| [Structory: Towers 1.0.15](https://modrinth.com/mod/structory-towers/version/lefqbuOP) | `Structory_Towers_1.21.x_v1.0.15.jar` | Towers |

**Optional: even more places** (Bobquest supports these and packs after 0.1.1 include them, but nobody has tried them together in-game yet)

| Download | File | Adds |
|---|---|---|
| [Dungeons and Taverns 4.4.4](https://modrinth.com/datapack/dungeons-and-taverns/version/BYUUUeZA) | `dungeons-and-taverns-v4.4.4.jar` | Dungeons, taverns and villages you can claim |
| [Towns and Towers 1.13.11](https://modrinth.com/mod/towns-and-towers/version/DZxwgj6V) | `t_and_t-fabric-neoforge-1.13.11.jar` | More kinds of villages and outposts |
| [Cristel Lib 3.1.7](https://modrinth.com/mod/cristel-lib/version/Sduz0AWP) | `cristellib-neoforge-1.21.1-3.1.7.jar` | Nothing by itself; Towns and Towers needs it |
| [Cloth Config 15.0.140](https://modrinth.com/mod/cloth-config/version/izKINKFg) | `cloth-config-15.0.140-neoforge.jar` | Nothing by itself; Cristel Lib needs it |

**Optional: new landscapes, food and trinkets** (packs from 0.1.4 on include these, but nobody has tried them in-game yet; the first three change the world, so use a new one)

| Download | File | Adds |
|---|---|---|
| [Terralith 2.6.2](https://modrinth.com/mod/terralith/version/IY93YaEe) | `Terralith_1.21.1_v2.6.2_Neoforge.jar` | Almost 100 biomes, and some new places |
| [Lithostitched 1.8.1](https://modrinth.com/mod/lithostitched/version/cZu4cHY3) | `lithostitched-1.8.1-neoforge-21.1.jar` | Nothing by itself; Terralith needs it |
| [Bounded Not Free 1.3.5](https://www.curseforge.com/minecraft/mc-mods/bounded-not-free/files/8859916) by CappleApple | `boundednotfree-1.3.5.jar` | Keeps harsh biomes away from spawn, but only with the pack's `config/boundednotfree/world-layout.json` ([copy it from here](../modpack/config/boundednotfree/world-layout.json)) |
| [Farmer's Delight 1.3.4](https://modrinth.com/mod/farmers-delight/version/XTVZDOol) | `FarmersDelight-1.21.1-1.3.4.jar` | More crops and meals |
| [Brewin' And Chewin' 4.5.0](https://modrinth.com/mod/brewin-and-chewin/version/MbcR48Ou) | `BrewinAndChewin-neoforge-4.5.0+1.21.1.jar` | Kegs, drinks and cheese; needs Farmer's Delight |
| [Artifacts 13.2.5](https://modrinth.com/mod/artifacts/version/lMfuK0o7) | `artifacts-neoforge-13.2.5.jar` | Trinkets to find and wear |

**Optional: minecart trains** (packs from 0.1.3 on include it, but nobody has tried it with Bobquest in-game yet)

| Download | File | Adds |
|---|---|---|
| [Modern Minecarts 1.3.1](https://modrinth.com/mod/modern-minecarts/version/6UOBpZOC) | `ModernMinecarts_1.3.1_NeoForge_1.21-1.21.1.jar` | Minecarts you can chain into trains, better furnace minecarts and faster rails |

**Optional: more mobs** (packs from 0.1.3 on include these, but nobody has tried them with Bobquest in-game yet)

| Download | File | Adds |
|---|---|---|
| [Friends&Foes 5.0.7](https://modrinth.com/mod/friends-and-foes-forge/version/BQsbvbcs) | `friendsandfoes-neoforge-5.0.7+mc1.21.1.jar` | Mobs from the mob votes, most of them friendly, and four kinds of places |
| [Variants&Ventures 1.0.30](https://modrinth.com/mod/variants-and-ventures/version/Efvt97uC) | `variantsandventures-neoforge-1.0.30+mc1.21.1.jar` | Zombies and skeletons that belong to a biome |
| [Creeper Overhaul 4.0.6](https://modrinth.com/mod/creeper-overhaul/version/HNrAYCLH) | `CreeperOverhaul-neoforge-1.21.1-4.0.6.jar` | A different creeper for each biome, in place of the usual one |
| [Resourceful Lib 3.0.12](https://modrinth.com/mod/resourceful-lib/version/x99nCLTm) | `resourcefullib-neoforge-1.21-3.0.12.jar` | Nothing by itself; Variants&Ventures and Creeper Overhaul need it |
| [Resourceful Config 3.0.11](https://modrinth.com/mod/resourceful-config/version/lSbyRD6v) | `resourcefulconfig-neoforge-1.21-3.0.11.jar` | Nothing by itself; Creeper Overhaul needs it |

**Optional: wildlife and hired companions** (packs from 0.1.4 on include these, but nobody has tried them in-game yet)

| Download | File | Adds |
|---|---|---|
| [Naturalist 2.0.7](https://modrinth.com/mod/naturalist/version/9Yn8ig4c) | `naturalist-2.0.7-neoforge-1.21.1.jar` | Wild animals that fit their biome |
| [Critters and Companions 2.7.1](https://modrinth.com/mod/critters-and-companions/version/zEJAY7PW) | `crittersandcompanions-neoforge-1.21.1-2.7.1.jar` | Small animals, some of them pets; also needs GeckoLib 4.9.1 or newer and Architectury (under cosmetic armor below) |
| [YetAnotherConfigLib 3.8.2](https://modrinth.com/mod/yacl/version/7TVdVtxF) | `yet_another_config_lib_v3-3.8.2+1.21.1-neoforge.jar` | Nothing by itself; Critters and Companions needs it |
| [Modern Companions 4.45](https://modrinth.com/mod/modern-companions/version/Tm7MSuJT) | `ModernCompanions-4.45.jar` | Companions to hire, from Summon Gems in tavern chests and dangerous places. The pack's `config/modern_companions-common.toml` turns off its own money ([copy it from here](../modpack/config/modern_companions-common.toml)) |
| [Easy NPC: Core 7.22.2](https://modrinth.com/mod/easy-npc-core/version/a2kHLUMF) | `easy_npc-neoforge-1.21.1-7.22.2.jar` | Townspeople: an innkeeper moves into claimed towns at level 2. Without it, nobody does. |

**Optional: horses, carts, ships, furniture and cosmetic armor** (packs from 0.1.3 on include these, but nobody has tried them with Bobquest in-game yet; only Cosmetic Armor needs another mod, Architectury API, which the 0.1.3 pack left out by mistake)

| Download | File | Adds |
|---|---|---|
| [AstikorCarts Redux 1.2.4](https://modrinth.com/mod/astikorcarts-redux/version/JtPCk233) | `astikorcartsredux-1.2.4.jar` | Carts and plows pulled by horses |
| [Horseman 1.5.15](https://modrinth.com/mod/horseman/version/DIRZhymX) | `horseman-neoforge-1.21.1-1.5.15.jar` | Easier riding, horses that swim, and a copper horn that calls yours |
| [Callable Horses 2.0.0](https://modrinth.com/mod/callable-horses/version/oMjJlMk8) | `callablehorses-neoforge-1.21.1-2.0.0.jar` | One horse of your own that you can call with a key |
| [Small Ships 2.0.2](https://modrinth.com/mod/small-ships/version/2iLK0Wz6) | `smallships-neoforge-1.21.1-2.0.2.jar` | Ships that sail and carry several players, with cannons |
| [Another Furniture 4.0.3](https://modrinth.com/mod/another-furniture/version/cugGiMKt) | `another_furniture-neoforge-4.0.3.jar` | Furniture that looks vanilla |
| [Cosmetic Armor Reworked Forked 0.0.4](https://modrinth.com/mod/cosmetic-armor-reworked-forked/version/U6kExSSz) | `cosmeticarmorreworkedforked-neoforge-1.21.1-0.0.4.jar` | A second set of armor slots, only for looks |
| [Architectury API 13.0.12](https://modrinth.com/mod/architectury-api/version/xGfBrBzj) | `architectury-13.0.12-neoforge.jar` | Nothing by itself; Cosmetic Armor Reworked Forked needs it |

**Optional: handy mods** (packs from 0.1.6 on include these, but nobody has played with them yet)

| Download | File | Adds |
|---|---|---|
| [Jade 15.10.6](https://modrinth.com/mod/jade/version/eYz2YBGT) | `Jade-1.21.1-NeoForge-15.10.6.jar` | A small HUD showing what block, chest or mob you're looking at |
| [Comforts 9.0.5](https://modrinth.com/mod/comforts/version/3kpPjcTc) | `comforts-neoforge-9.0.5+1.21.1.jar` | Sleeping bags (skip night without moving your respawn) and hammocks (skip day) |
| [Corpse 1.1.22](https://modrinth.com/mod/corpse/version/SElnDbg1) | `corpse-neoforge-1.21.1-1.1.22.jar` | Leaves a corpse holding your items where you die, plus a death history screen |
| [Enchantment Descriptions 21.1.11](https://modrinth.com/mod/enchantment-descriptions/version/IktklYWh) | `enchdesc-neoforge-1.21.1-21.1.11.jar` | Explains what each enchantment does on enchanted items and books |
| [Prickle 21.1.11](https://modrinth.com/mod/prickle/version/EE1FHDyD) | `prickle-neoforge-1.21.1-21.1.11.jar` | Nothing by itself; Enchantment Descriptions needs it |
| [Bookshelf 21.1.81](https://modrinth.com/mod/bookshelf-lib/version/1sdJl7J1) | `bookshelf-neoforge-1.21.1-21.1.81.jar` | Nothing by itself; Enchantment Descriptions needs it |
| [Inventory Profiles Next 2.2.5](https://modrinth.com/mod/inventory-profiles-next/version/vjuNnHLv) | `InventoryProfilesNext-neoforge-1.21.1-2.2.5.jar` | Inventory and chest sorting, auto-refill and gear profiles. The pack's `config/inventoryprofilesnext/inventoryprofiles.json` clears its shortcuts that start with R while you play, since R picks spells ([copy it from here](../modpack/config/inventoryprofilesnext/inventoryprofiles.json)) |
| [libIPN 6.6.3](https://modrinth.com/mod/libipn/version/BGe4KMlE) | `libIPN-neoforge-1.21.1-6.6.3.jar` | Nothing by itself; Inventory Profiles Next needs it |
| [Kotlin for Forge 5.13.0](https://modrinth.com/mod/kotlin-for-forge/version/9ZlVvei8) | `kotlinforforge-5.13.0-all.jar` | Nothing by itself; Inventory Profiles Next and libIPN need it |
| [Sophisticated Backpacks 3.26.27.2292](https://modrinth.com/mod/sophisticated-backpacks/version/vhkbiwCN) | `sophisticatedbackpacks-1.21.1-3.26.27.2292.jar` | Wearable and placeable backpacks with upgrades. The pack keeps them out of chests and off monsters, keeps artifacts and shulker boxes out of them, and turns off the mob catcher upgrades. Copy [`sophisticatedbackpacks-common.toml`](../modpack/config/sophisticatedbackpacks-common.toml), [`sophisticatedbackpacks-server.toml`](../modpack/config/sophisticatedbackpacks-server.toml) and [`sophisticatedcore-common.toml`](../modpack/config/sophisticatedcore-common.toml) into `config` for the same, on a server too |
| [Sophisticated Core 1.5.49.2524](https://modrinth.com/mod/sophisticated-core/version/SK3rLYCp) | `sophisticatedcore-1.21.1-1.5.49.2524.jar` | Nothing by itself; Sophisticated Backpacks needs it |

**Optional: maps**

| Download | File | Adds |
|---|---|---|
| [JourneyMap 6.0.11](https://modrinth.com/mod/journeymap/version/qolm27Hq) | `journeymap-neoforge-1.21.1-6.0.11.jar` | An in-game map (M) with your discovered places, towns, waystones, pins and the regions |
| [squaremap 1.3.2](https://modrinth.com/plugin/squaremap/version/z5esjXfR) | `squaremap-neoforge-mc1.21.1-1.3.2.jar` | A web map of the server |

## Who needs what

| Mod | Single player | Joining a server | The server |
|---|---|---|---|
| Bobquest | Yes | Yes | Yes |
| Iron's Spells, Iron's Lib, GeckoLib, Curios and playerAnimator | Yes | Yes | Yes |
| YUNG's Better Dungeons and YUNG's API | Optional | No | Optional |
| Structory and Structory: Towers | Optional | No | Optional |
| Dungeons and Taverns | Optional | No | Optional |
| Towns and Towers, Cristel Lib and Cloth Config | Optional | No | Optional |
| Modern Minecarts | Optional | If the server has it | Optional |
| Friends&Foes, Variants&Ventures, Creeper Overhaul, Resourceful Lib and Resourceful Config | Optional | If the server has them | Optional |
| Terralith, Lithostitched and Bounded Not Free | Optional | No | Optional |
| Farmer's Delight, Brewin' And Chewin' and Artifacts | Optional | If the server has them | Optional |
| AstikorCarts Redux, Horseman, Callable Horses, Small Ships, Another Furniture, Cosmetic Armor and Architectury API | Optional | If the server has them | Optional |
| Easy NPC: Core, Jade, Comforts, Corpse, Enchantment Descriptions, Prickle, Bookshelf, Sophisticated Backpacks and Sophisticated Core | Optional | If the server has them | Optional |
| Inventory Profiles Next, libIPN and Kotlin for Forge | Optional | Optional | No |
| JourneyMap | Optional | Optional | No |
| squaremap | No | No | Optional |

Everyone on a server needs the same versions of Bobquest and the magic mods as the server, and of any mod marked "If the server has it" or "If the server has them" that the server uses.

## Playing (Windows)

1. Install [Java 21](https://adoptium.net/temurin/releases/?version=21) if you don't have it. The NeoForge installer needs it to run.
2. Run Minecraft 1.21.1 once from the normal launcher, then close the game and the launcher.
3. Double-click the NeoForge installer, choose **Install client** and press the button to go ahead.
4. Press Win+R, type `%APPDATA%\.minecraft` and press Enter. Make a folder called `mods` there if there isn't one.
5. Put the Bobquest jar, the five magic mods and any other mods you picked in `mods`. Don't unzip them.
6. Open the launcher, pick the **NeoForge** profile next to the Play button and press Play.

To check that it worked, join a world and press **K**: the skills screen should open. You should also have a Fire Wand (a staff in 0.1.1), and a spellbook you're already wearing.

### Keys

| Key | What it does |
|---|---|
| K | Skills and perks |
| O | Party |
| J | Journal and fast travel |
| Z | Ping what you're looking at (0.1.1 and later) |
| R (hold) | Pick a spell (0.1.1 and later) |
| V | Cast the picked spell (0.1.1 and later) |
| M | Map, with JourneyMap |
| U | Make the horse you're sitting on yours, with Callable Horses |
| H | Call your horse, with Callable Horses |
| Y | See your horse's stats, with Callable Horses |
| N | Hitch or unhitch a cart, with AstikorCarts Redux |
| I | Go slower with a cart, with AstikorCarts Redux |
| X | Open or close the sail, with Small Ships |
| ; | Death history, with Corpse |
| B | Open your worn backpack, with Sophisticated Backpacks |
| C | Use your worn backpack's deposit, refill and restock upgrades on the chest you're looking at, with Sophisticated Backpacks |
| ' | Add a map waypoint, with JourneyMap |

Those horse, cart, ship, corpse and map mods normally use keys that Bobquest, the magic mods or each other already have. Bobquest moves them to the keys above the first time you join a world, unless you'd picked your own.

All of them can be changed under Options > Controls > Key Binds.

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

### Updating from 0.1.6

Version 0.1.7 needs no new mods, and worlds carry over. Replace the Bobquest jar on the server and for every player, or import the new modpack.

- The modpack has the same mods as before, but two changed settings files. If you update by hand, or run a server with Sophisticated Backpacks, replace `config/sophisticatedbackpacks-server.toml` with [the new one](../modpack/config/sophisticatedbackpacks-server.toml) while the game or server is stopped. The old one lets artifacts go into backpacks.
- Take any artifact out of its backpack before updating.

### Updating from 0.1.5

Version 0.1.6 needs no new mods, and worlds carry over. Replace the Bobquest jar on the server and for every player, or import the new modpack.

- For the innkeeper, add Easy NPC: Core. Towns that are already level 2 or higher get one too.
- The 0.1.6 modpack adds Easy NPC: Core and the [handy mods](#downloads). On a server, add the ones marked "If the server has it" or "If the server has them" [above](#who-needs-what), and the three Sophisticated settings files, before anyone joins with the new pack.

### Updating from 0.1.4

Version 0.1.5 needs no new mods, and worlds carry over. Replace the Bobquest jar on the server and for every player, or import the new modpack.

- The bounty board and the second Summon Gem at the starter tavern only come with new worlds. In an existing one, craft a board (3 planks over 3 paper over 2 sticks) and place it anywhere.
- Places cleared before the update refill too, once seven in-game days have passed since they were cleared.

### Updating from 0.1.3

Version 0.1.4 needs no new mods. If you install by hand, update GeckoLib to 4.9.6, on the server and for every player; Critters and Companions won't work with the old one.

The 0.1.4 modpack adds [new landscapes, food, trinkets, wildlife and companions](#downloads), and Architectury API, which the 0.1.3 pack left out by mistake. Start a new world with it: in an old one, Terralith would only change the parts nobody has visited yet, with hard edges where they meet. To keep playing an old world, take the Terralith, Lithostitched and Bounded Not Free files out of the instance's `mods` first. On a server, add the mods marked "If the server has it" or "If the server has them" [above](#who-needs-what) before anyone joins with the new pack.

### Updating from 0.1.2

Version 0.1.3 needs no new mods, and worlds carry over: regions and danger levels show up in them by themselves. If you had changed `coinDistanceStep` or `coinDistanceMax` in `config/bobquest-common.toml`, set `dangerDistanceStep` and `dangerMax` instead.

The 0.1.3 modpack has many more mods than the 0.1.2 one. On a server, add the ones marked "If the server has it" or "If the server has them" [above](#who-needs-what) before anyone joins with the new pack.

### Updating from 0.1.0

Version 0.1.1 and later need the five magic mods from the **Needed** table. Put them in `mods` along with the new Bobquest jar, on the server and for every player. Without them the game stops at startup and says which mod is missing.

Your world, skills and towns carry over, and everyone gets a starting wand and spellbook the next time they log in. Once you've played a world with the new version, go back to 0.1.0 only with your backup.

New places, from Bobquest or the other mods, only show up in parts of the world nobody has visited yet.

## If something goes wrong

- **The game says a mod is missing or needs another version:** check that the files match the ones above. The usual causes are one of the five magic mods missing, YUNG's Better Dungeons without YUNG's API, Towns and Towers without Cristel Lib and Cloth Config, Creeper Overhaul without Resourceful Lib and Resourceful Config, or a file made for another Minecraft version.
- **You can't join the server:** one of your mods probably isn't the same file as the server's.
- **K or another key does nothing:** check that you started the **NeoForge** profile, and that no other mod uses the same key (Options > Controls > Key Binds).
