"""Candidate H — 피글린 물물교환 계량소 (The Piglin Barter Exchange). Round 2.

Who built it and why: piglins raised a trading post on the open lava where cargo brought by strider barges was
weighed, sorted and paid for in gold (a working proposal). Who is there now: crimson nether golems still haul crates
between the piers and the hall, a piglin bastion executioner keeps the counting house. Daily verbs: 받는다 (take in at
the counters), 단다 (weigh), 가른다 (sort down the chutes), 내준다 (pay out), 쌓아 둔다 (stack in the storehouse),
센다 (count the gold).

Rewards follow the trade: sorted goods end in the storehouse behind the hall (mid reward); the gold taken in is
counted upstairs and locked in the domed treasury (final reward), reached through the clerks' office.
Customers and clerks split at the counter line: the player enters with the customers (open arcade), crosses to the
clerks' side at the counter gate, then follows the goods (scales -> chutes -> storehouse) and the gold (gallery ->
clerks' office -> counting house -> treasury).

Interior first: the barter hall (core room) is laid out in trade order from south to north
  arcade -> customer strip -> counters (intake hoppers, payout droppers, grille screens) -> hopper runs -> three
  balance scales (posts, beams at gallery height, cauldron pans on chains, weight stacks) -> overhead cargo trolley
  rail -> sorting chutes into the north wall -> storehouse bins; the clerks' gallery runs round three sides at 8.
Levels: G 2 (hall, storehouse, customs, cargo shed), M 8 (gallery, clerks' office), C 14 (roof terrace,
counting house, treasury under the gold dome).
"""
import math

from st11_lib import AIR, Build, S, mix
import st11_kit as K

FOUND = -12
G, M, C = 2, 8, 14

RB = S('resin_bricks')
CRB = S('chiseled_resin_bricks')
RBLK = S('resin_block')
CST = S('crimson_stem', axis='y')
SCX = S('stripped_crimson_stem', axis='x')
SCZ = S('stripped_crimson_stem', axis='z')
SCH = S('stripped_crimson_hyphae', axis='y')
CP = S('crimson_planks')
GOLD = S('gold_block')
RAWG = S('raw_gold_block')
SHROOM = S('shroomlight')
BARS = S('iron_bars')
CHAIN = S('iron_chain', axis='y')
CHX = S('iron_chain', axis='x')
RWALL = S('resin_brick_wall')
FENCE = S('crimson_fence')


def slab(kind='top'):
    return S('resin_brick_slab', type=kind, waterlogged='false')


def rstairs(facing, half='bottom'):
    return S('resin_brick_stairs', facing=facing, half=half, shape='straight', waterlogged='false')


def build(stage=5):
    B = K.plan(Build('h_barter_exchange', '피글린 물물교환 계량소 (The Piglin Barter Exchange)'))
    wall = mix([(S('mud_bricks'), 86), (S('packed_mud'), 14)], 81)
    base = mix([(S('magma_block'), 35), (S('blackstone'), 40), (S('basalt', axis='y'), 25)], 82)
    deep = mix([(S('blackstone'), 70), (S('basalt', axis='y'), 30)], 83)
    floor = mix([(CP, 70), (S('crimson_slab', type='top', waterlogged='false'), 0), (SCX, 15), (RB, 15)], 84)
    # ------------------------------------------------------------------ stage 3
    _plinth(B, wall, base, deep, floor)
    _hall(B, wall, floor)
    _north_block(B, wall, floor)
    _wings(B, wall, floor)
    _doors(B)
    _hall_equipment(B)
    if stage >= 4:
        _exterior(B, wall, base, deep)
    if stage >= 5:
        _other_rooms(B)
    _register(B)
    _views(B)
    return B


# ====================================================================== stage 3
def _plinth(B, wall, base, deep, floor):
    def col(x, z, top, st=None):
        for y in range(FOUND, top + 1):
            B.set(x, y, z, deep if y < -1 else base if y <= 1 else (st or wall))
    for x in range(-28, 29):
        for z in range(-27, 9):
            col(x, z, G, floor if -15 <= x <= 15 and -12 <= z <= 6 else None)
    for x0 in (-22, 18):                           # cargo piers
        for x in range(x0, x0 + 5):
            for z in range(9, 31):
                if x in (x0, x0 + 4) and z % 6 == 3 or z == 30:
                    col(x, z, G)
                else:
                    B.set(x, G, z, CP if (x + z) % 4 else SCZ)
                    B.set(x, G - 1, z, SCX)
    for x in range(-4, 5):                         # central landing stage
        for z in range(9, 19):
            col(x, z, G, RB if x in (-4, 4) else CP) if z % 5 == 3 or x in (-4, 4) else B.set(x, G, z, CP)
            if not (z % 5 == 3 or x in (-4, 4)):
                B.set(x, G - 1, z, SCX)


