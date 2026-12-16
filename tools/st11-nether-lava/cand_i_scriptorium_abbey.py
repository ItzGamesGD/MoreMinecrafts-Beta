"""Candidate I — 응회암 필사 수도원 (The Tuff Scriptorium Abbey). Round 2.

Who built it and why: an order of scribes built a cloistered abbey on the lava sea to keep the register of what the
sea takes: whatever their crane fishes out of the lava is received, catalogued, copied into the register and shelved
(a working proposal). Who is there now: wither skeletons in the scribes' places, ember blaze hounds in the cloister.
Daily verbs: 건져 올린다 (fish relics out at the landing crane), 접수한다 (receive), 기록한다 (register),
필사한다 (copy), 보관한다 (shelve, lift books between tiers), 종을 친다 (toll the bell for each entry).

Rewards follow the register: recovered relics wait in the relic store next to the receiving room (mid reward); the
sealed registers and the most precious relics are kept in the reliquary at the top of the bell tower, which opens
only from the stack hall's upper gallery (final reward).

Interior first: the stack hall (core room) is three tiers high and runs in the order a record is made
  sorting tables at the cloister door -> copy desks under the west windows -> ink and binding station (north-east)
  -> free-standing stacks on the floor with a central aisle -> book lift (chain hoist through all tiers) -> wall
  shelving on the middle (8) and upper (14) galleries with ladders -> the register dais at the north end.
Levels: G 2 (landing, receiving room, relic store, cloister, stack hall floor), M 8 (middle gallery, dormitory),
U 14 (upper gallery, tower door), R 20 (reliquary in the tower), bell chamber 26.
"""
import math

from st11_lib import AIR, Build, S, mix
import st11_kit as K

FOUND = -12
G, M, U, R, BELL = 2, 8, 14, 20, 26
HX0, HX1, HZ0, HZ1 = -21, -5, -32, -2        # stack hall interior

TB = S('tuff_bricks')
PT = S('polished_tuff')
CT = S('chiseled_tuff_bricks')
TUFF = S('tuff')
DO = S('dark_oak_planks')
DOL = S('dark_oak_log', axis='y')
BOOK = S('bookshelf')
SOUL = S('soul_lantern', hanging='true', waterlogged='false')
SOUL_F = S('soul_lantern', hanging='false', waterlogged='false')
TWALL = S('tuff_brick_wall')
BARS = S('iron_bars')


def tstairs(facing, half='bottom'):
    return S('tuff_brick_stairs', facing=facing, half=half, shape='straight', waterlogged='false')


def cbs(facing):
    return S('chiseled_bookshelf', facing=facing)


def build(stage=5):
    B = K.plan(Build('i_scriptorium_abbey', '응회암 필사 수도원 (The Tuff Scriptorium Abbey)'))
    wall = mix([(TB, 80), (TUFF, 10), (PT, 10)], 91)
    base = mix([(S('magma_block'), 35), (S('blackstone'), 40), (S('basalt', axis='y'), 25)], 92)
    deep = mix([(S('blackstone'), 70), (S('basalt', axis='y'), 30)], 93)
    # ------------------------------------------------------------------ stage 3
    _plinth(B, wall, base, deep)
    _stack_hall(B, wall)
    _tower(B, wall)
    _cloister(B, wall)
    _south_range(B, wall)
    _doors(B)
    _stack_hall_equipment(B)
    if stage >= 4:
        _exterior(B, wall)
    if stage >= 5:
        _other_rooms(B)
    _register(B)
    _views(B)
    return B


# ====================================================================== stage 3
def _plinth(B, wall, base, deep):
    for x in range(-29, 21):
        for z in range(-34, 15):
            if 6 <= x <= 10 and -19 <= z <= -15:
                continue                                   # the lava well in the cloister court
            if z > 7 and not (-6 <= x <= 12):
                continue
            for y in range(FOUND, G + 1):
                B.set(x, y, z, deep if y < -1 else base if y <= 1 else (PT if y == G else wall))


