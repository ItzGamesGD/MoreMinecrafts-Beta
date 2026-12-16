"""Candidate F — 석영 수도교 양수장 (Quartz Aqueduct Lift Works). Round 2.

Who built it and why: an old engineering works that lifted lava out of the sea and sent it north along a white quartz
aqueduct (a working proposal; the destination is left open). Who is there now: the works' treadwheel is still turned
by a magma core siege golem; blazes and magma cubes come up the intake pit. Daily verbs of the works: 퍼 올린다 (lift),
돌린다 (drive the treadwheel), 걸러 낸다 (skim slag), 저장한다 (hold in the header cistern), 흘려보낸다 (release
through the sluice), 정비한다 (maintain).

Interior first (round-2 rule): the pump hall is the core room, three storeys high around the process line
  intake pit (open to the lava sea) -> bucket chain (cauldron buckets between two chain loops) -> lower/upper drums
  -> treadwheel and gear train (wheel, gear, vertical shaft, head shaft) -> tipping trough (ceiling level)
  -> header cistern (second core room, in the tower) -> slag skimmer gantry and slag chute -> sluice gate
  -> aqueduct channel (lava runs in it and falls from the broken north end).
Levels: G (floor y 2), M gallery (y 10), C catwalk / cistern deck (y 18), V valve-master's room (y 26).
The exterior wraps those rooms: the hall's roof covers the three-storey pump hall, the stair turret holds the real
switchback stair, the tall tower holds the cistern with the valve-master's room on top, the workshop chimney stands on
its forge, the slag vent rises from the skimmer bench, and the aqueduct leaves the tower where the sluice is.
"""
import math

from st11_lib import AIR, Build, S, mix
import st11_kit as K

FOUND = -12
G, M, C, V = 2, 10, 18, 26

QB = S('quartz_bricks')
QS = S('smooth_quartz')
QBL = S('quartz_block')
CQ = S('chiseled_quartz_block')
QPY = S('quartz_pillar', axis='y')
QPX = S('quartz_pillar', axis='x')
QPZ = S('quartz_pillar', axis='z')
IRON = S('iron_block')
BARS = S('iron_bars')
CHAIN = S('iron_chain', axis='y')
CHAIN_X = S('iron_chain', axis='x')
LAVA = S('lava', level='0')
BAS_X = S('polished_basalt', axis='x')
BAS_Y = S('polished_basalt', axis='y')
BAS_Z = S('polished_basalt', axis='z')
DECK = S('smooth_quartz_slab', type='top', waterlogged='false')
GRATE = S('iron_trapdoor', facing='north', half='top', open='false', powered='false', waterlogged='false')
ROOF_ST = 'deepslate_tile_stairs'
ROOF = S('deepslate_tiles')
MAGMA = S('magma_block')
LANT = S('lantern', hanging='true', waterlogged='false')
LANT_F = S('lantern', hanging='false', waterlogged='false')


def trapdoor(facing, half='top', open_=False):
    return S('iron_trapdoor', facing=facing, half=half, open='true' if open_ else 'false', powered='false', waterlogged='false')


def build(stage=5):
    B = K.plan(Build('f_quartz_lift', '석영 수도교 양수장 (Quartz Aqueduct Lift Works)'))
    wall = mix([(QB, 78), (QBL, 14), (QS, 8)], 61)
    base = mix([(MAGMA, 40), (S('blackstone'), 35), (S('basalt', axis='y'), 25)], 62)
    deep = mix([(S('blackstone'), 70), (S('basalt', axis='y'), 30)], 63)

    # ------------------------------------------------------------------ stage 3: rooms, circulation, core equipment
    _plinths(B, wall, base, deep)
    _hall(B, wall)
    _stair_tower(B, wall)
    _wings(B, wall)
    _cistern_tower(B, wall)
    _aqueduct_channel(B, wall, base, deep)
    _dock(B, base, deep)
    _bucket_chain(B)
    _drive_train(B)
    _hall_floor_equipment(B)
    _cistern_equipment(B)
    if stage >= 4:
        # -------------------------------------------------------------- stage 4: exterior wrapping the rooms
        _exterior(B, wall, base, deep)
    if stage >= 5:
        # -------------------------------------------------------------- stage 5: walkable skeleton of the other rooms
        _other_rooms(B)
    _register(B)
    _views(B)
    return B


# ====================================================================== stage 3
def _plinths(B, wall, base, deep):
    """Quartz-faced plinths standing in the lava; the intake pit is left open to the sea."""
    def column(x, z, top):
        for y in range(FOUND, top + 1):
            B.set(x, y, z, deep if y < -1 else base if y <= 1 else wall)
    for x in range(-23, 23):
        for z in range(-28, 11):
            if -4 <= x <= 4 and -8 <= z <= -1:
                continue                       # intake pit: the lava sea itself shows through the hall floor
            if x < -11 and z < -13:
                continue
            if x > 11 and z < -13:
                continue
            column(x, z, G)
    for x in range(-4, 5):                     # the pit's air above the lava (y 1..2) belongs to the hall
        for z in range(-8, 0):
            for y in (1, 2):
                B.clear(x, y, z)


