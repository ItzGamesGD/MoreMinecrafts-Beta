"""Shared voxel/NBT helpers for the ST-11 Nether lava-sea structure candidates (design mock-ups only).

Authored frame used by every candidate:
  x = east, y = up, z = south; y = 0 is the TOP lava block of the Nether lava sea (world y 31), so the first
  walkable air layer above the lava is y = 1. The approach is always from +z (south).

Templates follow the repository's 26.3 format (DataVersion 5023, palette entries {id, properties},
blocks {pos, state[, nbt]}, entities []). Python stdlib only.
"""
import gzip, hashlib, json, math, struct
from pathlib import Path

DATA_VERSION = 5023
AIR = 'minecraft:air'

# Blocks that need a block entity tag in the template (id only; the game fills defaults).
BLOCK_ENTITIES = {'chest', 'trapped_chest', 'barrel', 'vault', 'campfire', 'soul_campfire', 'blast_furnace', 'smoker',
                  'furnace', 'brewing_stand', 'lectern', 'decorated_pot', 'bell'}

PARTIAL_WORDS = ('stairs', 'slab', 'wall', 'fence', 'pane', 'bars', 'chain', 'lantern', 'campfire', 'torch', 'button',
                 'trapdoor', 'door', 'carpet', 'candle', 'chest', 'anvil', 'cauldron', 'vault', 'air', 'lava', 'fire',
                 'rod', 'sign', 'banner', 'head', 'skull', 'pressure', 'rail', 'ladder', 'vine', 'roots', 'fungus',
                 'sprouts', 'flower', 'pot', 'hopper', 'bell', 'grindstone', 'lectern', 'brewing', 'enchanting',
                 'pointed', 'cluster', 'bud', 'heavy_core', 'lever', 'conduit', 'glass_pane', 'scaffolding')


def S(name, **props):
    """Block-state string. S('lantern', hanging='true') -> 'minecraft:lantern[hanging=true]'."""
    full = name if ':' in name else 'minecraft:' + name
    if not props:
        return full
    return full + '[' + ','.join('%s=%s' % (k, str(v).lower()) for k, v in sorted(props.items())) + ']'


def parse_state(text):
    if '[' not in text:
        return text, {}
    name, rest = text.split('[', 1)
    return name, dict(p.split('=', 1) for p in rest.rstrip(']').split(',') if p)


def state_str(name, props):
    return name + ('[' + ','.join('%s=%s' % kv for kv in sorted(props.items())) + ']' if props else '')


def short(state):
    return parse_state(state)[0].split(':', 1)[1]


def is_full(state):
    if state is None or state == AIR:
        return False
    n = short(state)
    return not any(w in n for w in PARTIAL_WORDS)


def h3(x, y, z, salt=0):
    """Deterministic hash -> [0, 1)."""
    v = (x * 73856093) ^ (y * 19349663) ^ (z * 83492791) ^ (salt * 2654435761)
    v = (v ^ (v >> 13)) * 1274126177 & 0xFFFFFFFF
    v ^= v >> 16
    return (v & 0xFFFFFF) / float(0x1000000)


def mix(options, salt=0):
    """Weighted texture mix: mix([(state, w), ...]) -> callable(x, y, z) -> state (deterministic per position)."""
    total = float(sum(w for _, w in options))

    def f(x, y, z):
        r = h3(x, y, z, salt) * total
        for s, w in options:
            r -= w
            if r < 0:
                return s
        return options[-1][0]
    return f


def _res(s, x, y, z):
    return s(x, y, z) if callable(s) else s