def _hall(B, wall, floor):
    """Barter hall: interior x -15..15, z -12..6, floor 2, open to 13, ceiling 14 (= roof terrace).
    Gallery at 8: west arm x -15..-13 (z -12..-1), north arm z -12..-10, east arm x 13..15 (z -12..-5)."""
    K.walls(B, -15, -12, 15, 6, G + 1, C, wall)
    K.rect(B, -16, -13, 16, 7, C, RB)
    K.air(B, -15, G + 1, -12, 15, C - 1, 6)
    for x in (-12, -6, 0, 6, 12):                  # open arcade to the quay
        K.arch_opening(B, 'z', 7, x - 1, x + 1, G + 1, G + 5)
    gal = set(K.deck(B, -15, -12, -13, -1, M, CP)) | set(K.deck(B, -12, -12, 12, -10, M, CP)) | \
        set(K.deck(B, 13, -12, 15, -5, M, CP))
    for (x, z) in gal:
        if x in (-13, 13) or z == -10:
            B.set(x, M - 1, z, SCX if z == -10 else SCZ)
    K.rail_around(B, gal, M + 1, FENCE)
    for (x, z) in ((-13, -1), (-13, -5), (-13, -9), (-8, -10), (-3, -10), (3, -10), (8, -10), (13, -9), (13, -5)):
        B.box(x, G + 1, z, x, M - 1, z, CST)
    # clerks' stair along the east wall: climbs north from z 1 to the east gallery arm (landing z -5)
    K.flight(B, [14, 15], 1, G, 'north', 6, 'resin_brick_stairs', support=RB)
    B.clear(14, M + 1, -5); B.clear(15, M + 1, -5)
    for z in range(-4, 2):
        B.set(13, M + 1 - (z + 4) if False else G + 1, z, AIR) if False else None


def _north_block(B, wall, floor):
    """Behind the hall (interior x -15..15, z -25..-14): storehouse G, clerks' office M, counting house C with the
    octagonal treasury (centre 0, -20, radius 4) under the dome."""
    K.room(B, -15, -25, 15, -14, G, 5, wall, CP)                   # storehouse 3..7, ceiling 8
    K.room(B, -15, -25, 15, -14, M, 5, wall, CP)                   # clerks' office 9..13, ceiling 14
    K.room(B, -12, -25, 12, -14, C, 6, wall, CP, ceil=RB)          # counting house 15..20, ceiling 21
    # stair office (8) -> counting house (14) in the east part: climbs east along z -16..-15 from x 6
    K.flight(B, [-16, -15], 6, M, 'east', 6, 'resin_brick_stairs', support=RB)
    # treasury octagon: walls rise through the counting-house roof as the dome's drum (to C + 12)
    for x in range(-5, 6):
        for z in range(-25, -14):
            dx, dz = x, z + 20
            if B.in_octo(dx, dz, 4.2):
                edge = not B.in_octo(dx, dz, 3.2)
                for y in range(C + 1, C + 13):
                    B.set(x, y, z, (CRB if y in (C + 7, C + 12) else wall) if edge else AIR)
                B.set(x, C, z, GOLD if (x + z) % 2 == 0 else RB)
    K.door(B, 0, C, -16, 'z', w=1, h=2)
    B.clear(0, C + 1, -16); B.clear(0, C + 2, -16)
    for y in (C + 1, C + 2):
        B.set(-1, y, -16, CRB); B.set(1, y, -16, CRB)


def _wings(B, wall, floor):
    """Customs (east) and cargo shed (west), interior x 18..27 / -27..-18, z -8..5, floor 2, open to 7."""
    for (x0, x1) in ((18, 27), (-27, -18)):
        K.room(B, x0, -8, x1, 5, G, 5, wall, CP)
        K.door(B, x0 + 2, G, 6, 'x', w=2, h=3)                 # to the pier
    K.door(B, 17, G, -3, 'z', w=2, h=2)
    K.door(B, -17, G, -3, 'z', w=2, h=2)
    for z in (-3, -2):                                        # passage between hall and wing walls
        for x in (16, 17, -16, -17):
            B.set(x, G, z, CP)
            B.clear(x, G + 1, z); B.clear(x, G + 2, z)


