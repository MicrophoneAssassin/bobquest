![Bobquest: a Minecraft RPG mod](docs/banner.webp)

# Bobquest

A NeoForge mod for Minecraft 1.21.1 that adds RPG progression to vanilla: skills that level by doing, perk trees, generated towns and dungeons, and exploration features. It's built for a private server of 4 to 8 players.

Design plan: https://claude.ai/artifact/EJcJthC91JSrahH1BfvGC3

**Want to play?** The [install guide](docs/INSTALL.md) has step-by-step instructions and links to every mod file. Helping test? Use the [testing checklist](docs/TESTING.md).

## Setup for development

Want to help build it? [CONTRIBUTING.md](CONTRIBUTING.md) explains forking, working with an AI agent and sending changes back.

- Java 21 (Temurin)
- Mod id `bobquest`, package `dev.bobquest`

## Common commands

```powershell
.\gradlew.bat build        # build the mod jar into build/libs
.\gradlew.bat runServer    # start a dev server (run/ folder)
.\gradlew.bat runClient    # start a dev client
.\gradlew.bat runGameTestServer  # run automated in-game tests
```

## Skills

14 skills level from 1 to 50 by doing: Blades, Axes, Archery, Defense, Mining, Woodcutting, Farming, Fishing, Smithing, Enchanting, Alchemy, Cooking, Sorcery and Mending. Mastering one takes about 20 hours of focused play (about 200,000 XP at about 10,000 XP an hour). Every 10 levels in any skill gives a perk point. There is no death penalty.

Press **K** (changeable in Controls, under Bobquest) to open the skills screen: every skill with its level, progress and perks. Click a skill to see its perk tree; hover a perk to see what it does and what it needs, and click a perk you can take twice to spend a point. Skills only earn XP in survival.