def _hall(B, wall):
    """Pump hall: interior x -10..10, z -12..8, floor G, open to y 26 (ceiling 27). Galleries at M (west + north
    arms) and C (west catwalk + crossing to the upper drum)."""
    K.walls(B, -10, -12, 10, 8, G + 1, 27, wall)
    K.rect(B, -11, -13, 11, 9, 27, QS)
    K.air(B, -10, G + 1, -12, 10, 26, 8)
    K.door(B, -1, G, 9, 'x', w=3, h=3)                       # front door (south)
    # M gallery (floor 10): west arm x -10..-8, z -12..8; north arm x -7..10, z -12..-10
    west = K.deck(B, -10, -12, -8, 8, M, QS)
    north = K.deck(B, -7, -12, 10, -10, M, QS)
    gallery = set(west) | set(north)
    for (x, z) in gallery:
        B.set(x, M - 1, z, S('smooth_quartz_slab', type='top', waterlogged='false') if (x + z) % 2 else QS)
        B.clear(x, M - 1, z) if False else None
    for (x, z) in gallery:                                   # beams under the deck
        if x == -8 or z == -10:
            B.set(x, M - 1, z, QPZ if x == -8 else QPX)
    K.rail_around(B, gallery, M + 1, BARS)
    B.clear(9, M + 1, -9)                                    # top of the service ladder
    for z in (-9, -4, 1, 6):                                 # gallery posts on the hall floor
        B.box(-8, G + 1, z, -8, M - 1, z, QPY)
    for x in (-3, 3):
        B.box(x, G + 1, -10, x, M - 1, -10, QPY)
    B.box(9, G + 1, -10, 9, M - 1, -10, QPY)
    K.ladder(B, 9, -9, G + 1, M, 'south')                    # engineers' shortcut floor -> gallery
    # C catwalk (floor 18): west run x -10..-9, z -12..7 and the crossing to the upper-drum platform along z -5
    cw = K.deck(B, -10, -12, -9, 7, C, GRATE)
    cross = K.deck(B, -8, -5, 3, -5, C, GRATE)
    plat = K.deck(B, 4, -6, 6, -4, C, GRATE)
    cat = set(cw) | set(cross) | set(plat)
    K.rail_around(B, cat, C + 1, BARS)
    for z in (-10, -3, 4):                                   # hangers from the ceiling
        B.chain(-8, z, 26, C + 2)
    for x in (-6, 6):
        B.chain(x, -6, 26, C + 2) if x == 6 else B.chain(x, -4, 26, C + 2)
    for (x, z) in cat:
        if B.get(x, C - 1, z) in (None, AIR) and (x + z) % 5 == 0:
            B.set(x, C - 1, z, trapdoor('north', 'top'))  # stiffeners under the grating (visual only)


def _stair_tower(B, wall):
    """Switchback stair turret west of the hall's south bay: interior x -16..-12, z 0..7, newel x -14.
    Landings: south G 2 / M 10 / C 18 (doors into the hall), north 6 / 14."""
    K.room(B, -16, 0, -12, 7, G, 19, wall, QS, ceil=QS)   # floor 2, walls to 22, ceiling 22
    K.switchback(B, [-16, -15], [-13, -12], 0, 7, G, C, 'smooth_quartz_stairs', QS, newel=-14, start='south')
    for y in (G, M, C):
        K.door(B, -11, y, 6, 'z', w=2, h=2)


def _wings(B, wall):
    """East wing: workshop (G) under the engineer's office (M). West wing: parts store (M) over the open slag yard."""
    K.room(B, 12, -12, 20, 3, G, 7, wall, QS)               # workshop y 3..9, ceiling 10 = office floor
    K.room(B, 12, -12, 20, 3, M, 4, wall, QS)               # office y 11..14, ceiling 15
    K.door(B, 11, G, -7, 'z', w=2, h=2)                      # hall <-> workshop
    K.door(B, 15, G, 4, 'x', w=2, h=3)                       # workshop <-> terrace
    K.door(B, 11, M, -11, 'z', w=1, h=2)                     # gallery <-> office
    # parts store over the slag yard
    K.room(B, -21, -12, -12, -3, M, 4, wall, QS)
    K.door(B, -11, M, -6, 'z', w=2, h=2)                     # gallery <-> parts store
    K.air(B, -22, G + 1, -13, -12, M - 1, -2)               # the yard under it is open
    for (x, z) in ((-22, -13), (-22, -8), (-22, -2), (-17, -13), (-17, -2), (-12, -13), (-12, -2)):
        B.box(x, G + 1, z, x, M - 1, z, QPY)