def _doors(B):
    """Doors are cut after every room shell stands: hall <-> storehouse (G), gallery <-> clerks' office (M),
    hall <-> customs / cargo shed (G)."""
    K.door(B, -12, G, -13, 'x', w=2, h=2)
    K.door(B, 0, M, -13, 'x', w=2, h=2)
    for x in (16, 17, -16, -17):
        K.door(B, x, G, -3, 'z', w=2, h=2)


def _hall_equipment(B):
    # 1. counters along z 2 (customer strip z 3..6 in front), gate at the west end (x -15..-14)
    for x in range(-13, 16):
        B.set(x, G + 1, 2, slab('top'))
        B.set(x, G + 2, 2, BARS if x % 6 not in (1, 2) else AIR)
        B.set(x, G + 3, 2, SCX)
    for x in (-11, -5, 1, 7, 13):                             # intake windows: hopper into the clerks' side
        B.set(x, G + 1, 2, S('hopper', facing='north', enabled='true'))
        B.set(x, G + 1, 1, S('hopper', facing='north', enabled='true'))
        B.set(x, G + 1, 0, S('barrel', facing='up', open='false'))
    for x in (-8, -2, 4, 10):                                 # payout windows: droppers facing the customers
        B.set(x, G + 1, 1, S('dropper', facing='south', triggered='false'))
        B.set(x, G + 2, 1, S('lever', face='floor', facing='south', powered='false'))
    for x in range(-15, 16, 6):                               # customer strip posts and lamps
        B.set(x, G + 1, 6, S('resin_brick_wall'))
        B.set(x, G + 2, 6, S('lantern', hanging='false', waterlogged='false'))
    # 2. three balance scales on the weighing line (z -3)
    for sx in (-9, 0, 9):
        for y in range(G + 1, M + 1):
            B.set(sx, y, -3, CST)
        B.set(sx, M + 1, -3, CRB)
        for x in range(sx - 3, sx + 4):
            if x != sx:
                B.set(x, M + 1, -3, SCX)
        for px in (sx - 3, sx + 3):
            B.chain(px, -3, M, G + 3)
            B.set(px, G + 2, -3, S('cauldron'))
        for (dx, dz) in ((-1, -2), (1, -2), (-1, -4), (1, -4)):
            B.box(sx + dx, G + 1, -3 + dz + (1 if dz == -2 else -1) * 0, sx + dx, G + (1 if dx < 0 else 2), -3 + dz, S('iron_block'))
        B.set(sx, G + 1, -2, S('heavy_weighted_pressure_plate', power='0'))
        B.set(sx + 2, G + 1, -4, S('heavy_core', waterlogged='false'))
    # hopper runs from the intake barrels to the scale pans
    for x in (-11, -5, 1, 7, 13):
        for z in (-1, -2):
            B.set(x, G + 1, z, S('hopper', facing='north', enabled='true'))
    # 3. sorting chutes north into the storehouse bins, sorting tables between them
    for x in (-9, 0, 9):
        for z in range(-5, -13, -1):
            B.set(x, G + 1, z, S('hopper', facing='north', enabled='true'))
        B.set(x, G + 1, -13, S('hopper', facing='north', enabled='true'))
        B.set(x - 1, G + 2, -6, S('crimson_trapdoor', facing='east', half='bottom', open='true', powered='false', waterlogged='false'))
        B.set(x + 1, G + 2, -6, S('crimson_trapdoor', facing='west', half='bottom', open='true', powered='false', waterlogged='false'))
    for x in (-5, 4):
        for z in (-7, -8):
            for dx in range(0, 3):
                B.set(x + dx, G + 1, z, slab('top'))
        B.set(x + 1, G + 2, -7, S('decorated_pot', facing='south', cracked='false', waterlogged='false'))
        B.set(x, G + 2, -8, S('barrel', facing='up', open='false'))
    # 4. overhead cargo trolley rail (ceiling, z -3 and z -7) with hooks and nets
    for x in range(-12, 13):
        B.set(x, C - 1, -3, CHX)
        B.set(x, C - 1, -7, CHX)
    for (x, z) in ((-5, -3), (5, -3), (-1, -7)):
        B.set(x, C - 2, z, S('iron_block'))
        B.chain(x, z, C - 3, M + 2)
        B.set(x, M + 1, z, S('barrel', facing='up', open='false'))
    for x in range(-12, 13, 4):
        B.set(x, C - 2, -5, S('shroomlight'))


