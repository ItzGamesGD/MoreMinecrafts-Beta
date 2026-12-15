"""Candidate D — 현무암 기둥 군락 (Basalt Stilt Hamlet).

A cluster of hexagonal basalt column stacks rises out of the lava. Strider-herders built open pavilions with red and
teal wart-block roofs on the stack tops and strung sagging crimson rope bridges between them. The route spirals up
from a lava-level dock and climbs stack to stack to the tallest stack, whose eyrie tower holds the hamlet's hoard.
A side loop leads to a lower stack with a herder's cache.
"""
import math

from st11_lib import AIR, Build, S, mix, h3

FOUND = -12
PLANK = S('crimson_planks')
SLAB_B = S('crimson_slab', type='bottom', waterlogged='false')
FENCE = S('crimson_fence')
POST = S('stripped_crimson_stem', axis='y')

# name: (x, z, top, radius, roof)
COLUMNS = {
    'P1': (0, 30, 12, 5, 'nether_wart_block'),
    'P2': (-22, 30, 17, 5, 'warped_wart_block'),
    'P3': (-22, 10, 22, 5, 'nether_wart_block'),
    'P4': (-22, -12, 27, 5, 'warped_wart_block'),
    'P5': (-22, -34, 32, 5, 'nether_wart_block'),
    'P6': (0, -34, 36, 5, None),
    'C': (0, -12, 36, 7, 'eyrie'),
    'P7': (22, -12, 24, 5, 'warped_wart_block'),
    'P8': (22, 10, 18, 5, 'nether_wart_block'),
    'P9': (22, 30, 14, 4, 'warped_wart_block'),
}
DECOR = [(-40, 2, 10, 4), (40, -26, 16, 4), (-40, -30, 20, 4), (40, 22, 8, 3), (12, 46, 5, 3), (-13, 44, 7, 3),
         (14, -52, 12, 4), (-9, -55, 18, 4), (-36, 18, 6, 3), (36, 4, 11, 3)]
BRIDGES = [('P1', 'P2'), ('P2', 'P3'), ('P3', 'P4'), ('P4', 'P5'), ('P5', 'P6'), ('P6', 'C'),
           ('P1', 'P9'), ('P9', 'P8'), ('P8', 'P7')]


def build():
    B = Build('d_basalt_hamlet', '현무암 기둥 군락 (Basalt Stilt Hamlet)')
    for i, (name, (x, z, top, r, roof)) in enumerate(COLUMNS.items()):
        _column(B, x, z, top, r, seed=i * 7 + 1)
    for i, (x, z, top, r) in enumerate(DECOR):
        _column(B, x, z, top, r, seed=100 + i)
    for a, b in BRIDGES:
        _bridge(B, COLUMNS[a], COLUMNS[b])
    for name, (x, z, top, r, roof) in COLUMNS.items():
        if roof == 'eyrie':
            _eyrie(B, x, z, top, r)
        elif roof:
            _pavilion(B, x, z, top, roof, cache=(name == 'P7'))
        else:
            _lookout(B, x, z, top, r)
    _dock(B)
    # small decor on the decorative stacks: lone lanterns and crimson fungus "gardens"
    for (x, z, top, r) in DECOR:
        if top >= 10:
            B.set(x, top + 1, z, S('crimson_fence'))
            B.set(x, top + 2, z, S('lantern', hanging='false', waterlogged='false'))
        for (dx, dz) in ((1, 1), (-1, 0)):
            B.set(x + dx, top + 1, z + dz, S('crimson_roots') if (x + dz) % 2 else S('crimson_fungus'))

    B.view('d-01-far-approach', 'far', (-20, 8, 66), (0, 26, -10), 'Approach from the south near the fog limit: the stack skyline and bridges')
    B.view('d-02-far-aerial', 'far', (52, 48, 40), (0, 24, -8), 'Elevated view of the cluster and the bridge chain (~75 blocks)')
    B.view('d-03-mid-dock', 'mid', (9, 3, 52), (-8, 18, 6), 'Mid-distance from the lava dock')
    B.view('d-04-route-bridge', 'route', (-22, 19, 23), (-22, 30, -24), 'On the rope bridges climbing the western stacks')
    B.view('d-05-interior-pavilion', 'interior', (24, 25, -9), (21, 25, -13), "Herder's cache pavilion on the side stack")
    B.view('d-06-interior-eyrie', 'interior', (1, 51, -9), (0, 51, -15), 'Eyrie summit room with the hoard')
    B.mark('reward_main', [0, 51, -15])
    B.mark('reward_side', [22, 25, -14])
    B.mark('entrance', [0, 2, 46])
    return B


