"""Candidate G — 사슬에 묶인 형벌 갤리선 (The Chained Penal Galley). Round 2.

Who built it and why: a warped-timber oared galley that ferried convicts across the lava sea under a piglin overseer
(a working proposal). Who is there now: wither skeletons still sit chained at the oars, a piglin bastion executioner
walks the gangway, a crimson pyre executioner keeps the punishment room. The ship no longer sails: it rides at its own
anchors, two bow cables and one stern cable running down into the lava. Daily verbs: 노를 젓게 한다 (row), 북을 친다
(beat the stroke), 가둔다 (lock up), 압수한다 (confiscate), 감시한다 (watch), 사슬로 묶어 둔다 (chain down).

Rewards follow the ship's order: what the convicts carried is taken from them in the hold and kept in the
confiscation store (mid reward, aft end of the hold); the bounty and the ship's pay sit in the captain's cabin at the
top of the stern castle (final reward). The captain's deck door is iron (locked), so the way in runs through the
oar deck: main deck -> hatch -> gangway (corsia) -> [down to the hold and back] -> overseer's room -> stern stair.

Interior first: the oar deck (core room) is laid out in rowing order along its length
  chain line on the floor -> benches -> oar looms at chest height through the oar ports -> raised central gangway
  (corsia) -> stroke drum platform at the aft end -> ceiling chain rail with lanterns and deck gratings over it.
Levels: hold floor -3, oar deck floor 3 (gangway top 5), main deck 9, forecastle deck 14,
stern castle: overseer 5, chart room 9, captain 14, poop deck 20.
"""
import math

from st11_lib import AIR, Build, S, mix
import st11_kit as K

HOLD, OAR, CORSIA, MAIN, FORE = -3, 3, 5, 9, 14
S1, S2, S3, POOP = 4, 9, 14, 20
X_AFT, X_FORE = -29, 30            # oar-deck bulkheads (stern castle aft of X_AFT, forecastle fore of X_FORE)

WP = S('warped_planks')
WH = S('warped_hyphae', axis='y')
SWX = S('stripped_warped_stem', axis='x')
SWZ = S('stripped_warped_stem', axis='z')
SWY = S('stripped_warped_stem', axis='y')
SWH = S('stripped_warped_hyphae', axis='y')
BARS = S('iron_bars')
IRON = S('iron_block')
CHAIN = S('iron_chain', axis='y')
CHX = S('iron_chain', axis='x')
CHZ = S('iron_chain', axis='z')
SOUL = S('soul_lantern', hanging='true', waterlogged='false')
SOUL_F = S('soul_lantern', hanging='false', waterlogged='false')
FENCE = S('warped_fence')
BALLAST = S('blackstone')


def hw(x):
    """Half beam at the main deck."""
    if x > 26:
        return 9.0 * math.sqrt(max(0.0, 1 - ((x - 26) / 19.0) ** 2))
    if x < -36:
        return 9.0 - (-36 - x) * 0.55
    return 9.0


def fy(y):
    """Hull section: share of the deck half beam at height y (keel at -5, main deck 9)."""
    if y >= MAIN:
        return 1.0
    return math.sqrt(max(0.0, 1 - ((MAIN - y) / 15.0) ** 2))


def inside(x, y, z, shrink=0.0):
    return abs(z) <= hw(x) * fy(y) - shrink and -45 <= x <= 45


def trap(name, facing, half='top', open_=False):
    return S(name, facing=facing, half=half, open='true' if open_ else 'false', powered='false', waterlogged='false')


def build(stage=5):
    B = K.plan(Build('g_penal_galley', '사슬에 묶인 형벌 갤리선 (The Chained Penal Galley)'))
    plank = mix([(WP, 86), (SWH, 8), (WH, 6)], 71)
    # ------------------------------------------------------------------ stage 3: hull volume, decks, rooms, oar deck
    _hull(B, plank)
    _decks(B, plank)
    _hold(B)
    _oar_deck(B)
    _stern_castle(B, plank)
    _forecastle(B, plank)
    _pontoon(B)
    if stage >= 4:
        _exterior(B, plank)
    if stage >= 5:
        _other_rooms(B)
    _register(B)
    _views(B)
    return B