def _exterior(B, wall, base, deep):
    # hall: pilasters and cornice, terrace parapet, skylight
    for x in range(-16, 17, 4):
        for y in range(G + 1, C):
            if B.get(x, y, 7) not in (None, AIR):
                B.set(x, y, 8, CRB if y % 4 == 0 else RB)
    for x in range(-17, 18):
        B.set(x, C, 8, slab('bottom') if x % 2 else RB)
        for z in range(-13, 9):
            if x in (-17, 17) or z == 8:
                B.set(x, C + 1, z, RWALL)
    for z in range(-13, 8):
        for x in (-16, 16):
            B.set(x, C, z, RB)
    for x in range(-6, 7):                                    # skylight over the weighing line
        for z in range(-6, 0):
            B.set(x, C, z, S('orange_stained_glass') if (x + z) % 3 else BARS)
    # arcade voussoirs
    for x in (-12, -6, 0, 6, 12):
        for dx in (-2, -1, 0, 1, 2):
            B.set(x + dx, G + 6, 7, CRB if dx == 0 else RB)
            B.set(x + dx, G + 6, 8, rstairs('north', 'top') if abs(dx) < 2 else RB)
    # wing roofs (resin-tile gables, ridge north-south) and windows
    for (x0, x1) in ((17, 28), (-28, -17)):
        K.gable_roof(B, x0, -9, x1, 6, G + 6, 'z', 'resin_brick_stairs', RB, over=1, gable=S('mud_bricks'))
        for z in (-5, -1, 3):
            K.arch_opening(B, 'x', x1 if x0 > 0 else x0, z, z + 1, G + 2, G + 4, BARS)
    # north block: windows on each storey, counting house parapet, dome and lantern
    for x in (-13, -8, -3, 3, 8, 13):
        K.arch_opening(B, 'z', -26, x, x + 1, M + 2, M + 4, BARS)
        K.arch_opening(B, 'z', -26, x, x + 1, G + 2, G + 3, BARS)
    for z in (-23, -18):
        for xx in (-16, 16):
            K.arch_opening(B, 'x', xx, z, z + 1, M + 2, M + 4, BARS)
        for xx in (-13, 13):
            K.arch_opening(B, 'x', xx, z, z + 1, C + 2, C + 5, BARS)
    for x in (-9, -4, 4, 9):
        K.arch_opening(B, 'z', -26, x - 1, x, C + 2, C + 5, BARS)
    for x in range(-13, 14):
        for z in range(-26, -12):
            if x in (-13, 13) or z in (-26, -13):
                B.set(x, C + 8, z, RWALL if (x + z) % 2 else CRB)
                B.set(x, C + 7, z, RB)
    for x in range(-14, 15):                                  # cornice
        for z in (-27, -12):
            B.set(x, C + 6, z, slab('top'))
    for z in range(-27, -11):
        for x in (-14, 14):
            B.set(x, C + 6, z, slab('top'))
    for z in range(-25, -14):                                 # drum windows and the dome
        for x in range(-5, 6):
            if B.in_octo(x, z + 20, 4.2) and not B.in_octo(x, z + 20, 3.2) and (x == 0 or z + 20 == 0):
                for y in range(C + 9, C + 12):
                    B.set(x, y, z, BARS)
    cy = C + 12
    for x in range(-7, 8):
        for z in range(-27, -12):
            for y in range(cy, cy + 8):
                d = math.sqrt(x * x + (z + 20) ** 2 + ((y - cy) * 1.1) ** 2)
                if 5.0 <= d <= 6.1:
                    B.set(x, y, z, GOLD if (y + x + z) % 6 else S('raw_gold_block'))
                elif d < 5.0:
                    B.set(x, y, z, AIR)
    for x in range(-6, 7):                                    # drum cornice
        for z in range(-26, -13):
            if B.in_octo(x, z + 20, 5.6) and not B.in_octo(x, z + 20, 4.2):
                B.set(x, cy, z, slab('bottom'))
    top = cy + 7
    for y in range(top, top + 4):
        B.set(0, y, -20, GOLD if y < top + 2 else SHROOM)
    for (dx, dz) in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        B.set(dx, top + 2, -20 + dz, S('iron_bars'))
    B.set(0, top + 4, -20, S('lightning_rod', facing='up', powered='false', waterlogged='false'))
    for y in range(C + 7, cy):                                # hanging lamp in the treasury
        pass
    B.chain(0, -20, cy + 4, C + 6)
    B.set(0, C + 5, -20, S('lantern', hanging='true', waterlogged='false'))
    # cargo cranes on the pier heads
    for (px, sgn) in ((-20, -1), (20, 1)):
        for y in range(G + 1, G + 17):
            B.set(px, y, 26, CST)
        B.polyline([(px, G + 16, 26), (px - 9 * sgn, G + 14, 26)], SCX, r=0.5)
        B.polyline([(px, G + 16, 26), (px + 3 * sgn, G + 15, 26)], SCX, r=0.5)
        B.set(px + 3 * sgn, G + 14, 26, S('iron_block'))
        B.chain(px - 8 * sgn, 26, G + 13, G + 5)
        B.set(px - 8 * sgn, G + 4, 26, S('barrel', facing='up', open='false'))
        B.set(px - 8 * sgn, G + 3, 26, S('barrel', facing='up', open='false'))
        B.set(px, G + 17, 26, S('lantern', hanging='false', waterlogged='false'))
    # signal masts with shroomlight lamps at the landing stage
    for x in (-4, 4):
        for y in range(G + 1, G + 9):
            B.set(x, y, 18, RWALL if y < G + 8 else CRB)
        B.set(x, G + 9, 18, SHROOM)
    # quay bollards and lanterns
    for x in range(-27, 28, 6):
        B.set(x, G + 1, 8, CRB)
        B.set(x, G + 2, 8, S('lantern', hanging='false', waterlogged='false'))