def _cistern_tower(B, wall):
    """Header-cistern tower north of the hall: interior x -10..10, z -26..-14. Solid masonry up to the deck (18)
    except the cistern (lava 15..17), the sluice pit and channel. Valve-master's room above (floor 26)."""
    for x in range(-11, 12):
        for z in range(-27, -12):
            for y in range(G + 1, C + 1):
                B.set(x, y, z, wall if (x in (-11, 11) or z in (-27, -13)) else QS)
    K.walls(B, -10, -26, 10, -14, C + 1, V, wall)
    K.air(B, -10, C + 1, -26, 10, V - 1, -14)
    K.rect(B, -10, -26, 10, -14, V, QS)                      # cistern room ceiling = valve-master's floor
    for x in range(-5, 6):                                   # the cistern
        for z in range(-22, -17):
            for y in range(15, 18):
                B.set(x, y, z, LAVA)
            B.clear(x, C, z)
    for x in range(-1, 2):                                   # sluice channel and pit (north)
        for z in range(-27, -22):
            B.set(x, 15, z, LAVA)
            if -26 <= z <= -24:
                for y in (16, 17, 18):
                    B.clear(x, y, z)
    for x in range(-1, 2):
        B.set(x, 16, -25, BARS)                              # the sluice gate, raised above the flow
        B.set(x, 17, -25, IRON)
    K.door(B, -10, C, -13, 'x', w=2, h=2)                    # catwalk -> cistern deck
    K.door(B, 3, C, -27, 'x', w=2, h=2)                      # cistern deck -> aqueduct walk
    # stair up to the valve-master's room along the east side (x 7..8), climbing north from z -15
    K.flight(B, [7, 8], -15, C, 'north', 8, 'smooth_quartz_stairs', support=QS)
    for z in range(-22, -14):
        for x in (7, 8):
            B.clear(x, V, z)
    # valve-master's room: interior x -8..8, z -25..-15, floor 26, walls 27..32, ceiling 33
    K.walls(B, -8, -25, 8, -15, V + 1, V + 6, wall)
    K.air(B, -8, V + 1, -25, 8, V + 5, -15)
    K.rect(B, -8, -25, 8, -15, V + 6, QS)
    for z in range(-22, -14):
        B.set(6, V + 1, z, BARS)                             # stairwell rail


def _aqueduct_channel(B, wall, base, deep):
    """Channel x -1..1 (lava at y 15), walls x -2 / 2 up to 17, maintenance walk x 3..5 at deck height 18."""
    for z in range(-76, -27):
        broken = z < -73
        for x in range(-2, 3):
            B.set(x, 14, z, QS)
        for x in (-2, 2):
            for y in (15, 16, 17):
                if not (broken and y > 15 - (z + 74) and x == -2):
                    B.set(x, y, z, wall)
        for x in range(-1, 2):
            B.set(x, 15, z, LAVA)
        if z >= -72:
            for x in range(2, 6):
                B.set(x, C, z, QS if x == 2 else GRATE)
                for y in (C + 1, C + 2, C + 3):
                    B.clear(x, y, z)
            B.set(2, C + 1, z, BARS)
            B.set(6, C + 1, z, BARS)
            if z % 4 == 0:
                for y in range(15, C):
                    B.set(5, y, z, QS)                    # brackets under the walk
                B.set(4, C - 1, z, trapdoor('west', 'top'))
    for x in range(-1, 2):                                   # the broken end: the last cells are open, lava falls
        B.clear(x, 14, -76)
        B.clear(x, 15, -77)


def _dock(B, base, deep):
    for x in range(-2, 3):
        for z in range(11, 27):
            for y in range(FOUND, G + 1):
                if y == G or (x in (-2, 2) and z % 5 == 0):
                    B.set(x, y, z, QS if y == G else (base if y <= 1 else deep))
    for x in range(-5, 6):
        for z in range(22, 28):
            B.set(x, G, z, QS)
            B.set(x, G - 1, z, base)


def _bucket_chain(B):
    """Bucket chain: lower drum in the intake pit (centre y 1, z -5), upper drum under the roof (y 23), two chain loops
    at x -2 / 2 rising on the south run (z -3, full lava cauldrons) and returning on the north run (z -7, empty)."""
    for x in range(-3, 4):
        for (cy, cz) in ((1, -5), (23, -5)):
            for dy in range(-2, 3):
                for dz in range(-2, 3):
                    if dy * dy + dz * dz <= 5:
                        B.set(x, cy + dy, cz + dz, IRON if (dy * dy + dz * dz >= 3 or x in (-3, 3)) else BAS_X)
    for x in range(-4, 5):                                   # lower axle and bearings on the pit rim
        if abs(x) == 4:
            B.set(x, 1, -5, BAS_X)
    for x in (-5, 5):
        B.set(x, G + 1, -5, IRON)
        B.set(x, G + 2, -5, S('heavy_core', waterlogged='false'))
    for x in range(-10, 11):                                 # upper axle wall to wall
        if abs(x) > 3:
            B.set(x, 23, -5, BAS_X)
    for x in (-5, 5):
        B.set(x, 22, -5, IRON)
        B.set(x, 24, -5, IRON)
        B.chain(x, -5, 26, 25)
    for x in range(-10, 11):                                 # ceiling beam
        B.set(x, 26, -5, IRON)
    for z in (-3, -7):
        for x in (-2, 2):
            B.chain(x, z, 20, 4)
    for y in (5, 9, 13, 17):
        for x in (-1, 0, 1):
            B.set(x, y, -3, S('lava_cauldron'))
    for y in (7, 11, 15, 19):
        for x in (-1, 0, 1):
            B.set(x, y, -7, S('cauldron'))
    # tipping trough: catches the north run as the buckets turn over, then runs north through the wall to the cistern
    for z in range(-17, -7):
        B.set(-1, 22, z, IRON); B.set(1, 22, z, IRON)
        B.set(0, 22, z, MAGMA)
        B.set(-2, 23, z, S('iron_trapdoor', facing='east', half='bottom', open='true', powered='false', waterlogged='false'))
        B.set(2, 23, z, S('iron_trapdoor', facing='west', half='bottom', open='true', powered='false', waterlogged='false'))
        if z % 3 == 0:
            B.chain(-1, z, 25 if z > -13 else 25, 23)
            B.chain(1, z, 25, 23)
    for x in (-2, -1, 0, 1, 2):
        B.set(x, 22, -13, IRON if x in (-2, 2) else (MAGMA if x == 0 else IRON))
        B.clear(x, 23, -13)