# ====================================================================== stage 3
def _hull(B, plank):
    """Planked hull shell from the keel (-5) to the bulwark (10); everything inside starts as air."""
    for x in range(-45, 46):
        for y in range(-5, MAIN + 2):
            w = hw(x) * (fy(y) if y <= MAIN else 1.0)
            if w < 0.6:
                continue
            for z in range(-int(w) - 1, int(w) + 2):
                if abs(z) > w:
                    continue
                shell = abs(z) > w - 1.15 or y == -5 or not inside(x + 1, y, z) or not inside(x - 1, y, z)
                if y > MAIN:
                    if abs(z) > w - 1.15:
                        B.set(x, y, z, FENCE if y == MAIN + 1 and x % 4 else SWY)
                    continue
                B.set(x, y, z, (WH if y <= 1 else plank) if shell else AIR)
        # keel
        if hw(x) > 0.6:
            B.set(x, -6, 0, WH)
    for x in range(-45, 46):                       # ballast in the bilge under the hold
        for y in range(-5, HOLD + 1):
            for z in range(-9, 10):
                if inside(x, y, z, 1.0) and -28 <= x <= 29:
                    B.set(x, y, z, BALLAST if y < HOLD else plank)


def _decks(B, plank):
    for x in range(-44, 46):
        for z in range(-9, 10):
            if inside(x, OAR, z, 0.9) and X_AFT < x < X_FORE:
                B.set(x, OAR, z, plank)
            if inside(x, MAIN, z, 0.9):
                B.set(x, MAIN, z, plank if (x % 6) else SWZ)
    for x in (X_AFT, X_FORE):                      # bulkheads closing the oar deck and the hold
        for y in range(HOLD, MAIN):
            for z in range(-9, 10):
                if inside(x, y, z, 0.9):
                    B.set(x, y, z, plank)


def _oar_deck(B):
    """Core room: floor 3, open to 8, main deck above at 9. Rowing order across the beam:
    chain line (floor) -> bench -> loom (chest height, through the port) ; raised corsia in the middle."""
    for x in range(X_AFT + 1, X_FORE):              # corsia: z -1..1, top at 5
        for z in (-1, 0, 1):
            B.set(x, OAR + 1, z, SWX)
            B.set(x, CORSIA, z, WP if z else S('warped_slab', type='top', waterlogged='false'))
    for side in (-1, 1):
        for x in range(X_AFT + 2, X_FORE - 1):     # chain line through every shackle, on the floor by the hull
            z = side * 6
            if inside(x, OAR + 1, z, 0.9):
                B.set(x, OAR + 1, z, CHX)
        for x in range(X_AFT + 3, X_FORE - 2, 3):
            for zz in range(3, 6):                  # bench (seat) and foot-stretcher
                B.set(x, OAR + 1, side * zz, S('warped_stairs', facing='west', half='bottom', shape='straight', waterlogged='false'))
                B.set(x + 1, OAR + 1, side * zz, trap('warped_trapdoor', 'east', 'bottom', True))
            for zz in range(2, 9):                  # loom from the handle (2) through the port (8)
                B.set(x, OAR + 3, side * zz, SWZ)
            B.set(x, OAR + 2, side * 8, AIR)        # port opening below the loom
            B.set(x, OAR + 4, side * 7, BARS)       # thole bar
            B.set(x - 1, OAR + 2, side * 4, CHAIN)  # shackle chain from bench to the chain line
    for side in (-1, 1):                            # ceiling chain rail with lanterns, deck gratings above
        for x in range(X_AFT + 1, X_FORE):
            B.set(x, MAIN - 1, side * 4, CHX)
            if x % 6 == 0:
                B.set(x, MAIN - 2, side * 4, SOUL)
        for x in range(-24, 27, 9):
            for zz in (3, 4, 5):
                B.set(x, MAIN, side * zz, trap('iron_trapdoor', 'north', 'top'))
                B.set(x + 1, MAIN, side * zz, trap('iron_trapdoor', 'north', 'top'))
    # stroke drum platform at the aft end, beside the corsia
    for x in range(X_AFT + 1, X_AFT + 5):
        for z in (2, 3, 4):
            B.set(x, CORSIA, z, WP)
            B.set(x, OAR + 1, z, SWY if (x + z) % 2 else WP)
            B.clear(x, OAR + 2, z) if False else None
    for (x, z) in ((X_AFT + 2, 3), (X_AFT + 3, 3), (X_AFT + 2, 4)):
        B.set(x, CORSIA + 1, z, S('note_block', instrument='basedrum', note='0', powered='false'))
    B.set(X_AFT + 3, CORSIA + 1, 4, S('bell', attachment='floor', facing='east', powered='false'))
    B.set(X_AFT + 1, CORSIA + 1, 2, S('lectern', facing='east', has_book='false', powered='false'))
    # hatch stair: corsia (5) up to the main deck (9), climbing east at x -12..-9, z 0..1
    K.flight(B, [0, 1], -12, CORSIA, 'east', 4, 'warped_stairs', support=WP)
    for x in range(-12, -8):
        for z in (0, 1):
            B.clear(x, MAIN, z) if x < -9 else None
    # hold stair: hold floor (-3) up to the corsia (5), climbing west at x 9..2, z 0..1
    K.flight(B, [0, 1], 9, HOLD, 'west', 8, 'warped_stairs', support=WP)
    for x in range(2, 11):
        for z in (0, 1):
            for y in range(OAR, CORSIA + 1):
                if B.get(x, y, z) and 'stairs' not in B.get(x, y, z):
                    B.clear(x, y, z)
    for x in range(2, 10):                          # rail along the stairwell on the open gangway side
        B.set(x, CORSIA + 1, 2, FENCE) if False else None
    # door to the overseer's room at the aft bulkhead (corsia height)
    K.door(B, X_AFT, CORSIA, 0, 'z', w=2, h=2)


