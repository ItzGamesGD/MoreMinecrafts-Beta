"""Candidate J — 블레이즈 관측 연구소 (The Blaze Observatory). Round 2.

Who built it and why: a society of natural philosophers raised a copper drum on legs over a hot plume in the lava sea,
where blazes gather, to catch blazes, keep them and watch them (a working proposal). Who is there now: blazes in the
cells and loose in the drum, ember blaze hounds walking the catwalk, wither skeleton keepers at the hoist.
Daily verbs: 끌어들인다 (lower the lure cages into the plume), 끌어올린다 (hoist a caught blaze up the well),
가둔다 (shift it into a cell along the ceiling rail), 관측한다 (watch and gauge it from the catwalk),
채취한다 (take rods and grind powder in the harvest room), 보관한다 (store specimens).

Rewards follow the work: what the keepers harvest is kept in the specimen store behind the harvest room (mid reward);
the director keeps the observation records and the finest specimens in the observatory on top of the north tower,
reached only from the catwalk (final reward).

Interior first: the containment drum (core room) runs in the order a blaze is handled
  capture well over the plume (centre, open to the lava) -> hoist (ceiling sheave, winch on the bridge, cage in the
  well) -> transfer pad on the north side of the well -> ceiling rail ring with hanging cages (mid height) ->
  ground-tier cells around the wall -> gauges and instrument stations on the catwalk (22) -> harvest bench at the west
  door -> harvest room -> specimen store.
Levels: dock 2, stair-leg landings 6 / 10, H 14 (drum floor, harvest room, specimen store, workshop),
C 22 (catwalk ring, bridge over the well, north tower door), O 30 (observatory).
"""
import math

from st11_lib import AIR, Build, S, mix
import st11_kit as K

FOUND = -10
DOCK, H, C, O = 2, 14, 22, 30
RI, RW, WELL = 12.4, 13.6, 4.4          # drum interior radius, wall outer radius, well radius
CELL_IN, CAT_IN = 9.5, 9.6               # cell zone and catwalk start at these radii


def W(n):
    return 'waxed_' + n


CU = S(W('weathered_copper'))
CUO = S(W('oxidized_copper'))
CUT = S(W('weathered_cut_copper'))
CUTO = S(W('oxidized_cut_copper'))
CUTE = S(W('exposed_cut_copper'))
CHIS = S(W('weathered_chiseled_copper'))
CHISO = S(W('oxidized_chiseled_copper'))
GRATE = S(W('weathered_copper_grate'), waterlogged='false')
GRATEO = S(W('oxidized_copper_grate'), waterlogged='false')
IRON = S('iron_block')
BARS = S('iron_bars')
TG = S('tinted_glass')
RAW = S('raw_copper_block')
MAG = S('magma_block')
CHAIN = S('iron_chain', axis='y')
LANT = S(W('copper_lantern'), hanging='true', waterlogged='false')
LANT_F = S(W('copper_lantern'), hanging='false', waterlogged='false')


def bulb(lit=True):
    return S(W('weathered_copper_bulb'), lit='true' if lit else 'false', powered='false')


def cst(facing, half='bottom', ox=False):
    return S(W('oxidized_cut_copper_stairs' if ox else 'weathered_cut_copper_stairs'), facing=facing, half=half,
             shape='straight', waterlogged='false')


def cslab(kind='bottom', ox=False):
    return S(W('oxidized_cut_copper_slab' if ox else 'weathered_cut_copper_slab'), type=kind, waterlogged='false')


def rod(facing='up'):
    return S(W('weathered_lightning_rod'), facing=facing, powered='false', waterlogged='false')


def d(x, z):
    return math.hypot(x, z)


def ang(x, z):
    """Angle in degrees from south (+z) towards east (+x): south 0, east 90, west -90, north +-180."""
    return math.degrees(math.atan2(x, z))


# Ground-tier cells: angular sectors (deg), each one cell. The gaps are the south entry, the west harvest door,
# the east workshop door and the north stair.
CELLS = [(16, 44), (46, 74), (106, 128), (-44, -16), (-74, -46), (-140, -106)]


