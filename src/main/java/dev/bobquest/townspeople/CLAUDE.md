# Notes for `townspeople/`

People who live in claimed towns and arrive as the town levels up. So far only the innkeeper (level 2), who tells each player about the nearest place they haven't discovered.

- `Townsperson`: id, job, name and home spot, saved in `Town.people`. The town is what counts; the entity (same id, tag `bobquest.townsperson`) only stands in. Nothing that matters may live only in the entity.
- `TownJob`: the jobs and the town level that brings each. Its id is saved, names the preset and is the lang key.
- `Townspeople`: every 5 seconds, lets in whoever the level brings and puts back anyone missing or moved more than 2 blocks. Only looks once the spot's entities are loaded, or it would make a second one. Taking down the charter removes them; one in unloaded land goes when it loads (`onJoin`). They can't be hurt or put in boats. Lowering a town's level with a command doesn't send anyone away.
- Home: beside the bounty board nearest the charter, or else by the charter. Putting up another board in the town moves the innkeeper there.
- `Rumors`: the innkeeper's answer. The search is `discovery/PlaceFinder` (shared with `bounty/BountyPlaces`), nearest first within 1,024 blocks. It took about 10 ms in a vanilla world (2026-12-13; not measured with Terralith and the structure mods). Tips are kept in memory until the player has been there; finding nothing is kept for the day. The GameTest world has no structures, so tests use `Rumors.set`.

## Easy NPC: Core

Optional (`easy_npc`): without it nobody moves in, and those who had already come return when it's back. `EasyNpcBridge` is the only class that may touch it, so our own characters can replace it later.

- Looks and dialogue are presets: `data/bobquest/easy_npc/preset/townspeople/<job>.npc.snbt`. It refuses any other folder. `access:"INTERNAL"` keeps players' commands from using them.
- Text and button names that look like lang keys are translated. The dialogue is the same for everyone, so answers that differ per player come from our code, in chat.
- A button runs our code with `Type:"CUSTOM",Cmd:"bobquest:<id>"`, registered in `EasyNpcBridge.register`. Easy NPC checks that the player has that dialogue open.
- Opening a dialogue goes through the client and back, so stand-in players in tests have to answer it (`TownspeopleTests.answerMenuRequest`).

Tried in the real game on 2026-12-13: after a restart the same innkeeper stood in the same spot, once.
