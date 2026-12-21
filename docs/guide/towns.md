# Towns and coins

## Towns

Any village can become your group's town. Craft a **Town Charter** (three paper over gold, a banner and gold, with a log under the banner) and place it in a village (vanilla, or from Dungeons and Taverns or Towns and Towers) or a Bobquest town to claim it, or on open land to found a new town. Name the charter in an anvil first, or type a name on the screen that opens. Charters must be at least 256 blocks apart.

Towns belong to everyone: anyone can deliver to a project, use the town chest and travel from the charter. Only the founder (or an operator) renames the town, gives nicknames or breaks the charter, which ends the town and spills its chest. Explosions can't break a charter.

Inside the border, from level 1: no monsters spawn by themselves (spawners still work), mobs can't change blocks (endermen, door-breaking zombies, creeper and ghast blasts, ravagers, withers), explosions not set off by a player break nothing, fire goes out instead of spreading, and nothing tramples farmland. Walking in and out shows the town's name.

Right-click the charter for the town screen. Each level is a project: deliver its items and coins (the **Deliver** button hands over whatever you carry that's still missing), and the town levels up when it's all in.

| Level | Border | Project | Unlocks |
|---|---|---|---|
| 1 | 48 blocks | The charter | Protection, name, nicknames |
| 2 | 64 | 64 logs, 64 cobblestone, 16 torches, 2 silver | Town chest, faster crops, an [innkeeper](#the-innkeeper) |
| 3 | 80 | 24 iron ingots, 32 bread, 64 stone bricks, 6 silver | Two iron golems (a lost one comes back within 30 seconds), slow healing inside, the charter becomes a travel point (see [Journal and travel](exploring.md#journal-and-travel)) |
| 4 | 96 | 8 ender pearls, 16 gold ingots, 16 lanterns, 1 gold 6 silver | Wider border |
| 5 | 128 | 8 diamonds, 16 emeralds, 32 hay bales, 3 gold | Two more golems as guards, Hero of the Village (better prices) inside |

The founder can give any player a nickname on the charter screen. While that player is inside the town, the nickname replaces their name over their head and in chat, and shows next to it in the tab list.

## The innkeeper

With [Easy NPC: Core](https://modrinth.com/mod/easy-npc-core) installed (it's in the modpack), an innkeeper moves into a claimed town once it reaches level 2. They stand by the bounty board nearest the charter, or by the charter if the town has no board; put up a board and they move to it.

Right-click the innkeeper and ask about places nearby. They name the nearest place you haven't discovered, within about 1,000 blocks, and say how far it is and in which direction. Each player gets their own answer. If there's nothing new, ask again the next day.

Nothing can hurt the innkeeper. They leave if the charter is broken.

## Sorting chests

Chests, barrels, ender chests and shulker boxes have a **Sort** button in the top-right corner. It merges partial stacks and orders the container by item; your own inventory is left alone. With Inventory Profiles Next, which is in the modpack, its own sort buttons take that place.

## Coins

There are three coins: **copper**, **silver** (9 copper) and **gold** (9 silver). Nine of a coin craft into the next one up, and one coin crafts back into nine. Prices are counted in copper, and paying makes change for you, so you never have to break coins by hand.

- **Chests:** every generated chest holds 4 to 16 copper.
- **Mobs:** hostile mobs you kill have a 30% chance to drop 1 or 2 copper. Mobs from spawners drop none.
- **Danger:** both are multiplied by the [danger level](exploring.md#regions-and-danger), from 1x to 4x.
- **Bounty boards:** [jobs](exploring.md#bounty-boards) pay coins, up to 5 a day.
- **Coin exchange:** crafted from 2 gold ingots, an emerald and 3 planks. Right-click it with emeralds to sell them for 3 copper each, up to 16 emeralds per player per day (32 once the castle's Treasury is restored); right-click with a coin to buy an emerald for 9 copper (sneak to buy up to a stack). Right-click empty-handed to see the rates and what you can still sell today.

All of these numbers are in `bobquest-common.toml`. The coin art is placeholder.