def in_cell(x, z):
    a = ang(x, z)
    return next((i for i, (a0, a1) in enumerate(CELLS) if a0 <= a <= a1), None)


def build(stage=5):
    B = K.plan(Build('j_blaze_observatory', '블레이즈 관측 연구소 (The Blaze Observatory)'))
    wall = mix([(CU, 62), (CUO, 26), (CUT, 12)], 101)
    # ------------------------------------------------------------------ stage 3
    _drum(B, wall)
    _stair_leg(B, wall)
    _north_tower(B, wall)
    _annexes(B, wall)
    _observatory(B, wall)
    _doors(B)
    _drum_equipment(B)
    if stage >= 4:
        _exterior(B, wall)
    if stage >= 5:
        _other_rooms(B)
    _register(B)
    _views(B)
    return B


# ====================================================================== stage 3
def _drum(B, wall):
    """Drum: interior d <= 12.4, floor H 14 (underside 13), air 15..29, roof slab 30. The well (d <= 4.4) is open
    from the drum floor down to the lava."""
    for x in range(-14, 15):
        for z in range(-14, 15):
            r = d(x, z)
            if r > RW:
                continue
            if r > WELL:
                B.set(x, H - 1, z, CUO if r > RI else CU)
                B.set(x, H, z, CUT if r <= RI else wall)
            if r > RI:
                for y in range(H + 1, O + 1):
                    B.set(x, y, z, wall)
            else:
                for y in range(H + 1, O):
                    B.clear(x, y, z)
                B.set(x, O, z, CUTO)
            if r <= WELL:
                for y in range(1, H + 1):
                    B.clear(x, y, z)
            elif r <= WELL + 1.1:                          # the well throat hangs below the drum to y 6
                for y in range(6, H):
                    B.set(x, y, z, CUO if (x + z) % 3 else IRON)
    # ground-tier cells: a cell column bordering a column of another sector (or a gap) is a partition wall;
    # bar fronts at d 8.6..9.5 with a copper sill, magma floors
    zone = {(x, z): in_cell(x, z) for x in range(-13, 14) for z in range(-13, 14) if 8.6 <= d(x, z) <= RI}
    for (x, z), s in zone.items():
        if s is None:
            continue
        nb = [zone.get((x + dx, z + dz), 'out') for dx in (-1, 0, 1) for dz in (-1, 0, 1) if (dx, dz) != (0, 0)]
        if any(n != s and n != 'out' for n in nb):
            for y in range(H + 1, C):
                B.set(x, y, z, CHIS if y in (H + 1, C - 1) else CU)
        elif d(x, z) < CELL_IN:
            B.set(x, H, z, CUT)
            B.set(x, H + 1, z, CUTE)
            for y in range(H + 2, C):
                B.set(x, y, z, BARS)
        else:
            B.set(x, H, z, MAG)
    for (x, z), s in zone.items():                          # close the front where a column sits just inside 9.5
        if s is None or B.get(x, H + 2, z) not in (None, AIR):
            continue
        if any(d(x + dx, z + dz) < 8.6 for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1))):
            B.set(x, H, z, CUT)
            B.set(x, H + 1, z, CUTE)
            for y in range(H + 2, C):
                B.set(x, y, z, BARS)
    # catwalk ring at C (grates), inner rail
    cat = []
    for x in range(-13, 14):
        for z in range(-13, 14):
            r = d(x, z)
            if CAT_IN <= r <= RI:
                B.set(x, C, z, GRATE)
                cat.append((x, z))
    K.rail_around(B, cat, C + 1, BARS)
    # stair from the drum floor to the catwalk (north side), climbing west along lanes z -10..-9
    for x in range(-4, 9):
        for z in range(-11, -7):
            for y in range(H + 1, C):
                if d(x, z) <= RI and B.get(x, y, z) not in (None, AIR):
                    B.clear(x, y, z)
    K.flight(B, [-10, -9], 5, H, 'west', 8, W('weathered_cut_copper_stairs'), support=CUT)
    for (x, z) in ((-3, -10), (-3, -9), (-4, -10), (-4, -9), (-3, -11), (-4, -11)):
        B.set(x, C, z, GRATE)
    for x in range(-2, 6):                                 # stair rail on the well side
        B.set(x, H + 1 + (5 - x) + 1, -8, BARS) if False else None
    for x in range(-1, 6):
        B.clear(x, C, -10); B.clear(x, C, -9)
    for x in range(-2, 7):
        if B.get(x, C, -8) in (None, AIR):
            pass
    # well curb: a low copper ring with a gap on the north side (the transfer gate)
    for x in range(-6, 7):
        for z in range(-6, 7):
            r = d(x, z)
            if WELL < r <= WELL + 0.9 and not (abs(x) <= 1 and z < 0):
                B.set(x, H + 1, z, BARS)


