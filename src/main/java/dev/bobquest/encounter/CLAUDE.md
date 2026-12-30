# Notes for `encounter/`

Guarded places: guards, a named leader and a sealed stash put into a structure, including other mods' structures, the first time a player comes near. The leader's death opens the stash and marks the place cleared for everyone; some time later it refills (see `refill/CLAUDE.md`).

- `Encounter`: one `data/<namespace>/encounter/<name>.json`. `Encounters` loads them (a plain reload listener, not a registry) and maps structure ids to encounters. Ids are only compared, so a structure from a missing mod never comes up and needs no condition.
- `EncounterService`: once a second, looks at structure references in the loaded chunks within 3 chunks of each player. A new place is set up when all its chunks are loaded and the world isn't peaceful. Also guard behaviour, clearing, and each player's share.
- `SpotFinder`: where things can stand. Walks in from 3 blocks outside the pieces like a player (steps, drops of 3, ladders, wooden doors), so results are always reachable; if nothing inside is, every spot with a floor and headroom. The stash takes the deepest roofed spot that doesn't cut others off (the walk is repeated with the stash in place), the leader stands beside it, guards spread out. A building of ours can name the stash's spot instead (`Blueprint.STASH`, read through `GeneratedBuildingPiece.stashSpot`), as the bandit camp does.
- `EncounterData` (overworld saved data): a `Site` per `Place`, `GUARDED`, `CLEARED` or `SKIPPED` (no room). Holds stash, leader UUID and each player's share (27 slots, new loot on the first opening after each clear, per player by the user's choice 2026-12-11).
- `StashBlock` (`bobquest:stash`): unbreakable, no item, no block entity. `locked` is only the look; `EncounterData` decides.

The leader's death posts `LeaderKilled` and then clears the place through `History.clear`; see `history/CLAUDE.md` for who gets credit. `EncounterData`'s `CLEARED` only says the stash is open; how often a place was cleared is in `ServerHistory`.

## JSON

`structures` (ids), `guards` (list of `type`, optional `weight`, `health` multiplier, `equipment` by slot), `min_guards`, `max_guards`, `leader` (same shape as a guard), `leader_names` (one picked), `loot` (loot tables from safe to dangerous, one per danger level), `uniques` (optional, the unique items likeliest here; see `gear/CLAUDE.md`), `artifact` (optional, one the leader may drop; see `artifact/CLAUDE.md`). Keep loot tables under `chests/` so they get coins. Helmets given here are unbreakable and never drop: they stop the undead burning by day.

## Numbers

Strength and loot go by the danger level at the stash (`Regions.danger`, 1 to 4; see `region/CLAUDE.md`). Per level above 1: one more guard, `HEALTH_PER_STEP` 35%, `DAMAGE_PER_STEP` 20% (applied in the damage event, so arrows count).

## Quirks

- Guards need the structure recorded in its chunk, so they appear in camps from world generation, not after `/place structure` or `/bobquest generate`. `/bobquest spawn` (`command/SpawnCommand`) does record it.
- The leader vanishing without dying (peaceful, zombie to drowned) sets `leader` to null and the next check puts it back. Any death counts as clearing, not only by a player.
- `canSeeSky` reads light, which is stale right after blocks are placed; roofs are checked with the heightmap.
- `EncounterTests.inTower` records the tower in every chunk it touches: tests land anywhere on the chunk grid. `DungeonTests` uses it too.
- `EncounterTests` guards our own watchtower through `Encounters.attach`, since other mods aren't in the test run. On 2026-12-11 the three encounters for other mods shipped then (camp, graveyard, lookout) were also tried once on the real Structory 1.3.14 and Towers 1.0.15 pieces with a throwaway test on flat ground; not seen in-game.
