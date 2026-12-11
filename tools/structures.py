r"""
Single source of truth for Bobquest's generated structures.

Run from the repo root after editing:   python tools/structures.py

For each structure in STRUCTURES it writes the worldgen files Minecraft needs:
  data/bobquest/worldgen/structure/<name>.json          where and how it generates
  data/bobquest/worldgen/structure_set/<name>.json      how far apart copies are
  data/bobquest/worldgen/template_pool/<name>/start.json  which build(s) it picks from
  data/bobquest/worldgen/processor_list/<name>.json     biome palette, weathering, chest loot
and also:
  data/bobquest/tags/worldgen/structure/generated_places.json  (part of bobquest:discoverable)
  assets/bobquest/lang/en_us.json                        (place names, merged in)
  docs/STRUCTURES.md                                     (how to build, and the list)

The builds themselves are structure-block saves in data/bobquest/structure/<piece>.nbt.
Anything older than this script's output is overwritten; edit here, not in the JSON.
"""
import json
import pathlib
import zlib

ROOT = pathlib.Path(__file__).resolve().parent.parent
DATA = ROOT / "src/main/resources/data/bobquest"

# Builders use oak and cobblestone (and stone bricks); these palettes re-material a piece for the
# biome it lands in. Each swap replaces whole words of a block id (oak_stairs -> spruce_stairs) and
# keeps the block's facing; ids that don't exist after the swap are left alone. First match wins.
PALETTES = [
    ("#c:is_snowy", {"oak": "spruce"}),
    ("#minecraft:is_taiga", {"oak": "spruce"}),
    ("#c:is_desert", {"cobblestone": "sandstone", "stone_bricks": "cut_sandstone", "stone_brick": "sandstone"}),
    ("#minecraft:is_badlands", {"oak": "dark_oak", "cobblestone": "red_sandstone", "stone_bricks": "cut_red_sandstone",
                                "stone_brick": "red_sandstone"}),
    ("#minecraft:is_jungle", {"oak": "jungle", "cobblestone": "mossy_cobblestone", "stone_bricks": "mossy_stone_bricks",
                              "stone_brick": "mossy_stone_brick"}),
    ("#minecraft:is_savanna", {"oak": "acacia"}),
    ("#c:is_swamp", {"oak": "mangrove", "cobblestone": "mossy_cobblestone"}),
    ("minecraft:dark_forest", {"oak": "dark_oak"}),
    ("#c:is_birch_forest", {"oak": "birch"}),
    ("minecraft:cherry_grove", {"oak": "cherry"}),
]

# name: the structure id (bobquest:<name>) and the place name players see on discovery.
# pieces: [(template, weight)]; each copy picks one, so extra pieces are variants of the same place.
# biomes: a biome tag or id. spacing/separation: average and minimum chunks between copies.
# terrain: beard_thin (sits on the ground), beard_box, bury (sunk in), encapsulate, or none.
# palette: re-material by biome. weathering: (min, max) aging, picked per copy. loot: fills empty chests.
# placeholder: True until the group's build replaces Claude's stand-in.
STRUCTURES = [
    dict(name="ruined_watchtower", title="Ruined Watchtower",
         pieces=[("ruined_watchtower", 1)],
         biomes="#minecraft:is_overworld", spacing=24, separation=8, terrain="beard_thin",
         palette=True, weathering=(0.2, 0.7), loot="bobquest:chests/ruins", discoverable=True, placeholder=True),
]

# Builds placed by code rather than spread by world generation; only their processor list is written.
# The starter tavern is built at spawn in new worlds (dev.bobquest.structure.StarterTavern). A data
# structure block with the metadata "spawn" marks where players appear.
SPECIAL = [
    dict(name="starter_tavern", title="Starter Tavern", pieces=[("starter_tavern", 1)],
         palette=True, weathering=None, loot="bobquest:chests/starter_tavern", placeholder=True,
         where="At spawn in each new world. New players, and players without a bed, start inside it."),
]

