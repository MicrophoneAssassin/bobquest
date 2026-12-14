# Notes for `refill/`

Cleared places come back: `refillDays` (config, 7 game days of server time, the user's choice 2026-12-13; 0 is never) after the clear, once nobody is in them.

- `Refills`: what every kind of place shares. `due` is the timer (`ServerHistory.Clears.last`), `blocked` says what holds a refill back, `addLoot` puts new loot in a container without touching what's in it (what doesn't fit goes to the player). If Lootr joins the modpack, start here.
- `Tries`: one place's turns at loot and at its unique. Every player has one turn per round. The first rolls for a unique at the full chance, later ones at half (`LATER_CHANCE`), and nobody who found one at this place rolls there again. Someone who skipped a round still has their full first chance. Kept and saved by `EncounterData.Site` and `DungeonData.Site`.
- Guarded places: `EncounterService.refill`, from the once-a-second check, so when a player comes near and the place is loaded. The stash keeps its spot; the leader gets a new name, and guards nobody killed count toward the new ones.
- Big dungeons: `DungeonWarp.refill`, every 30 seconds for all of them, loaded or not. Opened main chests are only marked (`fresh`) and get their loot when someone opens them. Chests and spawners players broke are put back when their chunk is loaded (`pending`), unless something else stands there.
- `/bobquest refill` (operators) skips the wait.

## Rules

- A refill waits while a player is inside or within 16 blocks, in a claimed town, and while the bed or spawn point of someone online is inside. An offline player's home isn't noticed.
- Artifacts aren't searched for again: `ArtifactHunt` counts each place once.
- Leftovers in a stash are sealed in with it until the leader is dead again.
- Torches players left around a spawner stay, and keep it quiet. Spawners lost to an explosion don't come back.
- Not remembered from before this: who already found a unique where, so in older worlds they get one more roll at half the chance. Chests opened back then get the dungeon's usual loot table.