def _hold(B):
    """Hold (floor -3, open to 2): cells along both sides of a central aisle, the confiscation store aft and the
    anchor-chain locker forward."""
    for x in range(X_AFT + 1, X_FORE):
        for z in range(-8, 9):
            if inside(x, HOLD + 1, z, 1.0) or abs(z) <= 1:
                for y in range(HOLD + 1, OAR):
                    if inside(x, y, z, 1.0):
                        B.clear(x, y, z)
    # cells: bars at z +-2, partitions every 4 x between -18 and 18
    for side in (-1, 1):
        for x in range(-19, 20):
            for y in range(HOLD + 1, OAR):
                B.set(x, y, side * 2, BARS)
            if (x + 19) % 4 == 0:
                for zz in range(3, 8):
                    for y in range(HOLD + 1, OAR):
                        if inside(x, y, side * zz, 1.0):
                            B.set(x, y, side * zz, S('warped_planks'))
        for x in range(-17, 20, 4):                 # cell doors (bars gap with a hanging chain) and shackles
            B.clear(x, HOLD + 1, side * 2); B.clear(x, HOLD + 2, side * 2)
            B.set(x, HOLD + 3, side * 2, CHAIN)
            B.set(x + 1, HOLD + 1, side * 5, S('iron_chain', axis='z'))
            B.set(x + 1, HOLD + 2, side * 6, CHAIN)
    # confiscation store aft: x -28..-21, walled off with a plank wall and a door
    for z in range(-7, 8):
        for y in range(HOLD + 1, OAR):
            if inside(-21, y, z, 1.0):
                B.set(-20, y, z, WP)
    K.door(B, -20, HOLD, 0, 'z', w=1, h=2)
    # chain locker forward: x 22..29
    for z in range(-7, 8):
        for y in range(HOLD + 1, OAR):
            if inside(21, y, z, 1.0):
                B.set(21, y, z, WP)
    K.door(B, 21, HOLD, 0, 'z', w=1, h=2)