TERRAIN = {"beard_thin", "beard_box", "bury", "encapsulate", "none"}


def check():
    names = set()
    for s in STRUCTURES:
        assert s["name"] not in names, f"duplicate structure {s['name']}"
        names.add(s["name"])
        assert s["terrain"] in TERRAIN, f"{s['name']}: terrain must be one of {sorted(TERRAIN)}"
        assert s["separation"] < s["spacing"], f"{s['name']}: separation must be less than spacing"
        for piece, weight in s["pieces"]:
            path = DATA / "structure" / f"{piece}.nbt"
            assert path.exists(), f"{s['name']}: missing build {path.relative_to(ROOT)}"
            assert weight >= 1
    for s in SPECIAL:
        for piece, _ in s["pieces"]:
            assert (DATA / "structure" / f"{piece}.nbt").exists(), f"{s['name']}: missing build {piece}.nbt"


def write_json(path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, indent=2) + "\n", encoding="utf-8")


def processors(s):
    out = []
    if s["palette"]:
        out.append({"processor_type": "bobquest:biome_palette",
                    "palettes": [{"biomes": b, "swaps": swaps} for b, swaps in PALETTES]})
    if s["weathering"]:
        lo, hi = s["weathering"]
        out.append({"processor_type": "bobquest:weathering", "min": lo, "max": hi})
    if s["loot"]:
        out.append({"processor_type": "bobquest:chest_loot", "loot_table": s["loot"]})
    return {"processors": out}


def write_worldgen():
    for kind in ("structure", "structure_set", "template_pool", "processor_list"):
        folder = DATA / "worldgen" / kind
        if folder.exists():
            for old in folder.rglob("*.json"):
                old.unlink()
    for s in STRUCTURES:
        n = s["name"]
        write_json(DATA / f"worldgen/structure/{n}.json", {
            "type": "minecraft:jigsaw",
            "biomes": s["biomes"],
            "step": "surface_structures",
            "spawn_overrides": {},
            "terrain_adaptation": s["terrain"],
            "start_pool": f"bobquest:{n}/start",
            "size": 1,
            "start_height": {"absolute": 0},
            "project_start_to_heightmap": "WORLD_SURFACE_WG",
            "max_distance_from_center": 80,
            "use_expansion_hack": False,
        })
        write_json(DATA / f"worldgen/structure_set/{n}.json", {
            "structures": [{"structure": f"bobquest:{n}", "weight": 1}],
            "placement": {"type": "minecraft:random_spread", "spacing": s["spacing"], "separation": s["separation"],
                          "salt": zlib.crc32(n.encode()) & 0x7FFFFFFF},
        })
        write_json(DATA / f"worldgen/template_pool/{n}/start.json", {
            "fallback": "minecraft:empty",
            "elements": [{"weight": w, "element": {
                "element_type": "minecraft:single_pool_element",
                "location": f"bobquest:{piece}",
                "processors": f"bobquest:{n}",
                "projection": "rigid",
            }} for piece, w in s["pieces"]],
        })
        write_json(DATA / f"worldgen/processor_list/{n}.json", processors(s))
    for s in SPECIAL:
        write_json(DATA / f"worldgen/processor_list/{s['name']}.json", processors(s))
    write_json(DATA / "tags/worldgen/structure/generated_places.json",
               {"values": [f"bobquest:{s['name']}" for s in STRUCTURES if s["discoverable"]]})


