"""Interior kit for the round-2 ST-11 candidates (F-J): room registration for the plan renders and the density
checks, walls, floors, doors, switchback stairs, ladders, decks, windows and roofs. Builds on st11_lib.Build without
changing it, so the round-1 candidates (A-E) export byte-identical templates.

Conventions: a room's interior is x0..x1, z0..z1 (inclusive) with its floor block at fy; walls stand one block outside
the interior. Vanilla stairs 'facing' is the direction a run climbs towards.
"""
from st11_lib import AIR, S

DIRS = {'north': (0, -1), 'south': (0, 1), 'east': (1, 0), 'west': (-1, 0)}
OPP = {'north': 'south', 'south': 'north', 'east': 'west', 'west': 'east'}


def plan(B):
    """Attach the round-2 plan data to a Build (rooms, plan levels, inhabitants' round, section plane)."""
    if not hasattr(B, 'rooms'):
        B.rooms, B.floors, B.inhabitant, B.section, B.plan_crop = [], [], [], None, None
    return B


def reg_room(B, name, ko, kind, x0, z0, x1, z1, fy, test=None, note=''):
    """Register a room for the plans and room metrics. Cells are measured on the finished template (st11_metrics.
    mask_rect): inside the rectangle (and `test`), with a floor block at fy and no 4-high solid column on it.
    kind: 'core' (core room, density threshold applies), 'reward', 'room', 'route'."""
    plan(B)
    B.rooms.append({'name': name, 'label_ko': ko, 'kind': kind, 'floor_y': fy,
                    'rect': [min(x0, x1), min(z0, z1), max(x0, x1), max(z0, z1)], 'test': test, 'note': note})


def floor_level(B, label, y):
    plan(B)
    if all(f[1] != y for f in B.floors):
        B.floors.append((label, y))


def walls(B, x0, z0, x1, z1, y0, y1, s):
    """Perimeter walls one block outside the interior x0..x1, z0..z1, from y0 to y1."""
    for x in range(x0 - 1, x1 + 2):
        for z in range(z0 - 1, z1 + 2):
            if x in (x0 - 1, x1 + 1) or z in (z0 - 1, z1 + 1):
                for y in range(y0, y1 + 1):
                    B.set(x, y, z, s)


def rect(B, x0, z0, x1, z1, y, s):
    B.box(x0, y, z0, x1, y, z1, s)


def air(B, x0, y0, z0, x1, y1, z1):
    B.box(x0, y0, z0, x1, y1, z1, AIR)


def room(B, x0, z0, x1, z1, fy, h, wall, floor, ceil=None):
    """Closed room: floor at fy (interior and walls), air fy+1..fy+h, walls up to fy+h(+1), ceiling at fy+h+1
    (ceil=None -> floor material, ceil=False -> no ceiling)."""
    rect(B, x0 - 1, z0 - 1, x1 + 1, z1 + 1, fy, floor)
    walls(B, x0, z0, x1, z1, fy + 1, fy + h + (0 if ceil is False else 1), wall)
    air(B, x0, fy + 1, z0, x1, fy + h, z1)
    if ceil is not False:
        rect(B, x0, z0, x1, z1, fy + h + 1, floor if ceil is None else ceil)


def door(B, x, fy, z, axis='x', w=1, h=2):
    """Clear a doorway w wide (along `axis`) and h high, standing on the floor at fy."""
    for i in range(w):
        for y in range(fy + 1, fy + h + 1):
            B.clear(x + (i if axis == 'x' else 0), y, z + (i if axis == 'z' else 0))


def stairs(name, facing, half='bottom'):
    return S(name, facing=facing, half=half, shape='straight', waterlogged='false')


def slab(name, kind='bottom'):
    return S(name, type=kind, waterlogged='false')