def _stern_castle(B, plank):
    """Stern castle x -43..-30 (interior), three rooms over each other and the poop deck on top.
    Stairs along the north side: S1 5 -> S2 9 (west, z -6..-5), S2 9 -> S3 14 (east, z -4..-3), S3 14 -> poop 20
    (west, z -6..-5)."""
    x0, x1 = -42, -30
    # S1 overseer (floor 5, air 6..8)
    for x in range(x0 - 1, x1 + 2):
        for z in range(-8, 9):
            if not inside(x, S1, z, 0.0):
                continue
            edge = not inside(x, S1, z, 1.15) or x in (x0 - 1, x1 + 1)
            B.set(x, S1, z, plank)
            for y in range(S1 + 1, MAIN):
                B.set(x, y, z, plank if edge else AIR)
    for x in range(x0 - 1, X_AFT):                 # under S1 down to the hold level: solid stores (no room)
        for z in range(-8, 9):
            for y in range(-4, S1):
                if inside(x, y, z, 0.9):
                    B.set(x, y, z, BALLAST if y < 0 else plank)
    # S2 chart room (floor 9, air 10..13), S3 captain (floor 14, air 15..19), poop deck 20
    for (f, top, tuck) in ((S2, S3, 0.0), (S3, POOP, 0.9)):
        for x in range(x0 - 1, x1 + 2):
            w = hw(x) - tuck
            for z in range(-9, 10):
                if abs(z) > w:
                    continue
                edge = x in (x0 - 1, x1 + 1) or abs(z) > w - 1.15
                B.set(x, f, z, plank)
                for y in range(f + 1, top):
                    B.set(x, y, z, plank if edge else AIR)
    for x in range(x0 - 1, x1 + 2):
        for z in range(-9, 10):
            if abs(z) <= hw(x) - 0.9:
                B.set(x, POOP, z, plank)
    # stairs
    K.flight(B, [-6, -5], -31, S1, 'west', 5, 'warped_stairs', support=plank)        # steps x -31..-35, top 9
    for x in range(-37, -35):                       # S2 landing between the two flights
        for z in (-6, -5, -4, -3):
            B.set(x, S2, z, plank)
            for y in range(S2 + 1, S2 + 4):
                B.clear(x, y, z)
    K.flight(B, [-4, -3], -35, S2, 'east', 5, 'warped_stairs', support=plank)        # steps x -35..-31, top 14
    K.flight(B, [-6, -5], -31, S3, 'west', 6, 'warped_stairs', support=plank)        # steps x -31..-36, top 20
    for x in range(-35, -30):                       # rail along the stairwell in the captain's cabin
        B.set(x, S3 + 1, -2, FENCE)
    # captain's iron deck door (locked) and the stern gallery door
    for y in (S2 + 1, S2 + 2):
        B.set(x1 + 1, y, 1, S('iron_door', facing='east', half='lower' if y == S2 + 1 else 'upper', hinge='left', open='false', powered='false'))
    K.door(B, x0 - 1, S3, 0, 'z', w=2, h=2)
    K.door(B, X_AFT, CORSIA, 0, 'z', w=2, h=2)       # from the corsia's aft end into the overseer's room


def _forecastle(B, plank):
    """Forecastle: punishment room / armoury at main-deck level (floor 9, air 10..13), forecastle deck at 14."""
    for x in range(X_FORE, 46):
        for z in range(-9, 10):
            if not inside(x, MAIN, z, 0.0):
                continue
            edge = not inside(x, MAIN, z, 1.15) or x == X_FORE
            for y in range(MAIN + 1, FORE):
                B.set(x, y, z, plank if edge else AIR)
            B.set(x, FORE, z, plank)
    K.door(B, X_FORE, MAIN, 0, 'z', w=2, h=2)
    # stair from the main deck up to the forecastle deck along the bulkhead, south side, climbing east
    K.flight(B, [5, 6], X_FORE - 5, MAIN, 'east', 5, 'warped_stairs', support=plank)
    for x in range(X_FORE, X_FORE + 1):
        for z in (5, 6):
            pass


def _pontoon(B):
    """Boarding pontoon south of the waist and the gangplank up to the entry port (z 9, x -1..1)."""
    for x in range(-7, 8):
        for z in range(18, 26):
            B.set(x, 1, z, WP if (x + z) % 5 else SWX)
            B.set(x, 0, z, WH)
    for (x, z) in ((-7, 18), (7, 18), (-7, 25), (7, 25)):
        B.set(x, 2, z, SWY); B.set(x, 3, z, SWY)
    K.flight(B, [-1, 0, 1], 17, 1, 'north', 8, 'warped_stairs')
    for i in range(8):
        z = 17 - i
        for x in (-2, 2):
            if i % 2 == 0:
                for y in range(0, 1 + i + 1):
                    B.set(x, y, z, FENCE if y > 0 else WH)
    for x in (-1, 0, 1):
        B.clear(x, MAIN + 1, 9); B.clear(x, MAIN + 2, 9)
        B.set(x, MAIN, 9, WP)
        B.set(x, MAIN, 10, WP)


