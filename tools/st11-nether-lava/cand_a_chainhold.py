"""Candidate A — 사슬 현수 성채 (Chainhold Citadel).

Four blackstone pylons stand in the lava sea on the diagonals. Flying beams run from their crowns to a central crown
boss; curtains of iron chains drop from the beams and hold a hanging octagonal citadel whose inverted keel points down
at the lava, seven blocks above it. A long chain-hung ramp rises from the lava-level causeway to the citadel door.
The treasury sits inside the keel, above an oculus that looks straight down onto the lava.
"""
import math

from st11_lib import AIR, Build, S, mix

FOUND = -12      # authored foundation depth (worldgen/capture extends deeper until terrain)
R = 15           # citadel octagon half-width
F1 = 22          # main hall floor
F2 = 30          # upper hall floor
ROOF = 38        # roof slab
KEEL_TIP = 6
SHAFT_TOP = 54   # pylon shaft top
SLAB_B = S('polished_blackstone_brick_slab', type='bottom', waterlogged='false')
SLAB_T = S('polished_blackstone_brick_slab', type='top', waterlogged='false')
WALL = S('polished_blackstone_brick_wall')


def keel_r(y):
    if y < KEEL_TIP:
        return 0
    return (R - 0.5) * min(1.0, (y - KEEL_TIP) / float(F1 - KEEL_TIP)) ** 0.72


def beam_profile(t):
    """t = 0 at the pylon face, 1 at the crown boss -> (bottom y, top y)."""
    return int(round(49 - 7 * (1 - t) ** 2.2)), int(round(57 + 3 * t))


def build():
    B = Build('a_chainhold', '사슬 현수 성채 (Chainhold Citadel)')
    brick = mix([(S('polished_blackstone_bricks'), 66), (S('cracked_polished_blackstone_bricks'), 20), (S('blackstone'), 14)], 1)
    dark = mix([(S('blackstone'), 55), (S('basalt', axis='y'), 30), (S('polished_blackstone'), 15)], 2)
    lavaline = mix([(S('magma_block'), 45), (S('blackstone'), 35), (S('basalt', axis='y'), 20)], 3)
    gild = mix([(S('gilded_blackstone'), 60), (S('chiseled_polished_blackstone'), 40)], 4)
    quoin = S('polished_basalt', axis='y')

    pylons = [(26, 26), (-26, 26), (26, -26), (-26, -26)]
    for (px, pz) in pylons:
        _pylon(B, px, pz, brick, dark, lavaline, gild, quoin)

    # ---------------- flying beams (diagonal) from each pylon crown to the central crown boss
    for (px, pz) in pylons:
        L = math.hypot(px, pz)
        ux, uz = px / L, pz / L
        d_face, d_crown = L - 5, 5.0
        steps = int((d_face - d_crown) * 3)
        for i in range(steps + 1):
            d = d_crown + (d_face - d_crown) * i / steps
            t = 1 - (d - d_crown) / (d_face - d_crown)
            bot, top = beam_profile(t)
            for w2 in range(-5, 6):
                w = w2 * 0.5
                x = int(round(ux * d - uz * w))
                z = int(round(uz * d + ux * w))
                for y in range(bot + (1 if abs(w) > 2 else 0), top + 1):
                    B.set(x, y, z, brick)
                if abs(w) > 2:
                    B.set(x, top + 1, z, WALL if int(d) % 2 == 0 else AIR)
                elif abs(w) < 0.6:
                    B.set(x, top, z, gild)

    # ---------------- central crown boss and pinnacle
    B.octo(0, 0, 6, 50, 60, brick)
    B.octo(0, 0, 7, 55, 55, gild)
    B.octo(0, 0, 7, 50, 50, S('polished_blackstone'))
    for y in range(61, 69):
        r = max(0.6, 5.0 * (1 - (y - 61) / 8.0))
        B.octo(0, 0, r, y, y, brick if y % 3 else gild)
    B.set(0, 69, 0, S('gold_block'))
    B.set(0, 70, 0, S('soul_campfire', lit='true', facing='south', signal_fire='false', waterlogged='false'))
    for (dx, dz) in ((4, 0), (-4, 0), (0, 4), (0, -4)):
        B.hanging_lantern(dx, 50, dz, length=1, soul=True)

    _citadel(B, brick, dark, gild, quoin, lavaline)

    # ---------------- chain curtains: beams -> citadel roof, crown -> spire
    for (px, pz) in pylons:
        L = math.hypot(px, pz)
        ux, uz = px / L, pz / L
        d_face, d_crown = L - 5, 5.0
        for d in (7.5, 10.5, 13.5, 16.5):
            t = 1 - (d - d_crown) / (d_face - d_crown)
            bot, _ = beam_profile(t)
            for w in (-2.0, 2.0):
                x = int(round(ux * d - uz * w))
                z = int(round(uz * d + ux * w))
                floor_y = ROOF + 1 if B.in_octo(x, z, R - 1) else ROOF + 2
                B.chain(x, z, bot - 1, floor_y)
    for (dx, dz) in ((1, 1), (-1, 1), (1, -1), (-1, -1)):
        B.chain(dx, dz, 49, ROOF + 8)

    _approach(B, brick, dark, lavaline, gild)

    # ---------------- views (feet position, look target), authored frame
    B.view('a-01-far-approach', 'far', (-12, 8, 76), (0, 34, 0), 'Approach across the lava near the Nether fog limit (~80 blocks)')
    B.view('a-02-far-aerial', 'far', (64, 50, 22), (0, 28, 0), 'Elevated three-quarter view of the whole citadel (~77 blocks)')
    B.view('a-03-mid-causeway', 'mid', (11, 7, 54), (0, 30, 0), 'Mid-distance from the causeway, the ramp rising ahead')
    B.view('a-04-route-ramp', 'route', (0, 15, 35), (0, 26, 8), 'On the chain-hung ramp just below the citadel door')
    B.view('a-05-interior-hall', 'interior', (0, F1 + 1, 11), (0, F1 + 3, -8), 'Main hall of the hanging keep')
    B.view('a-06-interior-treasury', 'interior', (-3, 14, 4), (0, 14, -5), 'Treasury inside the keel above the lava oculus')
    B.mark('reward_main', [0, 14, -5])
    B.mark('entrance', [0, 2, 92])
    return B


