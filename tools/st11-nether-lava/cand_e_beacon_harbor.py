"""Candidate E — 흑요석 등대 항구 (Obsidian Beacon Harbor).

A ring breakwater of obsidian encloses a calm lava basin. A chain boom spans the harbor mouth between two gate towers,
barges lie moored at the quays and a customs warehouse straddles the north arc. In the middle, on its own island, a
banded obsidian lighthouse carries a glowing lantern room (respawn anchors, shroomlight, purple glass) that reads from
far across the lava. Arched bridges join the ring to the island; the keeper's vault sits under the lantern gallery.
"""
import math

from st11_lib import AIR, Build, S, mix, h3, paste_rotated

FOUND = -12
DECK = 4
R_IN, R_OUT = 38, 45
MOUTH = 90.0      # degrees (south, +z)
MOUTH_HALF = 9.0
TOWER_TOP = 46
GALLERY = 47


def build():
    B = Build('e_beacon_harbor', '흑요석 등대 항구 (Obsidian Beacon Harbor)')
    obs = mix([(S('obsidian'), 86), (S('crying_obsidian'), 6), (S('polished_blackstone_bricks'), 8)], 41)
    deck = mix([(S('polished_blackstone'), 70), (S('polished_blackstone_bricks'), 30)], 42)
    lavaline = mix([(S('magma_block'), 40), (S('obsidian'), 40), (S('blackstone'), 20)], 43)

    _ring(B, obs, deck, lavaline)
    for sgn in (-1, 1):
        _gate_tower(B, MOUTH + sgn * (MOUTH_HALF + 4.5), obs)
    # chain boom across the mouth at y 8 (horizontal chains, axis x) with floats
    a0, a1 = math.radians(MOUTH - MOUTH_HALF - 4.5), math.radians(MOUTH + MOUTH_HALF + 4.5)
    xa, xb = 42 * math.cos(a1), 42 * math.cos(a0)
    zc = int(round(42 * math.sin(a0)))
    for x in range(int(round(xa)) + 5, int(round(xb)) - 4):
        sag = 3.0 * math.sin(math.pi * (x - xa - 5) / (xb - xa - 10))
        y = int(round(9 - sag))
        B.set(x, y, zc, S('iron_chain', axis='x'))
        if x % 5 == 0:
            B.set(x, y - 1, zc, S('iron_chain', axis='y'))
            B.set(x, y - 2, zc, S('soul_lantern', hanging='true', waterlogged='false'))
    _island_and_lighthouse(B, obs, deck, lavaline)
    for sgn in (-1, 1):
        _arch_bridge(B, sgn, obs)
    _warehouse(B, obs)
    _barge(B, -20, 22, 0.0)
    _barge(B, 22, -20, 180.0)
    # wreck sinking outside the mouth
    W = Build('w', 'wreck')
    _barge(W, 0, 0, 0.0, wreck=True)
    paste_rotated(B, W, pivot=(0, 0, 0), yaw=35, pitch=-14, roll=22, offset=(22, -2, 60), carve=False)
    _causeway(B, deck, lavaline)

    B.view('e-01-far-approach', 'far', (30, 10, 64), (0, 30, 0), 'Approach from the south near the fog limit: lighthouse, ring and gate towers')
    B.view('e-02-far-aerial', 'far', (-52, 46, 52), (0, 18, 0), 'Elevated view of ring, basin, bridges and island (~79 blocks)')
    B.view('e-03-mid-causeway', 'mid', (0, 6, 60), (0, 26, 0), 'Mid-distance in front of the harbor mouth, between the gate towers')
    B.view('e-04-route-bridge', 'route', (-30, 8, 0), (0, 30, 0), 'Crossing the west arched bridge to the island')
    B.view('e-05-interior-vault', 'interior', (0, TOWER_TOP - 5, 2), (0, TOWER_TOP - 5, -4), "Keeper's vault below the lantern gallery")
    B.view('e-06-interior-lantern', 'interior', (0, GALLERY + 1, 8), (0, GALLERY + 4, 0), 'Gallery and the glowing lantern room')
    B.mark('reward_main', [0, TOWER_TOP - 5, -4])
    B.mark('reward_mid', 'customs warehouse (north arc)')
    B.mark('entrance', [-14, 2, 96])
    return B