# ====================================================================== stage 4: exterior
def _exterior(B, plank):
    # wales and the waterline band
    for x in range(-45, 46):
        for (y, st) in ((1, SWX), (5, SWX), (MAIN, SWX)):
            w = hw(x) * fy(y)
            if w < 1:
                continue
            for z in (-int(round(w)), int(round(w))):
                if B.get(x, y, z) not in (None, AIR) and 'stairs' not in (B.get(x, y, z) or '') and abs(z) >= 6:
                    if B.get(x, y, z) in (WP, WH, SWH):
                        B.set(x, y, z, st)
    # oars outside: loom continues from the port down to a blade in the lava
    for side in (-1, 1):
        for x in range(X_AFT + 3, X_FORE - 2, 3):
            for k in range(1, 9):
                z = side * (8 + k)
                y = OAR + 3 - int(round(k * 6 / 8.0))
                B.set(x, y, z, SWZ)
            B.set(x, 0, side * 17, S('warped_slab', type='top', waterlogged='false'))
            B.set(x, 0, side * 18, S('warped_slab', type='top', waterlogged='false'))
            B.set(x, OAR + 2, side * 9, trap('warped_trapdoor', 'south' if side > 0 else 'north', 'top', True))
    # masts with lateen yards and set, tattered pale sails (one block thick in the z=0 plane,
    # hanging from the yard to a clew sheeted to the deck; holes and a frayed leech)
    for (mx, h, ya, yb) in ((-2, 38, (-20, 16), (14, 40)), (16, 33, (2, 15), (28, 34))):
        for y in range(HOLD + 1, h + 1):
            if B.get(mx, y, 0) is None or y >= MAIN or True:
                B.set(mx, y, 0, SWY if y >= MAIN else WH)
        B.polyline([(ya[0], ya[1], 0), (yb[0], yb[1], 0)], SWX, r=0.5)
        clew = (mx + 6, 14)
        tri = (ya, yb, clew)
        den = (tri[1][1] - tri[2][1]) * (tri[0][0] - tri[2][0]) + (tri[2][0] - tri[1][0]) * (tri[0][1] - tri[2][1])
        for x in range(min(p[0] for p in tri), max(p[0] for p in tri) + 1):
            for y in range(max(14, min(p[1] for p in tri)), max(p[1] for p in tri) + 1):
                a = ((tri[1][1] - tri[2][1]) * (x - tri[2][0]) + (tri[2][0] - tri[1][0]) * (y - tri[2][1])) / den
                b = ((tri[2][1] - tri[0][1]) * (x - tri[2][0]) + (tri[0][0] - tri[2][0]) * (y - tri[2][1])) / den
                c = 1 - a - b
                if min(a, b, c) < -0.02:
                    continue
                hsh = (x * 73856093 ^ y * 19349663 ^ mx * 83492791) & 0xffff
                if hsh % 9 == 0 or (min(b, c) < 0.08 and hsh % 3 == 0):
                    continue                          # holes, frayed leech and foot
                B.set(x, y, 0, S('light_gray_wool') if hsh % 5 == 0 else S('white_wool'), keep=True)
        B.polyline([(clew[0], clew[1], 0), (clew[0] + 2, MAIN + 1, 0)], S('iron_chain', axis='y'), r=0.35)  # sheet
        B.set(mx, h + 1, 0, SWY); B.set(mx, h + 2, 0, S('soul_lantern', hanging='false', waterlogged='false'))
        for side in (-1, 1):                         # shrouds (chains) from the masthead to the bulwarks
            B.polyline([(mx, h - 2, 0), (mx - 5, MAIN + 2, side * 8)], S('iron_chain', axis='y'), r=0.35)
            B.polyline([(mx, h - 2, 0), (mx + 5, MAIN + 2, side * 8)], S('iron_chain', axis='y'), r=0.35)
    # bow: ram at the waterline, figurehead, hawse and anchor cables
    for x in range(44, 51):
        for y in range(0, 3):
            if abs(y - 1) + (x - 44) * 0.3 <= 1.6:
                B.set(x, y, 0, IRON)
    B.set(46, MAIN + 2, 0, S('wither_skeleton_skull', rotation='4'))
    B.set(45, MAIN + 1, 0, SWY); B.set(46, MAIN + 1, 0, SWY)
    for side in (-1, 1):
        _cable(B, (40, MAIN - 1, side * 4), (56, 0, side * 14))
    _cable(B, (-44, S1 + 1, 0), (-58, 0, 0))
    # forecastle bulwark and lantern, anchor capstan on the forecastle deck
    for x in range(X_FORE, 46):
        for z in range(-9, 10):
            if inside(x, MAIN, z, 0.0) and not inside(x, MAIN, z, 1.15):
                B.set(x, FORE + 1, z, FENCE)
    for y in range(FORE + 1, FORE + 3):
        B.set(36, y, 0, SWY)
    for (dx, dz) in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        B.set(36 + dx, FORE + 2, dz, trap('warped_trapdoor', {(1, 0): 'east', (-1, 0): 'west', (0, 1): 'south', (0, -1): 'north'}[(dx, dz)], 'top', True))
    # stern castle: frame, windows, stern gallery, poop rail, stern lantern cage, flag
    for x in range(-43, -28):
        for (y, tuck) in ((S2 + 3, 0.0), (S3 + 3, 0.9), (S2, 0.0)):
            w = hw(x) - tuck
            for z in (-int(w), int(w)):
                if B.get(x, y, z) not in (None, AIR):
                    B.set(x, y, z, SWX if x % 4 else SWY)
    for (x0, x1) in ((-40, -38), (-35, -33)):
        for x in range(x0, x1 + 1):
            for (lo, hi, tuck) in ((S2 + 1, S2 + 2, 0.0), (S3 + 1, S3 + 3, 0.9)):
                w = int(hw(x) - tuck)
                for z in (-w, w):
                    for y in range(lo, hi + 1):
                        B.set(x, y, z, BARS)
    for z in range(-4, 5):                          # transom windows of the captain's cabin
        if z not in (0, 1):
            for y in range(S3 + 2, S3 + 4):
                B.set(-43, y, z, BARS)
    for x in range(-47, -43):                       # stern gallery (balcony) at the cabin level
        for z in range(-5, 6):
            B.set(x, S3, z, WP)
            edge = x == -47 or z in (-5, 5)
            if edge:
                B.set(x, S3 + 1, z, FENCE)
        B.set(x, S3 - 1, -5, trap('warped_trapdoor', 'north', 'top')) if False else None
    for z in (-5, 5):
        B.polyline([(-47, S3 - 1, z), (-44, S1, z)], SWX, r=0.4)
    for x in range(-43, -28):
        w = hw(x) - 0.9
        for z in range(-9, 10):
            if abs(z) <= w and (x in (-43, -29) or abs(z) > w - 1.15):
                B.set(x, POOP + 1, z, FENCE)
    for y in range(POOP + 1, POOP + 4):
        B.set(-41, y, 0, SWY)
    for y in range(POOP + 4, POOP + 8):
        for (dx, dz) in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)):
            if (dx, dz) == (0, 0):
                B.set(-41, y, 0, SOUL_F if y in (POOP + 5, POOP + 6) else IRON)
            elif y in (POOP + 5, POOP + 6):
                B.set(-41 + dx, y, dz, BARS)
            else:
                B.set(-41 + dx, y, dz, IRON)
    for y in range(POOP + 1, POOP + 13):
        B.set(-36, y, 4, SWY)
    for k, y in enumerate(range(POOP + 9, POOP + 13)):
        for dx in range(1, 6 - k):
            B.set(-36 + dx, y, 4, S('black_wool') if (dx + y) % 3 else S('blue_wool'))
    # tiller and helm post on the poop deck
    B.set(-38, POOP + 1, 0, SWY); B.set(-38, POOP + 2, 0, S('grindstone', face='floor', facing='west'))
    # deck furniture: capstan amidships, belaying rails, hatch coamings
    for y in range(MAIN + 1, MAIN + 3):
        B.set(6, y, 0, SWY)
    for (dx, dz, f) in ((1, 0, 'east'), (-1, 0, 'west'), (0, 1, 'south'), (0, -1, 'north')):
        B.set(6 + dx, MAIN + 2, dz, trap('warped_trapdoor', f, 'top', True))
    for x in range(-13, -8):
        for z in (-1, 2):
            B.set(x, MAIN + 1, z, FENCE)
    for x in range(-28, 30, 7):
        for side in (-1, 1):
            B.set(x, MAIN + 1, side * 7, S('soul_lantern', hanging='false', waterlogged='false')) if x % 2 else None


