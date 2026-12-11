"""Writes Claude's stand-in builds for the hamlet town until the group builds real ones.

Run from the repo root:   python tools/placeholder_builds.py
Then run tools/structures.py. Only the hamlet pieces whose status is still placeholder in
structures.py should be regenerated; delete a line in BUILDS once the group's build replaces it.

Coordinates are template-local: x east, y up, z south. Unset positions are structure void.
"""
import pathlib
import sys

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
import nbt  # noqa: E402

ROOT = pathlib.Path(__file__).resolve().parent.parent
OUT = ROOT / "src/main/resources/data/bobquest/structure"
DATA_VERSION = 3955  # Minecraft 1.21.1


class Build:
    def __init__(self, sx, sy, sz):
        self.size = (sx, sy, sz)
        self.blocks = {}

    def set(self, x, y, z, name, nbt_data=None, **props):
        assert 0 <= x < self.size[0] and 0 <= y < self.size[1] and 0 <= z < self.size[2], (x, y, z)
        self.blocks[(x, y, z)] = (name if ":" in name else "minecraft:" + name,
                                  {k: str(v).lower() for k, v in props.items()}, nbt_data)

    def fill(self, x0, y0, z0, x1, y1, z1, name, **props):
        for x in range(x0, x1 + 1):
            for y in range(y0, y1 + 1):
                for z in range(z0, z1 + 1):
                    self.set(x, y, z, name, **props)

    def jigsaw(self, x, y, z, facing, name="minecraft:empty", target="minecraft:empty",
               pool="minecraft:empty", final_state="minecraft:air"):
        self.set(x, y, z, "jigsaw", {
            "id": "minecraft:jigsaw", "name": name, "target": target, "pool": pool,
            "final_state": final_state, "joint": "aligned", "placement_priority": 0, "selection_priority": 0,
        }, orientation=f"{facing}_up")

    def save(self, name):
        palette, index, blocks = [], {}, []
        for pos in sorted(self.blocks, key=lambda p: (p[1], p[2], p[0])):
            block, props, data = self.blocks[pos]
            key = (block, tuple(sorted(props.items())))
            if key not in index:
                index[key] = len(palette)
                entry = {"Name": block}
                if props:
                    entry["Properties"] = dict(sorted(props.items()))
                palette.append(entry)
            entry = {"pos": list(pos), "state": index[key]}
            if data is not None:
                entry["nbt"] = data
            blocks.append(entry)
        path = OUT / f"{name}.nbt"
        path.parent.mkdir(parents=True, exist_ok=True)
        nbt.save(path, {"DataVersion": DATA_VERSION, "size": list(self.size), "palette": palette,
                        "blocks": blocks, "entities": []})
        print(f"wrote {path.relative_to(ROOT)}")


STREETS = "bobquest:hamlet/streets"
HOUSES = "bobquest:hamlet/houses"
PATH = "minecraft:dirt_path"


def square():
    """Start piece: a 9x9 cobbled square with a well, flush with the ground, streets on all sides."""
    b = Build(9, 5, 9)
    b.fill(0, 0, 0, 8, 0, 8, "cobblestone")
    b.fill(1, 0, 1, 7, 0, 7, "stone_bricks")
    b.fill(0, 1, 0, 8, 4, 8, "air")
    # well
    b.set(4, 0, 4, "water", level=0)
    for x, z in [(3, 3), (4, 3), (5, 3), (3, 4), (5, 4), (3, 5), (4, 5), (5, 5)]:
        b.set(x, 1, z, "stone_bricks")
    for x, z in [(3, 3), (5, 3), (3, 5), (5, 5)]:
        b.set(x, 2, z, "oak_fence")
        b.set(x, 3, z, "oak_fence")
    b.fill(3, 4, 3, 5, 4, 5, "oak_slab", type="bottom", waterlogged=False)
    # lamp posts
    for x, z in [(1, 1), (7, 1), (1, 7), (7, 7)]:
        b.set(x, 1, z, "oak_fence")
        b.set(x, 2, z, "oak_fence")
        b.set(x, 3, z, "lantern", hanging=False, waterlogged=False)
    for x, z, facing in [(4, 0, "north"), (4, 8, "south"), (0, 4, "west"), (8, 4, "east")]:
        b.jigsaw(x, 0, z, facing, target="bobquest:street", pool=STREETS, final_state="minecraft:cobblestone")
    b.save("hamlet/square")


def street():
    """A 3-wide, 11-long path that follows the ground, with a house plot on each side."""
    b = Build(3, 1, 11)
    b.fill(0, 0, 0, 2, 0, 10, "dirt_path")
    b.jigsaw(1, 0, 0, "north", name="bobquest:street", final_state=PATH)
    b.jigsaw(1, 0, 10, "south", target="bobquest:street", pool=STREETS, final_state=PATH)
    b.jigsaw(0, 0, 5, "west", target="bobquest:building", pool=HOUSES, final_state=PATH)
    b.jigsaw(2, 0, 5, "east", target="bobquest:building", pool=HOUSES, final_state=PATH)
    b.save("hamlet/street")