def _drive_train(B):
    """Treadwheel (x 6..9, centre y 8 z 2, radius 6) walked by the golem, gear and shafts up to the upper drum."""
    cy, cz, r = 8, 2, 6
    for y in range(cy - r - 1, cy + r + 2):
        for z in range(cz - r - 1, cz + r + 2):
            d = math.hypot(y - cy, z - cz)
            if abs(d - r) < 0.55:
                B.set(6, y, z, IRON)
                B.set(9, y, z, IRON)
                ang = math.atan2(y - cy, z - cz)
                if int(round(ang / (math.pi / 12))) % 2 == 0:
                    B.set(7, y, z, QS); B.set(8, y, z, QS)        # tread slats
            elif d < r - 0.6:
                for x in (7, 8):
                    B.clear(x, y, z)
    for k in range(8):                                       # spokes
        a = k * math.pi / 4
        for t in range(1, r):
            y, z = int(round(cy + t * math.sin(a))), int(round(cz + t * math.cos(a)))
            B.set(6, y, z, BARS); B.set(9, y, z, BARS)
    for x in range(5, 11):
        B.set(x, cy, cz, BAS_X if x not in (6, 9) else IRON)
    B.set(11, cy, cz, IRON)                                  # bearing in the east wall
    for dy in range(-2, 3):                                  # gear at the axle end
        for dz in range(-2, 3):
            if dy * dy + dz * dz <= 5:
                B.set(10, cy + dy, cz + dz, IRON if dy * dy + dz * dz >= 3 else BAS_X)
    B.set(10, cy - 2, cz, S('grindstone', face='wall', facing='west'))
    for y in range(cy + 3, 23):                              # vertical shaft
        B.set(10, y, cz, BAS_Y)
    B.set(10, 16, cz, IRON); B.set(10, 23, cz, IRON)
    for z in range(-4, cz):                                  # head shaft along z to the upper drum
        B.set(10, 23, z, BAS_Z)
    B.set(10, 23, -5, IRON)
    B.set(9, 23, -5, S('grindstone', face='wall', facing='west'))


def _hall_floor_equipment(B):
    """The pump-hall floor (band 1-4 blocks above G): pit rail, drum bearings, bucket racks, chain spools, the intake
    gate winch, spare gear stock and the floor drain to the pit."""
    for x in range(-5, 6):
        for z in range(-9, 1):
            if (x in (-5, 5) or z in (-9, 0)) and B.get(x, G + 1, z) in (None, AIR):
                B.set(x, G + 1, z, BARS)
    # intake gate on the pit's south edge: winch drum, chains down to a grate in the pit
    for x in range(-2, 3):
        B.set(x, G + 3, 1, BAS_X)
    for x in (-3, 3):
        B.box(x, G + 1, 1, x, G + 3, 1, IRON)
    for x in (-1, 1):
        B.chain(x, 0, G + 2, 1)
    for x in range(-2, 3):
        B.set(x, 1, -1, BARS)
    # spare bucket racks along the south wall (x -10..-3, z 8): cauldrons on two shelves
    for x in range(-10, -2):
        B.set(x, G + 1, 8, S('cauldron') if x % 2 else S('lava_cauldron'))
        B.set(x, G + 2, 8, trapdoor('north', 'top'))
        B.set(x, G + 3, 8, S('cauldron'))
        B.set(x, G + 4, 8, trapdoor('north', 'top'))
    # chain spools (two drums on stands) west of the pit
    for z in (2, 4):
        for x in (-10, -6):
            B.box(x, G + 1, z, x, G + 2, z, IRON)
        for x in range(-9, -6):
            B.set(x, G + 2, z, BAS_X)
            B.set(x, G + 3, z, CHAIN_X)
            B.set(x, G + 1, z, CHAIN_X if x == -8 else AIR)
    # spare gear stock and bench under the north gallery
    for x in range(-7, 3, 3):
        B.set(x, G + 1, -12, S('grindstone', face='floor', facing='south'))
        B.set(x + 1, G + 1, -12, IRON)
        B.set(x + 1, G + 2, -12, S('grindstone', face='floor', facing='south'))
    for x in range(4, 9):
        B.set(x, G + 1, -12, S('smooth_quartz_slab', type='top', waterlogged='false'))
    B.set(5, G + 2, -12, S('anvil', facing='east'))
    B.set(7, G + 2, -12, S('lever', face='floor', facing='south', powered='false'))
    # floor drain grates around the pit's north corners (spill runs back into the pit)
    for (x, z) in ((-6, -10), (6, -10), (-7, -2), (-7, -6)):
        B.set(x, G, z, GRATE)
    # pit-side drum brake: lever posts
    for z in (-3, -7):
        B.set(-6, G + 1, z, IRON)
        B.set(-6, G + 2, z, S('lever', face='floor', facing='east', powered='false'))