class Build:
    def __init__(self, cid, title):
        self.cid, self.title = cid, title
        self.b = {}
        self.views = []
        self.markers = {}

    # ---------------------------------------------------------------- primitives
    def set(self, x, y, z, s, keep=False):
        p = (int(x), int(y), int(z))
        if keep and self.b.get(p, AIR) != AIR:
            return
        st = _res(s, *p)
        if st is None:
            return
        self.b[p] = st

    def get(self, x, y, z):
        return self.b.get((int(x), int(y), int(z)))

    def clear(self, x, y, z):
        self.b[(int(x), int(y), int(z))] = AIR

    def box(self, x0, y0, z0, x1, y1, z1, s, keep=False):
        for x in range(min(x0, x1), max(x0, x1) + 1):
            for y in range(min(y0, y1), max(y0, y1) + 1):
                for z in range(min(z0, z1), max(z0, z1) + 1):
                    self.set(x, y, z, s, keep)

    def shell(self, x0, y0, z0, x1, y1, z1, s, floor=True, ceil=True):
        for x in range(x0, x1 + 1):
            for y in range(y0, y1 + 1):
                for z in range(z0, z1 + 1):
                    edge = x in (x0, x1) or z in (z0, z1) or (floor and y == y0) or (ceil and y == y1)
                    self.set(x, y, z, s if edge else AIR)

    def region(self, test, x0, y0, z0, x1, y1, z1, s, keep=False):
        for x in range(x0, x1 + 1):
            for y in range(y0, y1 + 1):
                for z in range(z0, z1 + 1):
                    if test(x, y, z):
                        self.set(x, y, z, s, keep)

    def ellipsoid(self, cx, cy, cz, rx, ry, rz, s, hollow=0.0, keep=False, clip=None):
        for x in range(int(math.floor(cx - rx)), int(math.ceil(cx + rx)) + 1):
            for y in range(int(math.floor(cy - ry)), int(math.ceil(cy + ry)) + 1):
                for z in range(int(math.floor(cz - rz)), int(math.ceil(cz + rz)) + 1):
                    d = ((x - cx) / rx) ** 2 + ((y - cy) / ry) ** 2 + ((z - cz) / rz) ** 2
                    if d <= 1.0 and (clip is None or clip(x, y, z)):
                        if hollow and d < (1.0 - hollow) ** 2:
                            continue
                        self.set(x, y, z, s, keep)

    def cyl(self, cx, cz, r, y0, y1, s, hollow=False, keep=False):
        R = r + 0.35
        for x in range(int(cx - r) - 1, int(cx + r) + 2):
            for z in range(int(cz - r) - 1, int(cz + r) + 2):
                d = math.hypot(x - cx, z - cz)
                if d <= R:
                    edge = d > R - 1.15
                    for y in range(y0, y1 + 1):
                        if hollow and not edge:
                            self.set(x, y, z, AIR)
                        else:
                            self.set(x, y, z, s, keep)

    def disk(self, cx, y, cz, r, s, keep=False):
        self.cyl(cx, cz, r, y, y, s, keep=keep)

    def octo(self, cx, cz, r, y0, y1, s, hollow=False, keep=False):
        """Regular-ish octagon prism, 'radius' r (half width)."""
        for x in range(int(cx - r) - 1, int(cx + r) + 2):
            for z in range(int(cz - r) - 1, int(cz + r) + 2):
                dx, dz = abs(x - cx), abs(z - cz)
                if max(dx, dz) <= r and dx + dz <= r * 1.42:
                    edge = max(dx, dz) >= r - 0.5 or dx + dz >= r * 1.42 - 1.0
                    for y in range(y0, y1 + 1):
                        if hollow and not edge:
                            self.set(x, y, z, AIR)
                        else:
                            self.set(x, y, z, s, keep)

    @staticmethod
    def in_octo(dx, dz, r):
        dx, dz = abs(dx), abs(dz)
        return max(dx, dz) <= r and dx + dz <= r * 1.42

    def line(self, p0, p1, s, r=0.5, keep=False, step=0.25):
        (x0, y0, z0), (x1, y1, z1) = p0, p1
        n = max(1, int(math.dist(p0, p1) / step))
        done = set()
        for i in range(n + 1):
            t = i / n
            cx, cy, cz = x0 + (x1 - x0) * t, y0 + (y1 - y0) * t, z0 + (z1 - z0) * t
            ir = int(math.ceil(r))
            for x in range(int(math.floor(cx)) - ir, int(math.floor(cx)) + ir + 2):
                for y in range(int(math.floor(cy)) - ir, int(math.floor(cy)) + ir + 2):
                    for z in range(int(math.floor(cz)) - ir, int(math.floor(cz)) + ir + 2):
                        if (x, y, z) in done:
                            continue
                        if (x - cx) ** 2 + (y - cy) ** 2 + (z - cz) ** 2 <= r * r:
                            done.add((x, y, z))
                            self.set(x, y, z, s, keep)

    def polyline(self, pts, s, r=0.5, keep=False):
        for a, b in zip(pts, pts[1:]):
            self.line(a, b, s, r, keep)

    def chain(self, x, z, y_top, y_bottom, s=None):
        st = s or S('iron_chain', axis='y')
        for y in range(min(y_top, y_bottom), max(y_top, y_bottom) + 1):
            self.set(x, y, z, st)

    def hanging_lantern(self, x, y_anchor, z, length=2, soul=False):
        """Chain of `length` below an anchor block at y_anchor, lantern at the end."""
        for i in range(1, length + 1):
            self.set(x, y_anchor - i, z, S('iron_chain', axis='y'))
        self.set(x, y_anchor - length - 1, z, S('soul_lantern' if soul else 'lantern', hanging='true'))

    def spiral(self, cx, cz, r_in, r_out, y0, y1, step_block, slab_bottom, slab_top, turn=16, ccw=False, core=None):
        """Spiral ramp of half-slab steps around (cx, cz): each step rises 0.5, one full turn = `turn` steps."""
        steps = int((y1 - y0) * 2)
        for t in range(steps + 1):
            a = (t / turn) * 2 * math.pi * (-1 if ccw else 1)
            yh = y0 + t * 0.5
            y = int(math.floor(yh))
            top = (yh - y) >= 0.5
            for rr in [r_in + k * 0.5 for k in range(int((r_out - r_in) * 2) + 1)]:
                for da in (-0.18, 0.0, 0.18):
                    x = int(round(cx + rr * math.cos(a + da)))
                    z = int(round(cz + rr * math.sin(a + da)))
                    self.set(x, y, z, slab_top if top else slab_bottom)
                    for k in range(1, 4):
                        self.clear(x, y + k, z)
        if core:
            self.cyl(cx, cz, max(0, r_in - 1), y0, y1, core)

    def view(self, name, kind, eye, look, note=''):
        self.views.append({'name': name, 'kind': kind, 'eye': list(eye), 'look': list(look), 'note': note})

    def mark(self, key, value):
        self.markers[key] = value

    # ---------------------------------------------------------------- post passes
    def connect(self):
        """Fill wall / pane / bars / fence connection properties from neighbours (vanilla-like, simplified)."""
        out = {}
        for p, st in self.b.items():
            name, props = parse_state(st)
            n = name.split(':', 1)[1]
            kind = 'wall' if n.endswith('_wall') else 'pane' if (n.endswith('_pane') or n == 'iron_bars') else \
                'fence' if n.endswith('_fence') else None
            if not kind:
                continue
            x, y, z = p
            sides = {}
            for d, (dx, dz) in {'north': (0, -1), 'south': (0, 1), 'west': (-1, 0), 'east': (1, 0)}.items():
                nb = self.b.get((x + dx, y, z + dz))
                nn = short(nb) if nb and nb != AIR else ''
                same = (kind == 'wall' and nn.endswith('_wall')) or \
                       (kind == 'pane' and (nn.endswith('_pane') or nn == 'iron_bars')) or \
                       (kind == 'fence' and nn.endswith('_fence')) or nn.endswith('fence_gate')
                sides[d] = same or is_full(nb)
            if kind == 'wall':
                for d, c in sides.items():
                    props[d] = 'low' if c else 'none'
                above = self.b.get((x, y + 1, z))
                straight = (sides['north'] and sides['south'] and not sides['east'] and not sides['west']) or \
                           (sides['east'] and sides['west'] and not sides['north'] and not sides['south'])
                an = short(above) if above and above != AIR else ''
                props['up'] = 'false' if straight and not any(w in an for w in ('lantern', 'torch', 'wall', 'campfire', 'candle')) else 'true'
            else:
                for d, c in sides.items():
                    props[d] = 'true' if c else 'false'
            props.setdefault('waterlogged', 'false')
            out[p] = state_str(name, props)
        self.b.update(out)

    def seal_below_lava(self, s):
        """Explicit air at or under the lava top (y <= 0) is a dry pocket: close every face that would open onto
        world lava (a position the template leaves untouched), so the pocket cannot flood after placement."""
        sealed = 0
        for (x, y, z), st in list(self.b.items()):
            if st != AIR or y > 0:
                continue
            for dx, dy, dz in ((1, 0, 0), (-1, 0, 0), (0, 0, 1), (0, 0, -1), (0, 1, 0), (0, -1, 0)):
                q = (x + dx, y + dy, z + dz)
                if q[1] <= 0 and q not in self.b:
                    self.b[q] = _res(s, *q)
                    sealed += 1
        return sealed

    # ---------------------------------------------------------------- export
    def bounds(self):
        xs = [p[0] for p in self.b]; ys = [p[1] for p in self.b]; zs = [p[2] for p in self.b]
        return (min(xs), min(ys), min(zs)), (max(xs), max(ys), max(zs))

    def stats(self):
        solid = {p: s for p, s in self.b.items() if s != AIR}
        counts = {}
        for s in solid.values():
            n = short(s)
            counts[n] = counts.get(n, 0) + 1
        return solid, dict(sorted(counts.items(), key=lambda kv: -kv[1]))


