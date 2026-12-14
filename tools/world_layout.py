"""Writes the modpack's world layout for Bounded Not Free: which biomes may appear how far from the middle.

    python tools/world_layout.py

Output: modpack/config/boundednotfree/world-layout.json, which tools/modpack.py puts in the pack.

The rings follow our own danger levels. A biome with a danger of its own (data_maps/worldgen/biome/danger.json)
doesn't appear closer than where regions reach that danger; the distance step is read from Config.java. Until then
its land gets the biome FALLBACK instead. Everything else is left to the world generator. Rerun this after changing
a biome's danger or the distance step.

Things about the mod that shape this file (1.3.5):
- These are distance rules on the normal layout, not its RADIAL layout: that one also moves terrain around to fit
  each ring, which tore Terralith's land up (3 to 4 times as many sudden cliffs, measured 2026-12-13).
- No structure generates outside the radius, so the radius is far larger than anyone will travel.
- Distances are measured from 0,0 but danger from world spawn, which is usually within a few hundred blocks of it.
- A world keeps the layout it was made with (lockLayoutAfterWorldCreation).
"""
import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DATA = ROOT / "src/main/resources/data/bobquest"
OUT = ROOT / "modpack/config/boundednotfree/world-layout.json"
RADIUS = 1_000_000
# Fits beside both cold and mild land, and is easy to build in.
FALLBACK = "minecraft:taiga"
NETHER = ("minecraft:soul_sand_valley", "minecraft:basalt_deltas")


def config_default(name):
    source = (ROOT / "src/main/java/dev/bobquest/Config.java").read_text(encoding="utf-8")
    return int(re.search(rf'defineInRange\("{name}", (\d+)', source).group(1))


def biome_danger():
    values = json.loads((DATA / "data_maps/worldgen/biome/danger.json").read_text(encoding="utf-8"))["values"]
    danger = {}
    for key, level in values.items():
        members = [key]
        if key.startswith("#bobquest:"):
            tag = json.loads((DATA / f"tags/worldgen/biome/{key.split(':')[1]}.json").read_text(encoding="utf-8"))
            members = [v["id"] if isinstance(v, dict) else v for v in tag["values"]]
        danger.update(dict.fromkeys(members, level))
    return danger


def is_cave(biome):
    """Cave biomes go by depth, so they may lie under any ring."""
    return ":cave/" in biome or biome == "minecraft:deep_dark"


def main():
    step = config_default("dangerDistanceStep")
    late = {b: level for b, level in biome_danger().items() if level > 1 and b not in NETHER and not is_cave(b)}
    layout = {
        "schemaVersion": 1,
        "requiredContentFailurePolicy": "WARN",
        "dimensions": {
            "minecraft:overworld": {
                "enabled": True,
                "centerX": 0,
                "centerZ": 0,
                "radius": RADIUS,
                "boundaryShape": "CIRCLE",
                "outsideMode": "NORMAL",
                "gameplayBorder": "NONE",
                "biomeLayout": "VANILLA",
                "invalidBiomeBehavior": "FALLBACK",
                "fallbackBiome": FALLBACK,
                "biomeRules": [{"selector": b, "minDistance": (level - 1) * step} for b, level in late.items()],
                "lockLayoutAfterWorldCreation": True,
            },
            "minecraft:the_nether": {"enabled": False},
            "minecraft:the_end": {"enabled": False},
        },
    }
    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_text(json.dumps(layout, indent=2) + "\n", encoding="utf-8")
    for level in sorted(set(late.values())):
        print(f"from {(level - 1) * step} blocks:", ", ".join(b for b in late if late[b] == level))


if __name__ == "__main__":
    main()