def _stack_hall(B, wall):
    """Interior x -21..-5, z -32..-2, floor 2, open to 19 (ceiling 20 under the roof).
    Galleries at M 8 and U 14: west arm x -21..-19, east arm x -7..-5, north arm z -32..-30."""
    K.walls(B, HX0, HZ0, HX1, HZ1, G + 1, 20, wall)
    K.rect(B, HX0 - 1, HZ0 - 1, HX1 + 1, HZ1 + 1, 20, DO)
    K.air(B, HX0, G + 1, HZ0, HX1, 19, HZ1)
    for lvl in (M, U):
        cells = set(K.deck(B, -21, -32, -19, -2, lvl, DO)) | set(K.deck(B, -7, -32, -5, -2, lvl, DO)) | \
            set(K.deck(B, -18, -32, -8, -30, lvl, DO))
        for (x, z) in cells:
            if x in (-19, -7) or z == -30:
                B.set(x, lvl - 1, z, S('dark_oak_log', axis='z' if x in (-19, -7) else 'x'))
        K.rail_around(B, cells, lvl + 1, TWALL)
        for z in range(-29, -1, 4):                         # wall shelving on the gallery walls
            for x in (-21, -5):
                for y in (lvl + 1, lvl + 2, lvl + 3):
                    B.set(x, y, z, cbs('east' if x < -10 else 'west'))
                    B.set(x, y, z + 1, BOOK)
            for x in (-21, -5):                             # rolling ladders on the shelving
                if z % 8 == 3:
                    pass
        for x, zs in ((-19, (-28, -24, -20, -16, -12, -8, -4)), (-7, (-28, -24, -12))):   # posts, clear of the stairs
            for z in zs:
                B.box(x, lvl - 5, z, x, lvl - 2, z, DOL)
    # stairs on the east side: G -> M climbing north (z -3..-8, landing z -9 on the east arm),
    # M -> U climbing north (z -16..-21 on the east arm's outer lane, landing z -22)
    K.flight(B, [-7, -6], -3, G, 'north', 6, 'tuff_brick_stairs', support=TB)
    for z in range(-8, -2):
        for x in (-7, -6):
            B.clear(x, M, z) if z > -8 else None
    K.flight(B, [-6, -5], -16, M, 'north', 6, 'tuff_brick_stairs', support=TB)
    for z in range(-21, -15):
        for x in (-6, -5):
            if z > -21:
                B.clear(x, U, z)
    for z in range(-21, -15):                               # keep the shelving clear of the second flight
        for y in range(M + 1, U + 3):
            if B.get(-5, y, z) and 'stairs' not in B.get(-5, y, z):
                B.clear(-5, y, z)


def _tower(B, wall):
    """Bell tower at the hall's south-west corner: interior x -27..-23, z -7..-1 (lanes x -27..-26 and -24..-23,
    newel x -25). Solid below U; switchback U 14 -> R 20; reliquary 21..24; bell chamber from 26."""
    for x in range(-28, -21):
        for z in range(-8, 1):
            for y in range(G + 1, U + 1):
                B.set(x, y, z, wall)
    K.walls(B, -27, -7, -23, -1, U + 1, BELL + 6, wall)
    K.air(B, -27, U + 1, -7, -23, R - 1, -1)
    K.switchback(B, [-27, -26], [-24, -23], -7, -1, U, R, 'tuff_brick_stairs', PT, newel=-25, start='south')
    # close the well at the reliquary floor except where the last flight arrives
    for x in range(-25, -22):                                # lane a (x -27..-26) stays open: the last flight
        for z in range(-7, -2):
            B.set(x, R, z, PT)
    for z in range(-6, -2):
        B.set(-25, R + 1, z, TWALL)
    K.air(B, -27, R + 1, -7, -23, R + 4, -1)
    for x in range(-27, -22):                                # reliquary ceiling / bell-chamber floor
        for z in range(-7, 0):
            B.set(x, R + 5, z, DO)
    K.ladder(B, -23, -7, R + 1, R + 5, 'south')             # ladder up to the bell chamber
    B.clear(-23, R + 5, -7)
    K.air(B, -27, R + 6, -7, -23, BELL + 5, -1)


