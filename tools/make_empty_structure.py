"""Writes an all-air structure template for GameTests.

Usage: python make_empty_structure.py <out.nbt> [x y z]   (default 3 3 3)
"""
import gzip, struct, sys

def s(v): b = v.encode(); return struct.pack('>H', len(b)) + b
def tag(t, name, payload): return bytes([t]) + s(name) + payload
def i(v): return struct.pack('>i', v)
def int_list(vals): return bytes([3]) + i(len(vals)) + b''.join(i(v) for v in vals)
def compound(*entries): return b''.join(entries) + b'\x00'
def comp_list(items): return bytes([10]) + i(len(items)) + b''.join(items)

DATA_VERSION = 3955  # Minecraft 1.21.1
sx, sy, sz = (int(v) for v in sys.argv[2:5]) if len(sys.argv) >= 5 else (3, 3, 3)
blocks = [compound(tag(9, 'pos', int_list([x, y, z])), tag(3, 'state', i(0)))
          for x in range(sx) for y in range(sy) for z in range(sz)]
root = tag(10, '', compound(
    tag(3, 'DataVersion', i(DATA_VERSION)),
    tag(9, 'size', int_list([sx, sy, sz])),
    tag(9, 'palette', comp_list([compound(tag(8, 'Name', s('minecraft:air')))])),
    tag(9, 'blocks', comp_list(blocks)),
    tag(9, 'entities', comp_list([])),
))
with gzip.open(sys.argv[1], 'wb') as f:
    f.write(root)
