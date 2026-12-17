"""Shared helpers for the ST-11 final builds (st11_final.py): reward chests with loot tables, guard mobs with a hitbox
space check, room registration and an interior 'fitter' that never blocks the walking route.

The fitter protects every cell a player needs: the shortest walking path (st11_metrics.walk_check) from the entrance
to each reward, widened by one block and three blocks high, plus any cells registered by hand (doors, stair heads).
Interior pieces are only placed into air cells outside that protected set, so furnishing a room cannot cut a route;
st11_final re-runs the walk check on the finished build anyway.
"""
import math

from st11_lib import AIR, S, short
import st11_metrics as metrics

LOOT = 'moreminecrafts:chests/st11/'

# hitbox (width, height) of every guard kind, from NewMobEntities (elites) and vanilla
HITBOX = {
    'moreminecrafts:basalt_colossus_golem': (1.8, 2.8),
    'moreminecrafts:magma_wyrm_guard': (2.0, 3.0),
    'moreminecrafts:crimson_pyre_executioner': (1.2, 2.6),
    'moreminecrafts:magma_core_siege_golem': (2.2, 3.0),
    'moreminecrafts:ember_blaze_hound': (1.3, 1.6),
    'moreminecrafts:piglin_bastion_executioner': (1.1, 2.0),
    'moreminecrafts:crimson_nether_golem': (1.8, 2.5),
    'minecraft:wither_skeleton': (0.7, 2.4),
    'minecraft:strider': (0.9, 1.7),
}

ELITES = {'moreminecrafts:basalt_colossus_golem', 'moreminecrafts:crimson_pyre_executioner',
          'moreminecrafts:magma_wyrm_guard', 'moreminecrafts:magma_core_siege_golem',
          'moreminecrafts:crimson_nether_golem'}   # NewMobEntities.ELITE_IDS on main

FACE = {'north': (0, -1), 'south': (0, 1), 'east': (1, 0), 'west': (-1, 0)}


def setup(B, final_id, title):
    """Attach the final-build lists to a Build."""
    B.final_id, B.final_title = final_id, title
    B.chests, B.guards, B.fin_rooms, B.protect, B.notes = [], [], [], set(), []
    return B


# ------------------------------------------------------------------ rewards
def chest(B, pos, facing, table, role, note=''):
    """Place (or replace) a single chest that rolls `table` (moreminecrafts:chests/st11/<table>) when first opened."""
    x, y, z = pos
    B.set(x, y, z, S('chest', facing=facing, type='single', waterlogged='false'))
    B.chests = [c for c in B.chests if tuple(c['pos']) != (x, y, z)]
    B.chests.append({'pos': [x, y, z], 'facing': facing, 'table': LOOT + table, 'role': role, 'note': note})


def drop_vaults(B):
    """The final builds use no vault blocks (no trial keys in the Nether); returns the old vault positions."""
    found = sorted(p for p, s in B.b.items() if s != AIR and short(s) == 'vault')
    for p in found:
        B.set(*p, AIR)
    return found


# ------------------------------------------------------------------ guards
def _span(c, w):
    lo, hi = c - w / 2.0, c + w / 2.0
    return list(range(math.floor(lo + 1e-6), math.ceil(hi - 1e-6)))


def place_box(x, z, w):
    """Entity centre for a mob of width w standing on block column (x, z): .5 for narrow mobs, the block corner when
    that keeps the box inside fewer blocks (2-wide mobs). Returns (cx, cz, xs, zs) with the blocks the box overlaps."""
    best = None
    for off in (0.5, 0.0, 1.0):
        cx, cz = x + off, z + off
        xs, zs = _span(cx, w), _span(cz, w)
        k = (len(xs) * len(zs), abs(off - 0.5))
        if best is None or k < best[0]:
            best = (k, (cx, cz, xs, zs))
    return best[1]