def _cloister(B, wall):
    """Cloister walk: ring 3 wide, outer x -3..19, z -32..-2 (court x 1..15, z -28..-6), floor 2, roof at 7."""
    ring = []
    for x in range(-3, 20):
        for z in range(-32, -1):
            if 1 <= x <= 15 and -28 <= z <= -6:
                continue
            ring.append((x, z))
            B.set(x, G, z, PT if (x + z) % 2 else TB)
            for y in range(G + 1, 7):
                B.set(x, y, z, AIR)
            B.set(x, 7, z, DO)
    for x in range(-4, 21):                                 # outer walls (west wall = the hall's east wall)
        for z in range(-33, 0):
            if (x in (-4, 20) or z in (-33, -1)) and not (1 <= x <= 15 and -28 <= z <= -6):
                for y in range(G + 1, 8):
                    B.set(x, y, z, wall)
    for x in range(0, 17):                                  # arcade on the court side: piers every 3
        for z in range(-29, -4):
            on_edge = (x in (0, 16) and -29 <= z <= -5) or (z in (-29, -5) and 0 <= x <= 16)
            if not on_edge:
                continue
            k = (x + z) % 3
            for y in range(G + 1, 7):
                if k == 0 or y >= 6:
                    B.set(x, y, z, PT if k == 0 else TB)
            B.set(x, G + 1, z, TWALL if k else PT)
    # court: soul soil garden around the lava well, tuff paths
    for x in range(1, 16):
        for z in range(-28, -5):
            if 6 <= x <= 10 and -19 <= z <= -15:
                continue
            B.set(x, G, z, PT if x == 8 or z == -17 else S('soul_soil'))
            for y in range(G + 1, 7):
                B.clear(x, y, z)
    for x in range(5, 12):
        for z in range(-20, -13):
            if x in (5, 11) or z in (-20, -14):
                B.set(x, G + 1, z, TWALL)
    for x in (8,):
        B.clear(x, G + 1, -14); B.clear(x, G + 1, -20)
    B.box(8, G + 1, -21, 8, G + 1, -21, PT)


def _south_range(B, wall):
    """Receiving room x -3..7 and relic store x 9..19 (z 0..5, floor 2, open to 7); dormitory above (M 8)."""
    K.room(B, -3, 0, 7, 5, G, 5, wall, PT)                  # receiving 3..7, ceiling 8
    K.room(B, 9, 0, 19, 5, G, 5, wall, PT)                  # relic store
    K.room(B, -3, 0, 19, 5, M, 4, wall, DO)                 # dormitory 9..12, ceiling 13
    # ladder from the receiving room up to the dormitory
    K.ladder(B, -3, 5, G + 1, M, 'north')
    B.clear(-3, M, 5)


def _doors(B):
    K.door(B, 1, G, 6, 'x', w=2, h=3)                       # landing -> receiving room
    K.door(B, 4, G, -1, 'x', w=2, h=2)                      # receiving room -> cloister walk
    K.door(B, 8, G, 2, 'z', w=2, h=2)                       # receiving room -> relic store
    K.door(B, -4, G, -4, 'z', w=2, h=3)                     # cloister walk -> stack hall
    K.door(B, -22, U, -2, 'z', w=1, h=2)                    # upper gallery -> tower (the abbot's door)
    B.clear(-22, U + 1, -1); B.clear(-22, U + 2, -1)


