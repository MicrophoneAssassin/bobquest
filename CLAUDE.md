# Bobquest: notes for working on the code

Minecraft 1.21.1, NeoForge 21.1.268 (ModDevGradle), Java 21. Mod id `bobquest`, package `dev.bobquest`. Work goes straight onto `main` and is pushed to github.com/MicrophoneAssassin/bobquest.

## Commands

```powershell
.\gradlew.bat compileJava          # quick check
.\gradlew.bat runGameTestServer    # all GameTests; look for "All N required tests passed"
.\gradlew.bat build                # jar in build/libs
python tools/perks.py              # regenerate PerkList.java, perk lang entries and docs/PERKS.md
python tools/uniques.py            # redraw the unique items' textures and models
python tools/wands.py              # redraw the wands' textures and models
python tools/artifacts.py          # redraw the artifacts' textures, models and pedestals
python tools/structures.py         # regenerate worldgen JSON, place names and docs/STRUCTURES.md
python tools/world_layout.py       # after changing a biome's danger: the modpack's world layout (Bounded Not Free)
python tools/modpack.py            # after build: the .mrpack modpack in build/modpack; its mod list is in the script, other mods' settings in modpack/
```

Minecraft sources for looking up vanilla code: `build/moddev/artifacts/neoforge-21.1.268-sources.jar`.

## Layout

Folders are under `src/main/java/dev/bobquest/`, apart from `tools/`. Folders with their own `CLAUDE.md` keep their details there: read it before changing that folder, and put new details there, not here.