def _other_rooms(B):
    # storehouse: bins at the chute ends, crate stacks with aisles, the mid reward
    for x in (-9, 0, 9):
        for dx in (-1, 0, 1):
            B.set(x + dx, G + 1, -15, S('barrel', facing='up', open='false') if dx else S('cauldron'))
    for x in range(-13, 14, 4):
        for z in (-20, -21, -24):
            for y in range(G + 1, G + 1 + (1 + (x + z) % 3)):
                B.set(x, y, z, S('barrel', facing='up', open='false'))
    B.set(-12, G + 1, -18, S('chest', facing='south', type='single', waterlogged='false'))
    for x in range(-14, 15):                                   # shelving along the back wall
        if x % 5:
            for y in (G + 1, G + 3):
                B.set(x, y, -25, S('crimson_shelf', facing='south', powered='false', side_chain='unconnected', waterlogged='false'))
            B.set(x, G + 2, -25, S('barrel', facing='south', open='false'))
    for z in range(-14, -23, -1):                              # the trolley rail continues over the bins
        B.set(-1, G + 5, z, S('iron_chain', axis='z'))
    B.chain(-1, -19, G + 4, G + 3)
    B.set(-1, G + 2, -19, S('iron_block'))
    for x in (-14, 14):                                        # hand trucks
        B.set(x, G + 1, -16, S('crimson_trapdoor', facing='north', half='bottom', open='false', powered='false', waterlogged='false'))
    # clerks' office: ledger desks and the archive wall
    for x in range(-12, 3, 4):
        B.set(x, M + 1, -18, S('lectern', facing='south', has_book='false', powered='false'))
        B.set(x + 1, M + 1, -18, slab('top'))
    for x in range(-14, 6):
        B.set(x, M + 1, -25, S('chiseled_bookshelf', facing='south'))
        B.set(x, M + 2, -25, S('chiseled_bookshelf', facing='south'))
    # counting house: counting tables with raw gold, small scales
    for z in (-24, -19):
        for x in (-10, -9, -8, 8, 9, 10):
            B.set(x, C + 1, z, slab('top'))
        B.set(-9, C + 2, z, S('raw_gold_block') if z == -24 else S('heavy_weighted_pressure_plate', power='0'))
        B.set(9, C + 2, z, S('lightning_rod', facing='up', powered='false', waterlogged='false'))
    # treasury: the vault and gold stacks
    B.set(0, C + 1, -23, S('vault', facing='south', ominous='false', vault_state='inactive'))
    for (x, z) in ((-2, -22), (2, -22)):
        B.set(x, C + 1, z, S('raw_gold_block'))
    # customs: inspection tables and seized cargo; cargo shed: crate stacks and a hand cart
    for x in range(20, 26, 2):
        B.set(x, G + 1, -2, slab('top'))
        B.set(x, G + 2, -2, S('barrel', facing='up', open='false') if x % 4 else S('decorated_pot', facing='south', cracked='false', waterlogged='false'))
    B.set(26, G + 1, -6, S('lectern', facing='west', has_book='false', powered='false'))
    B.set(22, G + 1, -6, S('iron_block')); B.chain(22, -6, G + 4, G + 2)
    B.set(22, G + 5, -6, SCX)
    for x in range(-26, -19, 2):
        for y in range(G + 1, G + 3):
            B.set(x, y, -6, S('barrel', facing='up', open='false'))
    B.set(-22, G + 1, 1, S('crimson_slab', type='bottom', waterlogged='false'))
    for x in range(-26, -18):                                  # hoist beam over the shed door
        B.set(x, G + 5, 3, SCX)
    B.chain(-21, 3, G + 4, G + 2); B.set(-21, G + 1, 3, S('barrel', facing='up', open='false'))