def _stack_hall_equipment(B):
    # 1. sorting tables at the cloister door
    for x in range(-12, -8):
        B.set(x, G + 1, -4, S('tuff_brick_slab', type='top', waterlogged='false'))
    B.set(-11, G + 2, -4, S('barrel', facing='up', open='false'))
    B.set(-9, G + 2, -4, S('decorated_pot', facing='south', cracked='false', waterlogged='false'))
    # 2. copy desks under the west windows (bays every 4): lectern, seat, ink well, candle
    for z in range(-28, -4, 4):
        B.set(-21, G + 1, z, S('lectern', facing='east', has_book='false', powered='false'))
        B.set(-20, G + 1, z, S('dark_oak_stairs', facing='west', half='bottom', shape='straight', waterlogged='false'))
        B.set(-21, G + 1, z + 1, S('tuff_brick_slab', type='top', waterlogged='false'))
        B.set(-21, G + 2, z + 1, S('flower_pot'))
        B.set(-21, G + 1, z - 1, S('chiseled_bookshelf', facing='east'))
    # 3. ink and binding station (north-east): ink cauldrons, brewing stands, binding press (anvil), drying racks
    for (x, z) in ((-8, -29), (-7, -29)):
        B.set(x, G + 1, z, S('cauldron'))
    B.set(-8, G + 1, -28, S('brewing_stand', has_bottle_0='false', has_bottle_1='false', has_bottle_2='false'))
    B.set(-6, G + 1, -28, S('anvil', facing='north'))
    for z in range(-27, -24):
        B.set(-5, G + 1, z, S('loom', facing='west'))
        for y in (G + 2, G + 3):
            B.set(-5, y, z, S('dark_oak_trapdoor', facing='west', half='bottom', open='true', powered='false', waterlogged='false'))
    # 4. free-standing stacks with a central aisle (x -14..-12)
    for z in (-26, -22, -18, -14, -10, -7):
        for x in list(range(-17, -14)) + list(range(-11, -8)):
            for y in (G + 1, G + 2, G + 3):
                B.set(x, y, z, BOOK if (x + y) % 3 else cbs('south'))
        B.set(-17, G + 4, z, SOUL_F)
        B.set(-9, G + 4, z, SOUL_F)
    # 5. book lift through all tiers (x -13, z -20): chain, shafts, platforms at each gallery height
    for y in range(G + 1, 20):
        B.set(-13, y, -20, S('iron_chain', axis='y'))
    for y in (G + 1, M, U):
        B.set(-14, y, -20, S('dark_oak_trapdoor', facing='east', half='top', open='false', powered='false', waterlogged='false'))
        B.set(-12, y, -20, S('barrel', facing='up', open='false'))
    for y in range(G + 1, 20):
        B.set(-13, y, -21, S('dark_oak_fence'))
        B.set(-13, y, -19, S('dark_oak_fence'))
    B.set(-13, 19, -20, S('grindstone', face='ceiling', facing='north'))
    # lift landings: bridges from the galleries to the lift (M and U), crossing the light well
    for lvl in (M, U):
        for x in range(-18, -13):
            B.set(x, lvl, -20, DO)
            B.set(x, lvl + 1, -21, TWALL); B.set(x, lvl + 1, -19, TWALL)
    # 6. register dais at the north end
    for x in range(-16, -9):
        for z in (-29, -28):
            B.set(x, G + 1, z, PT)
    B.set(-13, G + 2, -29, S('lectern', facing='south', has_book='false', powered='false'))
    for x in (-15, -11):
        B.set(x, G + 2, -28, S('candle', candles='3', lit='true', waterlogged='false'))
    B.set(-13, G + 1, -27, S('tuff_brick_stairs', facing='north', half='bottom', shape='straight', waterlogged='false'))
    # roof-truss lamps
    for z in range(-30, -2, 6):
        B.chain(-13, z, 19, 17)
        B.set(-13, 16, z, SOUL)


