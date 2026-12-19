"""Mechanical checks for ST-11 candidates (round 2 failure criteria). Pure functions over a Build's cell dict.

walk_check  : can a player walk from the entrance marker to a reward marker? Voxel BFS over standing cells:
              feet and head cells passable, the cell under the feet solid (or the feet cell climbable), moves to the
              four neighbours with a rise of at most 1 block (needs head room for the jump) or a drop of at most 3.
              Cells the template does not record are open air above the lava top (y >= 1) and lava at or below it.
room_metrics: for each annotated room, the volume 1-4 blocks above its floor: share of non-air cells, number of
              'equipment' cells (non-air cells that are not decoration: barrels, chests, vaults, stairs, slabs,
              carpets, lanterns, torches, candles) and how evenly the equipment spreads (share of 3x3 floor tiles
              holding any equipment).
"""
from collections import deque

from st11_lib import AIR, short

PASS_WORDS = ('door', 'fence_gate', 'carpet', 'torch', 'button', 'lever', 'sign', 'banner', 'pressure_plate', 'rail',
              'ladder', 'vine', 'roots', 'sprouts', 'flower', 'light', 'scaffolding', 'resin_clump')
NOT_PASS = ('iron_door', 'iron_trapdoor', 'lightning_rod')
CLIMB_WORDS = ('ladder', 'vine', 'scaffolding')
NO_STAND = ('fence', 'wall', 'bars', 'pane', 'chain', 'lantern', 'torch', 'campfire', 'lava', 'fire', 'rod', 'candle',
            'lava_cauldron')
DECOR_WORDS = ('barrel', 'chest', 'vault', 'stairs', 'slab', 'carpet', 'lantern', 'torch', 'candle')


def _name(st):
    return short(st) if st and st != AIR else ''


def make_world(cells):
    def get(x, y, z):
        st = cells.get((x, y, z))
        if st is None:
            return AIR if y >= 1 else 'minecraft:lava'
        return st
    return get


def passable(st):
    if st == AIR:
        return True
    n = _name(st)
    if any(w in n for w in NOT_PASS):
        return False
    return any(w in n for w in PASS_WORDS) and 'lava' not in n


def climbable(st):
    n = _name(st)
    return any(w in n for w in CLIMB_WORDS)


def standable(st):
    if st == AIR:
        return False
    n = _name(st)
    if n == 'lava' or any(w in n for w in NO_STAND):
        return False
    return not passable(st)


def _bounds(cells, pad=3):
    xs = [p[0] for p in cells]; ys = [p[1] for p in cells]; zs = [p[2] for p in cells]
    return (min(xs) - pad, min(ys) - pad, min(zs) - pad), (max(xs) + pad, max(ys) + pad, max(zs) + pad)


def walk_check(cells, start, goals, goal_reach=2, keep_visited=False):
    """BFS from the standing cell nearest `start`. goals: {name: (x, y, z)} target positions (a vault, a chest...).
    A goal counts as reached when a standing cell lies within `goal_reach` blocks horizontally and 1 vertically.
    Returns {'start': cell|None, 'visited': n, name: {'reachable', 'steps', 'path'} ...}."""
    get = make_world(cells)
    (bx0, by0, bz0), (bx1, by1, bz1) = _bounds(cells)

    def ok(x, y, z):
        if not (bx0 <= x <= bx1 and by0 <= y <= by1 and bz0 <= z <= bz1):
            return False
        f, h = get(x, y, z), get(x, y + 1, z)
        if not (passable(f) and passable(h)):
            return False
        return standable(get(x, y - 1, z)) or climbable(f)

    sx, sy, sz = start
    cand = sorted(((abs(dx) + abs(dz) + abs(dy) * 2, (sx + dx, sy + dy, sz + dz)) for dx in range(-4, 5)
                   for dy in range(-4, 5) for dz in range(-4, 5)))
    s = next((p for _, p in cand if ok(*p)), None)
    out = {'start': list(s) if s else None}
    if s is None:
        out['visited'] = 0
        for g in goals:
            out[g] = {'reachable': False, 'steps': None}
        return out
    prev = {s: None}
    q = deque([s])
    while q:
        x, y, z = q.popleft()
        here = get(x, y, z)
        nxt = []
        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            X, Z = x + dx, z + dz
            if ok(X, y, Z):
                nxt.append((X, y, Z))
            if passable(get(x, y + 2, z)) and ok(X, y + 1, Z):
                nxt.append((X, y + 1, Z))
            for drop in (1, 2, 3):
                if not (passable(get(X, y - drop + 1, Z)) and passable(get(X, y + 1, Z))):
                    break
                if ok(X, y - drop, Z):
                    nxt.append((X, y - drop, Z))
                    break
        # diagonal steps (spiral ramps sampled on a grid often touch only at corners): allowed when both corner
        # cells beside the move are open at the feet and head heights the move passes through
        for dx, dz in ((1, 1), (1, -1), (-1, 1), (-1, -1)):
            X, Z = x + dx, z + dz
            for dy in (0, 1, -1):
                lo = max(y, y + dy)
                if all(passable(get(cx, yy, cz)) for (cx, cz) in ((X, z), (x, Z)) for yy in (lo, lo + 1)) and \
                        (dy < 1 or passable(get(x, y + 2, z))) and ok(X, y + dy, Z):
                    nxt.append((X, y + dy, Z))
        if climbable(here) or climbable(get(x, y + 1, z)):
            if ok(x, y + 1, z) or (passable(get(x, y + 1, z)) and passable(get(x, y + 2, z)) and climbable(get(x, y + 1, z))):
                nxt.append((x, y + 1, z))
        if climbable(get(x, y - 1, z)) and passable(get(x, y - 1, z)):
            nxt.append((x, y - 1, z))
        for p in nxt:
            if p not in prev:
                prev[p] = (x, y, z)
                q.append(p)
    out['visited'] = len(prev)
    if keep_visited:
        out['_visited'] = set(prev)
    for g, (gx, gy, gz) in goals.items():
        best = None
        for p in prev:
            if abs(p[0] - gx) <= goal_reach and abs(p[2] - gz) <= goal_reach and abs(p[1] - gy) <= 1:
                d = abs(p[0] - gx) + abs(p[2] - gz)
                if best is None or d < best[0]:
                    best = (d, p)
        if best is None:
            out[g] = {'reachable': False, 'steps': None}
            continue
        path, p = [], best[1]
        while p is not None:
            path.append(list(p))
            p = prev[p]
        path.reverse()
        out[g] = {'reachable': True, 'steps': len(path) - 1, 'path': path}
    return out