def _ang(x, z):
    return math.degrees(math.atan2(z, x)) % 360


def _in_mouth(x, z):
    d = abs((_ang(x, z) - MOUTH + 180) % 360 - 180)
    return d < MOUTH_HALF


def _ring(B, obs, deck, lavaline):
    R = R_OUT + 6
    for x in range(-R, R + 1):
        for z in range(-R, R + 1):
            d = math.hypot(x, z)
            if d < R_IN - 0.5 or d > R:
                continue
            if _in_mouth(x, z):
                continue
            for y in range(FOUND, DECK + 1):
                r_out = R_OUT + (DECK - y) * 0.35 if y < DECK else R_OUT
                if d > r_out:
                    continue
                if y == DECK:
                    B.set(x, y, z, deck(x, y, z))
                elif y in (-1, 0, 1):
                    B.set(x, y, z, lavaline(x, y, z))
                else:
                    B.set(x, y, z, obs(x, y, z))
            # outer parapet with merlons
            if R_OUT - 1.2 < d <= R_OUT:
                B.set(x, DECK + 1, z, S('obsidian'))
                if int(_ang(x, z) * 1.3) % 2 == 0:
                    B.set(x, DECK + 2, z, S('polished_blackstone_brick_wall'))
            # inner quay edge trim and bollards
            if R_IN - 0.5 <= d < R_IN + 0.6:
                B.set(x, DECK, z, S('polished_blackstone_bricks'))
                if int(_ang(x, z)) % 9 == 0:
                    B.set(x, DECK + 1, z, S('polished_blackstone_wall'))
    # soul lanterns on the parapet and shroomlight under the quay lip
    for k in range(0, 360, 12):
        a = math.radians(k + 6)
        x, z = int(round((R_OUT - 0.6) * math.cos(a))), int(round((R_OUT - 0.6) * math.sin(a)))
        if not _in_mouth(x, z):
            B.set(x, DECK + 2, z, S('soul_lantern', hanging='false', waterlogged='false'))
        x, z = int(round((R_IN + 0.2) * math.cos(a))), int(round((R_IN + 0.2) * math.sin(a)))
        if not _in_mouth(x, z):
            B.set(x, DECK - 1, z, S('shroomlight'))
    # buttress ribs on the outer face every 15 degrees
    for k in range(0, 360, 15):
        a = math.radians(k)
        if _in_mouth(math.cos(a), math.sin(a)):
            continue
        for y in range(FOUND, DECK + 1):
            r = R_OUT + (DECK - y) * 0.35 + 1.0
            B.set(int(round(r * math.cos(a))), y, int(round(r * math.sin(a))), S('polished_blackstone_bricks'))


def _gate_tower(B, ang, obs):
    a = math.radians(ang)
    cx, cz = int(round(41.5 * math.cos(a))), int(round(41.5 * math.sin(a)))
    for y in range(FOUND, 25):
        B.cyl(cx, cz, 5.5 if y < 20 else 6.3, y, y, obs if y not in (8, 16) else S('crying_obsidian'))
    for y in range(21, 25):
        B.cyl(cx, cz, 5.3, y, y, AIR)
    B.cyl(cx, cz, 5.3, 20, 20, S('polished_blackstone'))
    for x in range(cx - 7, cx + 8):
        for z in range(cz - 7, cz + 8):
            d = math.hypot(x - cx, z - cz)
            if 5.4 < d <= 6.6 and (x + z) % 2 == 0:
                B.set(x, 25, z, S('obsidian'))
    for i in range(0, 9):
        B.cyl(cx, cz, max(0.4, 4.6 - i * 0.55), 21 + i, 21 + i, S('obsidian') if i % 3 else S('crying_obsidian'))
    B.set(cx, 30, cz, S('gold_block'))
    B.set(cx, 31, cz, S('soul_campfire', lit='true', facing='south', signal_fire='false', waterlogged='false'))
    for k in range(4):
        b = k * math.pi / 2
        for y in (12, 13):
            B.set(int(round(cx + 5.5 * math.cos(b))), y, int(round(cz + 5.5 * math.sin(b))), S('iron_bars'))
            B.set(int(round(cx + 4.5 * math.cos(b))), y, int(round(cz + 4.5 * math.sin(b))), S('shroomlight'))