def _hex(dx, dz, rr):
    dx, dz = abs(dx), abs(dz)
    return dz <= rr * 0.866 and dz * 0.577 + dx <= rr


def _column(B, cx, cz, top, r, seed):
    side = mix([(S('basalt', axis='y'), 80), (S('polished_basalt', axis='y'), 13), (S('blackstone'), 6), (S('magma_block'), 1)], seed)
    cap = mix([(S('polished_basalt', axis='y'), 55), (S('smooth_basalt'), 45)], seed + 1)
    prisms = [(cx, cz, r * 0.62, top)]
    n = 5 + int(h3(cx, 0, cz, seed) * 4)
    for k in range(n):
        a = h3(k, 1, seed, 3) * 2 * math.pi
        d = r * (0.35 + 0.45 * h3(k, 2, seed, 4))
        rr = 1.5 + 1.2 * h3(k, 3, seed, 5)
        hh = top - 1 - int(h3(k, 4, seed, 6) * min(9, top - 2))
        prisms.append((cx + math.cos(a) * d, cz + math.sin(a) * d, rr, hh))
    R = int(r + 3)
    for x in range(cx - R, cx + R + 1):
        for z in range(cz - R, cz + R + 1):
            hmax = None
            for (px, pz, rr, hh) in prisms:
                if _hex(x - px, z - pz, rr):
                    hmax = hh if hmax is None else max(hmax, hh)
            # flat plateau on the stack top
            if math.hypot(x - cx, z - cz) <= r - 0.6:
                hmax = top
            # flared talus at the lava line
            flare = math.hypot(x - cx, z - cz) <= r + 1.6 - 0.0
            if hmax is None and not flare:
                continue
            ytop = hmax if hmax is not None else 1 + int(h3(x, 5, z, seed) * 2)
            for y in range(FOUND, ytop + 1):
                if y in (-1, 0, 1) and math.hypot(x - cx, z - cz) > r - 0.5:
                    B.set(x, y, z, S('magma_block') if h3(x, y, z, seed + 9) < 0.45 else S('blackstone'))
                else:
                    B.set(x, y, z, cap(x, y, z) if y == ytop else side(x, y, z))


def _bridge(B, A, Bc):
    (xa, za, ha, ra, _), (xb, zb, hb, rb, _) = A, Bc
    along_x = abs(xb - xa) > abs(zb - za)
    if along_x:
        sgn = 1 if xb > xa else -1
        s0, s1 = xa + sgn * int(ra - 1), xb - sgn * int(rb - 1)
        cross = za
    else:
        sgn = 1 if zb > za else -1
        s0, s1 = za + sgn * int(ra - 1), zb - sgn * int(rb - 1)
        cross = xa
    n = abs(s1 - s0)
    sag = 1.6 if ha == hb else 0.9
    for i in range(n + 1):
        t = i / float(n)
        s = s0 + sgn * i
        h = ha + (hb - ha) * t - sag * math.sin(math.pi * t)
        hi = int(math.floor(h))
        half = (h - hi) >= 0.5
        for w in (-2, -1, 0, 1, 2):
            x, z = (s, cross + w) if along_x else (cross + w, s)
            if abs(w) <= 1:
                B.set(x, hi, z, PLANK if (i % 4) else S('stripped_crimson_hyphae', axis='x' if along_x else 'z'))
                if half:
                    B.set(x, hi + 1, z, SLAB_B)
                for y in range(hi + 1 + (1 if half else 0), hi + 4):
                    B.clear(x, y, z)
            else:
                B.set(x, hi + 1, z, FENCE)
                B.set(x, hi, z, PLANK)
                if i % 6 == 3:
                    B.set(x, hi + 2, z, FENCE)
                    B.set(x, hi + 3, z, S('lantern', hanging='false', waterlogged='false'))
                if i % 3 == 0:
                    B.set(x, hi - 1, z, S('iron_chain', axis='y'))
                    B.set(x, hi - 2, z, S('iron_chain', axis='y'))