def guard(B, entity, pos, room, note='', on_lava=False, extra=None):
    """Template entity (persistent). pos = (x, y, z): the block column the mob stands in, y = its feet block."""
    w, h = HITBOX[entity]
    x, y, z = pos
    cx, cz, xs, zs = place_box(x, z, w)
    get = metrics.make_world(B.b)
    blocked = [(bx, by, bz) for bx in xs for bz in zs for by in range(y, y + math.ceil(h - 1e-6))
               if not metrics.passable(get(bx, by, bz))]
    if on_lava:
        floor_ok = all(short(get(bx, y - 1, bz)) == 'lava' for bx in xs for bz in zs)
    else:
        floor_ok = any(metrics.standable(get(bx, y - 1, bz)) for bx in xs for bz in zs)
    nbt = {'id': (8, entity), 'PersistenceRequired': (1, 1)}
    if extra:
        nbt.update(extra)
    B.guards.append({'entity': entity, 'elite': entity in ELITES, 'pos': [cx, float(y), cz], 'block_pos': [x, y, z], 'room': room, 'note': note,
                     'hitbox': [w, h], 'box_blocks': [len(xs), math.ceil(h - 1e-6), len(zs)],
                     'space_clear': not blocked, 'blocked_cells': [list(p) for p in blocked[:6]],
                     'floor_ok': floor_ok, 'nbt': nbt})


# ------------------------------------------------------------------ rooms
def room(B, name, ko, kind, rect, fy, test=None, note=''):
    """rect = (x0, z0, x1, z1) inclusive; measured on the finished build like st11_kit.reg_room."""
    x0, z0, x1, z1 = rect
    B.fin_rooms.append({'name': name, 'label_ko': ko, 'kind': kind, 'floor_y': fy,
                        'rect': [min(x0, x1), min(z0, z1), max(x0, x1), max(z0, z1)], 'test': test, 'note': note})


# ------------------------------------------------------------------ fitter
def protect_routes(B, entrance, goals, widen=1, height=3):
    """Protect the shortest walking path to every goal (widened, `height` blocks of head room)."""
    w = metrics.walk_check(B.b, entrance, goals)
    for g in goals:
        if not w[g]['reachable']:
            raise AssertionError('%s: %s not reachable before furnishing' % (B.final_id, g))
        for (x, y, z) in w[g]['path']:
            for dx in range(-widen, widen + 1):
                for dz in range(-widen, widen + 1):
                    for k in range(-1, height):
                        B.protect.add((x + dx, y + k, z + dz))
    return w


def protect_box(B, x0, y0, z0, x1, y1, z1):
    for x in range(min(x0, x1), max(x0, x1) + 1):
        for y in range(min(y0, y1), max(y0, y1) + 1):
            for z in range(min(z0, z1), max(z0, z1) + 1):
                B.protect.add((x, y, z))


def free(B, x, y, z):
    return (x, y, z) not in B.protect and B.b.get((x, y, z), AIR) == AIR


def put(B, x, y, z, st):
    """Place only into a free (air, unprotected) cell. Returns True when placed."""
    if not free(B, x, y, z):
        return False
    B.set(x, y, z, st)
    return True


def put_all(B, cells):
    """All-or-nothing: place [(x, y, z, state)...] only if every cell is free."""
    if not all(free(B, x, y, z) for (x, y, z, _) in cells):
        return False
    for (x, y, z, st) in cells:
        B.set(x, y, z, st)
    return True