- `skill/`: skills, the XP curve, per-player data (`ModAttachments.SKILLS`) and `SkillEvents`, which holds every XP source and its constants.
- `perk/`: one `<Skill>Perks` class per tree. `PerkSupport` has shared helpers: `later()` runs a job at the end of the tick, `roll()` (forced to succeed when `forcedRolls` is set in tests), `dropAt`, `smelted`, `keepModifier`.
- `alchemy/`: ingredient alchemy. Ingredients and their one effect are the `ingredient` item data map; `AlchemyBrewing` is an `IBrewingRecipe` for the vanilla brewing stand, and ingredient potions store their recipe in custom data so each brewing step rebuilds them. Potion perks apply when a potion is taken out of the stand (`PlayerBrewedPotionEvent`), once per potion.
- `cooking/`: the cooking pot block, its `bobquest:cooking_pot` recipe type (`data/bobquest/recipe/`), and meal buffs (the `meal_buff` item data map, tracked per player in `ModAttachments.COOKING`).
- `discovery/`: discovering places. `PlaceFinder` finds places nobody has seen yet from the seed (bounties, the innkeeper). `Discovery` checks each player once a second against the `bobquest:discoverable` structure tag and shows a vanilla title card; `DiscoveryData` (`ModAttachments.DISCOVERY`) keeps each player's `Place`s (dimension, structure, start chunk) for the journal and maps.
- `journal/`: the journal (J), map markers, waystones and free fast travel, plus optional JourneyMap/squaremap layers. Details in `journal/CLAUDE.md`.
- `party/`: parties. `Parties` (saved data on the overworld) holds every party, each player's picked role and last-known names; invites live in memory. One party is the shared one: `PartyEvents.onLogin` puts players in it (`PartyService.autoJoin`; only clients with the mod, so not mock players), it survives with one member, and `staysOut` remembers who left. `PartyCompass` sends members' positions (`network/PartyPositionsPayload`) twice a second. `PartyService` does invite/accept/leave/kick/role and re-sends `network/PartyStatePayload` to everyone affected; the screen sends `PartyActionPayload`, `/bobquest party` (`command/PartyCommand`) does the same in chat. `Pings` checks a ping from the client (`network/PingActionPayload`; `client/PingMarkers` finds the target, Z), names it and sends `network/PingPayload` to party members within 256 blocks. `PartyBuffs` applies role buffs (transient attribute modifiers refreshed each second, Medic heals, Striker damage) only while another member is online. `PartyEvents.shareKill` (called from `SkillEvents.onDeath`) shares kill XP; `PartyService.near` is also what Feast uses. `Companions` keeps whatever fights for a player (Modern Companions' hires, tamed animals, summons; by ownership, no code from the mods) off their party and off golems in claimed towns. Summon Gems come from our loot tables through the item tags `companion_recruits` (taverns, shops) and `companion_veterans` (danger 2 and up); Nether Stars, which revive a dead one, are in `stash_far` and `place_far`; the mod's houses are turned off by the empty structure sets in `data/modern_companions/`, which only win because our mod loads after it (`neoforge.mods.toml`).
- `magic/`: how Iron's Spells 'n Spellbooks, a required mod, fits in: party members' spells spare each other, spells don't count as weapon hits, the steps from spellbook to wand to staff (`WandItem`, `Wands`, `Focuses`), and what the Sorcery and Mending skills need to know about a spell (`Spells`, `Shields`). Details in `magic/CLAUDE.md`.
- `blessing/`: shrine blessings. `Blessing` (8, each a `BlessingEffect` mob effect with no cures, registered in `registry/ModEffects`; attribute ones carry their modifiers there), `Blessings` (bless/current, the numbers, Hunt damage; Fortune is read in `CoinDrops`/`CoinLootModifier`, Learning in `SkillService.grant`), `ShrineBlock` (blockstate `blessing`, unbreakable, use = pray). Shrine builds are `structure/gen/Shrines` (`BuildingType.SHRINE`, town role `SHRINE`); `Shrines.seed` re-picks near the world centre so rare blessings only generate 1000+ blocks out. `StarterTavern.buildShrines` puts Stone, Ward and Hearth in front of the tavern.
- `bounty/`: bounty boards: daily jobs per region (kill mobs, hand in items, clear a place nearby), shared with the party, the journal's Jobs tab. Details in `bounty/CLAUDE.md`.
- `town/`: claimed towns that belong to everyone: charter, levels, border, protection, upkeep. Details in `town/CLAUDE.md`.
- `townspeople/`: people who move into claimed towns (so far an innkeeper at level 2), with looks and dialogue from Easy NPC: Core, an optional mod. Details in `townspeople/CLAUDE.md`.
- `castle/`: the one restorable castle (overworld only): its design in code, wings, goals, protection, vault, master anvil and steward's table. Details in `castle/CLAUDE.md`.
- `artifact/`: the six artifacts the whole server brings to the castle (`Artifact`, `ArtifactItem`, `PedestalBlock`). Their statues, saving and placing are in `castle/`; finding them, the trip home and bonuses are here. Details in `artifact/CLAUDE.md`.
- `encounter/`: guarded places, also in other mods' structures: guards, a named leader, a per-player stash. Details in `encounter/CLAUDE.md`.
- `history/`: the events our systems post for others to listen to (`BobquestEvent`: place discovered, place cleared, leader killed, town leveled up), clears per place, and milestones. Details in `history/CLAUDE.md`.
- `refill/`: cleared guarded places and big dungeons come back after a while, with another, smaller chance at a unique. Details in `refill/CLAUDE.md`.
- `region/`: named regions made from the seed, and danger levels: `Regions.danger(level, pos)` is what coins, loot and guarded places scale with. Details in `region/CLAUDE.md`.
- `gear/`: found gear (qualities and one bonus on gear in chests and stashes), extra chest loot by kind of place (`PlaceLoot`) and unique items (weapons, tools, armor). Details in `gear/CLAUDE.md`.
- `dungeon/`: the trip back to the entrance of YUNG's big dungeons: each player's way in, main chests (also each player's roll for a unique), `/bobquest leave`. Details in `dungeon/CLAUDE.md`.
- `economy/`: coins (`Coin`, worth 1/9/81 copper; `Coins` counts, pays with change and hands out), chest coins (`CoinLootModifier`; `isChest` says which loot tables count, other mods' included, and `fillsChest` leaves out pots and dispensers using one), mob coins (`CoinDrops`), and the coin exchange block with its per-player daily emerald cap (`ModAttachments.EXCHANGE`). Tunable numbers are in `Config`. `SneakUse` lets sneaking players use the exchange and the master anvil with an item in hand, which vanilla skips.
- `structure/`: structure processors used by generated structures: `BiomePaletteProcessor` (word swaps per biome, via `BlockSwaps`), `WeatheringProcessor` (random aging per piece) and `ChestLootProcessor` (fills empty chests). Registered in `registry/ModProcessors`. `StarterTavern` builds `starter_tavern.nbt` at spawn in new worlds (once, flagged in saved data) and moves first-time players and bedless respawns to its `spawn` data marker.
- `structure/gen/`: buildings, towns and shrines generated from a seed (`Blueprint`, `Style`, `Furnish`, `BuildingPlacer`, `TownPlanner`). Details in `structure/gen/CLAUDE.md`.
- `registry/`: blocks, items, block entities, recipe types, potions, attachments and data maps.
- `client/`: client-only code. Screens extend `BobquestScreen` and must work without a mouse (arrow keys, and controller mods like Controlify, which move vanilla focus): anything clickable is a widget, `SpotButton` for things the screen draws itself, and screens have to fit 240 GUI units of height. Each screen calls `backing()` from `renderBackground` to put a dark window behind everything it writes. `PartyScreen` (`SkillKeys.OPEN_PARTY`, O) reads `PartyStatePayload.latest`; `JournalScreen` (`SkillKeys.OPEN_JOURNAL`, J) reads `JournalStatePayload.latest`. `SkillKeys` also opens `PartyScreen` as a prompt once per login for party members without a role. `PartyCompassOverlay` is the party compass, a GUI layer at the top of the screen that moves boss bars down. `OtherModKeys` moves clashing keys of the modpack's horse, cart and ship mods, once per key (`ClientConfig.MOVED_KEYS`); check a new mod's default keys against ours and Iron's Spells' (R, V) and add them there. `PingMarkers` draws pings in the world (the compass draws them too, from `PingMarkers.spots`), using `PartyNameplates`' text helpers. `PartyNameplates` draws party members' names after the level, replacing the vanilla ones; end the batch between text passes there, since see-through text is sorted within a batch. `SkillsScreen` (opened with `SkillKeys.OPEN_SKILLS`, K) and `PerkTreeScreen` read the synced `SkillData`; unlocking sends `network/UnlockPerkPayload`, which calls `SkillService.unlockPerk` (shared with the perk command). Screens can't be covered by GameTests.
- `mixin/` + `src/main/resources/bobquest.mixins.json`: only for places NeoForge has no event (anvil, enchanting table, smithing table, cobwebs, held maps; `mixin/magic/` changes Iron's Spells). `AnvilScreenMixin` is client-only and can't be covered by GameTests.
- `test/`: GameTests, one class per group of skills.
- `tools/structures.py`: the single source of truth for generated structures. It writes `data/bobquest/worldgen/{structure,structure_set,template_pool,processor_list}`, the `bobquest:generated_places` and `other_mod_places` tags (parts of `discoverable`; the second lists optional mods' structures), one tag per kind of place (`dungeons`, `taverns`, `towers`, `settlements`, `ocean_structures`; at most one per structure), place names and `docs/STRUCTURES.md`. Builds are `.nbt` files in `data/bobquest/structure/`. Never edit the generated JSON by hand. Places made of saved pieces can use `pools` (jigsaw); the script checks every jigsaw's pool and target names. `tools/nbt.py` reads/writes `.nbt`.
- `tools/perks.py`: the single source of truth for perks. Set a perk's `active` flag to `True` there once its effect is built, then rerun it.
- Access transformer: `src/main/resources/META-INF/accesstransformer.cfg`.

## Rules for new skill work

- Each skill: XP sources in `SkillEvents` (only when `earnsXp(player)`, which means survival), perk effects in `perk/<Skill>Perks.java`, then GameTests, then flip `active` in perks.py.
- No XP from player-placed blocks; reduced XP from spawner mobs.
- Mechanics may be Skyrim-inspired, but no Skyrim names, lore or art.
- Commit messages end with `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.
- Docs: see "Keeping usage low" below.

## Keeping usage low

Agreed with the user on 2026-12-13 and tightened on 2026-12-14, after measuring where the usage went. These apply to every chat.

- **Read little at a time.** Search first (`grep -n`), then read only the lines needed. Keep each command's output under 8,000 characters (`.claude/settings.json` caps Bash output there, so ask for the lines you need); don't print whole files over 200 lines or several files at once. From Gradle, read only errors and result lines.
- **Docs per feature:** only the folder's `CLAUDE.md`, `docs/TESTING.md` and the tick in `docs/ROADMAP.md`. The README's status and the player guide (`docs/guide/`, one page per topic) wait for the release: update them then, from the commit messages since the last tag, opening only the pages that changed.
- **Testing notes:** at most 3 new checks per piece in `docs/TESTING.md`, only for what GameTests can't cover. Section 1 stays at about 10 checks, for what would spoil a play session. Delete a check once the user confirms it, rather than ticking it.
- **Few tests:** cover saving, rewards, XP and multiplayer rules, usually 1 to 4 tests per piece. Skip cosmetic details, texts and tuning numbers. Never drop a test to get a pass.
- **Two test runs per piece:** one when the code and tests are written, one after fixing every failure the first run showed. Go past two only while tests still fail, and fix all the failures before each run.
- **One piece per chat, ending at its commit.** The commit includes the piece's own docs (see above). Anything after it (a release, other docs, planning, the next idea) goes in a new chat: give the user a prompt for it. If a piece passes about 150,000 tokens before its commit, finish it without adding to it.
- **Model:** Sonnet by default: releases, docs, tuning, commands, adding mods, and features that copy an existing pattern (shopkeepers copy the innkeeper). Opus only for new systems and hard bugs. Say which one fits when suggesting the next chat.

## GameTest quirks

- A full run takes about half a minute and can't be filtered. Write a piece's code and tests first, then run once; rerun only to check fixes (see "Keeping usage low").
- Make stand-in players with `MockPlayers.join(helper)`, not `helper.makeMockServerPlayerInLevel()`: Iron's Spells sends them packets at login, which throws.
- The `empty` template is 3×3×3 inside barrier walls. Use `empty_large` for anything that needs room; players standing in a wall get hurt.
- PvP is off on the test server; see `MagicTests.allowPvp`.
- Mock players report `isCreative() == true`; check `player.gameMode.isSurvival()` instead, and call `setGameMode(GameType.SURVIVAL)` in tests.
- New players are invulnerable for 60 ticks; use `helper.runAfterDelay(61, ...)` before damaging them.
- All mock players share one name, and they stand near the world origin. The test world is saved between runs, so count only items that appear during the test.
- Mock players can't receive Bobquest's or NeoForge's payloads; attachment sync skips them.
- Events often hand out copies: changing `ItemFishedEvent` drops or a crafted stack after the event has no effect. Spawn extras yourself, or find the real stack with `PerkSupport.later`.
- To test structure code, generate a `StructureStart` with `Structure.generate` and record it in the chunk yourself (`/place structure` doesn't); see `DiscoveryTests.inStructure`, which also puts the chunk back.
- `MockPlayers.join` fires `PlayerLoggedInEvent`, so login handlers (like `StarterTavern.welcome`) run on mock players too.
- Stand-in players other tests left behind stay near the test areas. `EncounterTests.inTower` removes them, since players keep a place from refilling.
- Test areas get a barrier ceiling, so heightmaps inside a test find the ceiling, not the ground.
- Grant perks in tests with `SkillService.data(player).grantPerk(PerkList.X)`.
- The `/bobquest xprate` test saves the config; `run/config/bobquest-common.toml` should read `skillXpMultiplier = 1.0`.