def _pavilion(B, cx, cz, top, roof, cache=False):
    ry = top + 5
    for (dx, dz) in ((3, 3), (-3, 3), (3, -3), (-3, -3)):
        for y in range(top + 1, ry):
            B.set(cx + dx, y, cz + dz, POST)
    # half walls between posts, open in the middle of every side
    for k in range(-2, 3):
        if abs(k) == 2:
            for (x, z) in ((cx + k, cz + 3), (cx + k, cz - 3), (cx + 3, cz + k), (cx - 3, cz + k)):
                B.set(x, top + 1, z, PLANK)
                B.set(x, top + 2, z, S('crimson_trapdoor', facing='north', half='bottom', open='false', powered='false', waterlogged='false'))
    # floor
    for x in range(cx - 3, cx + 4):
        for z in range(cz - 3, cz + 4):
            B.set(x, top, z, PLANK if (x + z) % 2 else S('stripped_crimson_hyphae', axis='y'))
    # roof: stepped cone of wart blocks with crimson eaves
    for i in range(0, 7):
        rr = 5.2 - i * 0.85
        y = ry + i
        for x in range(int(cx - rr) - 1, int(cx + rr) + 2):
            for z in range(int(cz - rr) - 1, int(cz + rr) + 2):
                d = math.hypot(x - cx, z - cz)
                if d <= rr + 0.3 and (d > rr - 1.3 or i >= 5):
                    B.set(x, y, z, SLAB_B if i == 0 and d > rr - 0.6 else S(roof))
    B.set(cx, ry + 7, cz, S('shroomlight'))
    B.hanging_lantern(cx, ry, cz, length=1)
    B.set(cx, ry - 1, cz, S('iron_chain', axis='y'))
    B.set(cx, ry - 2, cz, S('lantern', hanging='true', waterlogged='false'))
    B.set(cx + 2, top + 1, cz - 2, S('barrel', facing='up', open='false'))
    B.set(cx - 2, top + 1, cz + 2, S('soul_campfire', lit='true', facing='south', signal_fire='false', waterlogged='false'))
    if cache:
        B.set(cx - 1, top + 1, cz - 2, S('chest', facing='south', type='single', waterlogged='false'))
        B.set(cx + 1, top + 1, cz - 2, S('chest', facing='south', type='single', waterlogged='false'))
        B.set(cx, top + 1, cz - 2, S('gold_block'))


def _lookout(B, cx, cz, top, r):
    for x in range(cx - 4, cx + 5):
        for z in range(cz - 4, cz + 5):
            d = math.hypot(x - cx, z - cz)
            if d <= 4.4:
                B.set(x, top, z, PLANK)
                if d > 3.5 and not (abs(x - cx) <= 1 or abs(z - cz) <= 1):
                    B.set(x, top + 1, z, FENCE)
    B.set(cx, top + 1, cz, S('crimson_fence'))
    B.set(cx, top + 2, cz, S('crimson_fence'))
    B.set(cx, top + 3, cz, S('soul_lantern', hanging='false', waterlogged='false'))