def _stair_leg(B, wall):
    """South leg: stair tower, interior x -2..2, z 14..21 (lanes x -2..-1 / 1..2, newel x 0), from the dock 2 to the
    drum floor 14 in three flights. Door to the dock at z 22, door into the drum at z 13."""
    for x in range(-3, 4):
        for z in range(13, 23):
            for y in range(FOUND, DOCK + 1):
                B.set(x, y, z, RAW if y < 0 else (MAG if y == 0 else CUT))
    K.walls(B, -2, 14, 2, 21, DOCK + 1, H + 5, wall)
    K.air(B, -2, DOCK + 1, 14, 2, H + 4, 21)
    K.switchback(B, [-2, -1], [1, 2], 14, 21, DOCK, H, W('weathered_cut_copper_stairs'), CUT, newel=0, start='south')
    K.rect(B, -3, 13, 3, 22, H + 5, CUTO)
    for x in range(-7, 8):                                  # the dock deck (the way in, so part of the plan)
        for z in range(23, 32):
            B.set(x, DOCK, z, CUT if (x + z) % 4 else CUTO)


def _north_tower(B, wall):
    """North tower: a structural leg below the catwalk; above it a stair, interior x -2..2, z -21..-14, from the
    catwalk C 22 to the observatory O 30 in two flights (door from the catwalk at z -13)."""
    for x in range(-3, 4):
        for z in range(-22, -12):
            for y in range(FOUND, C + 1):
                if d(x, z) > RI:
                    B.set(x, y, z, RAW if y < 0 else (MAG if y == 0 else wall))
    K.walls(B, -2, -21, 2, -14, C + 1, O + 1, wall)
    K.air(B, -2, C + 1, -21, 2, O + 3, -14)
    K.rect(B, -2, -21, 2, -14, C, CUT)
    K.switchback(B, [-2, -1], [1, 2], -21, -14, C, O, W('weathered_cut_copper_stairs'), CUT, newel=0, start='south')


def _annexes(B, wall):
    """West annex at H: harvest room x -22..-15, z -3..4 and specimen store x -22..-15, z -9..-5.
    East annex at H: workshop x 15..21, z -3..4."""
    K.room(B, -22, -3, -15, 4, H, 5, wall, CUT, CUTO)
    K.room(B, -22, -9, -15, -5, H, 5, wall, CUT, CUTO)
    K.room(B, 15, -3, 21, 4, H, 5, wall, CUT, CUTO)
    for x in range(-14, 15):                                # fill between the annex walls and the drum wall
        for z in range(-10, 6):
            if d(x, z) > RW and (x <= -14 or x >= 14):
                for y in range(H - 1, H + 7):
                    if B.get(x, y, z) in (None, AIR):
                        B.set(x, y, z, wall)