def write_lang():
    path = ROOT / "src/main/resources/assets/bobquest/lang/en_us.json"
    lang = json.loads(path.read_text(encoding="utf-8"))
    lang = {k: v for k, v in lang.items() if not k.startswith("place.bobquest.")}
    for s in STRUCTURES:
        lang[f"place.bobquest.{s['name']}"] = s["title"]
    path.write_text(json.dumps(lang, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


GUIDE = """# Structures

The group builds structures in-game; world generation places them, re-materials them for the biome,
and weathers each copy by a different amount. This file is generated by `tools/structures.py`.

## Building one

1. In a creative world, build with **oak** (logs, planks, stairs, slabs, fences, doors) and
   **cobblestone** or **stone bricks**. These are the neutral materials the biome palettes swap:
   a build turns spruce in taigas and snow, sandstone in deserts, jungle wood in jungles, and so on.
   Other blocks stay as built.
2. Leave chests and barrels **empty**. Each structure fills empty containers from its loot table, and
   coins are added on top. A container you fill by hand keeps what you put in it.
3. Glass, glass panes, torches and lanterns may be missing in weathered copies, and stone may turn
   mossy or cracked. Build the intact version; weathering does the rest.
4. Fill any space that should stay empty (rooms, doorways) with air as part of the save, and use
   **structure void** for space that should keep the terrain.
5. Place a **structure block** in Save mode, name it `bobquest:<name>` (for example
   `bobquest:old_mill`), size it to the build, and press Save. Keep the build's floor at the bottom
   of the box: the bottom layer sits at ground level.
6. The file appears in `saves/<world>/generated/bobquest/structures/<name>.nbt`. Send it to Claude
   (or drop it into `src/main/resources/data/bobquest/structure/`) with a name for the place, which
   biomes it belongs in, and how rare it should be.

For the starter tavern, also place a structure block in **Data** mode with the name `spawn` on
the floor where players should appear (it isn't placed in the world). Keep the build under about
15 by 15 blocks, since the ground around it is cleared and levelled.

Bigger places made of several rooms work too, joined with jigsaw blocks; ask Claude when the group
gets there.

## Trying one out

- `/place structure bobquest:<name>` places a copy where you stand, palette, weathering and loot
  included. `/place template bobquest:<name>` places the raw build.
- `/locate structure bobquest:<name>` finds the nearest generated copy.

## Biome palettes

| Biomes | Swaps |
|---|---|
"""


def write_doc():
    lines = [GUIDE]
    for biomes, swaps in PALETTES:
        lines.append(f"| `{biomes}` | " + ", ".join(f"{a} → {b}" for a, b in swaps.items()) + " |\n")
    lines.append("\n## Structures\n\n")
    lines.append("| Place | Builds | Biomes | Spacing (chunks) | Weathering | Loot | Status |\n")
    lines.append("|---|---|---|---|---|---|---|\n")
    for s in STRUCTURES:
        pieces = ", ".join(f"`{p}`" for p, _ in s["pieces"])
        weathering = f"{s['weathering'][0]:.0%}–{s['weathering'][1]:.0%}" if s["weathering"] else "none"
        loot = f"`{s['loot']}`" if s["loot"] else "none"
        status = "placeholder build" if s["placeholder"] else "built by the group"
        lines.append(f"| {s['title']} | {pieces} | `{s['biomes']}` | {s['spacing']} (min {s['separation']}) | "
                     f"{weathering} | {loot} | {status} |\n")
    lines.append("\n## Special builds\n\nThese are placed by the mod's code rather than spread by world generation.\n\n")
    lines.append("| Build | File | Where | Loot | Status |\n|---|---|---|---|---|\n")
    for s in SPECIAL:
        pieces = ", ".join(f"`{p}`" for p, _ in s["pieces"])
        status = "placeholder build" if s["placeholder"] else "built by the group"
        lines.append(f"| {s['title']} | {pieces} | {s['where']} | `{s['loot']}` | {status} |\n")
    (ROOT / "docs/STRUCTURES.md").write_text("".join(lines), encoding="utf-8")


if __name__ == "__main__":
    check()
    write_worldgen()
    write_lang()
    write_doc()
    print(f"Generated worldgen files for {len(STRUCTURES)} structure(s), place names and docs/STRUCTURES.md")