def validate_states(states, report_path):
    """Check every block id and property against the vanilla blocks.json report (generated with --reports)."""
    rep = json.loads(Path(report_path).read_text())
    errors = []
    for st in sorted(states):
        name, props = parse_state(st)
        if name not in rep:
            errors.append('unknown block ' + name)
            continue
        allowed = rep[name].get('properties', {})
        for k, v in props.items():
            if k not in allowed or v not in allowed[k]:
                errors.append('%s: bad property %s=%s' % (name, k, v))
    return errors


# ------------------------------------------------------------------ NBT writer (big-endian, gzip)
def _s(text):
    raw = text.encode('utf-8')
    return struct.pack('>H', len(raw)) + raw


def _payload(kind, value):
    if kind == 3:
        return struct.pack('>i', value)
    if kind == 1:
        return struct.pack('>b', value)
    if kind == 4:
        return struct.pack('>q', value)
    if kind == 5:
        return struct.pack('>f', value)
    if kind == 6:
        return struct.pack('>d', value)
    if kind == 8:
        return _s(value)
    if kind == 10:
        out = b''
        for name, (k, v) in value.items():
            out += bytes([k]) + _s(name) + _payload(k, v)
        return out + b'\x00'
    if kind == 9:
        k, items = value
        return bytes([k]) + struct.pack('>i', len(items)) + b''.join(_payload(k, v) for v in items)
    raise ValueError(kind)