def _exterior(B, wall):
    # hall: buttresses between the windows, tall lancets on all three tiers, steep dark-oak roof
    for z in range(-32, -1, 4):
        for x in (HX0 - 2, HX1 + 2):
            if x == HX1 + 2:
                continue
            for y in range(G + 1, 18):
                B.set(x, y, z, PT if y % 5 else CT)
    for z in range(-30, -3, 4):
        for lvl, (lo, hi) in ((G, (4, 7)), (M, (10, 12)), (U, (15, 18))):
            K.arch_opening(B, 'x', HX0 - 1, z, z + 1, lo, hi, BARS)
            if lvl != G:
                K.arch_opening(B, 'x', HX1 + 1, z, z + 1, lo + 1, hi, BARS) if lvl == U else None
    K.gable_roof(B, HX0 - 1, HZ0 - 1, HX1 + 1, HZ1 + 1, 21, 'z', 'dark_oak_stairs', DO, over=1, gable=wall)
    for y in range(21, 28):                                 # rose window in the south gable
        for x in range(-16, -9):
            d = math.hypot(x + 13, y - 24)
            if d <= 3.2:
                B.set(x, y, HZ1 + 1, BARS if d < 2.3 else CT)
    for y in range(21, 28):
        for x in range(-16, -9):
            d = math.hypot(x + 13, y - 24)
            if d <= 3.2:
                B.set(x, y, HZ0 - 1, BARS if d < 2.3 else CT)
    for z in range(-30, -1, 6):                             # roof ventilators (soul fire smoke over the lamps)
        B.set(-13, 31, z, PT)
    # tower: corner buttresses, lancets on the stair, belfry openings, spire
    for (x, z) in ((-29, -9), (-21, -9), (-29, 1)):
        for y in range(G + 1, BELL + 4):
            B.set(x, y, z, PT if y % 6 else CT)
    for y in (U + 3, U + 9):
        K.arch_opening(B, 'z', 0, -27, -26, y, y + 2, BARS)
    K.arch_opening(B, 'x', -28, -5, -3, R + 1, R + 3, BARS)
    K.arch_opening(B, 'z', -8, -26, -24, R + 1, R + 3, BARS)
    for (axis, at, u0, u1) in (('x', -28, -6, -2), ('x', -22, -6, -2), ('z', -8, -27, -23), ('z', 0, -27, -23)):
        K.arch_opening(B, axis, at, u0, u1, BELL + 1, BELL + 4)
    for (x, z) in ((-26, -5), (-24, -3)):
        B.set(x, BELL + 4, z, S('bell', attachment='ceiling', facing='north', powered='false'))
        B.set(x, BELL + 5, z, DO)
    for x in range(-28, -21):
        for z in range(-8, 1):
            B.set(x, BELL + 6, z, PT)
    top = K.hip_roof(B, -28, -8, -22, 0, BELL + 7, 'dark_oak_stairs', DO, over=0)
    for y in range(top + 1, top + 9):
        B.set(-25, y, -4, DO if y < top + 7 else (S('lightning_rod', facing='up', powered='false', waterlogged='false') if y == top + 8 else PT))
    for x in range(-26, -23):                               # needle spire on the pyramid
        for z in range(-5, -2):
            for y in range(top - 2, top + 3):
                B.set(x, y, z, DO)
    for y in range(top + 3, top + 12):
        B.set(-25, y, -4, PT if y < top + 11 else S('lightning_rod', facing='up', powered='false', waterlogged='false'))
    # cloister roofs (lean-to toward the court) and outer wall lancets
    for x in range(-4, 21):
        for z in range(-33, 0):
            if (x, z) and not (0 <= x <= 16 and -29 <= z <= -5):
                if B.get(x, 7, z) == DO or x in (-4, 20) or z in (-33, -1):
                    B.set(x, 8, z, S('dark_oak_slab', type='bottom', waterlogged='false'))
    for z in range(-30, -3, 4):
        K.arch_opening(B, 'x', 20, z, z + 1, G + 2, G + 4, BARS)
    for x in range(1, 18, 4):
        K.arch_opening(B, 'z', -33, x, x + 1, G + 2, G + 4, BARS)
    # south range: windows, gable roof, the porter's bell
    for x in (-1, 3, 12, 16):
        K.arch_opening(B, 'z', 6, x, x + 1, G + 2, G + 4, BARS)
        K.arch_opening(B, 'z', 6, x, x + 1, M + 2, M + 3, BARS)
    K.gable_roof(B, -4, -1, 20, 6, M + 6, 'x', 'dark_oak_stairs', DO, over=1, gable=wall)
    # landing: quay steps and the relic crane fishing over the lava
    for x in range(-6, 13):
        for z in range(7, 15):
            B.set(x, G, z, PT if (x + z) % 3 else TB)
    for y in range(G + 1, G + 14):
        B.set(10, y, 12, DOL)
    B.polyline([(10, G + 13, 12), (10, G + 11, 22)], S('dark_oak_log', axis='z'), r=0.5)
    B.chain(10, 22, G + 10, 1)
    B.set(10, 0, 22, S('iron_block'))
    B.set(11, G + 1, 12, S('grindstone', face='floor', facing='east'))
    for x in (-6, 12):
        for y in range(G + 1, G + 5):
            B.set(x, y, 14, PT)
        B.set(x, G + 5, 14, SOUL_F)


def _other_rooms(B):
    # receiving room: intake table, scales, register lectern
    for x in range(0, 5):
        B.set(x, G + 1, 1, S('tuff_brick_slab', type='top', waterlogged='false'))
    B.set(2, G + 2, 1, S('decorated_pot', facing='south', cracked='false', waterlogged='false'))
    B.set(6, G + 1, 4, S('lectern', facing='west', has_book='false', powered='false'))
    # relic store: racks and the mid reward
    for x in range(10, 19, 2):
        for z in (1, 4):
            B.set(x, G + 1, z, S('chiseled_bookshelf', facing='south' if z == 1 else 'north'))
            B.set(x, G + 2, z, S('decorated_pot', facing='south', cracked='false', waterlogged='false'))
    B.set(16, G + 1, 2, S('chest', facing='west', type='single', waterlogged='false'))
    # dormitory: cots along the walls, two beds at the east end
    for x in range(0, 13, 3):
        B.set(x, M + 1, 1, S('dark_oak_slab', type='bottom', waterlogged='false'))
        B.set(x, M + 1, 4, S('dark_oak_slab', type='bottom', waterlogged='false'))
    for x in (16, 18):
        B.set(x, M + 1, 4, S('black_bed', facing='north', occupied='false', part='foot'))
        B.set(x, M + 1, 3, S('black_bed', facing='north', occupied='false', part='head'))
    # reliquary: the vault on a plinth, reliquary niches
    B.set(-24, R + 1, -6, S('vault', facing='south', ominous='false', vault_state='inactive'))
    B.set(-23, R + 1, -6, S('chiseled_bookshelf', facing='south'))
    B.set(-24, R + 2, -7, S('candle', candles='2', lit='true', waterlogged='false')) if False else None
    for z in (-2,):
        B.set(-27, R + 1, z, S('lectern', facing='east', has_book='false', powered='false'))


