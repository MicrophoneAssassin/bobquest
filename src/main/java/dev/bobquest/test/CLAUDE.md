# Notes for `test/`

GameTests, one class per group of skills.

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

`tools/make_empty_structure.py <out.nbt> [x y z]` writes an all-air test template.