def _cistern_equipment(B):
    """Cistern room (deck 18): rim rail, skimmer gantry, slag bench and chute, float gauge, sluice pit."""
    for x in range(-6, 7):
        for z in range(-23, -16):
            if (x in (-6, 6) or z in (-23, -17)) and not (x == -6 and z == -20):
                B.set(x, C + 1, z, BARS)
    for x in range(-10, 6):                                  # skimmer gantry rail under the ceiling (clear of the stair)
        B.set(x, V - 1, -20, IRON)
    for (x, z) in ((-3, -20), (3, -20)):
        B.set(x, V - 2, z, S('heavy_core', waterlogged='false'))
        B.chain(x, z, V - 3, C + 1)
    for z in range(-22, -17):                                # rake head just above the lava
        B.set(-3, C, z, BARS)
        B.set(3, C, z, BARS)
    for x in range(-10, -6):                                 # slag bench (west deck)
        for z in range(-22, -17):
            B.set(x, C + 1, z, MAGMA if (x + z) % 3 else S('blackstone'))
            if (x + z) % 2 == 0:
                B.set(x, C + 2, z, S('blackstone_slab', type='bottom', waterlogged='false'))
    B.set(-10, C + 1, -15, S('hopper', facing='west', enabled='true'))
    B.set(-11, C + 1, -15, IRON)
    for (x, z) in ((-7, -16), (-8, -16)):
        B.set(x, C + 1, z, S('cauldron'))
    # float gauge on the east rim
    B.chain(5, -20, V - 1, C + 1)
    B.set(5, C, -20, S('heavy_core', waterlogged='false'))
    for y in range(C + 1, V - 1):
        B.set(10, y, -20, QS if y % 2 else S('target'))
    # sluice pit rail and gate rods up to the valve-master's wheel
    for x in range(-2, 3):
        for z in (-26, -23):
            if B.get(x, C + 1, z) in (None, AIR):
                B.set(x, C + 1, z, BARS)
    for z in (-26, -25, -24):
        for x in (-2, 2):
            B.set(x, C + 1, z, BARS)
    for x in (-1, 1):
        B.chain(x, -25, V, C - 0)
    B.set(0, C - 0, -25, AIR)


