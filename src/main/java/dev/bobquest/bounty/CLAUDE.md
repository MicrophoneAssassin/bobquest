# Notes for `bounty/`

Bounty boards: daily jobs to kill mobs or hand in items, for coins and skill XP.

- `BountyKind`: what jobs can ask for, with the usual count and pay at danger 1. Mobs go by class, so variants from other mods count. Ids are saved and are the lang keys (`bobquest.bounty.<id>`).
- `BountyJob`: one offered job. XP is pay × `XP_PER_COPPER`. Whoever takes it keeps the whole job, so retuning `BountyKind` doesn't change jobs already taken.
- `Bounties`: everything else. `offers` makes a region's jobs (two of each sort) from the world seed, region and day, so boards save nothing, extra boards don't give extra jobs, and everyone can take the same ones. Days go by game time, like the coin exchange.
- `BountyData` (`ModAttachments.BOUNTIES`): a player's active jobs, kept until done or given up, and the ids paid today.
- `BountyBoardBlock` (`bobquest:bounty_board`): in generated taverns (`Furnish.Item.BOUNTY_BOARD`), in front of the starter tavern in new worlds, and craftable.

Rules: 3 jobs at once (`MAX_ACTIVE`) and `Config.BOUNTIES_PER_DAY` paid per day, active ones counted. A kill counts for the killer and party members in range of shared kill XP (`PartyService.NEAR`), each for their own copy of the job, if it happened somewhere at least as dangerous as the job's region. Spawner mobs don't count. A kill job's XP goes to the skill of the weapon held at the last kill that counted. Pay is collected at any board.

`network/BountyStatePayload` carries the player's jobs, plus the board's offers when they're at one; `client/BountyScreen` and the journal's Jobs tab read it. Jobs are given up only in the journal.

Not built: jobs that send players to a place ("radiant" quests). They should be a new sort of `BountyKind` listening to `history/`'s `PlaceCleared`. Cleared places refill (`refill/CLAUDE.md`); `ServerHistory.cleared` says whether one is waiting to.