def _register(B):
    K.floor_level(B, 'G 대서고 바닥 · 회랑 · 접수실 · 유품 보관실', G)
    K.floor_level(B, 'M 중층 회랑 · 숙사', M)
    K.floor_level(B, 'U 상층 회랑 · 탑 계단 입구', U)
    K.floor_level(B, 'R 성유물실(탑)', R)
    K.reg_room(B, 'stack hall', '대서고', 'core', HX0, HZ0, HX1, HZ1, G)
    K.reg_room(B, 'middle gallery', '중층 회랑', 'route', HX0, HZ0, HX1, HZ1, M,
               test=lambda x, z: x <= -19 or x >= -7 or z <= -30 or z == -20)
    K.reg_room(B, 'upper gallery', '상층 회랑', 'route', HX0, HZ0, HX1, HZ1, U,
               test=lambda x, z: x <= -19 or x >= -7 or z <= -30 or z == -20)
    K.reg_room(B, 'cloister', '회랑(클로이스터)', 'route', -3, -32, 19, -2, G, test=lambda x, z: not (0 <= x <= 16 and -29 <= z <= -5))
    K.reg_room(B, 'court', '안뜰·용암 우물', 'room', 1, -28, 15, -6, G)
    K.reg_room(B, 'receiving room', '접수실', 'room', -3, 0, 7, 5, G)
    K.reg_room(B, 'relic store', '유품 보관실', 'reward', 9, 0, 19, 5, G)
    K.reg_room(B, 'dormitory', '숙사', 'room', -3, 0, 19, 5, M)
    K.reg_room(B, 'tower stair', '탑 계단', 'route', -27, -7, -23, -1, U)
    K.reg_room(B, 'reliquary', '성유물실', 'reward', -27, -7, -23, -1, R)
    K.reg_room(B, 'landing', '인양 부두', 'route', -6, 7, 12, 14, G)
    B.mark('entrance', [2, 3, 13])
    B.mark('reward_mid', [16, G + 1, 2])
    B.mark('reward_main', [-24, R + 1, -6])
    B.section = {'axis': 'z', 'at': -20, 'keep': '-'}
    B.inhabitant = [(10, 3, 12), (2, 3, 8), (2, 3, 3), (12, 3, 3), (4, 3, -2), (-2, 3, -4), (-6, 3, -4), (-10, 3, -5),
                    (-20, 3, -12), (-13, 3, -20), (-7, 3, -28), (-6, 3, -4), (-6, 9, -10), (-6, 9, -16), (-6, 15, -22),
                    (-20, 15, -20), (-21, 15, -2), (-25, 15, -1), (-24, 21, -4)]


def _views(B):
    B.view('i-01-far-approach', 'far', (36, 28, 74), (-6, 16, -14), 'South-east approach near the fog limit: bell tower, hall roof, cloister')
    B.view('i-02-far-west', 'far', (-82, 20, -6), (-10, 16, -16), 'From the west: the buttressed stack hall and the tower spire')
    B.view('i-03-mid-landing', 'mid', (16, 4, 36), (-4, 12, -6), 'Mid distance from the landing: relic crane, south range, tower')
    B.view('i-04-route-cloister', 'route', (18, 3, -3), (-2, 4, -30), 'In the cloister walk: arcade, soul-soil court and the lava well')
    B.view('i-05-interior-entrance', 'interior', (-7, 4, -3), (-18, 8, -10), 'Just inside the stack hall from the cloister: sorting tables, stacks, galleries')
    B.view('i-06-interior-core', 'interior', (-13, 3, -3), (-13, 10, -28), 'Stack hall down the central aisle to the register dais, the book lift on the way')
    B.view('i-07-interior-core-upper', 'interior', (-19, 16, -4), (-11, 4, -20), 'From the upper gallery down into the three tiers')
    B.view('i-08-interior-relic-store', 'interior', (12, 3, 3), (16, 3, 1), 'Relic store (mid reward)')
    B.view('i-09-interior-reward', 'interior', (-24, 21, -2), (-24, 21, -6), 'Reliquary at the top of the tower: the vault')