# ====================================================================== stage 4: exterior
def _exterior(B, wall, base, deep):
    # hall: pilasters, cornice, windows, roof
    for z in (-13, -7, -1, 4, 9):
        for x in (-12, 12):
            if x == -12 and -2 <= z <= 9 or x == 12 and -14 <= z <= 5:
                top0 = 23 if x == -12 else 16
            else:
                top0 = G + 1
            for y in range(top0, 27):
                B.set(x, y, z, QPY)
            B.set(x, 27, z, CQ)
    for x in (-12, -6, 0, 6, 12):
        if abs(x) < 12:
            for y in range(G + 1, 27):
                if not (-6 <= x <= 6 and y <= 10):
                    B.set(x, y, 10, QPY)
            B.set(x, 27, 10, CQ)
    for x in range(-12, 13):
        for z in (-14, 10):
            pass
    for x in range(-12, 13):
        B.set(x, 27, 10, B.get(x, 27, 10) or QS)
    # south facade: great arched window over the bucket chain, clerestory side windows
    K.arch_opening(B, 'z', 9, -4, 4, 12, 24, BARS)
    for x in range(-4, 5):
        B.set(x, 11, 10, S('smooth_quartz_slab', type='top', waterlogged='false'))
    for x in (-8, 8):
        K.arch_opening(B, 'z', 9, x - 1, x + 1, 13, 18, BARS)
    # clerestory on both long walls (catwalk / drum level), between pilasters
    for (z0, z1) in ((-11, -9), (-5, -3), (1, 2), (6, 7)):
        if z0 >= -1:
            K.arch_opening(B, 'x', -11, z0, z1, 23, 26, BARS) if z0 >= -1 else None
        K.arch_opening(B, 'x', 11, z0, z1, 20, 25, BARS) if z1 < 5 or z0 >= 6 else None
        if z1 <= -3:
            K.arch_opening(B, 'x', -11, z0, z1, 18, 25, BARS)
    for x in range(-12, 13):                                 # cornice
        for z in (-14, 10):
            if B.get(x, 27, z) in (None, AIR):
                B.set(x, 27, z, QS)
    for z in range(-14, 11):
        for x in (-12, 12):
            if B.get(x, 27, z) in (None, AIR):
                B.set(x, 27, z, QS)
    K.low_gable_roof(B, -11, -13, 11, 9, 28, 'z', 'deepslate_tile_slab', ROOF, over=1, gable=wall)
    for y in range(28, 33):                                  # oculus in the south gable over the drum line
        for x in range(-2, 3):
            if (x * x + (y - 30) ** 2) <= 5:
                B.set(x, y, 9, BARS if (x * x + (y - 30) ** 2) <= 2 else CQ)
    for z in range(-12, 9, 4):                               # roof ventilator caps along the ridge (drum heat)
        B.set(0, 35, z, IRON); B.set(0, 36, z, S('iron_trapdoor', facing='north', half='bottom', open='false', powered='false', waterlogged='false'))
    # portico
    for x in range(-6, 7):
        for z in range(10, 15):
            B.set(x, G, z, QS if (x + z) % 2 else QBL)
    for x in (-6, -3, 3, 6):
        for y in range(G + 1, 10):
            B.set(x, y, 14, QPY)
        B.set(x, 10, 14, CQ)
    for x in range(-7, 8):
        for z in range(10, 16):
            B.set(x, 11, z, QS)
        B.set(x, 10, 15, S('smooth_quartz_slab', type='top', waterlogged='false'))
    for i in range(0, 6):                                    # pediment
        for x in range(-7 + i, 8 - i):
            B.set(x, 12 + i, 15, S('smooth_quartz_stairs', facing='south', half='bottom', shape='straight', waterlogged='false')
                  if x in (-7 + i, 7 - i) else wall)
    B.set(0, 14, 15, CQ)
    # stair turret: windows at the landings, hip roof
    for (z, y) in ((8, G + 2), (8, M + 2), (8, C + 2)):
        K.arch_opening(B, 'z', z, -15, -13, y, y + 2, BARS)
    for y in (G + 6, M + 6):
        K.arch_opening(B, 'z', -1, -15, -13, y, y + 1, BARS)
    for z in (2, 4):
        B.set(-17, M + 4, z, BARS); B.set(-17, C + 3, z, BARS)
    for x in range(-18, -9):
        for z in range(-2, 10):
            if x in (-18, -10) or z in (-2, 9):
                B.set(x, 23, z, QS)
    K.hip_roof(B, -17, -1, -11, 8, 24, ROOF_ST, ROOF, over=1)
    B.set(-14, 28, 3, IRON); B.set(-14, 29, 3, S('lightning_rod', facing='up', powered='false', waterlogged='false'))
    # wings: windows and roofs
    for z in (-9, -4, 1):
        K.arch_opening(B, 'x', 21, z - 1, z, G + 2, G + 5, BARS)
        K.arch_opening(B, 'x', 21, z - 1, z, M + 2, M + 4, BARS)
    for x in (14, 18):
        K.arch_opening(B, 'z', 4, x, x + 1, M + 2, M + 4, BARS)
    _flat_roof(B, 11, -13, 21, 4, 15, wall)
    for z in (-10, -6):
        K.arch_opening(B, 'z', -13, z - 4, z - 3, M + 2, M + 3, BARS) if False else None
    for x in (-19, -15):
        K.arch_opening(B, 'z', -2, x, x + 1, M + 2, M + 3, BARS)
        K.arch_opening(B, 'z', -13, x, x + 1, M + 2, M + 3, BARS)
    K.arch_opening(B, 'x', -22, -9, -6, M + 2, M + 4, BARS)
    _flat_roof(B, -22, -13, -11, -2, 15, wall)
    # workshop chimney on the forge (east wall)
    for y in range(G + 1, 27):
        for x in (21, 22):
            for z in (-4, -3):
                B.set(x, y, z, QB if y < 24 else CQ)
    B.set(21, 27, -4, S('campfire', lit='true', signal_fire='true', facing='north', waterlogged='false'))
    B.set(22, 27, -3, S('campfire', lit='true', signal_fire='false', facing='north', waterlogged='false'))
    # cistern tower: windows on the cistern room (it glows), crown terrace, valve room windows, spire
    for x0 in (-8, -3, 3) if False else (-8, 4):
        K.arch_opening(B, 'x', -11, -24 + (0 if x0 < 0 else 0), -22, C + 2, C + 5, BARS) if x0 < 0 else None
    for (u0, u1) in ((-24, -22), (-19, -17)):
        K.arch_opening(B, 'x', -11, u0, u1, C + 2, C + 6, BARS)
        K.arch_opening(B, 'x', 11, u0, u1, C + 2, C + 6, BARS)
    for (u0, u1) in ((-8, -6), (6, 8)):
        K.arch_opening(B, 'z', -27, u0, u1, C + 2, C + 6, BARS)
    for x in range(-12, 13):
        for z in range(-28, -11):
            if x in (-12, 12) or z in (-28, -12):
                B.set(x, V, z, QS)
                if (x + z) % 2 == 0:
                    B.set(x, V + 1, z, S('quartz_slab', type='bottom', waterlogged='false'))
    for z in (-26, -20, -14):
        for x in (-11, 11):
            for y in range(G + 1, V):
                B.set(x + (1 if x > 0 else -1), y, z, QPY)
    for (u0, u1) in ((-24, -22), (-18, -16)):
        K.arch_opening(B, 'x', -9, u0, u1, V + 2, V + 4, BARS)
        K.arch_opening(B, 'x', 9, u0, u1, V + 2, V + 4, BARS)
    for (u0, u1) in ((-6, -3), (3, 6)):
        K.arch_opening(B, 'z', -26, u0, u1, V + 2, V + 4, BARS)
    K.arch_opening(B, 'z', -14, -2, 2, V + 2, V + 4, BARS)
    top = K.hip_roof(B, -9, -26, 9, -14, V + 7, ROOF_ST, ROOF, over=1)
    for y in range(top - 3, top + 4):                        # cistern fume vent / lantern on the spire
        B.set(0, y, -20, IRON if y < top + 1 else (S('iron_bars') if y < top + 3 else IRON))
    for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        B.set(dx, top + 1, -20 + dz, S('lantern', hanging='false', waterlogged='false'))
    B.set(0, top + 4, -20, S('lightning_rod', facing='up', powered='false', waterlogged='false'))
    # slag vent stack on the tower's west face, from the skimmer bench up past the eaves
    for y in range(C + 1, V + 9):
        B.set(-12, y, -19, IRON if y % 4 else QS)
        B.set(-12, y, -20, IRON if y % 4 else QS)
    B.set(-12, V + 9, -19, S('campfire', lit='true', signal_fire='true', facing='north', waterlogged='false'))
    # slag chute pipe down the tower's west face into the yard
    for y in range(G + 2, C + 1):
        B.set(-12, y, -15, S('hopper', facing='down', enabled='true') if y % 3 == 0 else IRON)
    B.set(-12, G + 1, -14, S('hopper', facing='south', enabled='true'))
    # aqueduct arches: piers every 8 blocks, semicircular arches between them
    for pz in range(-32, -80, -8):
        for z in (pz, pz - 1):
            for x in range(-3, 7):
                for y in range(FOUND, 14):
                    B.set(x, y, z, deep if y < -1 else base if y <= 1 else wall)
    for z in range(-76, -27):
        for x in range(-3, 7):
            if B.get(x, 13, z) is None:
                B.set(x, 13, z, wall)
        k = (-32 - z) % 8
        if k in (0, 1):
            continue
        u = (k - 1) - 2.5                                    # -2.5 .. 2.5 across the 6-wide opening
        intrados = 6 + int(round(math.sqrt(max(0.0, 9.6 - u * u))))
        for x in range(-3, 7):
            for y in range(intrados + 1, 14):
                B.set(x, y, z, wall if y > intrados + 1 else (CQ if x in (-3, 6) else wall))
    for z in range(-76, -27):                                # cornice line under the channel
        for x in (-3, 6):
            B.set(x, 14, z, QS if z % 8 else CQ)
    for z in range(-75, -80, -1):                            # broken stubs
        for x in range(-3, 2):
            if (x + z) % 3:
                B.set(x, 12 + ((x * 7 + z) % 3), z, wall)
    # dock details: bollards and lantern posts
    for z in range(13, 27, 4):
        for x in (-3, 3):
            B.set(x, G, z, QS)
            B.set(x, G + 1, z, S('quartz_slab', type='bottom', waterlogged='false') if z % 8 else QPY)
            if z % 8 == 1:
                B.set(x, G + 2, z, QPY); B.set(x, G + 3, z, LANT_F)
    for x in (-5, 5):
        for y in range(G + 1, G + 6):
            B.set(x, y, 27, QPY)
        B.set(x, G + 6, 27, CQ)
        B.set(x, G + 7, 27, LANT_F)