def _observatory(B, wall):
    """Observatory on the north tower: interior x -5..5, z -22..-12, floor O 30, air to 36, roof 37."""
    for x in range(-6, 7):
        for z in range(-23, -10):
            B.set(x, O, z, CUT)
    K.walls(B, -5, -22, 5, -12, O + 1, O + 7, wall)
    K.air(B, -5, O + 1, -22, 5, O + 6, -12)
    K.rect(B, -5, -22, 5, -12, O + 7, CUTO)
    for x in (-2, -1):                                      # the last flight comes up through the floor
        for z in range(-20, -15):
            B.clear(x, O, z)
    cells = [(x, z) for x in range(-5, 6) for z in range(-22, -11) if not (x in (-2, -1) and -20 <= z <= -16)]
    for x in (-3, 0):
        for z in range(-20, -15):
            B.set(x, O + 1, z, BARS)
    B.set(-2, O + 1, -21, BARS); B.set(-1, O + 1, -21, BARS)


def _doors(B):
    K.door(B, -1, H, 13, 'x', w=3, h=3)                     # stair leg -> drum
    K.door(B, -1, DOCK, 22, 'x', w=3, h=3)                  # dock -> stair leg
    for x in range(-14, -11):                               # drum -> harvest room (west)
        K.door(B, x, H, 0, 'z', w=2, h=3)
    for x in range(12, 15):                                 # drum -> workshop (east)
        K.door(B, x, H, 0, 'z', w=2, h=3)
    K.door(B, -19, H, -4, 'x', w=2, h=2)                    # harvest room -> specimen store
    for z in (-13, -14):
        K.door(B, -1, C, z, 'x', w=3, h=3) if z == -13 else None
    B.set(-1, C, -13, CUT); B.set(0, C, -13, CUT); B.set(1, C, -13, CUT)