def _cable(B, a, b):
    """Anchor cable as a stepped chain from a hawse (a) down to the lava (b)."""
    (x0, y0, z0), (x1, y1, z1) = a, b
    n = max(abs(x1 - x0), abs(y1 - y0), abs(z1 - z0))
    prev = None
    for i in range(n + 1):
        t = i / n
        x, y, z = (int(round(x0 + (x1 - x0) * t)), int(round(y0 + (y1 - y0) * t)), int(round(z0 + (z1 - z0) * t)))
        if prev:
            px, py, pz = prev
            ax = 'y' if py != y else ('x' if px != x else 'z')
        else:
            ax = 'y'
        B.set(x, y, z, S('iron_chain', axis=ax))
        prev = (x, y, z)
    B.set(x1, -1, z1, IRON)


# ====================================================================== stage 5
def _other_rooms(B):
    # confiscation store: racks and the mid reward
    for x in range(-27, -21):
        for side in (-1, 1):
            z = side * 4
            if inside(x, HOLD + 1, z, 1.0):
                B.set(x, HOLD + 1, z, S('barrel', facing='up', open='false') if x % 2 else S('chiseled_bookshelf', facing='south' if side < 0 else 'north'))
    B.set(-25, HOLD + 1, 0, S('chest', facing='east', type='single', waterlogged='false'))
    B.set(-23, HOLD + 1, -2, S('lectern', facing='south', has_book='false', powered='false'))
    # chain locker: the anchor cables come down through the deck and pile up
    for (x, z) in ((25, -3), (25, 3)):
        B.chain(x, z, OAR - 1, HOLD + 2)
        B.set(x, HOLD + 1, z, IRON)
        for dx in (-1, 1):
            B.set(x + dx, HOLD + 1, z, S('iron_chain', axis='x'))
    # overseer's room (S1): bunk, whip rack, door to the oar deck
    B.set(-40, S1 + 1, 4, S('warped_planks')); B.set(-39, S1 + 1, 4, S('warped_slab', type='bottom', waterlogged='false'))
    B.set(-35, S1 + 1, 5, S('lectern', facing='north', has_book='false', powered='false'))
    for x in range(-41, -37):
        B.set(x, S1 + 2, 6, S('iron_chain', axis='x'))
    # chart room (S2): chart table and cabinets
    B.set(-38, S2 + 1, 2, S('cartography_table'))
    B.set(-37, S2 + 1, 2, S('warped_slab', type='top', waterlogged='false'))
    for z in range(2, 7):
        B.set(-42, S2 + 1, z, S('chiseled_bookshelf', facing='east'))
    # captain's cabin (S3): the vault under the transom windows, strongbox and desk
    B.set(-42, S3 + 1, 3, S('vault', facing='east', ominous='false', vault_state='inactive'))
    B.set(-42, S3 + 1, 5, S('chest', facing='east', type='single', waterlogged='false'))
    B.set(-38, S3 + 1, 4, S('lectern', facing='west', has_book='false', powered='false'))
    for z in range(2, 7):
        B.set(-36, S3 + 1, z, S('warped_slab', type='top', waterlogged='false'))
    # punishment room / armoury in the forecastle
    for z in range(-5, 6, 2):
        B.set(38, MAIN + 1, z, S('grindstone', face='floor', facing='west') if z % 4 else S('anvil', facing='east'))
    for z in range(-4, 5):
        B.set(41, MAIN + 2, z, S('iron_chain', axis='z'))
        B.set(41, MAIN + 1, z, BARS)
    # hold cells: one bucket and bench per cell
    for side in (-1, 1):
        for x in range(-17, 20, 4):
            B.set(x + 2, HOLD + 1, side * 6, S('warped_slab', type='bottom', waterlogged='false')) if inside(x + 2, HOLD + 1, side * 6, 1.0) else None