def _flat_roof(B, x0, z0, x1, z1, y, wall):
    """Flat leaded roof with a quartz parapet (the wings stay low so the hall's clerestory stays open)."""
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            edge = x in (x0, x1) or z in (z0, z1)
            if edge and B.get(x, y + 1, z) in (None, AIR):
                B.set(x, y + 1, z, S('smooth_quartz_slab', type='bottom', waterlogged='false') if (x + z) % 2 else QS)
            if not edge:
                B.set(x, y, z, ROOF)


# ====================================================================== stage 5: skeleton of the other rooms
def _other_rooms(B):
    # workshop: forge hearth on the chimney, anvil, chain-spool rack, work bench
    B.set(20, G + 1, -4, S('blast_furnace', facing='west', lit='true'))
    B.set(20, G + 1, -3, S('lava_cauldron'))
    B.set(20, G + 2, -4, QB); B.set(20, G + 2, -3, QB)
    B.set(18, G + 1, -4, S('anvil', facing='north'))
    for z in range(-11, -6):
        B.set(20, G + 1, z, S('smooth_quartz_slab', type='top', waterlogged='false'))
        B.set(20, G + 2, z, S('iron_chain', axis='z') if z % 2 else S('grindstone', face='floor', facing='west'))
    for x in range(13, 18):
        B.set(x, G + 1, -12, S('chiseled_bookshelf', facing='south'))
    B.set(13, G + 1, 2, S('barrel', facing='up', open='false'))
    # engineer's office: drafting desks at the hall window, plan cabinets
    for z in range(-9, -5):
        B.set(11, M + 2, z, BARS); B.set(11, M + 3, z, BARS)
    B.set(12, M + 1, -8, S('lectern', facing='west', has_book='false', powered='false'))
    B.set(12, M + 1, -6, S('lectern', facing='west', has_book='false', powered='false'))
    for z in range(-3, 3):
        B.set(20, M + 1, z, S('chiseled_bookshelf', facing='west'))
        B.set(20, M + 2, z, S('chiseled_bookshelf', facing='west'))
    B.set(16, M + 1, -2, S('cartography_table'))
    # parts store: racks of spare buckets and chain, the mid reward
    for x in range(-20, -13, 2):
        for z in (-11, -10):
            B.set(x, M + 1, z, S('cauldron'))
            B.set(x, M + 2, z, trapdoor('south', 'top'))
            B.set(x, M + 3, z, S('iron_chain', axis='x'))
    for x in range(-20, -13):
        B.set(x, M + 1, -4, S('chiseled_bookshelf', facing='north') if x % 3 else S('barrel', facing='north', open='false'))
    B.set(-16, M + 1, -7, S('chest', facing='east', type='single', waterlogged='false'))
    # slag yard: heap under the chute, rail out to the tipping edge
    for (x, z, h) in ((-13, -12, 2), (-12, -12, 1), (-13, -11, 1), (-14, -12, 1)):
        for y in range(G + 1, G + 1 + h):
            B.set(x, y, z, MAGMA if (x + y) % 2 else S('blackstone'))
    for x in range(-21, -14):
        B.set(x, G + 1, -9, S('rail', shape='east_west', waterlogged='false'))
    B.set(-15, G + 1, -10, S('lava_cauldron'))
    # valve-master's room: sluice hand wheel, ledger desk, the vault
    cy, cx = V + 3, 0
    for y in range(V + 1, V + 6):
        for x in range(-2, 3):
            d = math.hypot(x, y - cy)
            if abs(d - 2) < 0.6:
                B.set(x, y, -22, IRON)
            elif d < 1.4 and (x == 0 or y == cy):
                B.set(x, y, -22, BARS)
    B.set(0, cy, -22, IRON)
    for z in range(-25, -22):
        B.set(0, cy, z, BAS_Z)
    for x in (-1, 1):
        B.chain(x, -24, V + 2, V + 1)
        B.set(x, V, -24, IRON)
    B.set(-6, V + 1, -24, S('vault', facing='south', ominous='false', vault_state='inactive'))
    B.set(-7, V + 1, -24, S('chiseled_bookshelf', facing='south'))
    B.set(-5, V + 1, -24, S('chiseled_bookshelf', facing='south'))
    B.set(-7, V + 1, -18, S('lectern', facing='east', has_book='false', powered='false'))
    for z in range(-20, -16):
        B.set(-8, V + 1, z, S('chiseled_bookshelf', facing='east'))