def _pylon(B, px, pz, brick, dark, lavaline, gild, quoin):
    for y in range(FOUND, 4):
        hw = 8 if y < 0 else 7
        for x in range(px - hw, px + hw + 1):
            for z in range(pz - hw, pz + hw + 1):
                if abs(x - px) + abs(z - pz) <= hw * 1.55:
                    B.set(x, y, z, lavaline if y in (-1, 0, 1) else dark)
    for (fx, fz) in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        for y in range(4, 20):
            e = max(0, int(4 - (y - 4) * 0.28))
            for k in range(0, e + 1):
                for w in (-1, 0, 1):
                    B.set(px + fx * (5 + k) + (fz != 0) * w, y, pz + fz * (5 + k) + (fx != 0) * w, brick)
    for y in range(4, SHAFT_TOP + 1):
        hw = 5 if y < SHAFT_TOP - 9 else 4
        for x in range(px - hw, px + hw + 1):
            for z in range(pz - hw, pz + hw + 1):
                corner = abs(x - px) == hw and abs(z - pz) == hw
                B.set(x, y, z, quoin if corner else brick)
        if y in (14, 28, 42):
            for x in range(px - hw - 1, px + hw + 2):
                for z in range(pz - hw - 1, pz + hw + 2):
                    if max(abs(x - px), abs(z - pz)) == hw + 1:
                        B.set(x, y, z, gild)
        if y in (19, 20, 33, 34, 47, 48):
            for (fx, fz) in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                x, z = px + fx * hw, pz + fz * hw
                B.set(x, y, z, S('iron_bars'))
                B.set(x - fx, y, z - fz, S('shroomlight') if y % 2 else S('soul_lantern', hanging='false', waterlogged='false'))
    for x in range(px - 6, px + 7):
        for z in range(pz - 6, pz + 7):
            m = max(abs(x - px), abs(z - pz))
            B.set(x, SHAFT_TOP + 1, z, gild if m == 6 else brick)
            if m == 6:
                B.set(x, SHAFT_TOP + 2, z, brick)
                if (x + z) % 2 == 0:
                    B.set(x, SHAFT_TOP + 3, z, WALL)
    for y in range(SHAFT_TOP + 2, SHAFT_TOP + 11):
        hw = max(0, int(round(4 - (y - SHAFT_TOP - 2) * 0.5)))
        B.box(px - hw, y, pz - hw, px + hw, y, pz + hw, brick if y % 3 else gild)
    B.set(px, SHAFT_TOP + 11, pz, S('gold_block'))
    B.set(px, SHAFT_TOP + 12, pz, S('soul_campfire', lit='true', facing='south', signal_fire='false', waterlogged='false'))


