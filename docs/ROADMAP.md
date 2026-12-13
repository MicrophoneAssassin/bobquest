# Roadmap

A suggested order for building the [ideas](IDEAS.md), written 2026-12-13. It's a guide, not a promise: each step still gets agreed on before work starts. What's already built is in the [README](../README.md#status).

How the order was picked:

1. **Whatever other things depend on comes first**, so we don't have to undo work later. That includes mods that change the world, since their places and ores only appear in newly explored land.
2. **Easy things fill the gaps.** Nothing waits for them, so they have [their own list](#any-time).

## The steps

| Done | Step | What it gives us | Needs |
| :---: | --- | --- | --- |
| ⬜ | [1. Modpack and world](#1-modpack-and-world) | A settled set of mods and a world worth keeping | |
| ⬜ | [2. Events and danger levels](#2-events-and-danger-levels) | Two small systems nearly everything else uses | |
| ⬜ | [3. Mobs and refilling dungeons](#3-mobs-and-refilling-dungeons) | More to fight, and reasons to go back | Steps 1 and 2 |
| ⬜ | [4. Quests](#4-quests) | Jobs, bounties and rewards | Step 2; better after step 3 |
| ⬜ | [5. Townspeople](#5-townspeople) | Trainers, shopkeepers, quest givers, guards | Step 4 for quest givers |
| ⬜ | [6. The big ideas](#6-the-big-ideas) | Story quests, guilds, sieges, raids and more | Depends on the idea |

### 1. Modpack and world

- [ ] Start the whole modpack together, and work through the [testing checklist](TESTING.md) for gear, uniques and towns.
- [x] **Pick the structure mods.** No new ones for now (2026-12-13); see [On hold](#on-hold).
- [x] **Decide on roads between towns.** None for now (2026-12-13); see [On hold](#on-hold).
- [x] **Choose the mob mods**, since one of them adds places (2026-12-13): [Friends&Foes](https://modrinth.com/mod/friends-and-foes-forge), [Variants&Ventures](https://modrinth.com/mod/variants-and-ventures) and [Creeper Overhaul](https://modrinth.com/mod/creeper-overhaul). They're in the modpack, not tried in-game yet.
- [ ] Start the long-term world once the pack is tested.

### 2. Events and danger levels

- [ ] **Events and server history.** One shared signal for things like "place discovered", "place cleared", "leader killed" and "town leveled up". Quests, guilds and seasons will listen to it. The first use is name plaques for first clears and server-wide announcements. A place must be able to be cleared more than once, or refilling dungeons won't fit later.
- [ ] **Danger levels.** Coins and guarded places already scale with distance from spawn, using a coin setting. Replace that with one danger rating per region and dimension, which mobs, loot and quests all read.

### 3. Mobs and refilling dungeons

- [ ] Balance the mob mods chosen in step 1 against the danger levels.
- [ ] Dungeons that refill. Decide what can be earned again: today each player gets one stash and one roll for a unique per place.

### 4. Quests

Built ourselves, because quests have to know our places, coins, parties and towns. None of this needs characters to talk to.

- [ ] Quest tracking, a journal tab and credit for the whole party.
- [ ] A bounty board, for mobs and items.
- [ ] Radiant quests: generated jobs that send players to places already in the world.

### 5. Townspeople

We have no characters of our own yet, so this is the largest new system. Try Easy NPC, MCA Reborn and Guard Villagers first, to see whether one could be the base.

- [ ] One basic townsperson with a job, some dialogue and a home town.
- [ ] Trainers and shopkeepers.
- [ ] Quest givers.
- [ ] Guards.

### 6. The big ideas

In any order, once what they need is built.

| Idea | Needs |
| --- | --- |
| Story quests | Quests, townspeople |
| Guilds and factions | Quests, townspeople |
| Crime and guards | Townspeople |
| Curses with upsides | Quests (for the cure), guards |
| Server events: sieges, boss attacks, a merchant caravan | Danger levels, townspeople |
| Followers | Townspeople, danger levels |
| Pets (*Bob's Best Friend*) | Danger levels; after followers if we build our own |
| Raids | Danger levels, mobs |
| World bosses | Danger levels, events |
| Space (*Bobs in Space*) | Danger levels that work in other dimensions |
| Seasons | Events, and enough of the rest to fill a season |

## Any time

Nothing else waits for these.

**Our own code**

- [ ] Journal pins and notes
- [ ] More wands
- [ ] Skill books (suggested as a first task for new contributors, so check nobody has started)
- [ ] Learning by breaking down items
- [ ] Player market stalls
- [ ] Shouts
- [ ] Lockpicking and sneaking (before crime and guards, if we want both)
- [ ] Legendary resets (after danger levels, since permanent bonuses change the balance)
- [ ] Steam trains (*Getting Railed*): a locomotive look, smoke and a whistle for Modern Minecarts' furnace minecart

**Mostly adding a mod**

- [ ] Furniture (*Livin' Large*)
- [ ] Hats (*Macaroni Time*)
- [ ] Card games (*Bobbywarez*)
- [ ] Carts and horses (*Handy Horsies, and Carts Too!*)
- [ ] Ships that sail (*Maximum Piracy*)
- [x] Chained minecarts and faster rails (*Getting Railed*), from [Modern Minecarts](https://modrinth.com/mod/modern-minecarts) (added 2026-12-13, not tried in-game yet)

## On hold

Not now, but not ruled out (decided 2026-12-13). All of these change the world, so if we add them later their places will only appear in newly explored land.

- **More structure mods:** Tidal Towns, When Dungeons Arise and Moog's Voyager Structures. Their places would also need adding to our lists.
- **Roads between towns:** hard to build.
- **[Illager Invasion](https://modrinth.com/mod/illager-invasion):** the first choice if we want more enemies later. It adds about a dozen illagers, among them spellcasters and a necromancer, and five kinds of places. It also makes village raids harder, so it should wait for the danger levels.

## Not planned

- **L_Ender's Cataclysm, Mowzie's Mobs and Born in Chaos:** we wanted mobs that look vanilla and aren't too hard, so the three in [step 1](#1-modpack-and-world) were picked instead (2026-12-13).
- **Create** (not for now), and Steam 'n' Rails, which needs it: great trains, but too complex and heavy for this pack. Modern Minecarts was picked instead (2026-12-13).
- **Ars Nouveau:** a second spell system, while our magic skills are built around Iron's Spells.
- **Apotheosis:** its random loot bonuses overlap with our own found gear.