def _register(B):
    K.floor_level(B, 'G 계량 홀 · 창고 · 세관 · 하역장', G)
    K.floor_level(B, 'M 서기 회랑 · 서기실', M)
    K.floor_level(B, 'C 옥상 테라스 · 계수실 · 금고(돔)', C)
    K.reg_room(B, 'barter hall', '계량 홀', 'core', -15, -12, 15, 6, G)
    K.reg_room(B, 'clerks gallery', '서기 회랑', 'route', -15, -12, 15, -1, M,
               test=lambda x, z: x <= -13 or z <= -10 or (x >= 13 and z <= -5))
    K.reg_room(B, 'storehouse', '창고', 'reward', -15, -25, 15, -14, G)
    K.reg_room(B, "clerks' office", '서기실', 'room', -15, -25, 15, -14, M)
    K.reg_room(B, 'counting house', '계수실', 'room', -12, -25, 12, -14, C, test=lambda x, z: not B.in_octo(x, z + 20, 4.2))
    K.reg_room(B, 'treasury', '금고(돔 아래)', 'reward', -4, -24, 4, -16, C, test=lambda x, z: B.in_octo(x, z + 20, 3.2))
    K.reg_room(B, 'customs', '세관 검사실', 'room', 18, -8, 27, 5, G)
    K.reg_room(B, 'cargo shed', '하역장', 'room', -27, -8, -18, 5, G)
    K.reg_room(B, 'quay and landing', '부두·선착장', 'route', -4, 8, 4, 18, G)
    B.mark('entrance', [0, 3, 17])
    B.mark('reward_mid', [-12, G + 1, -18])
    B.mark('reward_main', [0, C + 1, -23])
    B.section = {'axis': 'x', 'at': 0, 'keep': '+'}
    B.inhabitant = [(-20, 3, 20), (-20, 3, 7), (-22, 3, 2), (-17, 3, -3), (-12, 3, -1), (-9, 3, -1), (0, 3, -4),
                    (-12, 3, -12), (-12, 3, -16), (14, 3, 2), (14, 9, -6), (8, 9, -11), (0, 9, -11), (0, 9, -15),
                    (7, 9, -16), (12, 15, -15), (0, 15, -15), (0, 15, -20)]


def _views(B):
    B.view('h-01-far-approach', 'far', (30, 8, 78), (0, 14, -8), 'South-east approach near the fog limit: quay, arcade, terraces and the gold dome')
    B.view('h-02-far-west', 'far', (-80, 30, -18), (0, 14, -10), 'From the west: stepped terraces, the cargo crane and the dome')
    B.view('h-03-mid-quay', 'mid', (-12, 3, 36), (0, 10, -6), 'Mid distance from the landing stage: arcade, piers and cranes')
    B.view('h-04-route-arcade', 'route', (14, 3, 14), (-6, 6, 2), 'On the quay at the arcade: the counters seen through the arches')
    B.view('h-05-interior-entrance', 'interior', (12, 3, 5), (-8, 5, -6), 'Customer strip just inside the arcade: counters, grilles, scales behind')
    B.view('h-06-interior-core', 'interior', (-10, 3, 0), (8, 6, -8), "Barter hall from the clerks' side: scales, hopper runs, chutes")
    B.view('h-07-interior-core-upper', 'interior', (8, 9, -11), (-4, 3, 0), "From the clerks' gallery down onto the weighing line")
    B.view('h-08-interior-storehouse', 'interior', (10, 3, -15), (-10, 3, -24), 'Storehouse: chute bins and crate stacks (mid reward)')
    B.view('h-09-interior-reward', 'interior', (0, 15, -17), (0, 16, -23), 'Treasury under the gold dome: the vault')
