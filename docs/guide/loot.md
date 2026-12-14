# Fights and loot

## Guarded places

Some places hold a fight. The first time anyone comes near one, guards take up posts inside, with a named leader beside a sealed **stash**. Kill the leader and the stash opens, the place's name shows with "Cleared", and everyone's journal marks it cleared. Each player finds their own share of loot in the stash, once per clear, and can come back later for what they left. Guards don't respawn until the place [refills](#places-that-refill).

For every [danger level](exploring.md#regions-and-danger) above 1 there is one more guard, and they all have more health (+35%) and hit harder (+20%). The stash gets richer too.

**Bandit camps** are our own guarded places: a log palisade with a gate (and sometimes a gap in one side), a smoky campfire, tents, a low lookout, and barrels of supplies. No two are laid out alike. Five to seven pillagers and vindicators hold each one, more in dangerous regions, and the stash is in the leader's striped tent at the back. They stand on fairly level ground in plains, meadows, savanna, light forest, taiga, snowy plains and desert, away from villages. `/locate structure bobquest:bandit_camp` finds one; `/bobquest generate bandit_camp` builds an empty one to look at.

Also guarded, when the mod is installed: Structory's graveyard (undead) and abandoned camp (bandits), Structory: Towers' pillager lookout, and Terralith's mage towers (a witch and a few pillagers and vindicators) and Frozen Spire (strays and skeletons). Nothing is placed on peaceful. Data packs can guard any structure with a file in `data/<namespace>/encounter/`; the format is in [encounter/CLAUDE.md](../../src/main/java/dev/bobquest/encounter/CLAUDE.md).

Chests in these mods' places, and in Dungeons and Taverns' and Towns and Towers', also get Bobquest coins and gear qualities. Pots and dispensers don't, even when they share a chest's loot. Our own ruined watchtowers no longer generate, to leave room for Structory's towers; ones already in a world stay.

## Extra loot in dangerous places

Chests in some kinds of places can hold one extra find, whichever mod the place is from: a quarter of the chests in dungeons (temples, strongholds, trial chambers, and the dungeons of the mods above), and 15% of those in towers and outposts and in ocean ruins, wrecks and monuments. At danger 3 and up it can also, rarely, be a Nether Star. Villages and taverns get none, and neither do guarded stashes, which have their own loot.

The find is ingots, emeralds, a golden apple, an enchanted book, a wand or a piece of gear, usually enchanted, which can be Fine or Superior. It gets better with the [danger level](exploring.md#regions-and-danger): iron gear at 1, stronger enchantments and some diamonds at 2, and diamond gear from 3. The chances are under `places` in `data/bobquest/loot_modifiers/found_gear.json`, and the finds are the loot tables `chests/place_near`, `place_mid` and `place_far`.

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

Each player's share of a stash has a 15% chance to hold one at [danger level](exploring.md#regions-and-danger) 1, 30% at 2 and 45% from 3. In a big dungeon you get one roll with the same chances, the first time you open one of its main chests. A place that [refills](#places-that-refill) can give another roll. Other players share that chest, so your unique goes straight into your inventory, with a chat message; everyone who opens a main chest gets their own roll. A place's own uniques are three times as likely as the others, but any of them can be anywhere. You only find ones you haven't found before until you have had all twelve; after that they can repeat. Shares that were already opened keep what they had.

## Places that refill

Cleared guarded places and YUNG's big dungeons come back after 7 in-game days of server time, about two and a third hours (`refillDays` in `config/bobquest-common.toml`; 0 turns it off).

- **Guarded places:** the next time someone comes near, the guards are back under a newly named leader and the stash is sealed again. Beating the leader adds new loot, on top of anything you left.
- **Big dungeons:** the main chests get new loot, and chests and spawners that players broke are put back. Spawners lost to an explosion stay gone, and torches left around a spawner keep it quiet.
- **Uniques:** your first try at a place has the full chance. Later ones have half, and once you've found a unique at a place you don't roll there again.

A place doesn't refill while anyone is inside or within 16 blocks, while it's in a claimed town, or while the bed or spawn point of someone online is inside it. Artifacts aren't searched for again. In a world from before refills, nobody's earlier finds are remembered, so everyone gets one more roll at half the chance.

## Leaving a dungeon

With YUNG's Better Dungeons installed, its big dungeons have a quick way out. Open a main chest (the special room in a zombie dungeon, an egg room in a spider cave, any chest in the Catacombs) and you get a chat message with a **[Return to the entrance]** link that takes you back to where you walked in. Party members in the same dungeon get it too, and everyone goes when they're ready: it works until you leave the dungeon, also as `/bobquest leave`. Stay away for more than 30 seconds and the next visit starts over. A few zombie dungeons and spider caves have no main chest, so there you walk out. Small dungeons don't offer the trip.