def _drum_equipment(B):
    # 1. capture well: hoist sheave under the roof, chains, a cage in the well, the winch on the bridge
    for x in range(-1, 2):
        for z in range(-1, 2):
            B.set(x, O - 1, z, IRON if (x, z) == (0, 0) else CUO)
    B.set(0, O - 2, 0, S('grindstone', face='ceiling', facing='north'))
    for (x, z) in ((-1, 0), (1, 0)):                        # hoist chains down the well to the cage
        B.chain(x, z, O - 2, 12)
    _cage(B, 0, 0, 9, 11, 1)                                # the cage halfway up the well
    for x in range(-12, 13):                                # bridge over the well at C, z 2..3
        for z in (2, 3):
            if d(x, z) <= RI:
                B.set(x, C, z, GRATEO)
                for k in (1, 2, 3):
                    B.clear(x, C + k, z)
    for x in range(-12, 13):
        for z in (1, 4):
            if d(x, z) < CAT_IN and B.get(x, C, z) in (None, AIR):
                B.set(x, C + 1, z, BARS)
    for x in (-1, 1):                                       # winch on the bridge: drum, crank, rope up to the sheave
        B.set(x, C + 1, 2, S(W('weathered_copper_grate'), waterlogged='false'))
    B.set(0, C + 1, 2, S('grindstone', face='floor', facing='east'))
    B.set(0, C + 1, 3, S('lever', face='floor', facing='south', powered='false'))
    for y in range(C + 1, O - 1):
        B.set(0, y, 1, CHAIN)
    # 2. transfer pad north of the well: a cage set down on a grate pad, gauge
    for x in range(-2, 3):
        for z in range(-8, -5):
            B.set(x, H, z, GRATEO)
    _cage(B, 0, -7, H + 1, H + 3, 1, floor=False)
    B.set(3, H + 1, -6, S('comparator', facing='west', mode='compare', powered='false'))
    B.set(3, H + 1, -7, S('daylight_detector', inverted='false', power='0'))
    # 3. ceiling rail ring with hanging cages (mid height 17..20) on four trolleys
    for x in range(-9, 10):
        for z in range(-9, 10):
            if 6.5 <= d(x, z) <= 7.5:
                B.set(x, O - 1, z, GRATE)
    for (cx, cz) in ((5, 5), (-5, 5), (-5, -5), (5, -4)):
        _cage(B, cx, cz, 17, 20, 1)
        B.chain(cx, cz, O - 2, 21)
    # 4. ground-tier cells: lure lamp under the catwalk, a rod probe, gauges on the partitions
    for i, (a0, a1) in enumerate(CELLS):
        am = math.radians((a0 + a1) / 2)
        cx, cz = round(11 * math.sin(am)), round(11 * math.cos(am))
        B.set(cx, C - 1, cz, bulb())
        B.set(cx, H + 1, cz, S('soul_campfire', facing='north', lit='true', signal_fire='false', waterlogged='false'))
        for a in (a0 - 2.5, a1 + 2.5):
            px, pz = round(8.0 * math.sin(math.radians(a))), round(8.0 * math.cos(math.radians(a)))
            if B.get(px, H + 1, pz) in (None, AIR) and d(px, pz) > WELL + 1:
                B.set(px, H + 1, pz, CHIS)
                B.set(px, H + 2, pz, S('daylight_detector', inverted='false', power='0'))
    # 5. catwalk instrument stations: lectern, observer on the rail looking into the drum, bulb, rod probe
    for k in range(8):
        a = math.radians(22.5 + 45 * k)
        x, z = round(10.9 * math.sin(a)), round(10.9 * math.cos(a))
        if (x, z) in ((-4, -10), (4, -10)) or not (B.get(x, C, z) and 'grate' in B.get(x, C, z)):
            continue
        fx = 'east' if x < 0 else 'west'
        B.set(x, C + 1, z, S('lectern', facing=fx, has_book='false', powered='false')) if k % 2 else \
            B.set(x, C + 1, z, S('observer', facing='north' if z < 0 else 'south', powered='false'))
        ix, iz = round(9.4 * math.sin(a)), round(9.4 * math.cos(a))
        if B.get(ix, C + 1, iz) == BARS:
            B.set(ix, C + 1, iz, bulb())
        ox, oz = round(12.2 * math.sin(a)), round(12.2 * math.cos(a))
        if d(ox, oz) <= RI:
            B.set(ox, C + 3, oz, S('target', power='0'))
    # 6. harvest bench just inside the west door (the gap between the west cells)
    B.set(-11, H + 1, -2, S('smithing_table'))
    B.set(-10, H + 1, -2, S('grindstone', face='floor', facing='north'))
    B.set(-11, H + 1, 2, S('cauldron'))
    # roof lamps over the catwalk
    for k in range(6):
        a = math.radians(60 * k)
        B.set(round(11 * math.sin(a)), O - 1, round(11 * math.cos(a)), CUTO)
        B.set(round(11 * math.sin(a)), O - 2, round(11 * math.cos(a)), LANT)


def _cage(B, cx, cz, y0, y1, r, floor=True):
    """A cage (2r+1 square) from y0 to y1: grate floor and roof, bars on the sides, a copper post at each corner."""
    for x in range(cx - r, cx + r + 1):
        for z in range(cz - r, cz + r + 1):
            edge = abs(x - cx) == r or abs(z - cz) == r
            corner = abs(x - cx) == r and abs(z - cz) == r
            for y in range(y0, y1 + 1):
                if y == y1 or (y == y0 and floor):
                    B.set(x, y, z, GRATEO)
                elif corner:
                    B.set(x, y, z, CUO)
                elif edge:
                    B.set(x, y, z, BARS)
                else:
                    B.clear(x, y, z)
    B.set(cx, y0 + (1 if floor else 0), cz, MAG if floor else S('soul_campfire', facing='north', lit='true',
                                                                  signal_fire='false', waterlogged='false'))


