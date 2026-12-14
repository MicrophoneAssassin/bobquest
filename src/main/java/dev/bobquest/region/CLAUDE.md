# Notes for `region/`

Named regions and their danger levels (1 to `dangerMax`, 4). Anything that should get harder or richer reads `Regions.danger(level, pos)`; nothing else measures distance from spawn for that.

- `Regions`: the lookup. The world is cut into squares of `SIZE` (800) blocks, each with one center at a seeded spot; a region is everywhere nearest to one center, so its border is made of straight lines. Nothing is saved or cached, and unexplored land works too. `at` is null in dimensions without regions.
- `Region`: center and the region's own danger. `RegionNames`: a first word plus a word that suits the biome at the center. Names are plain text, the same in every language.
- `RegionBorders`: notices a player joining in or walking into a region and sends `network/RegionEnteredPayload`; `client/RegionBanner` draws it above the hotbar. Not the vanilla action bar: that lasts 3 seconds from when it is sent, so at login it ran out behind the loading screen, and skill XP overwrites it. `/bobquest region` (`command/RegionCommand`) shows the region and the danger where you stand.
- `RegionMap`: sends each player the regions around them (`network/RegionMapPayload`, `REACH` 5 squares each way) on joining, in a new dimension and after moving 2 squares, since clients don't know the seed. `Regions.outline` works out a border's corners by cutting a square with the line halfway to each nearby center. `journal/compat/JourneyMapRegions` draws them and keeps them until logout.

## Danger

- A region: its dimension's start (`data_maps/dimension_type/danger.json`: overworld 1, Nether 2, End 3) plus 1 per `dangerDistanceStep` (1000) between its center and the middle (world spawn in the overworld, 0,0 elsewhere). The region around the middle always gets the plain start. Distances are the dimension's own blocks, not times 8 for the Nether.
- A spot: its region's danger, or its biome's (`data_maps/worldgen/biome/danger.json`) if that is higher. Biomes only raise it. Other mods' biomes are in the biome tags `danger_2` to `danger_4`, as optional entries, because the data map logs an error for a biome that's missing.
- The modpack keeps a biome out until the distance where regions reach its danger: `tools/world_layout.py` turns the biome dangers and `dangerDistanceStep` into Bounded Not Free's layout. Rerun it after changing either. Why it uses distance rules and not that mod's radial layout is in the script.
- `dangerMax` caps both. A dimension that isn't in its file has no regions and danger 1, apart from its biomes.

These numbers were picked by Claude (2026-12-13) and the user may retune them.

Who reads it: coins (`CoinDrops`, `CoinLootModifier`), found gear and extra finds (`gear/`), unique rolls, and guarded places (`encounter/`, at the stash, for the whole place). Ordinary wild mobs aren't stronger in dangerous regions; that waits for the mob balancing in step 3 of the roadmap.

## Quirks

- `SIZE`, `MARGIN`, `SALT` and the order of the random draws decide every border and name in existing worlds. Moving the world's spawn changes the danger, not the borders.
- `name` samples the biome at the top of the world: cave biomes lie below the surface ones, even inside mountains.
- Data map values can't be read until data packs have loaded, so don't call this during registration.
