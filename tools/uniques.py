"""Draws the textures of the unique items (gear/Unique.java) and writes their item models.

Each texture is a 16x16 grid of letters, one colour per letter. Edit a grid and rerun:
    python tools/uniques.py                  write the textures and models
    python tools/uniques.py preview.png      also write one enlarged picture of them all
"""
import json
import struct
import sys
import zlib
from pathlib import Path

ASSETS = Path(__file__).resolve().parent.parent / "src/main/resources/assets/bobquest"

# Pale evening-gold blade, winged gold guard, violet stones.
VESPER = ({"o": "4a3564", "w": "fffbe6", "l": "fbe7a1", "m": "dfab52", "d": "2a1b3d", "g": "f7cf5c", "G": "a86a24",
           "h": "6d4630", "H": "3d2418", "p": "c79bf2", "P": "7d48b5"}, """
.............ooo
............owwo
...........owwlo
..........owwlmd
.........owwlmd.
........owwlmd..
.gg....owwlmd...
.Ggg..owwlmd....
..GggowwlmdG....
...GgpwwlmG.....
....PPpmgG......
....hPGGgg......
...hH..GGgg.....
.ohH.....GG.....
opP.............
oPo.............
""")

# A short blackened blade with one bright edge, and a red wrap.
QUIET_WORD = ({"o": "14161c", "e": "c9d3dc", "b": "6c7786", "k": "3b434f", "s": "8d97a3", "S": "4b5360",
               "r": "b0303a", "R": "6b1823"}, """
................
................
............ooo.
...........oeeo.
..........oebko.
.........oebko..
........oebko...
.......oebko....
..ss..oebko.....
..Sss.ebko......
...SssSko.......
....rSSs........
...rRoSss.......
..rRo..SS.......
.ssR............
.So.............
""")

# A double-bitted axe of dark stone, cracked through with heat, on an iron-shod haft.
UPHEAVAL = ({"o": "1b1a20", "a": "8b8d97", "b": "5d5f6b", "c": "3f404b", "f": "ff9a2e", "F": "ffd75e", "n": "c24a12",
             "h": "8a6238", "H": "5f3f20", "d": "2b1a0c", "i": "b9bec7", "I": "6f757f"}, """
.......ooo......
......oaabo.ii..
.....oaabfoiIo..
.....oabnFbIo...
.....obbfnhHfbo.
.....ocbbhHnFbo.
......ocHHdfnbbo
.......hHdobbfbo
......hHd.ocbbbo
.....hHd...occo.
....hHd.....oo..
...hHd..........
..iId...........
.iIo............
.Io.............
................
""")

# A broad, mossy grave spade with a bone shaft and a crossbar grip.
SEXTONS_SPADE = ({"o": "1d2420", "a": "c3cdc6", "b": "8b9890", "e": "5d6a63", "m": "6f9a3f", "M": "47692a",
                  "n": "ece4c8", "N": "bdb08a", "k": "5c5138"}, """
................
...........oooo.
.........ooabbbo
........oabbbmbo
.......oabbbmMbo
.......oabbbbbao
.......oebbmbaeo
.......oNebMbeo.
.......nNkeeeo..
......nNk.ooo...
.....nNk........
.nn.nNk.........
.NnnNk..........
..NNnk..........
...kNnn.........
....kNk.........
""")

# Brass head whose points burn like candle flames, on a shaft of dripping wax.
CANDLEJACK = ({"o": "3a2410", "a": "f2cf74", "b": "cf9a3c", "c": "93621f", "f": "f2801f", "y": "ffe97a", "Y": "fffbd9",
               "w": "f6ecd2", "W": "d3c19a", "k": "7d6a48", "h": "7a5230", "H": "4a2e18"}, """
................
....f...........
...fy.oooo......
..fyYyaaabohh...
...fffccbbabHo..
......ooocabao..
.........wWcabo.
........wWkocbo.
.......wWk..oco.
......wwk...obo.
.....wWkw...oaf.
....wWk.....fyf.
...wwk.....fyYy.
..wWkw......fyf.
..Wk.........f..
................
""")

