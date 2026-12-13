# Notes for `history/`

The shared signal for things that happened, and what the server remembers of them.

- `BobquestEvent`: the events, posted on `NeoForge.EVENT_BUS` on the server after the thing has happened and been saved. All carry `server`, `dimension` and `players` (who gets credit). Listen to a kind, never to the abstract class. A new system that cares about places, leaders or towns listens here instead of adding a call to `Discovery`, `EncounterService`, `DungeonWarp` or `TownService`.
- `ServerHistory` (overworld saved data): each `Place`'s clears, every place anyone has discovered, clears per party, and the milestones reached.
- `History`: `clear` and `ready`, the milestone listeners, and `catchUp` for worlds from before this.
- `Milestone`: the list. Ids are saved and are also the lang keys (`bobquest.milestone.<id>`).

## Events

| Event | Posted by | Credit |
| --- | --- | --- |
| `PlaceDiscovered` | `Discovery.discover` | Only the discoverer; party members discover for themselves |
| `LeaderKilled` | `EncounterService.onDeath` | The killer and party members within 64 blocks of the stash; if no player killed them, the nearest player stands in for the killer |
| `PlaceCleared` | `History.clear` | The same, or for dungeons whoever opened the chest and party members inside its bounds |
| `TownLeveledUp` | `TownService.levelUp` | Whoever made the last delivery and party members in the town; nobody for `/bobquest townupgrade`. `/bobquest townlevel` posts nothing |

`PartyService.credited` makes these lists: the player who did it is always first, and a party member who just died there still counts. Strangers get no credit.

## Cleared

A place is cleared when its main challenge is beaten: the leader of a guarded place dies, or the first unopened main chest of a dungeon (`DungeonWarp.DUNGEONS`) is opened. It then lies cleared, and nothing clears it again until `History.ready(server, place)` starts a new round. So a catacomb's many chests are one clear, and whoever opens a later chest isn't credited. A chest somebody already emptied never clears a dungeon.

Refilling (not built) has to call `ready` when it brings a dungeon's chests back. For a guarded place `EncounterService.setUp` already calls it. Clears don't touch anyone's stash share or roll for a unique; those stay in `EncounterData` and `DungeonData`. `Clears.last` (overworld game time) is there for the refill timer. For clears from before the history it's the moment the world was first opened with it.

## Milestones

Reached once, saved with the day, then announced to everyone in chat. Party milestones count clears with at least two members of one party, per party id, so a disbanded party's count is gone for good. What an older world had done already is saved quietly with day 0: clears and town levels at server start, discoveries when each player logs in.

`HistoryTests` empties the whole history around each test, because other tests discover and clear places too.
