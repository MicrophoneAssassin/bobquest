# Exploring

## Discovery

The first time you step inside a structure, its name appears on screen with a chime ("Plains Village", "Discovered"). Each structure counts once per player, and two villages are two places. Discoveries go in your journal and on your maps (see below).

The structures that count are in the `bobquest:discoverable` structure tag: villages, outposts, temples, the witch hut, igloos, shipwrecks, ocean ruins and monuments, mansions, strongholds, ancient cities, trail ruins, trial chambers, fortresses, bastions and end cities. Mineshafts, ruined portals, buried treasure and nether fossils don't count. With [YUNG's Better Dungeons](https://modrinth.com/mod/yungs-better-dungeons), [Structory](https://modrinth.com/mod/structory), [Structory: Towers](https://modrinth.com/mod/structory-towers), [Dungeons and Taverns](https://modrinth.com/datapack/dungeons-and-taverns), [Towns and Towers](https://modrinth.com/mod/towns-and-towers), [Friends&Foes](https://modrinth.com/mod/friends-and-foes-forge) or [Terralith](https://modrinth.com/mod/terralith) installed, their places count too (all seven are optional; the full list is in [docs/STRUCTURES.md](../STRUCTURES.md)). Names come from `place.<namespace>.<path>` lang keys, or from the structure's id in title case if there is none.

## Regions and danger

The world is divided into named regions, about 800 blocks across, such as "Thistle Fen". The name suits the land in the middle of the region. Each region has a **danger level** from 1 to 4. Walking into one shows its name and danger above the hotbar, and `/bobquest region` shows them again. Names and borders come from the world's seed, so existing worlds have them too.

With [JourneyMap](#journal-and-travel) installed, its maps show the regions a few thousand blocks around you, explored or not: a white border, shading from green (danger 1) through yellow and red to dark red (4), and on the full map the name and danger. Places you move away from stay on the map until you leave the server. The shading is the region's own danger; the biomes below that are more dangerous than their region aren't marked.

| Where | Danger |
| --- | --- |
| Overworld | 1 around spawn, one more for every 1000 blocks between spawn and the middle of the region |
| Nether | The same, but starting at 2 |
| End | The same, but starting at 3 |
| Dark forests, ice spikes | At least 2 |
| Soul sand valleys, basalt deltas | At least 3 |
| The deep dark | 4 |
| Terralith's wintry forest, ashen savanna, gravel desert, basalt and frozen cliffs, caldera, and frostfire and infested caves | At least 2 |
| Terralith's volcanic peaks, Yellowstone, warped mesa, glacial chasm and mantle caves | At least 3 |
| Terralith's volcanic crater | 4 |

More danger means more coins, stronger guards and better loot in guarded places, better extra finds and gear in chests, and better odds of a unique item. Ordinary mobs are no stronger in dangerous regions yet.

The blocks per level and the highest level are `dangerDistanceStep` and `dangerMax` in `config/bobquest-common.toml`; they replace `coinDistanceStep` and `coinDistanceMax`, so set them again if you had changed those. Data packs can change the dimensions (`data/bobquest/data_maps/dimension_type/danger.json`) and biomes (`data/bobquest/data_maps/worldgen/biome/danger.json`). Dimensions from other mods have no regions until they're added there.

## New landscapes

The modpack adds Terralith's biomes, and Bobquest's homesteads, hamlets and bandit camps turn up in the ones that suit them. Harsh biomes stay away from the middle of the world until the regions there are that dangerous: the danger 2 ones for about 1000 blocks, the danger 3 ones for about 2000, the volcanic crater for about 3000. Their land is taiga instead. That comes from the mod Bounded Not Free and the pack's own settings for it, and only works in worlds made with them.

## Journal and travel

Press **J** for the journal. It has seven tabs, and lines about places say how far away they are and which way (or which dimension they're in):

- **Places:** everything you've discovered, with "(cleared)" after a guarded place whose leader is dead. Discoveries are your own; party members don't share them.
- **Towns:** every claimed town on the server and its level.
- **Castle:** who found the castle, where it is, and what each wing needs.
- **Jobs:** the [bounty board](#bounty-boards) jobs you're on and your progress. This is where you give one up.
- **Travel:** the travel points you can travel to.
- **Pins:** spots you marked yourself. Stand somewhere, type a name, pick a color and press **Pin here**; without a name it becomes "Pin 1" and so on. **Edit** renames, recolors or deletes one. Up to 100.
- **Notes:** your own notes, with the last edited on top. A note's first line is its title. Up to 50, of 1,000 characters each.

Pins and notes are yours alone, and dying doesn't lose them. Closing the journal while you're writing saves the note.

**Fast travel** goes from one travel point to another, and it's free. Travel points are:

- the **starter tavern's waystone**, in front of the tavern, which everyone knows from the start;
- **waystones** players set: craft one from 7 stone bricks around an ender pearl, with a compass under it, and place it anywhere. Name it in an anvil first, or stand by it, press J and rename it. Only whoever set it (or an operator) can rename it or take it down; explosions can't;
- the **castle's gate**, once its Gatehouse is restored, which everyone knows;
- the **charter of every level 3 town**; the charter screen's Travel button opens the journal.

You can travel to a point once you've stood next to it ("Travel point found"), or once anyone in your party has. To travel, stand by a waystone or a level 3 charter, open the journal (J, or use the waystone) and press **Go** on the Travel tab.

**Maps:** hold a filled map and it shows your discovered places (villages, mansions, monuments, jungle temples, witch huts and trial chambers with their usual map icons, others as a small target), every town as a green banner, the waystones you know as light blue banners, the places your bounty jobs want cleared as red crosses, and your pins as banners in their own colors, with their names. The markers follow whoever holds the map.

**Map mods (optional):** with [JourneyMap](https://www.curseforge.com/minecraft/mc-mods/journeymap) installed on the client, the same places, towns, waystones, pins and job places show on its full map (and minimap), and so do the [regions](#regions-and-danger) and their danger. The first time you join a world with both mods, Bobquest hides the minimap and moves the full map from J to **M**, unless you had already picked another key; after that your own settings stay (Ctrl+J shows the minimap again). With [squaremap](https://modrinth.com/plugin/squaremap) on the server, its web map gets a Towns layer (each border as a green circle) and a Waystones layer; discovered places stay off it since they're personal. Bobquest works without either.

## Structures

The group builds structures in-game and saves them with a structure block; world generation places them across the world. Each copy is re-materialed for its biome (an oak-and-cobblestone build turns spruce in taigas, sandstone in deserts, jungle wood in jungles), weathered by a random amount (mossy and cracked stone, broken windows, burnt-out lights), and its empty chests are filled from a loot table, with coins on top. Every structure is also a discoverable place.

Buildings can also be generated from scratch: code builds a cottage, two-story house, longhouse or watchtower from a seed, each with its own size, materials, roof, windows, chimney and furniture, clearing trees in its way and standing on a footing on slopes. Operators preview one with `/bobquest generate <type> [seed] [weathering]`; above 0.5 weathering it collapses into a ruin. They also generate in the world: wayside shrines, bandit camps and abandoned homesteads (a lone cottage, house or longhouse in grassland and forest), each built only on fairly level, dry ground and kept away from villages. Towns are built from them too (below).

Structures are defined in `tools/structures.py`; run `python tools/structures.py` after editing it to regenerate the worldgen files. [docs/STRUCTURES.md](../STRUCTURES.md) explains how to build and save one, and lists the biome palettes and the current structures. Towns are laid out by code too: the Abandoned Hamlet is a square with a well and lamp posts, two to four roads that follow the ground (some with side roads), and buildings along them with roles, each with its own rooms: a tavern (tables and chairs, a kitchen with a cooking pot, beds to rent) and a smithy (forge, anvil, smithing table, grindstone) nearest the square, often an alchemist (brewing stands, a cauldron, shelves of books), half the time a shrine, homes, fields further out, and sometimes a lookout tower at the end of a road. Role buildings' chests hold loot for their trade. Every building fits its own patch of dry, gentle ground with its door on the road. `/bobquest town [seed]` builds one in front of you.

New worlds start with a **starter tavern** at spawn: the ground is levelled, the tavern is built in the biome's materials, its chest holds a small starter kit, and two named chests by the door hold the **Adventurer's Pack** (iron weapons and armor, bow, shield, food, torches, a bed) and the **Crafter's Pack** (iron tools, fishing rod, and what you need to try smithing, enchanting, alchemy, cooking and farming). Each chest fills once, for whoever opens it first; `/bobquest kit` hands out the same packs any time. New players appear inside it, and so does anyone who dies without a bed. It's built once, when the world is created, so existing worlds don't get one; the `starterTavern` config option turns it off. Its build is also a placeholder.

## Bounty boards

Bounty boards offer paid jobs. There's one in front of the starter tavern (in worlds created from now on), one inside generated taverns, and you can craft your own: 3 planks over 3 paper over 2 sticks. Right-click a board to take jobs and collect your pay.

Each [region](#regions-and-danger) offers new jobs every in-game day, the same ones to everyone:

- **Two hunting jobs:** kill zombies, skeletons, spiders or creepers, and from danger 2 also endermen, witches or pillagers and their kind. A kill only counts somewhere at least as dangerous as the job's region, and mobs from spawners don't count. If a party member on the same kind of job is within range of shared kill XP, it counts for both.
- **Two delivery jobs:** bring logs, coal, iron ingots, wheat, potatoes, raw cod or salmon, bread or arrows. Hand in what you carry, all at once or bit by bit.
- **Sometimes a job to clear a place:** a guarded place or big dungeon within about 1,000 blocks. It's marked on your maps with a red cross. Beat the leader there, or open a main chest of the dungeon; party members who share the clear get credit. If someone else clears it first, you keep the job and can do it once the place [refills](loot.md#places-that-refill), or give it up.

Jobs pay in coins and skill XP, more in dangerous regions. Delivery jobs give XP in the matching skill, and the others in the skill of the weapon you use. You can be on 3 jobs at once and be paid for 5 a day (`bountiesPerDay` in `config/bobquest-common.toml`). A job you've taken stays yours until you finish it or give it up in the journal (J, **Jobs** tab), and you can collect at any board.

## Milestones

When the whole server or a party reaches something together, everyone is told in chat, once:

| Who | Milestones |
| --- | --- |
| The server | 10, 25, 50 and 100 different places discovered, by anyone |
| The server | 1, 10, 25 and 50 places cleared |
| The server | The first town at level 3, and the first at level 5 |
| Each party | 5 and 25 places cleared with at least two members there |

A guarded place is cleared when its leader dies, and one of YUNG's big dungeons when someone opens the first of its main chests. Party members near the stash, or inside the dungeon, share the credit. In a world from before milestones, what was already done counts, but isn't announced.
