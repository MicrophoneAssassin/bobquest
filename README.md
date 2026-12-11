![Bobquest: a Minecraft RPG mod](docs/banner.webp)

# Bobquest

A NeoForge mod for Minecraft 1.21.1 that adds RPG progression to vanilla: skills that level by doing, perk trees, generated towns and dungeons, and exploration features. It's built for a private server of 4 to 8 players.

Design plan: https://claude.ai/artifact/EJcJthC91JSrahH1BfvGC3

## Setup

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

12 skills level from 1 to 50 by doing: Blades, Axes, Archery, Defense, Mining, Woodcutting, Farming, Fishing, Smithing, Enchanting, Alchemy and Cooking. Mastering one takes about 20 hours of focused play (about 200,000 XP at about 10,000 XP an hour). Every 10 levels in any skill gives a perk point. There is no death penalty.

XP sources so far: Mining and Woodcutting (block values in `data/bobquest/data_maps/block/block_xp.json`, editable by datapack) and Blades and Axes (melee damage plus a kill bonus). Blocks placed by players or made by lava and water give no XP, and mobs from spawners give a quarter.

## In-game commands

| Command | Who | What it does |
| --- | --- | --- |
| `/bobquest skills [player]` | Anyone (self), operators (others) | Show levels, progress and perk points |
| `/bobquest skill set <player> <skill> <level>` | Operators | Jump a skill to a level |
| `/bobquest skill addxp <player> <skill> <xp>` | Operators | Add raw XP |
| `/bobquest reset <player>` | Operators | Wipe a player's skills |
| `/bobquest xprate [multiplier]` | Operators | Show or change the XP multiplier live (10 = 10x faster) |
| `/bobquest perks [player]` | Anyone (self), operators (others) | List unlocked perks and unspent points |
| `/bobquest perk tree <skill>` | Anyone | Show a skill's perk tree; click a perk to unlock it |
| `/bobquest perk info <perk>` | Anyone | Show what a perk does and what it needs |
| `/bobquest perk unlock <perk>` | Anyone | Spend a perk point |
| `/bobquest perk reset [player]` | Operators | Refund all of a player's perk points |

Built from the official NeoForge MDK (see `TEMPLATE_LICENSE.txt`).

## Perks

Each skill has a tree of 9 perks. You earn 1 perk point for every 10 levels in any skill. A perk needs its skill level and any one connected perk below it. Every capstone gives +25% XP in its skill. All combat and gathering perks work (Blades, Axes, Archery, Defense, Mining, Woodcutting, Farming, Fishing). Smithing, Enchanting, Alchemy and Cooking are still to come. The full list is in [docs/PERKS.md](docs/PERKS.md).
