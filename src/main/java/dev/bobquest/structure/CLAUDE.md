# Notes for `structure/`

Structure processors used by generated structures: `BiomePaletteProcessor` (word swaps per biome, via `BlockSwaps`), `WeatheringProcessor` (random aging per piece) and `ChestLootProcessor` (fills empty chests). Registered in `registry/ModProcessors`. `StarterTavern` builds `starter_tavern.nbt` at spawn in new worlds (once, flagged in saved data) and moves first-time players and bedless respawns to its `spawn` data marker.

Buildings, towns and shrines made from a seed are in `gen/CLAUDE.md`. The data behind generated structures comes from `tools/structures.py`: see `tools/CLAUDE.md`.