def _citadel(B, brick, dark, gild, quoin, lavaline):
    floor = S('polished_blackstone')
    # ---- keel y KEEL_TIP..F1-1, treasury hollow y 19..26, oculus shaft below
    for y in range(KEEL_TIP, F1):
        r = keel_r(y)
        if r <= 0.4:
            continue
        mat = lavaline if y < KEEL_TIP + 4 else dark if y < 14 else brick
        B.octo(0, 0, r, y, y, mat)
        if 14 <= y <= F1 - 2:
            B.octo(0, 0, max(0, r - 2.2), y, y, AIR)
        if KEEL_TIP + 3 <= y <= 12:
            B.octo(0, 0, max(0, r - 2.0), y, y, AIR)
    for y in range(KEEL_TIP, KEEL_TIP + 4):
        B.clear(0, y, 0)
    for k in range(8):
        a = k * math.pi / 4 + math.pi / 8
        for y in range(KEEL_TIP + 2, F1):
            r = keel_r(y) + 0.8
            B.set(round(math.cos(a) * r), y, round(math.sin(a) * r), S('polished_basalt', axis='y'))
    for (dx, dz) in ((2, 0), (-2, 0), (0, 2), (0, -2)):
        B.set(dx, KEEL_TIP + 1, dz, S('iron_chain', axis='y'))
        B.set(dx, KEEL_TIP, dz, S('iron_chain', axis='y'))
        B.set(dx, KEEL_TIP - 1, dz, S('soul_lantern', hanging='true', waterlogged='false'))
    # treasury floor y 18, oculus of iron bars
    B.octo(0, 0, 9, 13, 13, floor)
    for k in range(8):
        a = k * math.pi / 4
        B.set(round(math.cos(a) * 2), 13, round(math.sin(a) * 2), S('gilded_blackstone'))
    B.box(-1, 13, -1, 1, 13, 1, S('iron_bars'))
    B.set(0, 14, -5, S('vault', facing='south', ominous='false', vault_state='inactive'))
    B.box(-1, 13, -6, 1, 13, -4, S('gold_block'))
    for x in (-2, 2):
        B.set(x, 14, -5, S('chest', facing='south', type='single', waterlogged='false'))
    for (x, z) in ((-5, 1), (5, 1), (-5, -2), (5, -2)):
        B.set(x, 14, z, S('barrel', facing='up', open='false'))
    for (x, z) in ((4, 4), (-4, 4)):
        B.set(x, 14, z, S('raw_gold_block'))
        B.set(x, 15, z, S('gold_block'))
    for (x, z) in ((5, 5), (-5, 5), (5, -5), (-5, -5), (8, 0), (-8, 0)):
        B.hanging_lantern(x, F1 - 1, z, length=2, soul=True)
    # ---- walls F1..ROOF+2
    for y in range(F1, ROOF + 3):
        B.octo(0, 0, R, y, y, brick)
    for (a, b) in ((F1 + 1, F2 - 1), (F2 + 1, ROOF - 1), (ROOF + 1, ROOF + 2)):
        for y in range(a, b + 1):
            B.octo(0, 0, R - 1, y, y, AIR)
    B.octo(0, 0, R - 1, F1, F1, floor)
    B.octo(0, 0, R - 1, F2, F2, floor)
    B.octo(0, 0, R - 1, ROOF, ROOF, S('polished_blackstone_bricks'))
    for y in (F1, F2, ROOF):  # outer band only; a filled disc would gild the whole floor
        for x in range(-R - 2, R + 3):
            for z in range(-R - 2, R + 3):
                if B.in_octo(x, z, R + 1) and not B.in_octo(x, z, R):
                    B.set(x, y, z, gild)
    for x in range(-R - 1, R + 2):
        for z in range(-R - 1, R + 2):
            if B.in_octo(x, z, R) and not B.in_octo(x, z, R - 1):
                B.set(x, ROOF + 2, z, S('polished_blackstone_bricks') if (x + z) % 2 == 0 else AIR)
    # floor inlay star, stair well down to the treasury
    for k in range(8):
        a = k * math.pi / 4
        for r in range(4, 13):
            B.set(round(math.cos(a) * r), F1, round(math.sin(a) * r), S('gilded_blackstone') if r % 2 else S('chiseled_polished_blackstone'))
    for y in range(14, F1 + 1):
        B.octo(0, 0, 3.4, y, y, AIR)
    B.cyl(0, 0, 0.6, 14, F1 - 1, S('polished_basalt', axis='y'))
    steps = (F1 - 14) * 2
    B.spiral(0, 0, 1.6, 3.2, 14, F1, None, SLAB_B, SLAB_T, turn=steps / 1.75, ccw=True)
    for x in range(-4, 5):
        for z in range(-4, 5):
            if B.in_octo(x, z, 4.4) and not B.in_octo(x, z, 3.4) and not (abs(x) <= 1 and z == 4):
                B.set(x, F1 + 1, z, WALL)
    # stair to the upper hall along the west wall (9 steps)
    n = F2 - F1
    for i in range(n):
        for y in range(F1 + 1 + i, F1 + 4 + i):
            B.clear(-11, y, 6 - i)
    for i in range(n):
        B.set(-11, F1 + 1 + i, 6 - i, S('polished_blackstone_brick_stairs', facing='north', half='bottom', shape='straight', waterlogged='false'))
        if i > 0:
            B.set(-11, F1 + i, 6 - i, S('polished_blackstone_bricks'))
    # lancet windows
    for k in range(8):
        a = k * math.pi / 4
        wx, wz = math.cos(a), math.sin(a)
        for (y0, y1) in ((F1 + 2, F1 + 6), (F2 + 2, F2 + 6)):
            if k == 2 and y0 == F1 + 2:
                continue
            for y in range(y0, y1 + 1):
                for w in (-1, 0, 1):
                    x = round(wx * (R - 0.2) - wz * w)
                    z = round(wz * (R - 0.2) + wx * w)
                    B.set(x, y, z, S('iron_bars') if (w == 0 or y < y1) else S('polished_blackstone_bricks'))
    # south door
    for x in (-1, 0, 1):
        for y in range(F1 + 1, F1 + 4):
            for z in (R - 1, R, R + 1):
                B.clear(x, y, z)
        B.set(x, F1 + 4, R, S('chiseled_polished_blackstone'))
    B.set(0, F1 + 5, R + 1, S('gilded_blackstone'))
    # interior light and dressing
    for k in range(8):
        a = k * math.pi / 4 + math.pi / 8
        x, z = round(math.cos(a) * 10), round(math.sin(a) * 10)
        B.hanging_lantern(x, F2, z, length=2, soul=(k % 2 == 0))
        B.hanging_lantern(x, ROOF, z, length=2, soul=(k % 2 == 1))
        B.set(round(math.cos(a) * 13), F2 - 1, round(math.sin(a) * 13), S('shroomlight'))
        B.set(round(math.cos(a) * 13), ROOF - 1, round(math.sin(a) * 13), S('shroomlight'))
    for (x, z) in ((-7, -11), (7, -11)):
        B.set(x, F2 + 1, z, S('barrel', facing='up', open='false'))
    B.set(0, F2 + 1, -12, S('chest', facing='south', type='single', waterlogged='false'))
    B.set(0, F2 + 1, -13, S('gilded_blackstone'))
    # corner turrets on the diagonal faces
    for (sx, sz) in ((1, 1), (-1, 1), (1, -1), (-1, -1)):
        cx, cz = sx * 11, sz * 11
        for y in range(F2 - 2, ROOF + 7):
            r = 2.2 if y < F2 + 1 else 3.0
            B.cyl(cx, cz, r, y, y, brick)
        for y in range(ROOF + 7, ROOF + 13):
            B.cyl(cx, cz, max(0.4, 3.4 - (y - ROOF - 7) * 0.62), y, y, brick if y < ROOF + 11 else gild)
        for (ox, oz) in ((3, 0), (-3, 0), (0, 3), (0, -3)):
            for y in (ROOF + 4, ROOF + 5):
                B.set(cx + ox, y, cz + oz, S('iron_bars'))
                B.set(cx + ox - (ox > 0) + (ox < 0), y, cz + oz - (oz > 0) + (oz < 0), S('shroomlight'))
    # central spire
    for y in range(ROOF + 1, ROOF + 9):
        r = max(1.2, 5.5 - (y - ROOF - 1) * 0.6)
        B.octo(0, 0, r, y, y, brick if y % 3 else gild)
    B.box(-1, ROOF + 9, -1, 1, ROOF + 9, 1, S('gold_block'))


