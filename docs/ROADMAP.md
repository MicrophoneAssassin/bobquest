# Roadmap

A suggested order for building the [ideas](IDEAS.md), written 2026-12-13. It's a guide, not a promise: each step still gets agreed on before work starts. What's already built is in the [README](../README.md#status).

How the order was picked:

1. **Whatever other things depend on comes first**, so we don't have to undo work later. That includes mods that change the world, since their places and ores only appear in newly explored land.
2. **Easy things fill the gaps.** Nothing waits for them, so they have [their own list](#any-time).

## The steps

| Done | Step | What it gives us | Needs |
| :---: | --- | --- | --- |
| ⬜ | [1. Modpack and world](#1-modpack-and-world) | A settled set of mods and a world worth keeping | |
| ✅ | [2. Events and danger levels](#2-events-and-danger-levels) | Two small systems nearly everything else uses | |
| ⬜ | [3. Mobs and refilling dungeons](#3-mobs-and-refilling-dungeons) | More to fight, and reasons to go back | Steps 1 and 2 |
| ✅ | [4. Quests](#4-quests) | Jobs, bounties and rewards | Step 2; better after step 3 |
| ⬜ | [5. Townspeople](#5-townspeople) | Trainers, shopkeepers, quest givers, guards | Step 4 for quest givers |
| ⬜ | [6. The big ideas](#6-the-big-ideas) | Story quests, guilds, sieges, raids and more | Depends on the idea |

### 1. Modpack and world

The mods that change the world were locked on 2026-12-13, then opened again the same day for Terralith. There's no rush to start the long-term world.

- [ ] Start the whole modpack together, and work through the [testing checklist](TESTING.md) for gear, uniques and towns.
- [x] **Pick the structure mods.** No new ones for now (2026-12-13); see [On hold](#on-hold).
- [x] **Decide on roads between towns.** None for now (2026-12-13); see [On hold](#on-hold).
- [x] **Choose the mob mods**, since one of them adds places (2026-12-13): [Friends&Foes](https://modrinth.com/mod/friends-and-foes-forge), [Variants&Ventures](https://modrinth.com/mod/variants-and-ventures) and [Creeper Overhaul](https://modrinth.com/mod/creeper-overhaul). They're in the modpack, not tried in-game yet.
- [x] **Add the world mods** (2026-12-13): [Terralith](https://modrinth.com/mod/terralith), with harsh biomes kept out of the calmer regions by [Bounded Not Free](https://www.curseforge.com/minecraft/mc-mods/bounded-not-free), plus Farmer's Delight, Brewin' And Chewin' and Artifacts. Not seen in-game yet.
- [x] **Add wildlife and hired companions** (built 2026-12-13, not seen in-game yet): [Naturalist](https://modrinth.com/mod/naturalist), [Critters and Companions](https://modrinth.com/mod/critters-and-companions) and [Modern Companions](https://modrinth.com/mod/modern-companions). Companions come from Summon Gems in our own loot, and spare the party and town golems.
- [ ] Look at two or three test worlds; see the [testing checklist](TESTING.md#13-extra-new-landscapes-food-and-trinkets).
- [x] Add the handy mods (added 2026-12-13, not seen in-game yet): Jade, Comforts, Corpse, Enchantment Descriptions, Inventory Profiles Next and Sophisticated Backpacks.
- [ ] Add and fit in the gear mods: Lootr, Simply Swords and Immersive Armors. Artifacts' trinkets move into our own loot by danger level here too. Simply Swords puts its weapons in every chest by itself, so that needs turning off or fitting in; so do Modern Companions' legendary weapons.
- [ ] Start the long-term world, but only once the pack is tested.

### 2. Events and danger levels

How both should work was decided on 2026-12-13.

- [x] **Events and server history** (built 2026-12-13, not seen in-game yet). One shared signal for things like "place discovered", "place cleared", "leader killed" and "town leveled up". Quests, guilds and seasons will listen to it. The first use is announcing milestones that a party or the whole server reached together. No plaques for who cleared a place first: the server works together, it doesn't compete. A place can be cleared more than once, which refilling dungeons and quests need. A place counts as cleared when its leader dies, or when the first main chest of a big dungeon is opened. The milestones are listed in the [guide](guide/exploring.md#milestones).
- [x] **Danger levels** (built 2026-12-13, not seen in-game yet). Named regions, made from the world's seed, replace the old coin setting. A region's danger goes up with its distance from spawn, and some biomes and dimensions set their own; the numbers are in the [guide](guide/exploring.md#regions-and-danger). Coins, loot and the guards of guarded places read it, and quests can once they exist. Ordinary mobs don't get stronger yet; that's the balancing in step 3.
- [x] **Regions on the map** (built 2026-12-13, not seen in-game yet). JourneyMap shows each region's border, name and danger (as shading), also for land nobody has explored yet. Details are in the [guide](guide/exploring.md#regions-and-danger).

Still open: whether the first picks for the distances, and for which biomes and dimensions set their own danger, feel right.

### 3. Mobs and refilling dungeons

- [ ] Balance the mob mods chosen in step 1 against the danger levels. This waits until the modpack has been played, since it depends on how fights feel; step 5 doesn't need it.
- [x] Dungeons that refill (built 2026-12-13, not seen in-game yet). Seven in-game days after a clear (a setting), once nobody is there, the mobs and the normal stash or main chests come back. Players who don't have that place's unique yet get another roll for it, at half the chance; players who have it don't, so uniques can't be farmed.

### 4. Quests

Built ourselves (decided 2026-12-13), because quests have to know our places, coins, parties and towns. None of this needs characters to talk to.

- [x] Quest tracking, a journal tab and credit for the whole party (built 2026-12-13 for bounty jobs, not seen in-game yet).
- [x] A bounty board: a block that gives out jobs to kill mobs or hand in items (built 2026-12-13, not seen in-game yet). Each region has four jobs a day, the same for everyone, and more danger pays better. Boards are in taverns and can be crafted.
- [x] Radiant quests (built 2026-12-13, not seen in-game yet). Most regions have a fifth job each day: clear a guarded place or big dungeon within about 1000 blocks. Maps mark it, the whole party gets credit, and more danger pays better.

### 5. Townspeople

We have no characters of our own yet, so this is the largest new system. [Easy NPC: Core](https://modrinth.com/mod/easy-npc-core) will supply the characters' looks and dialogue (decided 2026-12-13). Our code sets them up from presets, and the mod's editing screens aren't used. Everything that matters (roles, home towns, shops, trainers, quests) is saved by Bobquest, so characters of our own can replace Easy NPC later. It's in the modpack from this step on.

Checked on 2026-12-13: Easy NPC: Core 7.22.2 is out for NeoForge 1.21.1, under the MIT license, and needs no other mods. Going by its source code, our mod can register its own dialogue actions and conditions with it, and looks and dialogue can come from preset files in our data.

The pieces, in order, each a chat of its own:

- [x] **One basic townsperson** (built 2026-12-13): an innkeeper who moves into claimed towns at level 2 and tells each player about the nearest place they haven't discovered. Easy NPC passed the trial: it spawns from our code, talks to two players at once, runs our code from a button and survives a restart.
- [ ] **Shopkeepers**, who sell and buy for coins.
- [ ] **Trainers**, who sell skill levels up to a cap.
- [ ] **Quest givers**, who hand out the jobs bounty boards have now.
- [ ] **Guards** for claimed towns.

Agreed on 2026-12-13:

- Townspeople live only in claimed towns at first, arriving as the town levels up, so they're a reward for building it. Generated towns can follow.
- They can't die, so nobody loses a shop to a zombie.

### 6. The big ideas

Things to do together come first (decided 2026-12-13), in any order once what they need is built.

| Idea | Needs |
| --- | --- |
| Server events: merchant caravans, town sieges, boss attacks | Danger levels, townspeople |
| Raids: dungeons for 4 to 8 players | Danger levels, mobs |
| World bosses | Danger levels, events |
| Guilds and factions | Quests, townspeople |
| Pets (*Bob's Best Friend*) | Danger levels. Still open: a mod such as Doggy Talents Next, or our own |

Held until those are built, and then only if we want more:

| Idea | Needs |
| --- | --- |
| Story quests | Quests, townspeople |
| Crime and guards | Townspeople |
| Curses with upsides | Quests (for the cure), guards |
| Followers | Townspeople, danger levels |
| Seasons | Events, and enough of the rest to fill a season |
| Space (*Bobs in Space*) | Danger levels that work in other dimensions |

## Any time

Nothing else waits for these.

**Our own code, first** (picked 2026-12-13)

- [x] Journal pins and notes (built 2026-12-13, not seen in-game yet)
- [ ] Skill books (suggested as a first task for new contributors, so check nobody has started)
- [ ] More wands: lightning, nature, blood, ender and evocation
- [ ] Learning by breaking down items

**Our own code, when someone feels like it**

- [ ] Accessory slots (*Top Gear*), worn on the Curios screen that's already there (picked 2026-12-14; see the [ideas page](IDEAS.md#single-features)). No hats: the Artifacts mod has them. Suggested order:
  - [ ] Worn lantern, which also sets up our first slot
  - [ ] Flask
  - [ ] Relic with a button (overlaps with Shouts below, so build them as one)
  - [ ] Guild badge (leave room for full guilds later)
  - [ ] Pocket companion

**Our own code, after the danger levels**

- [ ] Legendary resets (permanent bonuses change the balance)
- [ ] Lockpicking and sneaking (before crime and guards, if we want both)
- [ ] Player market stalls
- [ ] Shouts
- [ ] Steam trains (*Getting Railed*): a locomotive look, smoke and a whistle for Modern Minecarts' furnace minecart

**Mostly adding a mod**

These are in the modpack, but nobody has tried them in-game yet.

- [x] Furniture (*Livin' Large*): [Another Furniture](https://modrinth.com/mod/another-furniture) (added 2026-12-13)
- [x] Armor for looks (*Macaroni Time*): [Cosmetic Armor Reworked Forked](https://modrinth.com/mod/cosmetic-armor-reworked-forked) (added 2026-12-13)
- [x] Carts and horses (*Handy Horsies, and Carts Too!*): [AstikorCarts Redux](https://modrinth.com/mod/astikorcarts-redux), [Horseman](https://modrinth.com/mod/horseman) and [Callable Horses](https://modrinth.com/mod/callable-horses) (added 2026-12-13)
- [x] Ships that sail (*Maximum Piracy*): [Small Ships](https://modrinth.com/mod/small-ships) (added 2026-12-13)
- [x] Chained minecarts and faster rails (*Getting Railed*), from [Modern Minecarts](https://modrinth.com/mod/modern-minecarts) (added 2026-12-13)

## On hold

Not now, but not ruled out (decided 2026-12-13). The held big ideas are in [step 6](#6-the-big-ideas).

The first three change the world, so if we add them later their places will only appear in newly explored land.

- **More structure mods:** Tidal Towns, When Dungeons Arise and Moog's Voyager Structures. Their places would also need adding to our lists.
- **Roads between towns:** hard to build.
- **[Illager Invasion](https://modrinth.com/mod/illager-invasion):** the first choice if we want more enemies later. It adds about a dozen illagers, among them spellcasters and a necromancer, and five kinds of places. It also makes village raids harder, so it should wait for the danger levels.
- **More furniture:** Handcrafted or Macaw's Furniture, if builders want more for taverns and the castle than Another Furniture has.

## Not planned

- **L_Ender's Cataclysm, Mowzie's Mobs and Born in Chaos:** we wanted mobs that look vanilla and aren't too hard, so the three in [step 1](#1-modpack-and-world) were picked instead (2026-12-13).
- **Create** (not for now), and Steam 'n' Rails, which needs it: great trains, but too complex and heavy for this pack. Modern Minecarts was picked instead (2026-12-13).
- **Card and casino games** (*Bobbywarez*: Charta, Charta: Casino and Jackpot): skipped for now, to keep the pack about adventure and travel (2026-12-13).
- **Ars Nouveau:** a second spell system, while our magic skills are built around Iron's Spells.
- **Apotheosis:** its random loot bonuses overlap with our own found gear.