# ====================================================================== stage 4
def _exterior(B, wall):
    # drum: vertical ribs, a band at the catwalk, windows on the catwalk (tinted glass) and cell slits (bars)
    for k in range(16):
        a = math.radians(11.25 + 22.5 * k)
        for rr in (13.5, 14.3):
            x, z = round(rr * math.sin(a)), round(rr * math.cos(a))
            for y in range(H - 2, O + 1):
                B.set(x, y, z, CHISO if y in (H, C, O) else CUO)
    for x in range(-15, 16):
        for z in range(-15, 16):
            r = d(x, z)
            if RI < r <= RW:
                a = ang(x, z)
                B.set(x, C, z, CUTE)
                B.set(x, O, z, CUTE)
                for k in range(16):
                    ak = 22.5 * k - 180
                    if abs(a - ak) <= 3.5:
                        for y in (C + 2, C + 3, C + 4):
                            B.set(x, y, z, TG)
                        if in_cell(x * 0.8, z * 0.8) is not None:
                            for y in (H + 3, H + 4, H + 5):
                                B.set(x, y, z, BARS)
    # roof: shallow cone of oxidized cut copper to the vent collar, vent stack over the well with a cage top
    top = O + 1
    for x in range(-15, 16):
        for z in range(-15, 16):
            r = d(x, z)
            if r > RW + 0.6 or r <= WELL or (-6 <= x <= 6 and z <= -11):      # not into the observatory
                continue
            h = O + 1 + int((RW + 0.6 - r) / 2.2)
            for y in range(O + 1, h + 1):
                B.set(x, y, z, CUTO if y == h else CUO)
            top = max(top, h)
    for x in range(-5, 6):
        for z in range(-5, 6):
            r = d(x, z)
            if r <= WELL:
                B.clear(x, O, z) if r < 2 else B.set(x, O, z, GRATEO)
            if 3.4 < r <= 4.6:
                for y in range(top - 1, top + 9):
                    B.set(x, y, z, CUO if y % 4 else IRON)
            elif 4.6 < r <= 5.4:
                B.set(x, top + 9, z, CUTE)
            elif r <= 3.4:
                for y in range(O + 1, top + 9):
                    B.clear(x, y, z)
    for x in range(-4, 5):
        for z in range(-4, 5):
            r = d(x, z)
            if 3.4 < r <= 4.6:
                for y in range(top + 10, top + 13):
                    B.set(x, y, z, BARS if (x + z) % 2 else CUO)
                B.set(x, top + 13, z, CUTO)
    for y in range(top + 14, top + 17):
        B.set(0, y, 0, rod() if y == top + 16 else CUO)
    # the sheave block must stay under the vent: hang it from a crossbeam
    for x in range(-4, 5):
        B.set(x, O - 1, 0, IRON if x == 0 else CUO)
    # legs: the south stair leg and the north tower stand in the lava; two raking struts carry each annex
    for (x0, z0, x1, z1) in ((-19, -1, -24, 6), (-19, -7, -24, -12), (18, -1, 23, 5)):
        B.line((x0, H - 1, z0), (x1, 0, z1), CUO, r=0.9)
        B.box(x1 - 1, FOUND, z1 - 1, x1 + 1, 0, z1 + 1, RAW)
        B.set(x1, 1, z1, MAG)
    for (x0, z0, x1, z1) in ((9, 8, 16, 15), (-9, 8, -16, 15), (9, -8, 15, -14), (-9, -8, -15, -14)):
        B.line((x0, H - 2, z0), (x1, 0, z1), CU, r=0.9)
        B.box(x1 - 1, FOUND, z1 - 1, x1 + 1, 0, z1 + 1, RAW)
    # stair-leg windows on the real stairwell, a lookout roof on top
    for y in (DOCK + 4, DOCK + 8):
        K.arch_opening(B, 'x', 3, 17, 18, y, y + 2, TG)
        K.arch_opening(B, 'x', -3, 17, 18, y + 2, y + 4, TG)
    K.hip_roof(B, -3, 13, 3, 22, H + 6, W('oxidized_cut_copper_stairs'), CUTO, over=1)
    # north tower: windows on the stair, corner piers
    K.arch_opening(B, 'x', 3, -19, -17, C + 3, C + 5, TG)
    K.arch_opening(B, 'x', -3, -19, -17, C + 5, C + 7, TG)
    for (x, z) in ((-3, -22), (3, -22)):
        for y in range(1, O):
            B.set(x, y, z, CHISO if y % 7 == 0 else CUO)
    # observatory: tinted glass bands, copper frame, telescope tube raking up to the north
    for x in range(-6, 7):
        for z in range(-23, -10):
            if x in (-6, 6) or z in (-23, -11):
                for y in (O + 2, O + 3, O + 4, O + 5):
                    if (x + z) % 3:
                        B.set(x, y, z, TG)
    hip_top = K.hip_roof(B, -6, -23, 6, -11, O + 8, W('oxidized_cut_copper_stairs'), CUTO, over=1)
    B.line((0, O + 6, -15), (0, O + 19, -30), CUO, r=1.6)
    B.line((0, O + 6, -15), (0, O + 19, -30), CUTE, r=0.6)
    B.line((0, O + 19, -30), (0, O + 20, -31.2), CHISO, r=1.9)
    for y in range(O + 7, O + 13):                         # the fork that carries the tube
        B.set(-2, y, -19, IRON); B.set(2, y, -19, IRON)
    B.line((-2, O + 12, -19), (2, O + 12, -19), IRON, r=0.5)
    # annexes: low hipped roofs (kept off the drum wall)
    K.hip_roof(B, -23, -10, -14, 5, H + 7, W('oxidized_cut_copper_stairs'), CUTO, over=0)
    K.hip_roof(B, 14, -4, 22, 5, H + 7, W('oxidized_cut_copper_stairs'), CUTO, over=0)
    for z in (-7, 1):                                       # harvest-room and store windows (bars) on the west face
        K.arch_opening(B, 'x', -23, z, z + 1, H + 2, H + 4, BARS)
    K.arch_opening(B, 'x', 22, 0, 1, H + 2, H + 4, BARS)
    # booms with lure cages hanging over the lava (SE and SW), lowered into the plume from the catwalk
    for sx in (-1, 1):
        x0, z0 = sx * 9, 10
        x1, z1 = sx * 18, 19
        B.line((x0, C + 6, z0), (x1, C + 6, z1), CUO, r=0.6)
        B.line((x0, C + 1, z0), (x1, C + 6, z1), IRON, r=0.5)
        B.chain(x1, z1, C + 5, 7)
        _cage(B, x1, z1, 3, 6, 1)
    # dock: piles under the deck, mooring bollards, lanterns
    for x in range(-7, 8):
        for z in range(23, 32):
            for y in range(FOUND, DOCK):
                if x in (-7, 7) or z == 31 or (x % 4 == 0 and z % 4 == 0):
                    B.set(x, y, z, RAW if y < 1 else CUO)
    for (x, z) in ((-7, 31), (7, 31), (-7, 25), (7, 25)):
        B.set(x, DOCK + 1, z, CHISO)
        B.set(x, DOCK + 2, z, LANT_F)
    for x in range(-6, 7):
        if x not in (-1, 0, 1):
            B.set(x, DOCK + 1, 31, BARS)