def _register(B):
    K.floor_level(B, '선창 (감방·압수품 창고·닻줄 창고)', HOLD)
    K.floor_level(B, '노 갑판 (코르시아 윗면 y5)', OAR)
    K.floor_level(B, '선미루 1층 감독관실', S1)
    K.floor_level(B, '상갑판 · 무기고 · 해도실', MAIN)
    K.floor_level(B, '선수루 갑판 · 선장실', S3)
    K.floor_level(B, '선미 갑판', POOP)
    K.reg_room(B, 'oar deck', '노 갑판', 'core', X_AFT + 1, -8, X_FORE - 1, 8, OAR)
    K.reg_room(B, 'hold cells', '선창 감방', 'room', -19, -8, 20, 8, HOLD)
    K.reg_room(B, 'confiscation store', '압수품 창고', 'reward', -28, -8, -21, 8, HOLD)
    K.reg_room(B, 'chain locker', '닻줄 창고', 'room', 22, -8, 29, 8, HOLD)
    K.reg_room(B, "overseer's room", '감독관실', 'room', -42, -7, -30, 7, S1)
    K.reg_room(B, 'main deck', '상갑판', 'route', -28, -8, 29, 8, MAIN)
    K.reg_room(B, 'chart room', '해도실', 'room', -42, -7, -30, 7, S2)
    K.reg_room(B, "captain's cabin", '선장실', 'reward', -42, -7, -30, 7, S3)
    K.reg_room(B, 'armoury', '무기고·형구실', 'room', 31, -8, 44, 8, MAIN)
    K.reg_room(B, 'forecastle deck', '선수루 갑판', 'route', 31, -8, 44, 8, FORE)
    K.reg_room(B, 'poop deck', '선미 갑판', 'route', -42, -7, -30, 7, POOP)
    K.reg_room(B, 'pontoon', '승선 부잔교', 'route', -7, 18, 7, 25, 1)
    B.mark('entrance', [0, 2, 24])
    B.mark('reward_mid', [-25, HOLD + 1, 0])
    B.mark('reward_main', [-42, S3 + 1, 3])
    B.section = {'axis': 'z', 'at': 0, 'keep': '-'}
    B.plan_crop = None
    B.inhabitant = [(-38, S1 + 1, 0), (X_AFT + 1, CORSIA + 1, 0), (20, CORSIA + 1, -1), (X_AFT + 2, CORSIA + 1, 3),
                    (0, MAIN + 1, 4), (-8, MAIN + 1, 0), (-12, CORSIA + 1, 0), (9, HOLD + 1, 0), (-21, HOLD + 1, 0),
                    (-25, HOLD + 1, 0)]