def _approach(B, brick, dark, lavaline, gild):
    """Causeway at lava level (z 92 -> 62), then a chain-hung ramp rising to the citadel door (y F1, z R+1)."""
    z_ramp0, z_ramp1 = 62, R + 2
    for z in range(z_ramp0, 93):
        for x in range(-2, 3):
            B.set(x, 0, z, dark)
            B.set(x, 1, z, S('polished_blackstone_bricks') if abs(x) <= 1 else SLAB_B)
            for y in range(2, 5):
                B.clear(x, y, z)
        for x in (-3, 3):
            B.set(x, 1, z, S('polished_blackstone_bricks'))
            B.set(x, 2, z, WALL)
        if z % 6 == 2:
            B.box(-3, FOUND, z - 1, 3, 0, z + 1, dark)
            for x in (-3, 3):
                B.set(x, -1, z, lavaline)
                B.set(x, 2, z, S('polished_blackstone_bricks'))
                B.set(x, 3, z, WALL)
                B.set(x, 4, z, S('soul_lantern', hanging='false', waterlogged='false') if z % 12 == 2 else WALL)
    # shore gate arch
    for x in (-5, 5):
        B.box(x, -2, 89, x, 11, 91, brick)
        B.set(x, 12, 90, S('chiseled_polished_blackstone'))
        B.set(x, 13, 90, S('soul_campfire', lit='true', facing='south', signal_fire='false', waterlogged='false'))
    for x in range(-5, 6):
        top = 11 - int(abs(x) ** 1.6 / 3)
        for y in range(max(top, 8), 12):
            B.set(x, y, 90, gild if (x == 0 and y == top) else brick)
    B.set(0, 7, 90, S('iron_chain', axis='y'))
    B.set(0, 6, 90, S('soul_lantern', hanging='true', waterlogged='false'))
    # ramp: smooth half-slab rise from y 1 at z_ramp0 to y F1 at z_ramp1
    span = z_ramp0 - z_ramp1
    for z in range(z_ramp1, z_ramp0 + 1):
        t = (z_ramp0 - z) / span
        h = 1 + (F1 - 1) * t
        hi = int(math.floor(h))
        half = (h - hi) >= 0.5
        for x in range(-2, 3):
            for y in range(hi + 1, hi + 5):
                B.clear(x, y, z)
            if abs(x) <= 1:
                B.set(x, hi, z, S('polished_blackstone_bricks'))
                if half:
                    B.set(x, hi + 1, z, SLAB_B)
                B.set(x, hi - 1, z, S('polished_blackstone_brick_slab', type='top', waterlogged='false'))
            else:
                B.set(x, hi, z, S('polished_blackstone_bricks'))
                B.set(x, hi + 1, z, S('polished_blackstone_bricks') if half else WALL)
                if half:
                    B.set(x, hi + 2, z, WALL)
        # slender basalt stilts under the lower half of the ramp
        if z % 8 == 6 and h < 17:
            for x in (-2, 2):
                for y in range(FOUND, hi):
                    B.set(x, y, z, lavaline if y in (-1, 0, 1) else S('basalt', axis='y'))
            for x in (-1, 0, 1):
                B.set(x, hi - 1, z, S('polished_blackstone_bricks'))
        if z % 7 == 3:
            B.set(0, hi - 2, z, S('iron_chain', axis='y'))
            B.set(0, hi - 3, z, S('soul_lantern', hanging='true', waterlogged='false'))
    # gantry arm from the citadel roof over the upper ramp; chains hold the ramp rails
    for z in range(R, 40):
        for x in range(-3, 4):
            top = ROOF + 3 - (1 if z > 34 else 0)
            bot = ROOF - 1 + int((z - R) / 6.0)
            for y in range(bot, top + 1):
                if abs(x) == 3 and y < top:
                    continue
                B.set(x, y, z, brick)
            if abs(x) == 3:
                B.set(x, top + 1, z, WALL if z % 2 == 0 else AIR)
        B.set(0, ROOF + 3, z, gild)
    for z in range(R + 3, 40, 3):
        t = (z_ramp0 - z) / span
        hi = int(math.floor(1 + (F1 - 1) * t))
        bot = ROOF - 1 + int((z - R) / 6.0)
        for x in (-3, 3):
            B.chain(x, z, bot, hi + 1)
            B.set(x, hi, z, S('polished_blackstone_bricks'))