def room_metrics(cells, rooms, height=4, tile=3):
    """rooms: list of {'name', 'kind', 'floor_y', 'cells': [(x, z), ...]} (interior floor cells, walls excluded)."""
    get = make_world(cells)
    res = []
    for r in rooms:
        fy = r['floor_y']
        cs = [tuple(c) for c in r['cells']]
        if not cs:                                   # the room has no floor yet (e.g. a stage-3 build)
            res.append({'name': r['name'], 'label_ko': r.get('label_ko', r['name']), 'kind': r['kind'], 'floor_y': fy,
                        'floor_cells': 0, 'volume': 0, 'non_air_ratio': 0, 'equipment_blocks': 0,
                        'equipment_tile_coverage': 0, 'top_equipment': {}, 'approximate': bool(r.get('approximate', False))})
            continue
        vol = non_air = equip = 0
        tiles, eq_tiles = set(), set()
        x0 = min(c[0] for c in cs); z0 = min(c[1] for c in cs)
        kinds = {}
        for (x, z) in cs:
            t = ((x - x0) // tile, (z - z0) // tile)
            tiles.add(t)
            for y in range(fy + 1, fy + height + 1):
                vol += 1
                st = get(x, y, z)
                if st == AIR:
                    continue
                non_air += 1
                n = _name(st)
                if not any(w in n for w in DECOR_WORDS):
                    equip += 1
                    eq_tiles.add(t)
                    kinds[n] = kinds.get(n, 0) + 1
        res.append({'name': r['name'], 'label_ko': r.get('label_ko', r['name']), 'kind': r['kind'], 'floor_y': fy,
                    'floor_cells': len(cs), 'volume': vol, 'non_air_ratio': round(non_air / vol, 3) if vol else 0,
                    'equipment_blocks': equip, 'equipment_tile_coverage': round(len(eq_tiles) / len(tiles), 3) if tiles else 0,
                    'top_equipment': dict(sorted(kinds.items(), key=lambda kv: -kv[1])[:6]),
                    'approximate': bool(r.get('approximate', False))})
    return res


def mask_rect(cells, x0, z0, x1, z1, floor_y, test=None):
    """Interior floor cells of a room: inside the rectangle (and `test`), with a floor block at floor_y and no
    4-high solid column (a wall or partition) standing on it."""
    from st11_lib import is_full
    out = []
    for x in range(min(x0, x1), max(x0, x1) + 1):
        for z in range(min(z0, z1), max(z0, z1) + 1):
            if test and not test(x, z):
                continue
            fl = cells.get((x, floor_y, z))
            if not fl or fl == AIR:
                continue
            if all(is_full(cells.get((x, floor_y + k, z))) for k in range(1, 5)):
                continue
            out.append((x, z))
    return out