# ====================================================================== stage 5
def _other_rooms(B):
    # harvest room: grinding line, quench cauldrons, a brewing stand, the chute into the store
    for x in (-21, -19, -17):
        B.set(x, H + 1, 3, S('grindstone', face='floor', facing='south'))
    B.set(-21, H + 1, -2, S('brewing_stand', has_bottle_0='false', has_bottle_1='false', has_bottle_2='false'))
    B.set(-16, H + 1, -2, S('cauldron'))
    B.set(-20, H + 1, -2, S('hopper', enabled='true', facing='north'))
    # specimen store: racks of tinted-glass jars, the mid reward
    for x in range(-22, -15, 2):
        B.set(x, H + 1, -9, TG)
        B.set(x, H + 2, -9, S('decorated_pot', facing='south', cracked='false', waterlogged='false'))
    B.set(-21, H + 1, -7, S('chest', facing='east', type='single', waterlogged='false'))
    # workshop: anvil and smithing table, spare bars
    B.set(20, H + 1, -2, S('anvil', facing='north'))
    B.set(17, H + 1, -2, S('smithing_table'))
    # observatory: the director's desk and chart table, the vault at the north wall
    B.set(0, O + 1, -22, S('vault', facing='south', ominous='false', vault_state='inactive'))
    B.set(3, O + 1, -21, S('cartography_table'))
    B.set(3, O + 1, -14, S('lectern', facing='west', has_book='false', powered='false'))