def template_bytes(cells, size, block_nbt=None, entities=None):
    """cells: {(x, y, z) template-frame: state}. Air entries are written (they carve lava/terrain on placement).
    block_nbt: optional {(x, y, z): {key: (tag type, value)}} merged into that block entity's nbt (e.g. a chest's
    LootTable). entities: optional list of (pos (x, y, z) doubles, block_pos (x, y, z), nbt {key: (type, value)}).
    Both default to none, which writes exactly the bytes the candidates always had."""
    palette, lookup, blocks = [], {}, []
    for pos in sorted(cells, key=lambda p: (p[1], p[2], p[0])):
        name, props = parse_state(cells[pos])
        key = state_str(name, props)
        if key not in lookup:
            tag = {'id': (8, name)}
            if props:
                tag['properties'] = (10, {k: (8, v) for k, v in sorted(props.items())})
            lookup[key] = len(palette)
            palette.append(tag)
        entry = {'pos': (9, (3, list(pos))), 'state': (3, lookup[key])}
        if name.split(':', 1)[1] in BLOCK_ENTITIES:
            entry['nbt'] = (10, dict({'id': (8, name)}, **((block_nbt or {}).get(pos) or {})))
        blocks.append(entry)
    root = {'DataVersion': (3, DATA_VERSION), 'size': (9, (3, list(size))), 'palette': (9, (10, palette)),
            'blocks': (9, (10, blocks)),
            'entities': (9, (10, [{'pos': (9, (6, list(p))), 'blockPos': (9, (3, list(bp))), 'nbt': (10, nbt)}
                                  for (p, bp, nbt) in entities]) if entities else (0, []))}
    raw = b'\x0a' + _s('') + _payload(10, root)
    data = bytearray(gzip.compress(raw, compresslevel=9, mtime=0))
    data[9] = 3
    return bytes(data)


