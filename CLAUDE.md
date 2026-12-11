# Bobquest: notes for working on the code

Minecraft 1.21.1, NeoForge 21.1.268 (ModDevGradle), Java 21. Mod id `bobquest`, package `dev.bobquest`. Work goes straight onto `main` and is pushed to github.com/MicrophoneAssassin/bobquest.

## Commands

```powershell
.\gradlew.bat compileJava          # quick check
.\gradlew.bat runGameTestServer    # all GameTests; look for "All N required tests passed"
.\gradlew.bat build                # jar in build/libs
python tools/perks.py              # regenerate PerkList.java, perk lang entries and docs/PERKS.md
python tools/structures.py         # regenerate worldgen JSON, place names and docs/STRUCTURES.md
```

Minecraft sources for looking up vanilla code: `build/moddev/artifacts/neoforge-21.1.268-sources.jar`.

## Layout

- `skill/`: skills, the XP curve, per-player data (`ModAttachments.SKILLS`) and `SkillEvents`, which holds every XP source and its constants.
- `perk/`: one `<Skill>Perks` class per tree. `PerkSupport` has shared helpers: `later()` runs a job at the end of the tick, `roll()` (forced to succeed when `forcedRolls` is set in tests), `dropAt`, `smelted`, `keepModifier`.
- `alchemy/`: ingredient alchemy. Ingredients and their one effect are the `ingredient` item data map; `AlchemyBrewing` is an `IBrewingRecipe` for the vanilla brewing stand, and ingredient potions store their recipe in custom data so each brewing step rebuilds them. Potion perks apply when a potion is taken out of the stand (`PlayerBrewedPotionEvent`), once per potion.
- `cooking/`: the cooking pot block, its `bobquest:cooking_pot` recipe type (`data/bobquest/recipe/`), and meal buffs (the `meal_buff` item data map, tracked per player in `ModAttachments.COOKING`).
- `discovery/`: discovering places. `Discovery` checks each player once a second against the `bobquest:discoverable` structure tag and shows a vanilla title card; `DiscoveryData` (`ModAttachments.DISCOVERY`) keeps each player's `Place`s (dimension, structure, start chunk) for the coming map.
- `party/`: parties. `Parties` (saved data on the overworld) holds every party, each player's picked role and last-known names; invites live in memory. `PartyService` does invite/accept/leave/kick/role and re-sends `network/PartyStatePayload` to everyone affected; the screen sends `PartyActionPayload`, `/bobquest party` (`command/PartyCommand`) does the same in chat. `PartyBuffs` applies role buffs (transient attribute modifiers refreshed each second, Medic heals, Striker damage) only while another member is online. `PartyEvents.shareKill` (called from `SkillEvents.onDeath`) shares kill XP; `PartyService.near` is also what Feast uses.
- `blessing/`: shrine blessings. `Blessing` (8, each a `BlessingEffect` mob effect with no cures, registered in `registry/ModEffects`; attribute ones carry their modifiers there), `Blessings` (bless/current, the numbers, Hunt damage; Fortune is read in `CoinDrops`/`CoinLootModifier`, Learning in `SkillService.grant`), `ShrineBlock` (blockstate `blessing`, unbreakable, use = pray). Shrine builds are `structure/gen/Shrines` (`BuildingType.SHRINE`, town role `SHRINE`); `Shrines.seed` re-picks near the world centre so rare blessings only generate 1000+ blocks out. `StarterTavern.buildShrines` puts Stone, Ward and Hearth in front of the tavern.
- `town/`: claimed towns. `Towns` (saved data on the overworld) holds every `Town` (charter pos, level, project progress, nicknames, its 27-slot chest); the border is a circle round the charter, all heights, radius from `TownLevel`, which also holds each level's project and the level numbers that unlock upgrades. Towns belong to everyone; only the founder or an operator renames, gives nicknames or breaks the charter. `TownService` does found/deliver/level up/rename/nickname/travel/disband; `CharterBlock` (`bobquest:town_charter`) founds on placement (claiming a structure in the `bobquest:claimable` tag if it's inside one) and opens `client/CharterScreen` through `network/CharterStatePayload`; the screen sends `CharterActionPayload`. `TownProtection` blocks natural monster spawns, mob griefing, non-player explosion damage and trampling, and speeds crops; fire is put out by `mixin/FireBlockMixin`. `TownUpkeep` runs once a second: border messages, healing, Hero of the Village, golems, and nicknames (`Nicknames` keeps separate server and client maps; `NicknamePayload` tells clients). Town GameTests (`ClaimTests`) each run in their own batch and clear all towns, because a border would cover other tests.
- `economy/`: coins (`Coin`, worth 1/9/81 copper; `Coins` counts, pays with change and hands out), chest coins (`CoinLootModifier`), mob coins (`CoinDrops`), and the coin exchange block with its per-player daily emerald cap (`ModAttachments.EXCHANGE`). Tunable numbers are in `Config`.
- `structure/`: structure processors used by generated structures: `BiomePaletteProcessor` (word swaps per biome, via `BlockSwaps`), `WeatheringProcessor` (random aging per piece) and `ChestLootProcessor` (fills empty chests). Registered in `registry/ModProcessors`. `StarterTavern` builds `starter_tavern.nbt` at spawn in new worlds (once, flagged in saved data) and moves first-time players and bedless respawns to its `spawn` data marker.
- `structure/gen/`: buildings generated from a seed. A generator (`Houses`, `Towers`) fills a `Blueprint` (local coords, front faces north, door spot marked; `REACH` marks must be walkable from it), `Style` picks neutral materials, `Furnish` places furniture only where everything stays reachable, `Ruin` collapses the top. `Blueprint.toTemplate` makes a vanilla `StructureTemplate`, so `BuildingPlacer` places it with the `bobquest:generated/<type>` processor list (palette, loot) plus weathering, after clearing the box, then extends the floor layer down as a footing. Types are in `BuildingType`; preview with `/bobquest generate`. In world generation `GeneratedStructure` (structure type `bobquest:generated`, registered in `registry/ModStructures`) picks type/seed/facing/weathering per copy, skips steep or wet sites, and adds one `GeneratedBuildingPiece`, which saves only those values and builds the part inside each chunk. Places of this kind are entries with `buildings` in `tools/structures.py`. Towns: `TownPlanner` lays out a square, roads and lots with roles from a seed and a `Ground` (heights and water), touching no world, so it is tested with made-up ground (`TownTests`); `TownStructure` (`bobquest:town`, entries with `town=True`) plans from terrain noise and adds a `GeneratedBuildingPiece` per lot, then a `TownSurfacePiece` per road and the square, which paves the top of the ground as each chunk generates. `Yards` makes the well and fields (`BuildingType`s that aren't `walkIn`). A town role is its own `BuildingType` (`SMITHY`, `TAVERN`, `ALCHEMIST` in `Houses`): a `Plan` sets the chimney's `hearth`, ground-floor `tables` (`Furnish.tables`) and a `loot` table that `Blueprint.loot` writes into each chest, which `ChestLootProcessor` then leaves alone, so role chests keep their own loot under the town's processors. Preview a town with `/bobquest town [seed]`. `GeneratedBuildingTests` walks every type over 60 seeds and checks chunk-by-chunk placement matches whole placement. The GameTest world is superflat, so slope and water checks only run on real terrain.
- `registry/`: blocks, items, block entities, recipe types, potions, attachments and data maps.
- `client/`: client-only code. `PartyScreen` (`SkillKeys.OPEN_PARTY`, O) reads `PartyStatePayload.latest`. `SkillsScreen` (opened with `SkillKeys.OPEN_SKILLS`, K) and `PerkTreeScreen` read the synced `SkillData`; unlocking sends `network/UnlockPerkPayload`, which calls `SkillService.unlockPerk` (shared with the perk command). Screens can't be covered by GameTests.
- `mixin/` + `src/main/resources/bobquest.mixins.json`: only for places NeoForge has no event (anvil, enchanting table, smithing table). `AnvilScreenMixin` is client-only and can't be covered by GameTests.
- `test/`: GameTests, one class per group of skills.
- `tools/structures.py`: the single source of truth for generated structures. It writes `data/bobquest/worldgen/{structure,structure_set,template_pool,processor_list}`, the `bobquest:generated_places` tag (part of `discoverable`), place names and `docs/STRUCTURES.md`. Builds are `.nbt` files in `data/bobquest/structure/`. Never edit the generated JSON by hand. Places made of saved pieces can use `pools` (jigsaw); the script checks every jigsaw's pool and target names. `tools/nbt.py` reads/writes `.nbt`.
- `tools/perks.py`: the single source of truth for perks. Set a perk's `active` flag to `True` there once its effect is built, then rerun it.
- Access transformer: `src/main/resources/META-INF/accesstransformer.cfg`.

## Rules for new skill work

- Each skill: XP sources in `SkillEvents` (only when `earnsXp(player)`, which means survival), perk effects in `perk/<Skill>Perks.java`, then GameTests, then flip `active` in perks.py.
- No XP from player-placed blocks; reduced XP from spawner mobs.
- Mechanics may be Skyrim-inspired, but no Skyrim names, lore or art.
- Commit messages end with `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.
- Update README (XP table, status) and the docs after each skill.

## GameTest quirks

- Mock players report `isCreative() == true`; check `player.gameMode.isSurvival()` instead, and call `setGameMode(GameType.SURVIVAL)` in tests.
- New players are invulnerable for 60 ticks; use `helper.runAfterDelay(61, ...)` before damaging them.
- All mock players share one name, and they stand near the world origin. The test world is saved between runs, so count only items that appear during the test.
- Mock players can't receive mod payloads; attachment sync skips them.
- Events often hand out copies: changing `ItemFishedEvent` drops or a crafted stack after the event has no effect. Spawn extras yourself, or find the real stack with `PerkSupport.later`.
- To test structure code, generate a `StructureStart` with `Structure.generate` and record it in the chunk yourself (`/place structure` doesn't); see `DiscoveryTests.inStructure`, which also puts the chunk back.
- `makeMockServerPlayerInLevel` fires `PlayerLoggedInEvent`, so login handlers (like `StarterTavern.welcome`) run on mock players too.
- Test areas get a barrier ceiling, so heightmaps inside a test find the ceiling, not the ground.
- Grant perks in tests with `SkillService.data(player).grantPerk(PerkList.X)`.
- The `/bobquest xprate` test saves the config; `run/config/bobquest-common.toml` should read `skillXpMultiplier = 1.0`.
