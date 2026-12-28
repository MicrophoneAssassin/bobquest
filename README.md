![Bobquest: a Minecraft RPG mod](docs/banner.webp)

# Bobquest

A NeoForge mod for Minecraft 1.21.1 that adds RPG progression to vanilla: skills that level by doing, perk trees, generated towns and dungeons, and exploration features. It's built for a private server of 4 to 8 players.

Design plan: https://claude.ai/artifact/EJcJthC91JSrahH1BfvGC3

**Want to play?** The [install guide](docs/INSTALL.md) has step-by-step instructions and links to every mod file. New to the mod? The [quickstart](docs/QUICKSTART.md) lists the keybinds and what to do first. Helping test? Use the [testing checklist](docs/TESTING.md).

## Gallery

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/castle-ruin.jpg" width="400" alt="The ruin"><br>The ruin</td>
    <td align="center"><img src="docs/screenshots/castle-restored.jpg" width="400" alt="Every wing restored"><br>Every wing restored</td>
  </tr>
</table>

[See places to find, skills and perks in the gallery](GALLERY.md)

## Guide

How everything in Bobquest works:

- [Skills and perks](docs/guide/skills.md): the 14 skills, perks, alchemy and cooking
- [Magic](docs/guide/magic.md): spells, and the steps from spellbook to wand to staff
- [Parties and shrines](docs/guide/parties.md): parties, roles, pings and shrine blessings
- [Towns and coins](docs/guide/towns.md): claiming and upgrading towns, the innkeeper, sorting chests, coins
- [Exploring](docs/guide/exploring.md): discovery, regions and danger, the journal, maps and fast travel, generated places, bounty boards
- [The castle](docs/guide/castle.md): restoring the castle, and its artifacts
- [Fights and loot](docs/guide/loot.md): guarded places, found gear, unique items, places that refill, leaving a dungeon
- [Commands](docs/guide/commands.md): every `/bobquest` command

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

## Status

Phases 1 to 3 are done; the latest release is 0.1.7. Phase 1 (the core framework) was playtested in co-op: the first 12 skills with XP and all their perks, the skills screen (K) and perk commands, ingredient alchemy, the cooking pot and meal buffs, coins and the coin exchange, discovery popups, the structure pipeline (biome palettes, weathering, chest loot), generated buildings (`/bobquest generate`) and towns (`/bobquest town`), and the starter tavern with two starter packs. Phase 2 added parties with a party screen (O), picked roles with buffs and shared kill XP (0.0.4), then shrine blessings, a Sort button on chests and operator testing commands (0.0.5); parties were playtested in co-op. Phase 3 replaces buying a house with claimable towns: a charter, protection from mobs, five levels of projects, a town chest, golems and nicknames (0.0.6, not yet playtested), and adds the journal (J) with map markers and free fast travel between waystones, the tavern and level 3 towns (0.0.6; the journal and waystones were playtested and work). Phase 4: the ruined castle, its protection, the steward's table and the Gatehouse (0.0.7), then the Great Hall, Chapel, Library, Forge and Treasury (0.0.8, seen in-game). Phase 5 (in progress): guarded places, bandit camps, the trip back to a dungeon's entrance, and support for YUNG's Better Dungeons and Structory (0.0.10, not yet seen in-game). Then the shared party everyone joins at login, the role prompt and the party compass (0.1.0, seen in-game only with stand-in players). Phase 6 (in progress) is gear: found gear with qualities and bonuses and twelve unique items, six of them armor, are built (0.1.1, not yet seen in-game). Optional support for Dungeons and Taverns and Towns and Towers and extra loot by kind of place are also built, not yet tried with the mods installed. Magic comes from Iron's Spells 'n Spellbooks, with a starting Mage's Pack and the Sorcery and Mending skills, also in 0.1.1, and so are party pings (Z); both were playtested and work well. Version 0.1.2 adds the steps from spellbook to wand to staff, with three wands, and six artifacts the whole server finds and carries home to the castle; neither has been seen in-game yet. Version 0.1.3 adds named regions with danger levels, which JourneyMap shows, a history of cleared places with milestones, and pins and notes in the journal. Its modpack also brings new mobs, minecart trains, horses, carts, ships, furniture and cosmetic armor from other mods. Version 0.1.4 adds commands for testers, and shows a region's name once the loading screen is gone. Its modpack brings Terralith's landscapes with harsh biomes kept away from spawn, more food and drinks, trinkets, wildlife and companions to hire. None of what 0.1.3 and 0.1.4 added has been seen in-game yet. Version 0.1.5 adds bounty boards with daily jobs, including jobs to clear a place nearby, and cleared guarded places and big dungeons that refill after a while; it also makes testing with two or more players easier. None of it has been seen in-game yet. Version 0.1.6 adds the first townsperson, an innkeeper who moves into claimed towns at level 2 (with Easy NPC: Core; seen once in a test game). Its modpack brings backpacks, sleeping bags, corpses that keep your items, inventory sorting and other handy mods, not seen in-game yet. 306 automated GameTests pass.

Still to try: the innkeeper, the handy mods, bounty boards, refilled places, the new landscapes, wildlife and companions, journal pins and notes, regions and danger levels (also on the map), milestones, artifacts, wands and staffs, towns, found gear and uniques, the guarded places, bandit camps and dungeon trips, and the whole modpack together. Everything else we might add one day is in [docs/IDEAS.md](docs/IDEAS.md), and a suggested order for it is in [docs/ROADMAP.md](docs/ROADMAP.md).