def sha256(data):
    return hashlib.sha256(data).hexdigest()


# ------------------------------------------------------------------ rigid rotation (for sinking / tilted pieces)
KEEP_ON_ROTATE = ('chain', 'lantern', 'chest', 'barrel', 'vault', 'campfire', 'cauldron', 'anvil', 'blast_furnace',
                  'smoker', 'bars', 'fence', 'wall', 'hay_block', 'bell', 'grindstone', 'smithing_table', 'crafting_table')


def _flatten(state):
    """Stairs/slabs/trapdoors become their full block when tilted (their facing no longer matches)."""
    if state == AIR:
        return state
    n = short(state)
    for suf, rep in (('_brick_stairs', '_bricks'), ('_brick_slab', '_bricks'), ('_stairs', ''), ('_slab', '')):
        if n.endswith(suf):
            base = n[: -len(suf)] + rep
            base = {'nether_brick': 'nether_bricks', 'red_nether_brick': 'red_nether_bricks', 'crimson': 'crimson_planks',
                    'warped': 'warped_planks', 'polished_blackstone_brick': 'polished_blackstone_bricks',
                    'blackstone': 'blackstone', 'polished_blackstone': 'polished_blackstone'}.get(base, base)
            return 'minecraft:' + base
    return state


def _rot(yaw, pitch, roll):
    cy, sy = math.cos(math.radians(yaw)), math.sin(math.radians(yaw))
    cp, sp = math.cos(math.radians(pitch)), math.sin(math.radians(pitch))
    cr, sr = math.cos(math.radians(roll)), math.sin(math.radians(roll))
    Ry = [[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]]
    Rx = [[1, 0, 0], [0, cp, -sp], [0, sp, cp]]      # pitch about x
    Rz = [[cr, -sr, 0], [sr, cr, 0], [0, 0, 1]]      # roll about z

    def mm(A, Bm):
        return [[sum(A[i][k] * Bm[k][j] for k in range(3)) for j in range(3)] for i in range(3)]
    return mm(Ry, mm(Rx, Rz))


def paste_rotated(dst, src, pivot, yaw=0.0, pitch=0.0, roll=0.0, offset=(0, 0, 0), carve=True):
    """Rotate `src` cells about `pivot` (src coords) and paste into `dst`, translated by `offset`.
    Inverse sampling: every target voxel takes the nearest source voxel, so no holes appear."""
    M = _rot(yaw, pitch, roll)
    MT = [[M[j][i] for j in range(3)] for i in range(3)]
    px, py, pz = pivot
    pts = list(src.b.keys())
    corners = [(x, y, z) for x in (min(p[0] for p in pts), max(p[0] for p in pts))
               for y in (min(p[1] for p in pts), max(p[1] for p in pts))
               for z in (min(p[2] for p in pts), max(p[2] for p in pts))]
    tx, ty, tz = [], [], []
    for (x, y, z) in corners:
        v = (x - px, y - py, z - pz)
        w = [sum(M[i][k] * v[k] for k in range(3)) for i in range(3)]
        tx.append(w[0] + px); ty.append(w[1] + py); tz.append(w[2] + pz)
    for X in range(int(math.floor(min(tx))) - 1, int(math.ceil(max(tx))) + 2):
        for Y in range(int(math.floor(min(ty))) - 1, int(math.ceil(max(ty))) + 2):
            for Z in range(int(math.floor(min(tz))) - 1, int(math.ceil(max(tz))) + 2):
                v = (X - px, Y - py, Z - pz)
                w = [sum(MT[i][k] * v[k] for k in range(3)) for i in range(3)]
                sp = (int(math.floor(w[0] + px + 0.5)), int(math.floor(w[1] + py + 0.5)), int(math.floor(w[2] + pz + 0.5)))
                st = src.b.get(sp)
                if st is None or (st == AIR and not carve):
                    continue
                n = short(st) if st != AIR else ''
                if not any(k in n for k in KEEP_ON_ROTATE):
                    st = _flatten(st)
                dst.set(X + offset[0], Y + offset[1], Z + offset[2], st)