def _register(B):
    K.floor_level(B, 'G 펌프 홀 바닥 · 공방 · 슬래그 하치장', G)
    K.floor_level(B, 'M 기어 회랑 · 사무실 · 부품 창고', M)
    K.floor_level(B, 'C 상부 통로 · 수조실 · 수도교 순찰로', C)
    K.floor_level(B, 'V 수문장실', V)
    K.reg_room(B, 'pump hall floor', '펌프 홀', 'core', -10, -12, 10, 8, G)
    K.reg_room(B, 'gear gallery', '기어 회랑', 'route', -10, -12, 10, -10, M, test=lambda x, z: x <= -8 or z <= -10)
    K.reg_room(B, 'gear gallery west', '기어 회랑(서)', 'route', -10, -9, -8, 8, M)
    K.reg_room(B, 'upper catwalk', '상부 통로·드럼 정비대', 'route', -10, -12, 6, 7, C,
               test=lambda x, z: x <= -9 or -6 <= z <= -4)
    K.reg_room(B, 'cistern room', '수조실', 'core', -10, -26, 10, -14, C)
    K.reg_room(B, 'workshop', '정비 공방', 'room', 12, -12, 20, 3, G)
    K.reg_room(B, 'engineer office', '기술자 사무실', 'room', 12, -12, 20, 3, M)
    K.reg_room(B, 'parts store', '부품 창고', 'reward', -21, -12, -12, -3, M)
    K.reg_room(B, 'slag yard', '슬래그 하치장', 'room', -21, -12, -12, -3, G)
    K.reg_room(B, 'stair turret', '계단탑', 'route', -16, 0, -12, 7, G)
    K.reg_room(B, "valve-master's room", '수문장실', 'reward', -8, -25, 8, -15, V)
    K.reg_room(B, 'aqueduct walk', '수도교 순찰로', 'route', 3, -72, 5, -28, C)
    K.reg_room(B, 'dock and portico', '부두·현관', 'route', -6, 10, 6, 27, G)
    B.mark('entrance', [0, 3, 26])
    B.mark('reward_mid', [-16, M + 1, -7])
    B.mark('reward_main', [-6, V + 1, -24])
    B.section = {'axis': 'x', 'at': 0, 'keep': '+'}
    B.plan_crop = ((-25, -46, 25, 29), '수도교는 z -46에서 잘라 표시(실제 z -78까지)')
    B.inhabitant = [(0, 3, 25), (0, 3, 12), (9, 3, 9), (15, 3, 7), (15, 3, 0), (12, 3, -6), (9, 3, -8),
                    (9, 11, -11), (11, 11, -11), (16, 11, -6), (11, 11, -11), (-9, 11, -11), (-9, 11, 6),
                    (-12, 11, 7), (-12, 19, 7), (-9, 19, 6), (-9, 19, -12), (-9, 19, -15), (-8, 19, -20),
                    (8, 19, -15), (8, 27, -23), (0, 27, -20)]


def _views(B):
    B.view('f-01-far-approach', 'far', (34, 9, 74), (0, 22, -18), 'South-east approach near the fog limit: hall, turret, cistern tower, aqueduct going north')
    B.view('f-02-far-aqueduct', 'far', (78, 14, -40), (0, 18, -38), 'From the east: the arcade of the aqueduct and the lavafall at its broken end')
    B.view('f-03-mid-dock', 'mid', (-16, 5, 40), (0, 16, -4), 'Mid distance from the landing stage: portico, great window, turret')
    B.view('f-04-route-aqueduct', 'route', (4, 19, -66), (0, 26, -20), 'On the aqueduct walk looking back at the cistern tower (dead-end lookout branch)')
    B.view('f-05-interior-entrance', 'interior', (0, 3, 7), (0, 9, -8), 'Just inside the front door: intake pit, bucket chain, treadwheel')
    B.view('f-06-interior-core', 'interior', (-6, 3, 7), (5, 8, -8), 'Pump-hall floor overview from the turret door')
    B.view('f-07-interior-core-upper', 'interior', (-8, 19, -5), (4, 4, 2), 'From the upper catwalk down onto the pit, the bucket chain and the wheel')
    B.view('f-08-interior-cistern', 'interior', (6, 19, -18), (-6, 19, -22), 'Cistern room: skimmer gantry, slag bench, float gauge')
    B.view('f-09-interior-reward', 'interior', (5, 27, -16), (-6, 28, -23), "Valve-master's room: sluice hand wheel and the vault")