# A tall night-blue bow with silver horns and a gold eye at the grip. Bows are symmetric about the diagonal,
# so only the half at and right of it counts; the other half is mirrored.
BOW = {"L": "16243f", "A": "4d78b8", "B": "2f5288", "D": "0c1426", "t": "e6edf5", "T": "97a5b8", "s": "7d8794",
       "G": "f4c542", "g": "a8741c", "F": "ffe27a", "W": "f4c542", "w": "c9cfd8", "q": "8a6238"}
LONGWATCH = (BOW, """
.............tt.
.........LLLLTTt
......LLLABABDT.
....LLABBDDDDs..
....GgBDD...s...
.....GgD...s....
......D...s.....
.........s......
........s.......
""")
PULLS = [(BOW, """
................
.FW.............
..w.........LLt.
...q..LLLLLABTTt
....qLABABBDDDT.
.....GgBDD....s.
......gD.....s..
.......q.....s..
........q...s...
.........q.s....
..........s.....
"""), (BOW, """
................
................
..FW........LLt.
...w...LLLLLABTt
....qLLABABBDDT.
.....GgBDDDD..s.
......gD......s.
.......q.....s..
........q....s..
.........q..s...
..........q.s...
...........s....
"""), (BOW, """
................
................
................
...FW...LLLLLLt.
....wLLLABABABTt
.....GgBBDDDDDT.
......gBD.....s.
.......q......s.
........q....s..
.........q...s..
..........q..s..
...........qs...
............s...
""")]


def pixels(texture, mirrored=False):
    palette, grid = texture
    rows = [row.ljust(16, ".") for row in grid.strip("\n").split("\n")]
    rows += ["." * 16] * (16 - len(rows))
    assert len(rows) == 16 and all(len(row) == 16 for row in rows), rows
    if mirrored:
        rows = ["".join(rows[min(x, y)][max(x, y)] for x in range(16)) for y in range(16)]
    return [[(0, 0, 0, 0) if c == "." else (*bytes.fromhex(palette[c]), 255) for c in row] for row in rows]


def write_png(path, rows):
    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))
    raw = b"".join(b"\0" + b"".join(bytes(p) for p in row) for row in rows)
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", len(rows[0]), len(rows), 8, 6, 0, 0, 0))
                     + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))


def write_model(name, model):
    (ASSETS / f"models/item/{name}.json").write_text(json.dumps(model, indent=2) + "\n", newline="\n")


def preview(path, textures, scale=14, columns=5):
    """Every texture enlarged, on the grey of an inventory slot."""
    cell = 16 * scale + scale * 2
    rows = [[(139, 139, 139, 255)] * (cell * columns) for _ in range(cell * -(-len(textures) // columns))]
    for i, texture in enumerate(textures.values()):
        left, top = i % columns * cell + scale, i // columns * cell + scale
        for y in range(16 * scale):
            for x in range(16 * scale):
                if texture[y // scale][x // scale][3]:
                    rows[top + y][left + x] = texture[y // scale][x // scale]
    write_png(path, rows)


def main():
    textures = {"vesper": pixels(VESPER), "quiet_word": pixels(QUIET_WORD), "upheaval": pixels(UPHEAVAL),
                "sextons_spade": pixels(SEXTONS_SPADE), "candlejack": pixels(CANDLEJACK)}
    for name in textures:
        write_model(name, {"parent": "minecraft:item/handheld", "textures": {"layer0": f"bobquest:item/{name}"}})

    textures["longwatch"] = pixels(LONGWATCH, True)
    # The vanilla bow gives the way it is held; gear/Unique's bow has the same pull and pulling properties.
    overrides = [{"predicate": {"pulling": 1, **pull}, "model": f"bobquest:item/longwatch_pulling_{i}"}
                 for i, pull in enumerate([{}, {"pull": 0.65}, {"pull": 0.9}])]
    write_model("longwatch", {"parent": "minecraft:item/bow", "textures": {"layer0": "bobquest:item/longwatch"}, "overrides": overrides})
    for i, pull in enumerate(PULLS):
        name = f"longwatch_pulling_{i}"
        textures[name] = pixels(pull, True)
        write_model(name, {"parent": "bobquest:item/longwatch", "textures": {"layer0": f"bobquest:item/{name}"}})

    for name, rows in textures.items():
        write_png(ASSETS / f"textures/item/{name}.png", rows)
    if len(sys.argv) > 1:
        preview(Path(sys.argv[1]), textures)
    print(f"wrote {len(textures)} textures")


if __name__ == "__main__":
    main()