def _eyrie(B, cx, cz, top, r):
    stone = mix([(S('polished_blackstone_bricks'), 60), (S('basalt', axis='y'), 25), (S('cracked_polished_blackstone_bricks'), 15)], 77)
    # balcony ring at the column top
    for x in range(cx - 8, cx + 9):
        for z in range(cz - 8, cz + 9):
            d = math.hypot(x - cx, z - cz)
            if d <= 8.3:
                B.set(x, top, z, PLANK if d > 5 else S('polished_basalt', axis='y'))
                if d > 7.4 and not (abs(x - cx) <= 1 and z < cz):
                    B.set(x, top + 1, z, FENCE)
    # tower walls r 4.5 from top+1 to top+15, summit room top+15..top+20 with open arches
    tw0, tw1 = top + 1, top + 14
    summit = top + 14
    for y in range(tw0, summit + 7):
        B.cyl(cx, cz, 4.5, y, y, stone, hollow=True)
    # north door from the balcony
    for x in (cx - 1, cx, cx + 1):
        for y in (tw0, tw0 + 1, tw0 + 2):
            B.clear(x, y, cz - 4); B.clear(x, y, cz - 5)
    # internal spiral to the summit floor
    steps = (summit - tw0) * 2
    B.cyl(cx, cz, 0.6, tw0, summit - 1, S('polished_basalt', axis='y'))
    B.spiral(cx, cz, 1.5, 3.4, tw0, summit, None, SLAB_B, S('crimson_slab', type='top', waterlogged='false'), turn=steps / 2.25)
    # summit floor with a stair hole where the spiral arrives (south-east quarter)
    for x in range(cx - 4, cx + 5):
        for z in range(cz - 4, cz + 5):
            d = math.hypot(x - cx, z - cz)
            if d <= 4.0:
                ang = math.degrees(math.atan2(z - cz, x - cx))
                if 1.2 <= d <= 3.7 and -15 <= ang <= 95:
                    B.clear(x, summit, z)
                else:
                    B.set(x, summit, z, S('polished_blackstone') if (x + z) % 2 else S('gilded_blackstone'))
    for k in range(8):
        a = k * math.pi / 4
        for y in range(summit + 2, summit + 5):
            for w in (-0.35, 0.0, 0.35):
                x = int(round(cx + 4.5 * math.cos(a + w)))
                z = int(round(cz + 4.5 * math.sin(a + w)))
                B.clear(x, y, z)
    B.set(cx, summit + 1, cz - 3, S('vault', facing='south', ominous='false', vault_state='inactive'))
    B.set(cx - 2, summit + 1, cz - 2, S('chest', facing='east', type='single', waterlogged='false'))
    B.set(cx - 3, summit + 1, cz, S('chest', facing='east', type='single', waterlogged='false'))
    B.set(cx - 2, summit + 1, cz + 2, S('raw_gold_block'))
    B.set(cx + 3, summit + 1, cz - 2, S('barrel', facing='up', open='false'))
    # roof: large teal cone with crimson eaves and a gold spire (the hamlet's landmark)
    ry = summit + 6
    for i in range(0, 10):
        rr = 7.0 - i * 0.75
        y = ry + i
        for x in range(int(cx - rr) - 1, int(cx + rr) + 2):
            for z in range(int(cz - rr) - 1, int(cz + rr) + 2):
                d = math.hypot(x - cx, z - cz)
                if d <= rr + 0.3 and (d > rr - 1.4 or i >= 8):
                    B.set(x, y, z, SLAB_B if i == 0 and d > rr - 0.7 else S('warped_wart_block'))
    for y in range(ry + 10, ry + 13):
        B.set(cx, y, cz, S('gold_block') if y < ry + 12 else S('lightning_rod', facing='up', powered='false', waterlogged='false'))
    for k in range(6):
        a = k * math.pi / 3
        B.set(int(round(cx + 6 * math.cos(a))), ry - 1, int(round(cz + 6 * math.sin(a))), S('shroomlight'))
    B.hanging_lantern(cx, ry, cz, length=2, soul=True)
    for k in range(4):
        a = k * math.pi / 2 + math.pi / 4
        B.set(int(round(cx + 3.4 * math.cos(a))), tw0 + 6, int(round(cz + 3.4 * math.sin(a))), S('shroomlight'))


def _dock(B):
    # lava-level dock south of P1 and the external spiral ramp up P1
    for z in range(35, 47):
        for x in range(-4, 5):
            edge = abs(x) == 4 or z == 46
            B.set(x, 1, z, S('stripped_crimson_hyphae', axis='z') if edge else PLANK)
            B.set(x, 0, z, S('blackstone'))
            for y in range(2, 5):
                B.clear(x, y, z)
            if edge and z % 3 == 0:
                B.set(x, 2, z, FENCE)
        if z % 4 == 0:
            for x in (-4, 4):
                for y in range(FOUND, 1):
                    B.set(x, y, z, S('crimson_stem', axis='y'))
                B.set(x, 2, z, FENCE)
                B.set(x, 3, z, S('lantern', hanging='false', waterlogged='false'))
    # ramp around P1: from the dock (south side, y 1) one and a half turns up to the top (y 12)
    cx, cz, top, r = 0, 30, 12, 5
    steps = (top - 1) * 2
    turn = steps / 1.5
    for t in range(steps + 1):
        a = math.pi / 2 - (t / turn) * 2 * math.pi
        yh = 1 + t * 0.5
        y = int(math.floor(yh))
        topslab = (yh - y) >= 0.5
        for rr in (r + 1.0, r + 1.7, r + 2.4):
            for da in (-0.1, 0.0, 0.1):
                x = int(round(cx + rr * math.cos(a + da)))
                z = int(round(cz + rr * math.sin(a + da)))
                B.set(x, y, z, S('crimson_slab', type='top', waterlogged='false') if topslab else SLAB_B)
                if not topslab:
                    B.set(x, y - 1, z, S('basalt', axis='y') if B.get(x, y - 1, z) in (None, AIR) else B.get(x, y - 1, z))
                for k in range(1, 4):
                    B.clear(x, y + k, z)
        x = int(round(cx + (r + 3.1) * math.cos(a)))
        z = int(round(cz + (r + 3.1) * math.sin(a)))
        B.set(x, y + 1, z, FENCE)
