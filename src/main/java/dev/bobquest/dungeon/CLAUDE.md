# Notes for `dungeon/`

The quick way out of YUNG's Better Dungeons (optional mod): where each player walks in is remembered, opening a main chest offers them and party members inside the same dungeon a trip back there, and each player takes it when they like with the chat link or `/bobquest leave` (`command/LeaveCommand`).

- `DungeonWarp`: the `DUNGEONS` map (structure id to the loot tables of the chests that count and the uniques likeliest there), the once-a-second check, the chest events and the trip. Ids missing from the registry are skipped, so without the mod nothing runs. Small dungeons are left out (user's choice, 2026-12-11).
- `DungeonData` (overworld saved data): a `Site` per `Place` with each player's way in, who has been offered the trip, and chests already opened, with their loot table (a chest forgets it once opened, and later players opening it still count), who has had their roll for a unique, and the spawners players broke.

## Rules

- The first main chest a player opens in a dungeon also gives their one roll for a unique (`gear/UniqueDrops.rollInDungeon`). Once per player until the dungeon refills (see `refill/CLAUDE.md`), also after a new visit: in the Catacombs every chest counts. Party members who don't open one get no roll.
- The way in is the last safe spot just outside (under 10 seconds ago, within 16 blocks), or else the first safe spot inside. Someone falling or swimming in gets one when they first stand somewhere.
- "Inside" for the way in means inside a piece; for the offer and the trip it means inside the structure's whole bounds, so gaps between rooms don't matter.
- 30 seconds outside the bounds makes the next time in a new visit: new way in, and the trip must be earned again. Logging out doesn't reset anything.
- The landing spot is checked again at the trip and moved up to 6 blocks if it isn't safe any more.
- A chest counts only when it opens (click and `PlayerContainerEvent.Open` in the same tick). Breaking it doesn't count.

- The first main chest anyone opens in a dungeon is also the server's one search for the Gravekeeper's Lantern there (`artifact/ArtifactHunt`). Carrying it doesn't block the trip to the entrance, only fast travel.
- The first main chest with its loot still in it clears the dungeon (`History.clear`), once until the dungeon refills; see `history/CLAUDE.md`.

## YUNG's main chests (read from the files on its `1.21` branch, 2026-12-11; not played)

- Zombie dungeon: `special`, two chests in one special room; at most one per dungeon, and not guaranteed.
- Spider cave: `egg_room`, in 60% of egg rooms (a spawner in the rest).
- Catacombs (`skeleton_dungeon`): `middle` is in 2 of 9 campfire props, so most have none. The user chose to let every chest (`common` too) count there.

`DungeonTests` uses `EncounterTests.inTower`, with our watchtower as the dungeon.