def crossroads():
    """A 3x3 junction: streets carry on ahead and to both sides."""
    b = Build(3, 1, 3)
    b.fill(0, 0, 0, 2, 0, 2, "dirt_path")
    b.jigsaw(1, 0, 0, "north", name="bobquest:street", final_state=PATH)
    b.jigsaw(1, 0, 2, "south", target="bobquest:street", pool=STREETS, final_state=PATH)
    b.jigsaw(0, 0, 1, "west", target="bobquest:street", pool=STREETS, final_state=PATH)
    b.jigsaw(2, 0, 1, "east", target="bobquest:street", pool=STREETS, final_state=PATH)
    b.save("hamlet/crossroads")


def street_end():
    """Where a street stops: a short path with one more house plot at the end."""
    b = Build(3, 1, 2)
    b.fill(0, 0, 0, 2, 0, 1, "dirt_path")
    b.jigsaw(1, 0, 0, "north", name="bobquest:street", final_state=PATH)
    b.jigsaw(1, 0, 1, "south", target="bobquest:building", pool=HOUSES, final_state=PATH)
    b.save("hamlet/street_end")


def house(name, depth, beds):
    """A plank house, 7 wide, door facing the street (north, z=0), on a cobblestone footing."""
    w = 7
    b = Build(w, 7, depth)
    last = depth - 1
    b.set(3, 0, 0, "cobblestone")  # doorstep
    b.jigsaw(3, 1, 0, "north", name="bobquest:building")
    b.fill(0, 0, 1, w - 1, 0, last, "cobblestone")
    b.fill(1, 0, 2, w - 2, 0, last - 1, "oak_planks")
    b.fill(1, 1, 2, w - 2, 3, last - 1, "air")
    b.fill(0, 1, 1, w - 1, 3, 1, "oak_planks")
    b.fill(0, 1, last, w - 1, 3, last, "oak_planks")
    b.fill(0, 1, 1, 0, 3, last, "oak_planks")
    b.fill(w - 1, 1, 1, w - 1, 3, last, "oak_planks")
    for x in (0, w - 1):
        for z in (1, last):
            b.fill(x, 1, z, x, 3, z, "oak_log", axis="y")
    # windows: panes in the side walls run north-south, in the end walls east-west
    for z in range(3, last - 1, 3):
        for x in (0, w - 1):
            b.set(x, 2, z, "glass_pane", north=True, south=True, east=False, west=False, waterlogged=False)
    for x in (1, w - 2):
        b.set(x, 2, 1, "glass_pane", east=True, west=True, north=False, south=False, waterlogged=False)
    b.set(3, 2, last, "glass_pane", east=True, west=True, north=False, south=False, waterlogged=False)
    # door
    for y, half in ((1, "lower"), (2, "upper")):
        b.set(3, y, 1, "oak_door", facing="south", half=half, hinge="left", open=False, powered=False)
    # roof: a plank ceiling and a slab cap with an overhang
    b.fill(0, 4, 1, w - 1, 4, last, "oak_planks")
    b.fill(1, 5, 2, w - 2, 5, last - 1, "oak_slab", type="bottom", waterlogged=False)
    # furniture
    b.set(1, 1, last - 1, "chest", facing="east", type="single", waterlogged=False)
    b.set(w - 2, 1, last - 1, "crafting_table")
    b.set(3, 3, (1 + last) // 2, "lantern", hanging=True, waterlogged=False)
    for i in range(beds):
        z = 2 + i * 3
        b.set(w - 2, 1, z, "red_bed", facing="south", part="foot", occupied=False)
        b.set(w - 2, 1, z + 1, "red_bed", facing="south", part="head", occupied=False)
    b.save(f"hamlet/{name}")


def stall():
    """An open market stall with a wool awning and two barrels."""
    b = Build(5, 4, 5)
    b.set(2, 0, 0, "cobblestone")
    b.jigsaw(2, 1, 0, "north", name="bobquest:building")
    b.fill(0, 0, 1, 4, 0, 4, "oak_planks")
    b.fill(0, 1, 1, 4, 2, 4, "air")
    for x, z in [(0, 1), (4, 1), (0, 4), (4, 4)]:
        b.set(x, 1, z, "oak_fence")
        b.set(x, 2, z, "oak_fence")
    b.fill(0, 3, 1, 4, 3, 4, "red_wool")
    b.fill(1, 1, 3, 3, 1, 3, "oak_slab", type="top", waterlogged=False)
    b.set(1, 1, 4, "barrel", facing="up", open=False)
    b.set(3, 1, 4, "barrel", facing="up", open=False)
    b.save("hamlet/stall")


BUILDS = [square, street, crossroads, street_end, lambda: house("house_small", 8, 1),
          lambda: house("house_long", 12, 2), stall]

if __name__ == "__main__":
    for build in BUILDS:
        build()