def _island_and_lighthouse(B, obs, deck, lavaline):
    # island quay
    for x in range(-13, 14):
        for z in range(-13, 14):
            d = math.hypot(x, z)
            if d > 12.6:
                continue
            for y in range(FOUND, DECK + 1):
                if y == DECK:
                    B.set(x, y, z, deck(x, y, z))
                elif y in (-1, 0, 1):
                    B.set(x, y, z, lavaline(x, y, z))
                else:
                    B.set(x, y, z, obs(x, y, z))
            if 11.8 < d <= 12.6 and not (abs(z) <= 1):
                B.set(x, DECK + 1, z, S('polished_blackstone_brick_wall'))
    # tower: octagon tapering r 8 -> 5.5, banded
    pil = S('polished_blackstone_bricks')
    for y in range(DECK + 1, TOWER_TOP + 1):
        t = (y - DECK - 1) / float(TOWER_TOP - DECK - 1)
        r = 8.0 - 2.5 * t
        band = (y - DECK) % 8
        mat = S('crying_obsidian') if band == 0 else S('polished_blackstone') if band == 1 else S('obsidian')
        for x in range(-9, 10):
            for z in range(-9, 10):
                if B.in_octo(x, z, r):
                    inner = B.in_octo(x, z, r - 1.6)
                    corner = not B.in_octo(x, z, r - 0.6) and (abs(abs(x) - abs(z)) <= 1 or abs(x) <= 0 or abs(z) <= 0) and \
                        min(abs(x), abs(z)) > r * 0.25
                    B.set(x, y, z, AIR if inner else (pil if corner else mat))
    # door (west and east, toward the bridges)
    for sx in (-1, 1):
        for x in range(5 * sx, 9 * sx, sx):
            for y in range(DECK + 1, DECK + 4):
                for z in (-1, 0, 1):
                    B.clear(x, y, z)
        for z in (-2, 2):
            B.set(8 * sx, DECK + 4, z, S('gilded_blackstone'))
    # interior: spiral to the vault level, slit windows along it
    B.cyl(0, 0, 0.6, DECK + 1, TOWER_TOP - 7, S('polished_basalt', axis='y'))
    top = TOWER_TOP - 6
    steps = (top - DECK - 1) * 2
    B.spiral(0, 0, 1.5, 4.0, DECK + 1, top, None, S('polished_blackstone_brick_slab', type='bottom', waterlogged='false'),
             S('polished_blackstone_brick_slab', type='top', waterlogged='false'), turn=steps / 4.5)
    for y in range(DECK + 6, TOWER_TOP - 6, 5):
        a = (y * 0.7)
        t = (y - DECK - 1) / float(TOWER_TOP - DECK - 1)
        r = 8.0 - 2.5 * t
        x, z = int(round((r - 0.5) * math.cos(a))), int(round((r - 0.5) * math.sin(a)))
        B.set(x, y, z, S('iron_bars'))
        B.set(x, y + 1, z, S('iron_bars'))
        B.set(int(round((r - 2) * math.cos(a))), y + 2, int(round((r - 2) * math.sin(a))), S('shroomlight'))
    # keeper's vault floor at TOWER_TOP-6 (hole where the spiral arrives, west side)
    vf = top
    for x in range(-6, 7):
        for z in range(-6, 7):
            if B.in_octo(x, z, 5.6 - 1.6 + 1.2):
                ang = math.degrees(math.atan2(z, x))
                d = math.hypot(x, z)
                if 1.2 <= d <= 4.2 and (ang >= 135 or ang <= -160):
                    B.clear(x, vf, z)
                else:
                    B.set(x, vf, z, S('gilded_blackstone') if (x + z) % 3 == 0 else S('polished_blackstone'))
    for y in range(vf + 1, TOWER_TOP + 1):
        B.octo(0, 0, 4.0, y, y, AIR)
    B.set(-1, vf + 1, -4, S('vault', facing='south', ominous='false', vault_state='inactive'))
    B.set(1, vf + 1, -4, S('chest', facing='south', type='single', waterlogged='false'))
    B.set(3, vf + 1, -2, S('chest', facing='west', type='single', waterlogged='false'))
    B.set(3, vf + 1, 1, S('barrel', facing='up', open='false'))
    B.set(-1, vf + 1, 3, S('raw_gold_block'))
    B.set(1, vf + 1, 3, S('gold_block'))
    B.hanging_lantern(0, TOWER_TOP, 0, length=2, soul=True)
    # stair from the vault up to the gallery (east wall)
    for i in range(GALLERY - vf):
        B.set(3, vf + 1 + i, 3 - i, S('polished_blackstone_brick_stairs', facing='north', half='bottom', shape='straight', waterlogged='false'))
        for k in range(1, 4):
            B.clear(3, vf + 1 + i + k, 3 - i)
    # gallery: corbelled balcony ring r 9
    for x in range(-10, 11):
        for z in range(-10, 11):
            if B.in_octo(x, z, 9):
                if not B.in_octo(x, z, 5.5):
                    B.set(x, GALLERY, z, S('polished_blackstone_bricks'))
                    B.set(x, GALLERY - 1, z, S('polished_blackstone_brick_slab', type='top', waterlogged='false') if not B.in_octo(x, z, 7) else S('obsidian'))
                if not B.in_octo(x, z, 8.2):
                    B.set(x, GALLERY + 1, z, S('polished_blackstone_brick_wall'))
    B.octo(0, 0, 5.5, GALLERY, GALLERY, S('polished_blackstone'))
    B.clear(3, GALLERY, -4 + 1)
    B.clear(3, GALLERY, -4 + 2)
    # lantern room: obsidian mullions, purple glass, light core
    L0, L1 = GALLERY + 1, GALLERY + 9
    for y in range(L0, L1 + 1):
        for x in range(-6, 7):
            for z in range(-6, 7):
                if B.in_octo(x, z, 5) and not B.in_octo(x, z, 4):
                    mull = (abs(x) == abs(z)) or x == 0 or z == 0
                    if y in (L0, L1) or mull:
                        B.set(x, y, z, S('obsidian'))
                    else:
                        B.set(x, y, z, S('purple_stained_glass'))
                elif B.in_octo(x, z, 4):
                    B.set(x, y, z, AIR)
    for (x, z) in ((0, 5), (0, 4), (-1, 5), (1, 5)):
        for y in (L0, L0 + 1, L0 + 2):
            B.clear(x, y, z)
    core = mix([(S('respawn_anchor', charges=4), 40), (S('shroomlight'), 40), (S('crying_obsidian'), 20)], 44)
    B.box(-1, L0 + 1, -1, 1, L1 - 1, 1, core)
    B.set(0, L0, 0, S('gold_block'))
    # roof cone and spire
    for i in range(0, 8):
        B.octo(0, 0, max(0.6, 6.4 - i * 0.85), L1 + 1 + i, L1 + 1 + i, S('obsidian') if i % 3 else S('crying_obsidian'))
    for y in range(L1 + 9, L1 + 12):
        B.set(0, y, 0, S('gold_block') if y < L1 + 11 else S('lightning_rod', facing='up', powered='false', waterlogged='false'))
    # boat landings on the island (north and south) at lava level
    for sz in (-1, 1):
        for z in range(13 * sz, 17 * sz, sz):
            for x in range(-2, 3):
                B.set(x, 1, z, S('crimson_planks'))
        for x in (-2, 2):
            B.set(x, 2, 16 * sz, S('crimson_fence'))
            B.set(x, 3, 16 * sz, S('soul_lantern', hanging='false', waterlogged='false'))
        for i, y in enumerate(range(DECK, 1, -1)):
            for x in (-1, 0, 1):
                B.set(x, y, (11 + i) * sz, S('polished_blackstone_brick_stairs', facing='north' if sz > 0 else 'south', half='bottom', shape='straight', waterlogged='false'))
                for k in range(1, 4):
                    B.clear(x, y + k, (11 + i) * sz)