def flight(B, lanes, r0, fy, d, n, mat, support=None, head=3):
    """Straight flight of n steps climbing in direction d from a landing whose floor is at fy.
    lanes: cross coordinates of the lane (x values for a north/south run, z values for an east/west run);
    r0: run coordinate of the first step. Step i stands at height fy + 1 + i. Returns the run coordinate just past
    the last step (where the upper landing starts; its floor is at fy + n)."""
    dx, dz = DIRS[d]
    step = dz if dx == 0 else dx
    for i in range(n):
        r = r0 + i * step
        y = fy + 1 + i
        for c in lanes:
            X, Z = (c, r) if dx == 0 else (r, c)
            B.set(X, y, Z, stairs(mat, d))
            if support:
                for yy in range(fy + 1, y):
                    B.set(X, yy, Z, support)
            for k in range(1, head + 1):
                B.clear(X, y + k, Z)
    return r0 + n * step


def switchback(B, lane_a, lane_b, z_lo, z_hi, y_from, y_to, mat, floor, newel=None, start='south'):
    """Switchback stair in a north-south well: interior z_lo..z_hi, two lanes (lists of x) and an optional newel wall
    column x between them. Landings are 2 deep at both ends; each flight climbs (z_hi - z_lo + 1 - 4) steps. The first
    flight leaves the `start` landing in lane_b. Returns the landing heights reached."""
    n = z_hi - z_lo + 1 - 4
    assert (y_to - y_from) % n == 0, (y_to - y_from, n)
    xs_all = sorted(set(lane_a) | set(lane_b) | ({newel} if newel is not None else set()))
    south = (z_hi - 1, z_hi)
    north = (z_lo, z_lo + 1)
    here = south if start == 'south' else north
    y = y_from
    out = []
    lane = lane_b
    while y < y_to:
        for x in xs_all:
            for z in range(here[0], here[1] + 1):
                B.set(x, y, z, floor)
        going_north = here == south
        d = 'north' if going_north else 'south'
        r0 = here[0] - 1 if going_north else here[1] + 1
        flight(B, lane, r0, y, d, n, mat, support=floor)
        y += n
        here = north if going_north else south
        for x in xs_all:
            for z in range(here[0], here[1] + 1):
                B.set(x, y, z, floor)
                for k in range(1, 4):
                    B.clear(x, y + k, z)
        out.append(y)
        lane = lane_a if lane is lane_b else lane_b
    if newel is not None:
        for z in range(z_lo + 2, z_hi - 1):
            for yy in range(y_from + 1, y_to + 1):
                B.set(newel, yy, z, floor)
    return out


def ladder(B, x, z, y0, y1, facing):
    """Ladder cells at (x, z) from y0 to y1. `facing` points away from the supporting block."""
    for y in range(y0, y1 + 1):
        B.set(x, y, z, S('ladder', facing=facing, waterlogged='false'))


def rail_around(B, cells, y, rail):
    """Railing at height y around a set of deck cells (x, z) wherever the neighbour has no deck and is open."""
    cells = set(cells)
    for (x, z) in cells:
        for dx, dz in DIRS.values():
            q = (x + dx, z + dz)
            if q in cells:
                continue
            if B.get(q[0], y - 1, q[1]) in (None, AIR) and B.get(q[0], y, q[1]) in (None, AIR):
                B.set(q[0], y, q[1], rail)


def deck(B, x0, z0, x1, z1, y, s, head=3):
    out = []
    for x in range(min(x0, x1), max(x0, x1) + 1):
        for z in range(min(z0, z1), max(z0, z1) + 1):
            B.set(x, y, z, s)
            for k in range(1, head + 1):
                B.clear(x, y + k, z)
            out.append((x, z))
    return out


def arch_opening(B, axis, at, u0, u1, y0, y1, fill=AIR):
    """Opening in a wall plane (axis 'x': wall at x = at, opening along z = u0..u1; 'z': wall at z = at, along x)
    with a rounded head: the outer columns stop 1 (w >= 3) or 2 (w >= 6) blocks lower."""
    w = u1 - u0 + 1
    for u in range(u0, u1 + 1):
        edge = min(u - u0, u1 - u)
        drop = 0
        if w >= 3 and edge == 0:
            drop = 1 if w < 6 else 2
        elif w >= 6 and edge == 1:
            drop = 1
        for y in range(y0, y1 - drop + 1):
            if axis == 'x':
                B.set(at, y, u, fill)
            else:
                B.set(u, y, at, fill)