def tiles(cells, tile=3):
    """Group floor cells into the same 3x3 tiles room_metrics uses."""
    if not cells:
        return {}
    x0 = min(c[0] for c in cells); z0 = min(c[1] for c in cells)
    out = {}
    for (x, z) in cells:
        out.setdefault(((x - x0) // tile, (z - z0) // tile), []).append((x, z))
    return out


def room_cells(B, r):
    x0, z0, x1, z1 = r['rect']
    return metrics.mask_rect(B.b, x0, z0, x1, z1, r['floor_y'], r['test'])


def tile_has_equipment(B, cells, fy, height=4):
    for (x, z) in cells:
        for y in range(fy + 1, fy + height + 1):
            st = B.b.get((x, y, z), AIR)
            if st != AIR and not any(w in short(st) for w in metrics.DECOR_WORDS):
                return True
    return False


def fill_tiles(B, r, kit, seed=0, share=0.62, wall_first=True):
    """Give tiles of room r a piece from `kit` until `share` of its tiles hold equipment. kit: list of callables
    f(B, x, fy, z, h) -> bool placing one piece at floor cell (x, z). Wall-side cells are tried first so the room
    keeps an open middle."""
    fy = r['floor_y']
    cells = room_cells(B, r)
    cellset = set(cells)
    groups = tiles(cells)
    keys = sorted(groups)
    have = sum(1 for k in keys if tile_has_equipment(B, groups[k], fy))
    need = math.ceil(share * len(keys))
    order = sorted(keys, key=lambda k: _h(k[0], k[1], seed))
    i = 0
    for k in order:
        if have >= need:
            break
        if tile_has_equipment(B, groups[k], fy):
            continue
        cs = groups[k]
        if wall_first:
            cs = sorted(cs, key=lambda c: (sum((c[0] + dx, c[1] + dz) in cellset for dx, dz in FACE.values()), _h(c[0], c[1], seed + 1)))
        done = False
        for (x, z) in cs:
            for j in range(len(kit)):
                f = kit[(i + j) % len(kit)]
                if f(B, x, fy, z, _h(x, z, seed + 2)):
                    done = True
                    i += 1
                    break
            if done:
                break
        if done:
            have += 1
    return have, len(keys)


def _h(a, b, salt):
    v = (a * 73856093) ^ (b * 19349663) ^ (salt * 83492791)
    v = (v ^ (v >> 13)) * 1274126177 & 0xFFFFFFFF
    return ((v ^ (v >> 16)) & 0xFFFFFF) / float(0x1000000)


# ------------------------------------------------------------------ small pieces (kit entries)
def one(state, dy=1):
    def f(B, x, fy, z, h):
        return put(B, x, fy + dy, z, state)
    return f


def stack(*states):
    """States from the floor up."""
    def f(B, x, fy, z, h):
        return put_all(B, [(x, fy + 1 + i, z, st) for i, st in enumerate(states)])
    return f


def overhead(state, y_off=4, length=1):
    """Something hanging from the ceiling: `length` cells ending y_off above the floor (head room kept)."""
    def f(B, x, fy, z, h):
        if not all(free(B, x, fy + k, z) for k in (1, 2, 3)):
            return False
        return put_all(B, [(x, fy + y_off - i, z, st) for i, st in enumerate([state] * length)])
    return f


def pair(a, b, axis='x'):
    def f(B, x, fy, z, h):
        dx, dz = (1, 0) if axis == 'x' else (0, 1)
        return put_all(B, [(x, fy + 1, z, a), (x + dx, fy + 1, z + dz, b)])
    return f


def chain_post(B, x, z, y_top, y_bottom):
    for y in range(y_bottom, y_top + 1):
        put(B, x, y, z, S('iron_chain', axis='y'))


def guard_first(B, entity, room, candidates, note='', **kw):
    """Try candidate feet positions in order; keep the first with a clear hitbox and a floor (else the last try,
    recorded as blocked so the build fails loudly)."""
    for i, pos in enumerate(candidates):
        guard(B, entity, pos, room, note, **kw)
        g = B.guards[-1]
        if g['space_clear'] and g['floor_ok']:
            return g
        if i < len(candidates) - 1:
            B.guards.pop()
    return B.guards[-1]


def rename_views(B, prefix, keep=None):
    """Final views get their own prefix so capture files never collide with the candidates'."""
    out = []
    for v in B.views:
        if keep is not None and v['name'].split('-', 1)[1] not in keep:
            continue
        out.append(dict(v, name=prefix + v['name'][v['name'].index('-'):]))
    B.views = out