def _register(B):
    K.floor_level(B, 'D 부두 · 계단 다리', DOCK)
    K.floor_level(B, 'H 격납 드럼 · 채취실 · 표본실 · 정비실', H)
    K.floor_level(B, 'C 관측 캣워크 · 우물 다리 · 북탑 입구', C)
    K.floor_level(B, 'O 관측실', O)
    K.reg_room(B, 'containment drum', '격납 드럼', 'core', -12, -12, 12, 12, H, test=lambda x, z: d(x, z) <= RI)
    K.reg_room(B, 'catwalk', '관측 캣워크', 'route', -12, -12, 12, 12, C, test=lambda x, z: d(x, z) <= RI)
    K.reg_room(B, 'stair leg', '계단 다리', 'route', -2, 14, 2, 21, DOCK)
    K.reg_room(B, 'harvest room', '채취실', 'room', -22, -3, -15, 4, H)
    K.reg_room(B, 'specimen store', '표본 보관실', 'reward', -22, -9, -15, -5, H)
    K.reg_room(B, 'workshop', '정비실', 'room', 15, -3, 21, 4, H)
    K.reg_room(B, 'north tower stair', '북탑 계단', 'route', -2, -21, 2, -14, C)
    K.reg_room(B, 'observatory', '관측실', 'reward', -5, -22, 5, -12, O)
    K.reg_room(B, 'dock', '부두', 'route', -7, 23, 7, 31, DOCK)
    B.mark('entrance', [0, 3, 29])
    B.mark('reward_mid', [-21, H + 1, -7])
    B.mark('reward_main', [0, O + 1, -22])
    B.section = {'axis': 'x', 'at': 0, 'keep': '+'}
    B.inhabitant = [(0, 15, -7), (5, 18, 5), (-8, 15, 6), (-11, 15, 0), (-18, 15, 1), (-18, 15, -7),
                    (-11, 15, 0), (6, 15, -9), (-3, 23, -11), (-10, 23, 2), (0, 23, 2), (10, 23, 3), (0, 23, -12),
                    (0, 31, -18)]


def _views(B):
    B.view('j-01-far-approach', 'far', (44, 10, 78), (0, 22, 0), 'South-east approach near the fog limit: copper drum on its legs, vent stack, telescope')
    B.view('j-02-far-west', 'far', (-84, 16, -6), (0, 24, -4), 'From the west: drum, observatory tube, lure cages over the lava')
    B.view('j-03-mid-dock', 'mid', (16, 5, 46), (0, 18, 4), 'Mid distance from the lava: dock, stair leg, lure booms')
    B.view('j-04-route-dock', 'route', (4, 3, 30), (0, 8, 20), 'On the dock: the stair-leg door and the drum above')
    B.view('j-05-interior-entrance', 'interior', (0, 15, 11), (0, 18, -6), 'Just inside the drum: the well, hoist, hanging cages, cells')
    B.view('j-06-interior-core', 'interior', (-5, 15, 4), (5, 19, -5), 'Containment drum from the floor: cells, hanging cages, catwalk above')
    B.view('j-07-interior-core-upper', 'interior', (-7, 23, 7), (3, 14, -2), 'From the catwalk down into the well and the cells')
    B.view('j-08-interior-store', 'interior', (-17, 15, 3), (-20, 15, -7), 'Harvest room towards the specimen store (mid reward)')
    B.view('j-09-interior-reward', 'interior', (2, 31, -13), (0, 31, -22), 'Observatory: the vault under the telescope')