def gable_roof(B, x0, z0, x1, z1, y, ridge_axis, st, full, over=1, gable=None):
    """Gable roof over the outer wall rectangle x0..x1, z0..z1 with eaves at height y (45 degrees). ridge_axis 'z'
    -> the ridge runs north-south and the slopes face east and west. The gable end walls are filled with `gable`."""
    gable = gable or full
    if ridge_axis == 'z':
        a0, a1 = x0 - over, x1 + over
        lo, hi = z0 - over, z1 + over
    else:
        a0, a1 = z0 - over, z1 + over
        lo, hi = x0 - over, x1 + over
    i = 0
    while a0 + i <= a1 - i:
        yy = y + i
        p, q = a0 + i, a1 - i
        for b in range(lo, hi + 1):
            for a, f in ((p, 'east' if ridge_axis == 'z' else 'south'), (q, 'west' if ridge_axis == 'z' else 'north')):
                X, Z = (a, b) if ridge_axis == 'z' else (b, a)
                B.set(X, yy, Z, full if p >= q - 0 and p == q else stairs(st, f))
                if i > 0:
                    X2, Z2 = (a, b) if ridge_axis == 'z' else (b, a)
                    B.set(X2, yy - 1, Z2, full)
        for a in range(p + 1, q):
            for b in ((z0, z1) if ridge_axis == 'z' else (x0, x1)):
                X, Z = (a, b) if ridge_axis == 'z' else (b, a)
                B.set(X, yy, Z, gable)
        i += 1
    return y + i - 1


def hip_roof(B, x0, z0, x1, z1, y, st, full, over=1):
    """Hipped / pyramidal roof over the outer rectangle, 45 degrees, eaves at y. Returns the top height."""
    a0, a1, b0, b1 = x0 - over, x1 + over, z0 - over, z1 + over
    i = 0
    while a0 + i <= a1 - i and b0 + i <= b1 - i:
        yy = y + i
        X0, X1, Z0, Z1 = a0 + i, a1 - i, b0 + i, b1 - i
        for x in range(X0, X1 + 1):
            for z in range(Z0, Z1 + 1):
                if not (x in (X0, X1) or z in (Z0, Z1)):
                    continue
                if X0 == X1 or Z0 == Z1 or (x in (X0, X1) and z in (Z0, Z1)):
                    B.set(x, yy, z, full)
                else:
                    f = 'south' if z == Z0 else 'north' if z == Z1 else 'east' if x == X0 else 'west'
                    B.set(x, yy, z, stairs(st, f))
                if i > 0:
                    B.set(x, yy - 1, z, full)
        i += 1
    return y + i - 1


def low_gable_roof(B, x0, z0, x1, z1, y, ridge_axis, slab_name, full, over=1, gable=None):
    """Half-pitch gable roof (rise 1 per 2 blocks) of slabs over the outer wall rectangle, eaves at y.
    Returns the ridge height."""
    gable = gable or full
    if ridge_axis == 'z':
        a0, a1, lo, hi = x0 - over, x1 + over, z0 - over, z1 + over
    else:
        a0, a1, lo, hi = z0 - over, z1 + over, x0 - over, x1 + over
    top = y
    i = 0
    while a0 + i <= a1 - i:
        h = y + i // 2
        st = S(slab_name, type='bottom' if i % 2 == 0 else 'top', waterlogged='false')
        for a in {a0 + i, a1 - i}:
            for b in range(lo, hi + 1):
                X, Z = (a, b) if ridge_axis == 'z' else (b, a)
                B.set(X, h, Z, full if (a0 + i) >= (a1 - i) - 1 else st)
                if i >= 2:
                    B.set(X, h - 1, Z, full)
            for b in ((z0, z1) if ridge_axis == 'z' else (x0, x1)):
                if x0 <= (a if ridge_axis == 'z' else b) <= x1 and z0 <= (b if ridge_axis == 'z' else a) <= z1:
                    X, Z = (a, b) if ridge_axis == 'z' else (b, a)
                    for yy in range(y, h):
                        B.set(X, yy, Z, gable)
        top = h
        i += 1
    return top