def _views(B):
    B.view('g-01-far-broadside', 'far', (-46, 9, 70), (2, 12, 0), 'South-west near the fog limit: the whole broadside, oars in the lava, masts')
    B.view('g-02-far-bow', 'far', (76, 16, -40), (8, 12, 0), 'From the north-east: the bow, ram, anchor cables and the stern castle behind')
    B.view('g-03-mid-pontoon', 'mid', (16, 3, 38), (0, 12, 0), 'Mid distance from the boarding pontoon: gangplank, entry port, oar bank')
    B.view('g-04-route-deck', 'route', (12, 10, 3), (-36, 16, 0), 'On the main deck looking aft at the stern castle (hatch to the oar deck on the right)')
    B.view('g-05-interior-entrance', 'interior', (-12, 6, -1), (12, 5, 0), 'Foot of the hatch stair on the corsia, looking forward along the oar deck')
    B.view('g-06-interior-core', 'interior', (-27, 6, 3), (6, 5, -5), 'Oar deck overview from the stroke drum platform')
    B.view('g-07-interior-core-upper', 'interior', (6, 6, -1), (-4, 3, 7), 'From the raised gangway down onto the benches, looms and chain line')
    B.view('g-08-interior-hold', 'interior', (12, -2, 0), (-20, -1, 0), 'Hold: the aisle between the cells, the confiscation store at the far end')
    B.view('g-09-interior-reward', 'interior', (-31, 15, 4), (-42, 15, 2), "Captain's cabin: the vault under the transom windows")
