"""Minimal reader and writer for Minecraft's gzipped NBT, enough for structure templates.

Values map to Python like this: compound -> dict, list -> list, string -> str, int -> Int (or a
plain int), byte/short/long/float/double -> the wrappers below. Reading returns plain ints for
TAG_Int and wrappers for the rest, so a file read and written back is unchanged.
"""
import gzip
import struct


class Byte(int): pass
class Short(int): pass
class Long(int): pass
class Float(float): pass
class Double(float): pass


END, BYTE, SHORT, INT, LONG, FLOAT, DOUBLE, BYTE_ARRAY, STRING, LIST, COMPOUND, INT_ARRAY, LONG_ARRAY = range(13)


def _type_of(v):
    if isinstance(v, Byte) or isinstance(v, bool): return BYTE
    if isinstance(v, Short): return SHORT
    if isinstance(v, Long): return LONG
    if isinstance(v, int): return INT
    if isinstance(v, Float): return FLOAT
    if isinstance(v, float): return DOUBLE
    if isinstance(v, str): return STRING
    if isinstance(v, list): return LIST
    if isinstance(v, dict): return COMPOUND
    raise TypeError(f"can't write {type(v)} as NBT")


def _write(t, v, out):
    if t == BYTE: out += struct.pack(">b", int(v))
    elif t == SHORT: out += struct.pack(">h", v)
    elif t == INT: out += struct.pack(">i", v)
    elif t == LONG: out += struct.pack(">q", v)
    elif t == FLOAT: out += struct.pack(">f", v)
    elif t == DOUBLE: out += struct.pack(">d", v)
    elif t == STRING:
        b = v.encode("utf-8")
        out += struct.pack(">H", len(b)) + b
    elif t == LIST:
        et = _type_of(v[0]) if v else END
        out += bytes([et]) + struct.pack(">i", len(v))
        for e in v:
            _write(et, e, out)
    elif t == COMPOUND:
        for k, e in v.items():
            et = _type_of(e)
            out += bytes([et])
            _write(STRING, k, out)
            _write(et, e, out)
        out += bytes([END])


def _read(t, b, i):
    if t == BYTE: return Byte(struct.unpack_from(">b", b, i)[0]), i + 1
    if t == SHORT: return Short(struct.unpack_from(">h", b, i)[0]), i + 2
    if t == INT: return struct.unpack_from(">i", b, i)[0], i + 4
    if t == LONG: return Long(struct.unpack_from(">q", b, i)[0]), i + 8
    if t == FLOAT: return Float(struct.unpack_from(">f", b, i)[0]), i + 4
    if t == DOUBLE: return Double(struct.unpack_from(">d", b, i)[0]), i + 8
    if t == STRING:
        n = struct.unpack_from(">H", b, i)[0]
        return b[i + 2:i + 2 + n].decode("utf-8"), i + 2 + n
    if t in (BYTE_ARRAY, INT_ARRAY, LONG_ARRAY):
        n = struct.unpack_from(">i", b, i)[0]
        size, fmt = {BYTE_ARRAY: (1, "b"), INT_ARRAY: (4, "i"), LONG_ARRAY: (8, "q")}[t]
        return list(struct.unpack_from(f">{n}{fmt}", b, i + 4)), i + 4 + n * size
    if t == LIST:
        et, n = b[i], struct.unpack_from(">i", b, i + 1)[0]
        i += 5
        out = []
        for _ in range(n):
            v, i = _read(et, b, i)
            out.append(v)
        return out, i
    if t == COMPOUND:
        out = {}
        while b[i] != END:
            et = b[i]
            k, i = _read(STRING, b, i + 1)
            out[k], i = _read(et, b, i)
        return out, i + 1
    raise ValueError(f"unknown NBT tag type {t}")


def load(path):
    b = gzip.decompress(open(path, "rb").read())
    assert b[0] == COMPOUND, f"{path}: not an NBT compound"
    _, i = _read(STRING, b, 1)
    return _read(COMPOUND, b, i)[0]


def save(path, root):
    out = bytearray([COMPOUND])
    _write(STRING, "", out)
    _write(COMPOUND, root, out)
    with open(path, "wb") as f:
        f.write(gzip.compress(bytes(out), mtime=0))


def jigsaws(template):
    """The jigsaw blocks of a structure template: [(pos, orientation, nbt)]."""
    palette = template["palette"]
    out = []
    for block in template["blocks"]:
        state = palette[block["state"]]
        if state["Name"] == "minecraft:jigsaw":
            out.append((tuple(block["pos"]), state.get("Properties", {}).get("orientation"), block.get("nbt", {})))
    return out