Every Bobquest screen also works without a mouse: move with the arrow keys and press Enter. That should let controller mods such as [Controlify](https://modrinth.com/mod/controlify) use them too (not tried with a controller yet); give the skills, party and journal keys a button, or put them on the radial menu, in its settings.

Where XP comes from:

| Skill | XP from |
| --- | --- |
| Blades, Axes | Melee damage with a sword or axe, plus a bonus for the kill based on the mob's health |
| Archery | Arrow and bow damage, plus a kill bonus |
| Defense | Damage from mobs that you block with a shield, absorb with armor or take |
| Mining, Woodcutting | Breaking natural blocks; values in `data/bobquest/data_maps/block/block_xp.json`, editable by datapack |
| Farming | Harvesting grown crops (even ones you planted), melons and pumpkins, and breeding animals |
| Fishing | Each catch: fish, treasure or junk |
| Smithing | Crafting gear (more for better materials), taking ingots from a furnace, anvil repairs, netherite upgrades and armor trims |
| Enchanting | The enchanting table (10 per level of the option you pick) and anvil jobs that change enchantments |
| Alchemy | Each potion you take out of a brewing stand (more for two-effect potions, plus a bonus the first time you brew each kind) and learning an ingredient's effect |
| Cooking | Meals from the cooking pot (XP set per recipe, plus a bonus the first time you cook each meal) and food taken out of a furnace or smoker |
| Sorcery | Damage from your spells, plus a kill bonus |
| Mending | Health your healing spells give back to players (yourself included), mob damage stopped by your Shield, Fortify and Oakskin, and half the usual combat XP for what your summoned creatures hurt and kill |

Blocks placed by players or made by lava and water give no XP, mobs from spawners give a quarter, and creative mode gives none.

## Alchemy

24 plants and mob drops are alchemy ingredients, each with one hidden effect: flowers, mushrooms, berries, nether fungi, kelp, ink sacs, slime balls and more. Eat one (right-click the air, or eat it normally if it is food) to learn its effect, which then shows in its tooltip. The full table is in `data/bobquest/data_maps/item/ingredient.json` and can be changed by datapack.

Ingredient potions brew in the vanilla brewing stand:

- Water bottle + an ingredient makes a potion of its effect. No nether wart needed.
- Add a second ingredient with a different effect to get a potion with both.
- Redstone makes it last longer or glowstone makes it stronger (one of the two). Gunpowder and dragon's breath make splash and lingering potions.

Vanilla potions brew as before. Potion perks (longer, stronger, purer) apply when you take a potion out of the stand, once per potion.

## Cooking

The **cooking pot** is crafted from 7 copper ingots in a cauldron shape. Put it on heat (a lit campfire, fire, magma block or lava), right-click it with ingredients, and it cooks 2 servings of a meal in 10 seconds. Right-click with an empty hand to take the meal; sneak and right-click to take the last ingredient back.

| Meal | Ingredients | Buff |
| --- | --- | --- |
| Hearty Stew | Raw beef, potato, carrot | Health Boost, 8 min |
| Miner's Broth | Raw mutton, potato, brown mushroom | Haste, 8 min |
| Seaside Chowder | Raw fish, potato, kelp | Luck, 8 min |
| Hunter's Ragout | Raw rabbit, carrot, sweet berries | Speed, 8 min |
| Forager's Salad | Sweet berries, beetroot, dandelion | Regeneration, 90 s |
| Spiced Pork | Raw porkchop, beetroot, sugar | Strength, 5 min |
| Honey Chicken | Raw chicken, honey bottle, wheat | Resistance, 5 min |
| Glowberry Porridge | Glow berries, wheat, egg | Night Vision, 8 min |
| Fireroot Chili | Crimson fungus, raw beef, beetroot | Fire Resistance, 8 min |
| Kelp Noodle Soup | Dried kelp, raw fish, egg | Water Breathing, 8 min |

Some vanilla foods give smaller buffs too: mushroom stew, beetroot soup, rabbit stew, pumpkin pie, cookies and cooked salmon. You can have one meal buff at a time (two with Master Chef). A new one replaces the oldest. Recipes are in `data/bobquest/recipe/` and buffs in `data/bobquest/data_maps/item/meal_buff.json`, and both can be changed by datapack. The meal icons are placeholder art.

## Magic

Spells come from [Iron's Spells 'n Spellbooks](https://modrinth.com/mod/irons-spells-n-spellbooks), which Bobquest needs (see the [install guide](docs/INSTALL.md)). Find scrolls, put them in a spellbook at an inscription table, pick a spell with the wheel (**R**) and cast it with **V**, or by right-clicking with a wand or staff. Spells use mana, which comes back by itself.

Everyone starts with a **Mage's Pack**: a spellbook (already worn) with Firebolt, Icicle and Heal in it and room for two more spells, and a Fire Wand. Each player gets one the first time they log in, also in worlds from before this; the `starterMagic` config option turns it off.

What Bobquest changes:

- Party members' harmful spells don't hurt, push or curse each other. Healing circles work on everyone.
- Iron's places count as discoveries. Their chests get Bobquest coins, gear qualities and extra loot; their barrels, which are mostly bookshelves, don't.
- Scrolls and other magic finds also turn up in Bobquest's ruins, bandit camps, alchemists' houses and stashes, and in the extra loot of dangerous places.
- Spells don't train Blades, Axes or Archery or set off those skills' perks, whatever you hold. They train two skills of their own, Sorcery (damage) and Mending (healing, protection and summons). Anyone can cast from the start; no level is needed.
- Digging spells can't change the castle, and give no Mining XP or perks, whatever you hold.
- Fighting a creature that a player summoned gives no XP.

### Spellbook, wand, staff

Your spellbook holds your spells. Better magic comes from what you hold in your main hand while casting them:

| | Power | Helps | Lasts |
| --- | --- | --- | --- |
| Spellbook | 100% | Every spell in it | Forever |
| Wand | 120% | Spells of its element | 250 casts |
| Staff | 140% | Every spell | 500 casts, or 1000 for the ice, pyrium and blood staffs and the lightning rod |

A wand or staff counts whether you cast by right-clicking or with **V**, and each spell it helps wears it by one. A wand does nothing for spells of other elements, and right-clicking only casts its own. Fine ones have 5% more power, Superior 10% and Legendary 15%, and they last longer. Staffs with an element give their own spells another 15%.

| Wand | Element | Made with |
| --- | --- | --- |
| Fire Wand | Fire | Blaze powder |
| Ice Wand | Ice | Packed ice |
| Healing Wand | Holy | Glistering melon slice |

Craft a wand from a stick (bottom left), Arcane Essence (middle), that item (top right) and two gold ingots (top middle and middle right), or find one in a stash or as the extra find in a dangerous place's chest. Mend it on an anvil with Arcane Essence.

The two plain staffs are made from a wand, any kind:

- **Graybeard's staff:** the wand in the middle, Arcane Essence on its four sides, an Arcane Ingot top right and a diamond bottom left.
- **Artificer's cane:** amethyst and crimson planks on top, crimson planks and the wand in the middle, crimson planks and an Arcane Ingot at the bottom.

The other staffs are made or found the way Iron's Spells has it. Mend staffs with Arcane Ingots. Unbreaking and the Reinforced perk make wands and staffs last longer, and both have their own found bonuses, Thrift and Quickening ([found gear](#found-gear)).

## Parties

Everyone who logs in joins the same party, and a player who hasn't picked a role yet is asked for one. If you leave or are removed, you stay out until you accept an invite. In a world that already has parties, the biggest one becomes the shared party and other parties stay as they are. Server owners can turn this off with `autoJoinParty` in `config/bobquest-common.toml`.

Press **O** to open the party screen. Invite anyone online, accept or decline invites, and leave; the leader can remove members. Parties have no size limit. You can also use `/bobquest party` in chat.

Each player picks the role they want to play in their party, and anyone can pick any role. A role's buff is on while you're in a party with another member online:

| Role | Buff |
| --- | --- |
| Guardian | +2 hearts, 25% knockback resistance |
| Striker | 10% more damage to mobs, melee and ranged |
| Scout | 10% faster on foot, 3 more blocks of safe falling |
| Medic | Heals you and party members within 16 blocks half a heart every 5 seconds |
| Prospector | Breaks blocks 15% faster |

When a party member gets a kill bonus, party members within 32 blocks get half of it, in the skill of the weapon they're holding (Blades, Axes or Archery), the higher of Sorcery and Mending if they hold a staff, a wand's own skill (Mending for the Healing Wand, Sorcery for the others), or Defense otherwise. The Feast perk shares meal buffs with party members.

Party members' names show in their role's color (white without a role), through walls, while they sneak and from as far away as the server sends players to you. Distant names stay readable. F1 hides them along with the rest of the HUD.

While another member is online, a **party compass** shows at the top of the screen: each member's head, framed in their role's color, sits in the direction they are, at any distance. Members to your sides or behind you wait at the end you should turn towards. An arrow over or under a head means that member is well above or below you. Face someone to see their name and how far away they are. Members in another dimension are named with the dimension they're in. Boss bars move down to make room. To hide the compass, turn off Party Compass in the mod's client settings.

Press **Z** (changeable in Controls) to **ping** the block, mob, item or player you're looking at, up to 256 blocks away. You and party members within 256 blocks hear a bell and see a diamond there for 10 seconds, through walls, with what it is, who pinged it and how far away it is; it also shows on the party compass. Pings are in the pinger's role color, or red for hostile mobs, and follow whatever was pinged. A new ping replaces your last one.

## Shrines

Right-click a shrine's altar to take its blessing. You carry one blessing at a time: praying at another shrine replaces it. Once the [castle's](#the-castle) Chapel is restored everyone can carry two, and a third replaces the older. It lasts until you die, or beyond once the [Gravekeeper's Lantern](#the-castle) stands at the castle (milk and totems don't remove it) and shows as a status effect.

| Blessing | Effect | Where |
| --- | --- | --- |
| Stone | +20% mining speed | Starter tavern |
| Ward | +2 armor | Starter tavern |
| Hearth | Heals half a heart every 5 seconds while your hunger bar is above 3 | Starter tavern |
| Night | Night vision | Wild and town shrines |
| Wind | +10% speed | Wild and town shrines |
| Hunt | +10% damage to mobs | Wild and town shrines |
| Fortune | +50% coins from chests and mobs; each stack in a chest you open has a 20% chance to come doubled | Rarer, 1000+ blocks from the world's centre |
| Learning | +10% skill XP | Rarer, 1000+ blocks from the world's centre |

Three shrines (Stone, Ward, Hearth) stand in front of the starter tavern in new worlds; `/bobquest spawnshrines` builds them in a world made before shrines existed. Wayside shrines are small stone platforms, under a roof on four pillars or ringed by standing stones, found anywhere in the overworld, and about half of all towns have one. Shrines can't be broken in survival.

## Towns

Any village can become your group's town. Craft a **Town Charter** (three paper over gold, a banner and gold, with a log under the banner) and place it in a village (vanilla, or from Dungeons and Taverns or Towns and Towers) or a Bobquest town to claim it, or on open land to found a new town. Name the charter in an anvil first, or type a name on the screen that opens. Charters must be at least 256 blocks apart.

Towns belong to everyone: anyone can deliver to a project, use the town chest and travel from the charter. Only the founder (or an operator) renames the town, gives nicknames or breaks the charter, which ends the town and spills its chest. Explosions can't break a charter.

Inside the border, from level 1: no monsters spawn by themselves (spawners still work), mobs can't change blocks (endermen, door-breaking zombies, creeper and ghast blasts, ravagers, withers), explosions not set off by a player break nothing, fire goes out instead of spreading, and nothing tramples farmland. Walking in and out shows the town's name.

Right-click the charter for the town screen. Each level is a project: deliver its items and coins (the **Deliver** button hands over whatever you carry that's still missing), and the town levels up when it's all in.

| Level | Border | Project | Unlocks |
|---|---|---|---|
| 1 | 48 blocks | The charter | Protection, name, nicknames |
| 2 | 64 | 64 logs, 64 cobblestone, 16 torches, 2 silver | Town chest, faster crops |
| 3 | 80 | 24 iron ingots, 32 bread, 64 stone bricks, 6 silver | Two iron golems (a lost one comes back within 30 seconds), slow healing inside, the charter becomes a travel point (see [Journal and travel](#journal-and-travel)) |
| 4 | 96 | 8 ender pearls, 16 gold ingots, 16 lanterns, 1 gold 6 silver | Wider border |
| 5 | 128 | 8 diamonds, 16 emeralds, 32 hay bales, 3 gold | Two more golems as guards, Hero of the Village (better prices) inside |

The founder can give any player a nickname on the charter screen. While that player is inside the town, the nickname replaces their name over their head and in chat, and shows next to it in the tab list.

## Sorting chests

Chests, barrels, ender chests and shulker boxes have a **Sort** button in the top-right corner. It merges partial stacks and orders the container by item; your own inventory is left alone.

## Coins

There are three coins: **copper**, **silver** (9 copper) and **gold** (9 silver). Nine of a coin craft into the next one up, and one coin crafts back into nine. Prices are counted in copper, and paying makes change for you, so you never have to break coins by hand.

- **Chests:** every generated chest holds 4 to 16 copper.
- **Mobs:** hostile mobs you kill have a 30% chance to drop 1 or 2 copper. Mobs from spawners drop none.
- **Danger:** both are multiplied by the [danger level](#regions-and-danger), from 1x to 4x.
- **Coin exchange:** crafted from 2 gold ingots, an emerald and 3 planks. Right-click it with emeralds to sell them for 3 copper each, up to 16 emeralds per player per day (32 once the castle's Treasury is restored); right-click with a coin to buy an emerald for 9 copper (sneak to buy up to a stack). Right-click empty-handed to see the rates and what you can still sell today.

All of these numbers are in `bobquest-common.toml`. The coin art is placeholder.

## Discovery

The first time you step inside a structure, its name appears on screen with a chime ("Plains Village", "Discovered"). Each structure counts once per player, and two villages are two places. Discoveries go in your journal and on your maps (see below).

The structures that count are in the `bobquest:discoverable` structure tag: villages, outposts, temples, the witch hut, igloos, shipwrecks, ocean ruins and monuments, mansions, strongholds, ancient cities, trail ruins, trial chambers, fortresses, bastions and end cities. Mineshafts, ruined portals, buried treasure and nether fossils don't count. With [YUNG's Better Dungeons](https://modrinth.com/mod/yungs-better-dungeons), [Structory](https://modrinth.com/mod/structory), [Structory: Towers](https://modrinth.com/mod/structory-towers), [Dungeons and Taverns](https://modrinth.com/datapack/dungeons-and-taverns), [Towns and Towers](https://modrinth.com/mod/towns-and-towers) or [Friends&Foes](https://modrinth.com/mod/friends-and-foes-forge) installed, their places count too (all six are optional; the full list is in [docs/STRUCTURES.md](docs/STRUCTURES.md)). Names come from `place.<namespace>.<path>` lang keys, or from the structure's id in title case if there is none.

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

More danger means more coins, stronger guards and better loot in guarded places, better extra finds and gear in chests, and better odds of a unique item. Ordinary mobs are no stronger in dangerous regions yet.

The blocks per level and the highest level are `dangerDistanceStep` and `dangerMax` in `config/bobquest-common.toml`; they replace `coinDistanceStep` and `coinDistanceMax`, so set them again if you had changed those. Data packs can change the dimensions (`data/bobquest/data_maps/dimension_type/danger.json`) and biomes (`data/bobquest/data_maps/worldgen/biome/danger.json`). Dimensions from other mods have no regions until they're added there.

## Journal and travel

Press **J** for the journal. It has six tabs, and lines about places say how far away they are and which way (or which dimension they're in):

- **Places:** everything you've discovered, with "(cleared)" after a guarded place whose leader is dead. Discoveries are your own; party members don't share them.
- **Towns:** every claimed town on the server and its level.
- **Castle:** who found the castle, where it is, and what each wing needs.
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

**Maps:** hold a filled map and it shows your discovered places (villages, mansions, monuments, jungle temples, witch huts and trial chambers with their usual map icons, others as a small target), every town as a green banner, the waystones you know as light blue banners and your pins as banners in their own colors, with their names. The markers follow whoever holds the map.

**Map mods (optional):** with [JourneyMap](https://www.curseforge.com/minecraft/mc-mods/journeymap) installed on the client, the same places, towns, waystones and pins show on its full map (and minimap), and so do the [regions](#regions-and-danger) and their danger. The first time you join a world with both mods, Bobquest hides the minimap and moves the full map from J to **M**, unless you had already picked another key; after that your own settings stay (Ctrl+J shows the minimap again). With [squaremap](https://modrinth.com/plugin/squaremap) on the server, its web map gets a Towns layer (each border as a green circle) and a Waystones layer; discovered places stay off it since they're personal. Bobquest works without either.

## The castle

Every new world has one ruined castle, 500 to 1,000 blocks from spawn, on the driest and most level land there. New players find an **Old Castle Map** in their pack with a red cross on it; everyone's copies are the same map, so they fill in together. The first player to get there finds the castle for the whole server.

The castle belongs to everyone, and what the group restores stays restored. Nobody can break or place blocks on its grounds, mobs can't grief and explosions break nothing, but doors, barrels, beds and work stations can be used. Operators in creative mode can still build.

The **steward's table**, under the striped canopy in the courtyard, shows each wing and what it needs. Press **Deliver** to hand in whatever you carry that a wing still needs, coins included. Kills, meals, discoveries, skill levels and crafted gear count by themselves, whoever does them. The journal's Castle tab shows the same progress from anywhere.

The **Gatehouse** (the gate, its towers and the whole front wall) comes first. It's restored in three stages and rebuilt a step further after each:

| Stage | Goals | Then |
| --- | --- | --- |
| Clear the grounds | 20 monsters killed at the castle, 32 torches | Scaffolding goes up; monsters stop spawning there by themselves |
| Rebuild the walls | 192 stone bricks, 96 logs, 12 cooking pot meals, 6 silver | Walls, towers and roofs stand again |
| Fit out the gate | 32 iron ingots, 24 wool, 5 newly discovered places, 1 gold 3 silver | Doors, rooms, lamps and banners; a waystone everyone can travel to; two iron golems at the gate |

While the first stage needs kills, squatters (zombies and skeletons in caps) keep turning up as long as someone is there, day or night.

Once the grounds are cleared, the group can also work on the other five wings, in any order or all at once. Each has two stages: the first puts its walls and roof back up, the second fits it out. A restored wing does something for **every player, wherever they are**, and has something to use at the castle:

| Wing | To rebuild it | To fit it out | For everyone, anywhere | At the castle |
| --- | --- | --- | --- | --- |
| Great Hall | 192 stone bricks, 128 logs, 1 gold | 32 wool, 12 candles, 24 cooking pot meals, 1 gold 6 silver | Meal buffs last 25% longer | Two cooking pots on hearths that never go out, tables for everyone |
| Chapel | 160 stone bricks, 64 logs, 1 gold | 48 glass, 16 gold ingots, 60 undead killed anywhere, 1 gold 6 silver | Carry two shrine blessings | Altars for Stone, Ward, Hearth, Night, Wind and Hunt |
| Library | 128 stone bricks, 192 planks, 1 gold | 48 books, 32 lapis lazuli, 20 skill levels gained, 2 gold | 10% more skill XP | An enchanting table at full power |
| Forge | 96 stone bricks, 64 logs, 1 gold | 64 iron ingots, 64 coal, 16 pieces of iron or better gear crafted, 1 gold 6 silver | Chances of better quality gear are 25% higher (25% becomes about 31%) | The master's anvil, an anvil that never wears out, blast furnaces |
| Treasury | 192 stone bricks, 32 iron ingots, 2 gold | 32 gold ingots, 32 emeralds, 8 newly discovered places, 4 gold | Sell twice as many emeralds a day | A coin exchange and the vault, a double chest everyone shares |

The **master's anvil** (the golden one) mends gear for coins: 1 copper for every 40 durability, with no levels spent and enchantments kept. Use it with a damaged item to see the price; sneak and use it to pay.

When all six wings are restored, the side and back walls and the back towers are rebuilt too, and lamps go up along the paths.

A restored wing has **furniture**: set spots where the group picks a look. The first choice comes free; the others are bought once, and then switching back and forth is free. The Gatehouse and the Great Hall have banners in seven colors (3 silver each), the Great Hall and the Library carpets (3 silver), the Gatehouse and the Forge lamps (soul lanterns for 6 silver), the Chapel stained glass (6 silver), and the Treasury the treasure on show (emerald blocks for 1 gold, diamond blocks for 2).

Six **artifacts** belong at the castle. Each has its own pedestal on the lawns in front of the Great Hall: the Drowned Bell, the Cinder Heart, the Gravekeeper's Lantern, the Bandit King's Crown, the Wayfarer's Boot and the Hollow Star. Use an empty pedestal to read a riddle about where its artifact is. Use it with the artifact in hand and its statue rises for good, everyone is told, and the pedestal remembers who brought it, on which day, and who else was there. Castles from before this get their pedestals when the world is next opened.

| Artifact | Where it may be | Its statue, for everyone, anywhere |
| --- | --- | --- |
| Bandit King's Crown | Carried by the leader of a bandit camp, or of Structory's abandoned camps and pillager lookouts | Mobs drop 50% more coins |
| Gravekeeper's Lantern | In a main chest of YUNG's big dungeons (needs YUNG's Better Dungeons) | Shrine blessings outlast death |
| Drowned Bell | In a chest of an ocean ruin, or carried by an elder guardian in an ocean monument | Everyone holds their breath twice as long |
| Wayfarer's Boot | In a chest of a tower or pillager outpost at least 1000 blocks from the world's spawn | 20% faster on foot on dirt paths, coarse dirt and gravel |
| Cinder Heart | In a chest of a nether fortress | Fires on you burn out in half the time |
| Hollow Star | In a chest of an end city | Half damage from falls |

The whole server searches together. The first likely place has a 20% chance to hold the artifact, and each one searched in vain adds 20%, so the fifth surely has it. Each place counts once, and the pedestal says how many were searched. Where the artifact lies in an ordinary chest, the first unopened loot chest anyone opens there is the search.

Finding one is announced to everyone, and then it has to be **carried home**: whoever holds it can't use waystones, or the Recall, Portal and Pocket Dimension spells, and ender chests, shulker boxes and bundles won't take it. The short trip out of a dungeon still works. Dropped on the ground it glows, never disappears and can't be destroyed, and its pedestal tells you where it lies or who had it last. If it falls into the void, or nobody online has carried it for ten hours of play, it's lost, and the next new place of the right kind surely holds it.

Worlds made before the castle don't get one by themselves: an operator can run `/bobquest castle place` to build one near spawn (it avoids water, villages, towns and places players have spent time), or `/bobquest castle place here`. To try the stages quickly, use `/bobquest castle advance`. Set `castle = false` in the config to make new worlds without one.

## Guarded places

Some places hold a fight. The first time anyone comes near one, guards take up posts inside, with a named leader beside a sealed **stash**. Kill the leader and the stash opens, the place's name shows with "Cleared", and everyone's journal marks it cleared. Each player finds their own share of loot in the stash, once, and can come back later for what they left. Guards don't respawn.

For every [danger level](#regions-and-danger) above 1 there is one more guard, and they all have more health (+35%) and hit harder (+20%). The stash gets richer too.

**Bandit camps** are our own guarded places: a log palisade with a gate (and sometimes a gap in one side), a smoky campfire, tents, a low lookout, and barrels of supplies. No two are laid out alike. Five to seven pillagers and vindicators hold each one, more in dangerous regions, and the stash is in the leader's striped tent at the back. They stand on fairly level ground in plains, meadows, savanna, light forest, taiga, snowy plains and desert, away from villages. `/locate structure bobquest:bandit_camp` finds one; `/bobquest generate bandit_camp` builds an empty one to look at.

Also guarded, when the mod is installed: Structory's graveyard (undead) and abandoned camp (bandits), and Structory: Towers' pillager lookout. Nothing is placed on peaceful. Data packs can guard any structure with a file in `data/<namespace>/encounter/`; the format is in [encounter/CLAUDE.md](src/main/java/dev/bobquest/encounter/CLAUDE.md).

Chests in these mods' places, and in Dungeons and Taverns' and Towns and Towers', also get Bobquest coins and gear qualities. Pots and dispensers don't, even when they share a chest's loot. Our own ruined watchtowers no longer generate, to leave room for Structory's towers; ones already in a world stay.

## Milestones

When the whole server or a party reaches something together, everyone is told in chat, once:

| Who | Milestones |
| --- | --- |
| The server | 10, 25, 50 and 100 different places discovered, by anyone |
| The server | 1, 10, 25 and 50 places cleared |
| The server | The first town at level 3, and the first at level 5 |
| Each party | 5 and 25 places cleared with at least two members there |

A guarded place is cleared when its leader dies, and one of YUNG's big dungeons when someone opens the first of its main chests. Party members near the stash, or inside the dungeon, share the credit. In a world from before milestones, what was already done counts, but isn't announced.

## Extra loot in dangerous places

Chests in some kinds of places can hold one extra find, whichever mod the place is from: a quarter of the chests in dungeons (temples, strongholds, trial chambers, and the dungeons of the mods above), and 15% of those in towers and outposts and in ocean ruins, wrecks and monuments. Villages and taverns get none, and neither do guarded stashes, which have their own loot.

The find is ingots, emeralds, a golden apple, an enchanted book, a wand or a piece of gear, usually enchanted, which can be Fine or Superior. It gets better with the [danger level](#regions-and-danger): iron gear at 1, stronger enchantments and some diamonds at 2, and diamond gear from 3. The chances are under `places` in `data/bobquest/loot_modifiers/found_gear.json`, and the finds are the loot tables `chests/place_near`, `place_mid` and `place_far`.

## Found gear

Weapons, armor, shields, digging tools, wands and staffs in generated chests and stashes can be better than plain. **Fine** finds last longer and hit or protect a little more. **Superior** finds improve on that and carry one special bonus, shown in the tooltip:

| Bonus | On | What it does |
| --- | --- | --- |
| Embers | Melee weapons, bows, crossbows | Sets what you hit on fire for 3 seconds |
| Frost | Melee weapons, bows, crossbows | Slows what you hit for 2 seconds |
| Leeching | Melee weapons, bows, crossbows | A kill heals one heart |
| Thrift | Wands, staffs | Casting costs 25% less mana (you still need the full amount to start) |
| Quickening | Wands, staffs | 25% shorter cooldown |
| Reach | Melee weapons | Hit from half a block farther away |
| Haste | Pickaxes, shovels, hoes | Dig 10% faster |
| Long Arm | Pickaxes, shovels, hoes | Reach blocks one block farther away |
| Vigor | Armor | One more heart |
| Sturdy | Shields, helmets, chestplates, leggings | 10% less knockback |
| Swiftness | Leggings, boots | Walk 5% faster |
| Soft Landing | Boots | Fall 3 blocks farther unhurt |
| Deep Breath | Helmets | More air under water |

A quarter of the gear in chests is Fine. At danger level 1, 8% is Superior, rising to 32% at level 4; the stash of a guarded place doubles that. The chances are in `data/bobquest/loot_modifiers/found_gear.json`. Crafted gear keeps its own edge: only a smith's perks add their bonuses, and only a smith makes Legendary gear. Chests that were opened before this was added keep what they had.

## Unique items

Twelve named items can turn up in the stashes of guarded places and, with YUNG's Better Dungeons installed, in the main chests of its big dungeons. They have diamond stats (Quiet Word trades damage for speed), can be enchanted and are repaired with diamonds, but never have a quality or a found bonus, and can't be upgraded to netherite. The armor has its own color and trim, which can't be changed.

| Unique | What it is | What it does | Favored by |
| --- | --- | --- | --- |
| Vesper | Sword | Undead it kills burst with light: 3 hearts of damage to other undead within 4 blocks, which can burst too | Graveyards, zombie dungeons, the Catacombs |
| Sexton's Spade | Shovel | Digs a 3x3 area of anything a shovel digs; sneak to dig one block | Graveyards, zombie dungeons |
| Quiet Word | Dagger: 5 damage, 2 hits a second | Double damage from behind | Bandit camps, spider caves |
| Upheaval | Axe | Fully charged hits throw the target about four blocks up (not bosses) | Bandit camps, the Catacombs |
| Longwatch | Bow | Marks what its arrows hit for 8 seconds: the target glows and takes 20% more damage from everyone | Pillager lookouts |
| Candlejack | Pickaxe | Mining in the dark puts one of your torches at your feet; sneak to stop it | Pillager lookouts, spider caves |
| Lychgate | Helmet | Undead only notice you from a quarter of the usual distance, until you hurt them | Graveyards, zombie dungeons |
| Magpie | Helmet | Pulls in items within 6 blocks; sneak to stop it | Bandit camps |
| Ossuary | Chestplate | Each hostile mob you kill gives an absorption heart, up to 4 | The Catacombs |
| Near Miss | Leggings | Once every 10 seconds, a mob's hit or arrow misses you | Bandit camps, the Catacombs |
| Gossamer | Boots | Cobwebs, berry bushes and powder snow don't slow you | Spider caves |
| Long Way Down | Boots | Falling hurts enemies within 4 blocks instead of you, for up to 10 hearts | Pillager lookouts |

Each player's share of a stash has a 15% chance to hold one at [danger level](#regions-and-danger) 1, 30% at 2 and 45% from 3. In a big dungeon you get one roll with the same chances, the first time you open one of its main chests. Other players share that chest, so your unique goes straight into your inventory, with a chat message; everyone who opens a main chest gets their own roll. A place's own uniques are three times as likely as the others, but any of them can be anywhere. You only find ones you haven't found before until you have had all twelve; after that they can repeat. Shares that were already opened keep what they had.

## Leaving a dungeon

With YUNG's Better Dungeons installed, its big dungeons have a quick way out. Open a main chest (the special room in a zombie dungeon, an egg room in a spider cave, any chest in the Catacombs) and you get a chat message with a **[Return to the entrance]** link that takes you back to where you walked in. Party members in the same dungeon get it too, and everyone goes when they're ready: it works until you leave the dungeon, also as `/bobquest leave`. Stay away for more than 30 seconds and the next visit starts over. A few zombie dungeons and spider caves have no main chest, so there you walk out. Small dungeons don't offer the trip.

## Structures

The group builds structures in-game and saves them with a structure block; world generation places them across the world. Each copy is re-materialed for its biome (an oak-and-cobblestone build turns spruce in taigas, sandstone in deserts, jungle wood in jungles), weathered by a random amount (mossy and cracked stone, broken windows, burnt-out lights), and its empty chests are filled from a loot table, with coins on top. Every structure is also a discoverable place.

Buildings can also be generated from scratch: code builds a cottage, two-story house, longhouse or watchtower from a seed, each with its own size, materials, roof, windows, chimney and furniture, clearing trees in its way and standing on a footing on slopes. Operators preview one with `/bobquest generate <type> [seed] [weathering]`; above 0.5 weathering it collapses into a ruin. They also generate in the world: wayside shrines, bandit camps and abandoned homesteads (a lone cottage, house or longhouse in grassland and forest), each built only on fairly level, dry ground and kept away from villages. Towns are built from them too (below).

Structures are defined in `tools/structures.py`; run `python tools/structures.py` after editing it to regenerate the worldgen files. [docs/STRUCTURES.md](docs/STRUCTURES.md) explains how to build and save one, and lists the biome palettes and the current structures. Towns are laid out by code too: the Abandoned Hamlet is a square with a well and lamp posts, two to four roads that follow the ground (some with side roads), and buildings along them with roles, each with its own rooms: a tavern (tables and chairs, a kitchen with a cooking pot, beds to rent) and a smithy (forge, anvil, smithing table, grindstone) nearest the square, often an alchemist (brewing stands, a cauldron, shelves of books), half the time a shrine, homes, fields further out, and sometimes a lookout tower at the end of a road. Role buildings' chests hold loot for their trade. Every building fits its own patch of dry, gentle ground with its door on the road. `/bobquest town [seed]` builds one in front of you.

New worlds start with a **starter tavern** at spawn: the ground is levelled, the tavern is built in the biome's materials, its chest holds a small starter kit, and two named chests by the door hold the **Adventurer's Pack** (iron weapons and armor, bow, shield, food, torches, a bed) and the **Crafter's Pack** (iron tools, fishing rod, and what you need to try smithing, enchanting, alchemy, cooking and farming). Each chest fills once, for whoever opens it first; `/bobquest kit` hands out the same packs any time. New players appear inside it, and so does anyone who dies without a bed. It's built once, when the world is created, so existing worlds don't get one; the `starterTavern` config option turns it off. Its build is also a placeholder.

## In-game commands

| Command | Who | What it does |
| --- | --- | --- |
| `/bobquest skills [player]` | Anyone (self), operators (others) | Show levels, progress and perk points |
| `/bobquest skill set <player> <skill\|all> <level>` | Operators | Jump a skill (or every skill) to a level |
| `/bobquest skill addxp <player> <skill> <xp>` | Operators | Add raw XP |
| `/bobquest reset <player>` | Operators | Wipe a player's skills |
| `/bobquest places [player]` | Anyone (self), operators (others) | List discovered places |
| `/bobquest places forget <player>` | Operators | Wipe a player's discovered places |
| `/bobquest region` | Anyone | Show the region you're in and how dangerous it is |
| `/bobquest xprate [multiplier]` | Operators | Show or change the XP multiplier live (10 = 10x faster) |
| `/bobquest perks [player]` | Anyone (self), operators (others) | List unlocked perks and unspent points |
| `/bobquest perk tree <skill>` | Anyone | Show a skill's perk tree; click a perk to unlock it |
| `/bobquest perk info <perk>` | Anyone | Show what a perk does and what it needs |
| `/bobquest perk unlock <perk>` | Anyone | Spend a perk point |
| `/bobquest perk reset [player]` | Operators | Refund all of a player's perk points |
| `/bobquest perk points <player> <amount>` | Operators | Give perk points on top of those from levels (negative takes them back) |
| `/bobquest perk grant <player> <perk\|all>` | Operators | Unlock a perk, or every perk, for free, ignoring level and order |
| `/bobquest kit <adventurer\|crafter\|iron\|mage\|wands> [players]` | Operators | Hand out a kit: a starter pack, the same as the tavern chests, or `iron` (iron armor, weapons and tools, shield, bow, 128 arrows, food), `mage` (the starting spellbook and Fire Wand) or `wands` (one of each). Armor goes on if the slot is free. `/bobquest kit iron @a` equips everyone online |
| `/bobquest coins <player> <amount>` | Operators | Give coins worth that many copper |
| `/bobquest bless <blessing> [player]` | Operators | Give a shrine blessing, replacing the current one |
| `/bobquest spawnshrines` | Operators | Build the three starter tavern shrines in a world made before them |
| `/bobquest towns` | Anyone | List every claimed town |
| `/bobquest townupgrade [town\|all]` | Operators | Raise the town you stand in, a town by name, or every town one level, for free. Anything already delivered towards that level is used up |
| `/bobquest townlevel <level> [town]` | Operators | Set the level of the town you stand in, or of a town by name |
| `/bobquest castle` | Operators | Show where the castle is and how far each wing has come |
| `/bobquest castle place [here]` | Operators | Build the castle near spawn, or with its gate in front of you |
| `/bobquest castle advance [wing]` | Operators | Finish a wing's current stage (by default the first wing that isn't restored) |
| `/bobquest castle stage <wing> <stage>` | Operators | Put a wing at a stage; 0 is the ruin, 3 the restored gatehouse, 2 any other restored wing |
| `/bobquest castle map [player]` | Operators | Hand out another map to the castle |
| `/bobquest castle tp` | Operators | Go to the castle's courtyard |
| `/bobquest castle artifact <artifact> [remove]` | Operators | Put an artifact on its pedestal, or take it off again |
| `/bobquest castle artifact <artifact> next` | Operators | Start its search over, with the artifact in the next new place of the right kind |
| `/bobquest castle forget` | Operators | Stop treating the castle as one (its blocks stay and the vault's contents drop), so another can be placed |
| `/bobquest bonus <bonus>` | Operators | Make the plain gear in your hand Superior, with that bonus |
| `/bobquest unique <unique\|all> [players]` | Operators | Hand out a unique item, or all twelve; doesn't count as finding them |
| `/bobquest party` | Anyone | Show your party, role and invites |
| `/bobquest party invite\|accept\|decline <player>` | Anyone | Invite someone, or answer their invite |
| `/bobquest party leave` | Anyone | Leave your party |
| `/bobquest party kick <player>` | Party leader | Remove a member |
| `/bobquest party role <role>` | Anyone | Pick your role |
| `/bobquest leave` | Anyone | Go back to the entrance of the big dungeon you're in, after opening a main chest |

## Perks

Each skill has a tree of 9 perks. You earn 1 perk point for every 10 levels in any skill. A perk needs its skill level and any one connected perk below it. Every capstone gives +25% XP in its skill. All 126 perks work. Crafted gear can roll Fine, Superior or Legendary quality with Smithing perks. The full list is in [docs/PERKS.md](docs/PERKS.md).

Spend points in the perk tree on the skills screen (K), or with `/bobquest perk tree <skill>` in chat.

Some perks change parts of vanilla that NeoForge has no hook for (anvil costs and limits, the enchanting table, the smithing table), using mixins in `src/main/java/dev/bobquest/mixin`.

## Status

Phases 1 to 3 are done; the latest release is 0.1.3. Phase 1 (the core framework) was playtested in co-op: the first 12 skills with XP and all their perks, the skills screen (K) and perk commands, ingredient alchemy, the cooking pot and meal buffs, coins and the coin exchange, discovery popups, the structure pipeline (biome palettes, weathering, chest loot), generated buildings (`/bobquest generate`) and towns (`/bobquest town`), and the starter tavern with two starter packs. Phase 2 added parties with a party screen (O), picked roles with buffs and shared kill XP (0.0.4), then shrine blessings, a Sort button on chests and operator testing commands (0.0.5); parties were playtested in co-op. Phase 3 replaces buying a house with claimable towns: a charter, protection from mobs, five levels of projects, a town chest, golems and nicknames (0.0.6, not yet playtested), and adds the journal (J) with map markers and free fast travel between waystones, the tavern and level 3 towns (0.0.6; the journal and waystones were playtested and work). Phase 4: the ruined castle, its protection, the steward's table and the Gatehouse (0.0.7), then the Great Hall, Chapel, Library, Forge and Treasury (0.0.8, seen in-game). Phase 5 (in progress): guarded places, bandit camps, the trip back to a dungeon's entrance, and support for YUNG's Better Dungeons and Structory (0.0.10, not yet seen in-game). Then the shared party everyone joins at login, the role prompt and the party compass (0.1.0, seen in-game only with stand-in players). Phase 6 (in progress) is gear: found gear with qualities and bonuses and twelve unique items, six of them armor, are built (0.1.1, not yet seen in-game). Optional support for Dungeons and Taverns and Towns and Towers and extra loot by kind of place are also built, not yet tried with the mods installed. Magic comes from Iron's Spells 'n Spellbooks, with a starting Mage's Pack and the Sorcery and Mending skills, also in 0.1.1, and so are party pings (Z); both were playtested and work well. Version 0.1.2 adds the steps from spellbook to wand to staff, with three wands, and six artifacts the whole server finds and carries home to the castle; neither has been seen in-game yet. Version 0.1.3 adds named regions with danger levels, which JourneyMap shows, a history of cleared places with milestones, and pins and notes in the journal. Its modpack also brings new mobs, minecart trains, horses, carts, ships, furniture and cosmetic armor from other mods. None of that has been seen in-game yet. 292 automated GameTests pass.

Still to try: journal pins and notes, regions and danger levels (also on the map), milestones, artifacts, wands and staffs, towns, found gear and uniques, the guarded places, bandit camps and dungeon trips, and the whole modpack together. Everything else we might add one day is in [docs/IDEAS.md](docs/IDEAS.md), and a suggested order for it is in [docs/ROADMAP.md](docs/ROADMAP.md).
