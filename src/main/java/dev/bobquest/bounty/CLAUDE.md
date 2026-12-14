# Notes for `bounty/`

Bounty boards: daily jobs to kill mobs, hand in items or clear a place, for coins and skill XP.

- `BountyKind`: what jobs can ask for, with the usual count and pay at danger 1. Mobs go by class, so variants from other mods count. Ids are saved and are the lang keys (`bobquest.bounty.<id>`).
- `BountyJob`: one offered job. XP is pay × `XP_PER_COPPER`. Whoever takes it keeps the whole job, so retuning `BountyKind` doesn't change jobs already taken.
- `Bounties`: everything else. `offers` makes a region's jobs (two of each sort) from the world seed, region and day, so boards save nothing, extra boards don't give extra jobs, and everyone can take the same ones. Days go by game time, like the coin exchange.
- `BountyData` (`ModAttachments.BOUNTIES`): a player's active jobs, kept until done or given up, and the ids paid today.
- `BountyBoardBlock` (`bobquest:bounty_board`): in generated taverns (`Furnish.Item.BOUNTY_BOARD`), in front of the starter tavern in new worlds, and craftable.

Rules: 3 jobs at once (`MAX_ACTIVE`) and `Config.BOUNTIES_PER_DAY` paid per day, active ones counted. A kill counts for the killer and party members in range of shared kill XP (`PartyService.NEAR`), each for their own copy of the job, if it happened somewhere at least as dangerous as the job's region. Spawner mobs don't count. A kill job's XP goes to the skill of the weapon held at the last kill that counted. Pay is collected at any board.

`network/BountyStatePayload` carries the player's jobs, plus the board's offers when they're at one; `client/BountyScreen` and the journal's Jobs tab read it. Jobs are given up only in the journal.

## Jobs to clear a place

- `BountyKind.PLACE`, one per region per day on top of the four, with the `Place` in `BountyJob.place`. Never picked with the other kinds. The id names the day and the place, so two regions offering the same place offer the same job, and `BountyData.isOn` also stops a second day's job for it.
- `BountyPlaces` finds the place: guarded places (`Encounters.guarding`) and big dungeons (`DungeonWarp.isDungeon`) within `RANGE` chunks of the region's middle, not lying cleared, not in a claimed town. The search is `discovery/PlaceFinder`, which asks the seed the way `/locate` does, so it makes no land, but it can take 0.2 s (measured 2026-12-13). That's why it's capped (`MAX_CHECKS`, `MAX_LOOKS`) and kept in memory for the day. Nothing found means no such job. After a restart the same day, a region whose place was cleared can offer another.
- It's done when `PlaceCleared` is posted for that place, for the credited players. Anyone else on the job is told, keeps it, and can do it once the place refills.
- The GameTest world has no structures: tests put a place in with `BountyPlaces.set`. To try the search itself, open a board in a normal world.
- Maps mark the place with a red cross (`MapMarkers`, `JourneyMapMarkers`).