def _arch_bridge(B, sgn, obs):
    x0, x1 = 12 * sgn, 38 * sgn
    n = abs(x1 - x0)
    for i in range(n + 1):
        t = i / float(n)
        x = x0 + sgn * i
        h = DECK + 5 * math.sin(math.pi * t)
        hi = int(math.floor(h))
        half = (h - hi) >= 0.5
        intrados = DECK - 1 + 3.5 * math.sin(math.pi * t)
        for z in range(-2, 3):
            for y in range(int(intrados), hi + 1):
                B.set(x, y, z, S('polished_blackstone_bricks') if abs(z) < 2 else S('obsidian'))
            if abs(z) <= 1:
                if half:
                    B.set(x, hi + 1, z, S('polished_blackstone_brick_slab', type='bottom', waterlogged='false'))
                for y in range(hi + 1 + (1 if half else 0), hi + 5):
                    B.clear(x, y, z)
            else:
                B.set(x, hi + 1, z, S('polished_blackstone_brick_wall'))
                if i % 7 == 3:
                    B.set(x, hi + 2, z, S('soul_lantern', hanging='false', waterlogged='false'))
        # piers at the quarter points
        if i in (n // 3, 2 * n // 3):
            for z in range(-2, 3):
                for y in range(FOUND, int(intrados)):
                    B.set(x, y, z, S('magma_block') if y in (-1, 0) else obs(x, y, z))
                    B.set(x + sgn, y, z, obs(x + sgn, y, z))


def _warehouse(B, obs):
    x0, x1, z0, z1 = -14, 14, -52, -35
    top = DECK + 12
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            wall = x in (x0, x1) or z in (z0, z1)
            for y in range(FOUND if wall else DECK, DECK + 1):
                if B.get(x, y, z) is None:
                    B.set(x, y, z, obs(x, y, z))
            B.set(x, DECK, z, S('polished_blackstone_bricks') if wall else S('polished_blackstone'))
            for y in range(DECK + 1, top + 1):
                pil = wall and ((x - x0) % 7 == 0 or (z - z0) % 6 == 0) and (x in (x0, x1) or z in (z0, z1))
                B.set(x, y, z, (S('obsidian') if pil else S('polished_blackstone_bricks')) if wall else AIR)
    # pitched roof (ridge along x)
    half = (z1 - z0) // 2 + 1
    for i in range(half + 1):
        y = top + 1 + i
        for x in range(x0 - 1, x1 + 2):
            zs, zn = z0 - 1 + i, z1 + 1 - i
            if zs >= zn:
                B.set(x, y, zs, S('obsidian'))
                continue
            B.set(x, y, zs, S('blackstone_stairs', facing='south', half='bottom', shape='straight', waterlogged='false'))
            B.set(x, y, zn, S('blackstone_stairs', facing='north', half='bottom', shape='straight', waterlogged='false'))
            if x in (x0 - 1, x1 + 1):
                for z in range(zs + 1, zn):
                    B.set(x, y, z, S('polished_blackstone_bricks'))
    # big harbor doors (south face) and windows
    for x in range(-4, 5):
        for y in range(DECK + 1, DECK + 7):
            B.clear(x, y, z1)
    for x in range(-5, 6):
        B.set(x, DECK + 7, z1, S('gilded_blackstone') if x % 2 == 0 else S('obsidian'))
    for x in range(x0 + 3, x1 - 1, 5):
        for y in (DECK + 4, DECK + 5, DECK + 6):
            B.set(x, y, z0, S('iron_bars'))
            if abs(x) > 6:
                B.set(x, y, z1, S('iron_bars'))
    # cargo inside: stacks of barrels, chests, gold, a strongroom cage
    for x in range(x0 + 2, x1 - 1, 3):
        for z in (z0 + 2, z0 + 4):
            for y in range(DECK + 1, DECK + 1 + 1 + (abs(x) % 2)):
                B.set(x, y, z, S('barrel', facing='up', open='false'))
    for x in range(x0 + 2, x0 + 7):
        for z in range(z1 - 6, z1 - 1):
            edge = x in (x0 + 2, x0 + 6) or z in (z1 - 6, z1 - 2)
            if edge:
                for y in range(DECK + 1, DECK + 4):
                    B.set(x, y, z, S('iron_bars'))
    B.clear(x0 + 4, DECK + 1, z1 - 2); B.clear(x0 + 4, DECK + 2, z1 - 2)
    B.set(x0 + 4, DECK + 1, z1 - 4, S('chest', facing='south', type='single', waterlogged='false'))
    B.set(x0 + 3, DECK + 1, z1 - 5, S('gold_block'))
    for (x, z) in ((6, -44), (-6, -44), (0, -40), (0, -48)):
        B.hanging_lantern(x, top, z, length=2)
    # loading crane on the quay
    for y in range(DECK + 1, DECK + 14):
        B.set(10, y, -33, S('polished_blackstone_bricks'))
    for z in range(-33, -26):
        B.set(10, DECK + 14, z, S('polished_blackstone_bricks'))
    B.chain(10, -27, DECK + 13, DECK + 5)
    B.set(10, DECK + 4, -27, S('barrel', facing='up', open='false'))


def _barge(B, cx, cz, yaw, wreck=False):
    L, W = 11, 4
    hull = S('polished_blackstone_bricks')
    for i in range(-L, L + 1):
        w = W * math.sqrt(max(0.0, 1 - (i / (L + 0.8)) ** 4))
        for j in range(-W - 1, W + 2):
            if abs(j) > w + 0.3:
                continue
            x, z = (cx + i, cz + j) if yaw == 0 else (cx - i, cz - j)
            for y in range(-1, 3):
                edge = abs(j) > w - 1.0 or abs(i) >= L - 1
                if y == 2:
                    B.set(x, y, z, hull if edge else S('crimson_planks'))
                elif edge or y == -1:
                    B.set(x, y, z, S('blackstone') if y < 1 else hull)
            if abs(j) > w - 1.0:
                B.set(x, 3, z, S('crimson_fence'))
    mx = cx
    for y in range(3, 15 if not wreck else 11):
        B.set(mx, y, cz, S('crimson_stem', axis='y'))
    for k in range(-5, 6):
        B.set(mx + k, 12 if not wreck else 9, cz, S('stripped_crimson_stem', axis='x'))
    if not wreck:
        for k in (-5, 5):
            B.set(mx + k, 11, cz, S('iron_chain', axis='y'))
            B.set(mx + k, 10, cz, S('soul_lantern', hanging='true', waterlogged='false'))
        for k in range(-4, 5):
            for y in range(6, 12):
                if abs(k) <= 4 - (11 - y) // 3:
                    B.set(mx + k, y, cz + 1, S('red_nether_bricks') if (y + k) % 4 else S('nether_wart_block'))
        B.set(cx + 6, 3, cz, S('barrel', facing='up', open='false'))
        B.set(cx + 7, 3, cz, S('barrel', facing='up', open='false'))
        B.set(cx - 7, 3, cz, S('chest', facing='east', type='single', waterlogged='false'))


def _causeway(B, deck, lavaline):
    x = -14
    zr = int(math.sqrt(R_OUT ** 2 - x ** 2)) + 1
    for z in range(zr, 97):
        for dx in range(-2, 3):
            B.set(x + dx, 1, z, S('polished_blackstone_bricks') if abs(dx) < 2 else S('obsidian'))
            for y in range(2, 5):
                B.clear(x + dx, y, z)
            if abs(dx) == 2:
                B.set(x + dx, 2, z, S('polished_blackstone_brick_wall'))
        if z % 7 == 0:
            for dx in (-2, -1, 0, 1, 2):
                for y in range(FOUND, 1):
                    B.set(x + dx, y, z, lavaline(x, y, z) if y in (-1, 0) else S('obsidian'))
            for dx in (-2, 2):
                B.set(x + dx, 3, z, S('soul_lantern', hanging='false', waterlogged='false'))
    # stair up the outer face to the ring deck
    for i, y in enumerate(range(2, DECK + 2)):
        z = zr - i
        for dx in range(-1, 2):
            B.set(x + dx, y, z, S('polished_blackstone_brick_stairs', facing='north', half='bottom', shape='straight', waterlogged='false'))
            B.set(x + dx, y - 1, z, S('obsidian'))
            for k in range(1, 4):
                B.clear(x + dx, y + k, z)
    for dx in range(-1, 2):
        for z in range(zr - 6, zr - 2):
            for y in range(DECK + 1, DECK + 4):
                if B.get(x + dx, y, z) not in (None, AIR):
                    B.clear(x + dx, y, z)
    # landing obelisks
    for dx in (-4, 4):
        for y in range(FOUND, 13):
            B.set(x + dx, y, 94, S('obsidian') if y != 9 else S('crying_obsidian'))
        B.set(x + dx, 13, 94, S('soul_campfire', lit='true', facing='south', signal_fire='false', waterlogged='false'))
