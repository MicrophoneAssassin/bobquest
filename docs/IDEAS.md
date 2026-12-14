# Ideas

Things Bobquest could add one day. Nothing here is planned or promised; what's built and what's next is in the [README](../README.md#status). A suggested order for building them is in the [roadmap](ROADMAP.md).

Difficulty is a quick guess at the work to build a first version:

- **Easy:** mostly builds on systems the mod already has.
- **Medium:** a new system of its own.
- **Hard:** several new systems, or a lot of custom art, models or writing.
- **Very hard:** close to a mod in its own right.

## Expansions

Big themed updates, each of which could be built in smaller pieces.

Difficulty here is for building it ourselves. Done: ✅ built (it may still need testing), 🚧 partly built, ⬜ not started.

| Done | Name | Idea | Difficulty | Why |
| :---: | --- | --- | --- | --- |
| 🚧 | **Bobquest: Might and Magic. Demons and Wizards. Fire and Ice.** | Mobs, magic, elements | Hard | Spells and elemental damage are medium; new mobs each need a model, animations and AI |
| ⬜ | **Bobquest: Maximum Piracy** | Boat and water structures | Medium | Structures can reuse the world generation tools, but those only build on dry land today. Large ships that sail would make it very hard |
| ⬜ | **Bobquest: Bobs in Space** | Steampunk space adventure | Very hard | New dimensions, a way to travel there, low gravity, and a full set of blocks, mobs and art |
| ⬜ | **Bobquest: Bob's Best Friend** | Pet expansion | Medium | Leveling and perks for vanilla pets are manageable; new kinds of pet need models and AI |
| ⬜ | **Bobquest: Bobbywarez** | Mini games | Medium | Each game is its own small project, so it can grow one at a time |
| ⬜ | **Bobquest: Handy Horsies, and Carts Too!** | Animal expansion | Medium to hard | Horse upgrades are the easy part; carts that are pulled smoothly in multiplayer are the hard part |
| ✅ | **Bobquest: Top Gear** | Gear system, loot, uniques | Medium | Builds on the Smithing quality tiers and chest loot; most of the work is balance and item art |
| ⬜ | **Bobquest: Macaroni Time** | Cosmetics, hats | Easy to medium | Simple code; each hat needs a model and texture |
| ⬜ | **Bobquest: Lads on the Town** | Villager expansion for the town system | Medium to hard | Claimable towns are there to build on; villagers with jobs and routines need new AI |
| 🚧 | **Bobquest: Re-questing Bobs** | Quest system | Medium to hard | Bounty boards with daily jobs and a journal tab are built; hand-written quests add a lot of writing |
| ⬜ | **Bobquest: Getting Railed** | Minecarts and trains | Medium to hard | Faster carts, better rails and stations are medium; coupled trains that stay together smoothly in multiplayer are the hard part |
| ✅ | **Bobquest: Over Der** | More world structures | Easy to medium | The world generation tools are already there, so places can be added one at a time; the work is designing each one |
| ⬜ | **Bobquest: Livin' Large** | Furniture | Medium | Simple blocks, but each piece needs a model and texture; seats and storage need a little code |

### Progress

The expansions that have been started, as of 2026-12-13.

| Expansion | Built | Still to build | Still to try in-game |
| --- | --- | --- | --- |
| 🚧 **Might and Magic** | Spells (from Iron's Spells 'n Spellbooks), the Sorcery and Mending skills, the steps from spellbook to wand to staff | Mobs of our own; the enemy wizards and bosses come from Iron's Spells | Wands and staffs |
| ✅ **Top Gear** | Found gear with qualities and bonuses, twelve uniques, six artifacts with castle statues | Nothing | All of it |
| ✅ **Over Der** | Homesteads, hamlets, wayside shrines, bandit camps and the starter tavern, plus support for five structure mods and the places in Friends&Foes | Nothing | Bandit camps, and the places from Dungeons and Taverns and Towns and Towers |

Lads on the Town has its groundwork, claimable towns, but nothing for the villagers themselves yet.

### Using other mods instead

The same expansions, covered by other people's mods. "In our modpack" lists mods in the [modpack](INSTALL.md#the-easy-way-the-modpack) that already cover some of the idea; what Bobquest itself does is in the [guide](../README.md#guide). "Mods that could cover it" lists mods that aren't in the pack. Each had a NeoForge 1.21.1 version on Modrinth on 2026-12-13, but none has been tried with Bobquest in-game, and some need library mods too.

Integration is a quick guess at the work to make those mods feel like part of Bobquest:

- **Easy:** add them to the pack, with little or no code.
- **Medium:** some code or a lot of balancing, so they fit our skills, coins, towns and loot.
- **Hard:** they overlap or clash with systems we already have.

| Expansion | In our modpack | Mods that could cover it | Integration |
| --- | --- | --- | --- |
| **Might and Magic** | Iron's Spells 'n Spellbooks (spells in several elements, enemy wizards, bosses), Friends&Foes (mob vote mobs), Variants&Ventures (biome zombies and skeletons), Creeper Overhaul (biome creepers) | [Illager Invasion](https://modrinth.com/mod/illager-invasion) (a dozen illagers with their own places; [on hold](ROADMAP.md#on-hold), first choice for later), [L_Ender's Cataclysm](https://modrinth.com/mod/l_enders-cataclysm) (bosses), [Mowzie's Mobs](https://modrinth.com/mod/mowzies-mobs) (mobs and bosses), [Born in Chaos](https://modrinth.com/mod/borninchaos) (mobs), [Ars Nouveau](https://modrinth.com/mod/ars-nouveau) (a second spell system) | Medium. New mobs and bosses need balancing against our skills and gear. Ars Nouveau would be hard: our magic skills are built around Iron's Spells |
| **Maximum Piracy** | [Small Ships](https://modrinth.com/mod/small-ships) (ships that sail, with cannons). Some structures: Towns and Towers (villager and pillager ships, wrecks), Dungeons and Taverns (ocean ruins), Structory (moored boats), Structory: Towers (lighthouses), Iron's Spells 'n Spellbooks (an icebound ship) | [Tidal Towns](https://modrinth.com/mod/tidal-towns) (floating ocean villages), [Upgrade Aquatic](https://modrinth.com/mod/upgrade-aquatic) (sea life) | Easy. Ships work by themselves; ocean villages need adding to our lists of places. Tidal Towns is [on hold](ROADMAP.md#on-hold) |
| **Bobs in Space** | None | [Ad Astra](https://modrinth.com/mod/ad-astra) (rockets and planets), [Stellaris](https://modrinth.com/mod/stellaris) (rockets and planets), [Create: Northstar - Redux](https://modrinth.com/mod/northstar-redux) (build your own rocket; beta, needs Create), [Immersive Aircraft](https://modrinth.com/mod/immersive-aircraft) (airships and biplanes, no space) | Medium. The mods work by themselves; the work is giving planets a place in our skills, loot and travel |
| **Bob's Best Friend** | None | [Doggy Talents Next](https://modrinth.com/mod/doggy-talents-next) (dogs that level up and learn talents), [Critters and Companions](https://modrinth.com/mod/critters-and-companions) (new animals, some tameable), [Dragon Mounts Remastered](https://modrinth.com/mod/dmr) (pet dragons) | Easy to medium. Pets work by themselves; tying them to our skills and parties needs some code |
| **Bobbywarez** | None | [Charta](https://modrinth.com/mod/charta) (card games), [Charta: Casino](https://modrinth.com/mod/charta-casino) (adds blackjack and poker to Charta), [Jackpot](https://modrinth.com/mod/jackpot) (casino games; beta) | Easy. Games work by themselves; betting with our coins would need a little code. [Skipped for now](ROADMAP.md#not-planned) |
| **Handy Horsies, and Carts Too!** | [AstikorCarts Redux](https://modrinth.com/mod/astikorcarts-redux) (horse-drawn carts and plows), [Horseman](https://modrinth.com/mod/horseman) (smoother riding, horses that swim, a horn that calls your horse), [Callable Horses](https://modrinth.com/mod/callable-horses) (call your horse with a key) | [Naturalist](https://modrinth.com/mod/naturalist) (wild animals) | Easy. Carts and horses work by themselves |
| **Top Gear** | Iron's Spells 'n Spellbooks (mage armor, staves, rings and amulets), worn in slots from Curios | [Artifacts](https://modrinth.com/mod/artifacts) (special items found by exploring), [Simply Swords](https://modrinth.com/mod/simply-swords) (weapons), [Immersive Armors](https://modrinth.com/mod/immersive-armors) (armor sets), [Apotheosis](https://modrinth.com/mod/apotheosis) (random loot bonuses; overlaps most with Bobquest's own) | Medium. Adding items to our chests is easy; balancing them against our qualities and uniques is the work |
| **Macaroni Time** | [Cosmetic Armor Reworked Forked](https://modrinth.com/mod/cosmetic-armor-reworked-forked) (show one armor set while wearing another). Curios can supply a hat slot | [Simple Hats](https://modrinth.com/mod/simple-hats) (almost 300 hats), [Figura](https://modrinth.com/mod/figura) (custom player models) | Easy. Hats work by themselves, and could go in our chests as loot |
| **Lads on the Town** | None | [MCA Reborn](https://modrinth.com/mod/minecraft-comes-alive-reborn) (villagers you can talk to, befriend and marry), [Guard Villagers](https://modrinth.com/mod/guard-villagers) (town guards), [Villager Recruits](https://modrinth.com/mod/villager-recruits) (villager armies), [Easy NPC](https://modrinth.com/mod/easy-npc) (characters with dialogue; [picked](ROADMAP.md#5-townspeople) for the first version) | Medium to hard. Their villagers and guards know nothing about our claimed towns, levels and protection |
| **Re-questing Bobs** | None | [Questlog](https://modrinth.com/mod/questlog) (quests written as JSON files), [Odyssey Quests](https://modrinth.com/mod/odyssey-quests) (quest trees; beta), [Bountiful](https://modrinth.com/mod/bountiful) (bounty boards; beta), [Easy NPC](https://modrinth.com/mod/easy-npc) (quest givers with dialogue) | Medium. Quests rewarding our coins and XP, or asking for our places, need some code; the quests still need writing. We're [building our own](ROADMAP.md#4-quests) instead |
| **Getting Railed** | Modern Minecarts (chained minecarts, better furnace minecarts, faster rails) | [Railcraft Reborn](https://modrinth.com/mod/railcraft-reborn) (steam locomotives and signals, but also a lot of industry), [Create](https://modrinth.com/mod/create) (trains, and much more), [Steam 'n' Rails Neoforge](https://modrinth.com/mod/create-steam-n-rails-1.21.1) (more for Create's trains; unofficial port, beta), [Little Logistics](https://modrinth.com/mod/little-logistics) (locomotives and tugboats; beta), [Improvement Minecarts!](https://modrinth.com/mod/improvement-minecarts) (faster, coupled minecarts; beta) | Easy with Modern Minecarts; making its furnace minecart look like a steam locomotive is extra work of our own, mostly art. Create was ruled out (see the [note on Create's trains](#note-on-creates-trains)) |
| **Over Der** | YUNG's Better Dungeons, Structory, Structory: Towers, Dungeons and Taverns, Towns and Towers (villages and outposts), Iron's Spells 'n Spellbooks (towers, forts, catacombs) | [Moog's Voyager Structures](https://modrinth.com/mod/moogs-voyager-structures) (130+ small structures), [When Dungeons Arise](https://modrinth.com/mod/when-dungeons-arise) (huge dungeons) | Easy. Add their places to our lists and give them names, as we did for Dungeons and Taverns. Both are [on hold](ROADMAP.md#on-hold) |
| **Livin' Large** | [Another Furniture](https://modrinth.com/mod/another-furniture) (vanilla style) | [Handcrafted](https://modrinth.com/mod/handcrafted) (250+ pieces) and [Macaw's Furniture](https://modrinth.com/mod/macaws-furniture) (lots of cabinets, chairs and tables), both [on hold](ROADMAP.md#on-hold), [Supplementaries](https://modrinth.com/mod/supplementaries) (decorations and useful blocks) | Easy. Furniture works by itself |

## Single features

The original brainstorm list. "Fits with" is an expansion above that could include it.

| Idea | What it adds | Difficulty | Fits with |
| --- | --- | --- | --- |
| Shared server history | Announcements of milestones a party or the whole server reached together. Built | Easy | |
| Skill books and trainers | Books in dungeons grant a level; NPC trainers sell levels up to a cap | Easy | Lads on the Town |
| Legendary resets | Reset a maxed skill for a permanent bonus or cosmetic | Easy | Macaroni Time |
| Regions with danger levels | Named regions that get more dangerous further from spawn, shown on the map. Built | Easy | |
| Accessory slots | Our own things to wear on the Curios screen: the five below. Iron's Spells already has rings and amulets, and the Artifacts mod has hats, gloves, shoes and belts | Easy to medium | Top Gear |
| Worn lantern | Lights your way with both hands free. Better ones do more: a soul lantern keeps weak mobs back, another glows near hidden chests | Medium (the light has to move with you) | Top Gear |
| Guild badge | Join hunters, miners, scholars or merchants and wear their badge, which ranks up as you do bounty jobs. A first step to guilds and factions | Medium | Re-questing Bobs |
| Flask | Holds one of your own potions for several sips, and refills at a tavern or cooking pot | Easy to medium | Top Gear |
| Relic with a button | One active power on a key with a long cooldown: a dash, a shout that knocks mobs back, a quick heal | Medium | Top Gear, Might and Magic |
| Pocket companion | A tiny creature on your shoulder: a moth that glows, a magpie that picks up coins, a mole that finds ore | Medium to hard (models and animation) | Macaroni Time |
| Journal pins and notes | Two more journal tabs: your own map pins, and notes. Built | Easy | |
| Learning by breaking down items | Take apart enchanted gear to learn its enchantment | Easy to medium | Top Gear |
| Artifacts for everyone | Six artifacts the whole server searches for and brings to the castle, each raising a statue that helps everyone. All six are built | Medium | Top Gear |
| Server events | Boss attacks on towns, sieges, a wandering merchant caravan | Medium | Lads on the Town |
| Player shops and bounties | Market stalls; bounties on mobs and items (built) or (opt-in) players | Medium | Lads on the Town |
| Curses with upsides | A rare transformation that is stronger at night, shunned by guards, curable by quest | Medium | Might and Magic |
| Dungeons that refill | Mobs and loot come back some time after a clear, with another, smaller chance at a unique you missed (built) | Medium | Top Gear |
| Crime and guards | Per-town bounties for stealing or attacking; pay, serve time or flee | Medium | Lads on the Town |
| Seasons | New regions or artifacts every few months; characters carry over | Medium | |
| Guilds and factions | Join a guild, rise through ranks, unlock its perks | Medium | Re-questing Bobs |
| Radiant quests | Generated jobs that send players to structures already in the world (built, as bounty jobs) | Medium | Re-questing Bobs |
| Shouts or spells | Cooldown abilities found at hidden shrines | Medium | Might and Magic |
| More wands | Other elements (lightning, nature, blood, ender, evocation), and rare wands as uniques; fire, ice and healing (holy) wands are built | Easy | Might and Magic |
| Lockpicking and sneaking | Locked chests and a sneak skill that affects mob detection | Medium | |
| Raids | Large dungeons built for 4 to 8 players, with coordination mechanics | Medium to hard | |
| Roads between towns | Paths that generate between towns ([on hold](ROADMAP.md#on-hold)) | Hard | Handy Horsies |
| Talking NPCs | Dialogue, shopkeepers, quest givers, daily schedules | Hard | Lads on the Town, Re-questing Bobs |
| Story quests | Hand-written multi-step quests | Hard (mostly writing) | Re-questing Bobs |
| Followers | Companions that fight, follow and carry items | Hard | Bob's Best Friend |
| World bosses | A large flying boss with a custom model | Hard (art) | Might and Magic |

---

#### Note on Create's trains

[Create](https://modrinth.com/mod/create) with [Steam 'n' Rails](https://modrinth.com/mod/create-steam-n-rails-1.21.1) has the steam trains we like best: large ones you build yourself and can walk around in. We left them out on 2026-12-13 because the two mods together would make Bobquest too complex and the modpack too heavy. [Modern Minecarts](https://modrinth.com/mod/modern-minecarts) is the pick instead, though its trains are only minecart-sized.
