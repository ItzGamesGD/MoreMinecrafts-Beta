"""Candidate B — 거신의 유골 (Ossuary of the Fallen Colossus).

The fossil of a colossal horned beast lies half-sunk in the lava sea: the tail rises out of the lava toward the
approach, the spine forms a walkway between paired dorsal spikes, ribs arch over a chest cavity where explorers hung a
camp under a smouldering heart, and the horned skull holds the treasure chamber behind glowing eye sockets.
A clawed forelimb reaches out of the lava beside the jaw.
"""
import math

from st11_lib import AIR, Build, S, mix, h3

FOUND = -10


def catmull(points, z):
    """points: [(z, value)] sorted by z ascending; Catmull-Rom interpolation at z."""
    zs = [p[0] for p in points]
    if z <= zs[0]:
        return points[0][1]
    if z >= zs[-1]:
        return points[-1][1]
    i = max(k for k in range(len(zs) - 1) if zs[k] <= z)
    p0 = points[max(0, i - 1)][1]; p1 = points[i][1]; p2 = points[i + 1][1]; p3 = points[min(len(points) - 1, i + 2)][1]
    t = (z - zs[i]) / float(zs[i + 1] - zs[i])
    return 0.5 * ((2 * p1) + (-p0 + p2) * t + (2 * p0 - 5 * p1 + 4 * p2 - p3) * t * t + (-p0 + 3 * p1 - 3 * p2 + p3) * t ** 3)


SPINE_Y = [(-34, 15), (-24, 16), (-10, 20), (6, 24), (20, 24.5), (34, 19), (47, 11.5), (60, 4), (72, -1.5)]
SPINE_R = [(-34, 3.0), (-10, 3.6), (14, 4.0), (40, 3.2), (60, 2.0), (72, 1.2)]


def xs(z):
    return 5.0 * math.sin((z + 34) / 106.0 * math.pi * 1.25)


def ys(z):
    return catmull(SPINE_Y, z)


def rs(z):
    return catmull(SPINE_R, z)


def bone(axis):
    return S('bone_block', axis=axis)


def axis_of(dx, dy, dz):
    a = max((abs(dx), 'x'), (abs(dy), 'y'), (abs(dz), 'z'))
    return a[1]


def build():
    B = Build('b_ossuary', '거신의 유골 (Ossuary of the Fallen Colossus)')
    plank = S('crimson_planks')
    pslab = S('crimson_slab', type='bottom', waterlogged='false')

    # ---------------- spine: vertebrae from the tail tip (z 72) to the skull (z -34)
    for z in range(-34, 73):
        cx, cy, r = xs(z), ys(z), rs(z)
        groove = (z % 4 == 0)
        rr = r * (0.82 if groove else 1.0)
        for x in range(int(cx - rr) - 1, int(cx + rr) + 2):
            for y in range(int(cy - rr) - 1, int(cy + rr) + 2):
                d = ((x - cx) / (rr * 1.15)) ** 2 + ((y - cy) / rr) ** 2
                if d <= 1.0:
                    B.set(x, y, z, S('calcite') if groove and d > 0.55 else bone('z'))
        # transverse processes
        if z % 4 == 2 and z < 50:
            for sgn in (-1, 1):
                B.line((cx + sgn * rr, cy - 0.5, z), (cx + sgn * (rr + 3), cy - 1.5, z + 1), bone('x'), r=0.7)
    # paired dorsal spikes, leaning back and out; tallest over the ribcage
    for z in range(-30, 62, 4):
        cx, cy, r = xs(z), ys(z), rs(z)
        top = cy + r * 0.85
        hs = 3.0 + 7.0 * math.exp(-((z - 12) / 26.0) ** 2)
        for sgn in (-1, 1):
            # blades lean back along the spine and only slightly outward, so each reads as one solid fin
            base = (cx + sgn * 2.7, top, z)
            mid = (cx + sgn * (3.0 + hs * 0.08), top + hs * 0.55, z + hs * 0.18)
            tip = (cx + sgn * (3.2 + hs * 0.14), top + hs, z + hs * 0.42)
            B.line(base, mid, bone('y'), r=1.1)
            B.line(mid, tip, bone('y'), r=0.75)
    # ---------------- ribs: barrel-shaped pairs over the chest cavity
    broken = {(-1, -1), (29, 1), (39, -1), (-6, 1)}
    for zr in range(-6, 45, 5):
        cx, cy, r = xs(zr), ys(zr), rs(zr)
        reach = 7.0 + 16.0 * math.sin(math.pi * min(1.0, max(0.0, (zr + 14) / 64.0)))
        for sgn in (-1, 1):
            P = [(cx + sgn * 3.0, cy, zr), (cx + sgn * reach * 0.8, cy + 8.0, zr + 1),
                 (cx + sgn * reach * 1.12, cy - 7.0, zr + 3), (cx + sgn * reach * 0.86, -7.0, zr + 4)]
            n = 28
            tmax = 0.62 if (zr, sgn) in broken else 1.0
            prev = None
            for i in range(n + 1):
                t = tmax * i / n
                pt = tuple((1 - t) ** 3 * P[0][k] + 3 * (1 - t) ** 2 * t * P[1][k] + 3 * (1 - t) * t * t * P[2][k] + t ** 3 * P[3][k] for k in range(3))
                if prev is not None:
                    ax = axis_of(pt[0] - prev[0], pt[1] - prev[1], pt[2] - prev[2])
                    rad = 1.55 - 0.6 * t
                    B.line(prev, pt, bone(ax), r=rad)
                prev = pt
            # explorers' lantern on each rib crest
            apex = tuple((0.5 ** 3) * P[0][k] + 3 * 0.25 * 0.5 * P[1][k] + 3 * 0.5 * 0.25 * P[2][k] + 0.125 * P[3][k] for k in range(3))
            if (zr, sgn) not in broken and zr % 10 == 4:
                ax, ay, az = int(round(apex[0])), int(round(apex[1])), int(round(apex[2]))
                lowest = ay - 1
                while B.get(ax, lowest, az) not in (None, AIR) and lowest > ay - 4:
                    lowest -= 1
                B.hanging_lantern(ax, lowest + 1, az, length=2)
    # walkway on the spine top (crimson boards with half-slab rises), x0-1..x0+1
    for z in range(-33, 73):
        cx, cy, r = xs(z), ys(z), rs(z)
        h = cy + r * 0.85
        h = max(0.0, h)
        hi = int(math.floor(h))
        half = (h - hi) >= 0.5
        x0 = int(round(cx))
        w = 1
        for x in range(x0 - w, x0 + w + 1):
            B.set(x, hi, z, plank)
            if half:
                B.set(x, hi + 1, z, pslab)
            for y in range(hi + 1 + (1 if half else 0), hi + 5):
                B.clear(x, y, z)
    # ---------------- hind limb (mostly sunk) and clawed forelimb reaching out of the lava
    _limb(B, shoulder=(xs(-18) + 3, ys(-18) - 2, -18), elbow=(xs(-18) + 15, 2, -14), wrist=(24, 13, -26),
          fingers=[(19, 24, -33), (23, 26, -34), (27, 25, -32), (30, 22, -28)])
    _limb(B, shoulder=(xs(48) - 2, ys(48) - 1, 48), elbow=(-13, 6, 52), wrist=(-20, -3, 44),
          fingers=[(-26, 2, 39), (-27, 3, 44), (-25, 1, 48)])
    # ---------------- skull
    _skull(B, plank)
    # ---------------- smouldering heart hanging in the chest cavity, explorers' camp below it
    hx, hz = int(round(xs(16))), 16
    heart = mix([(S('magma_block'), 50), (S('shroomlight'), 25), (S('crying_obsidian'), 15), (S('nether_wart_block'), 10)], 7)
    B.ellipsoid(hx, 8, hz, 3.3, 3.6, 3.3, heart)
    for (dx, dz) in ((1, 0), (-1, 0), (0, 1), (0, -1), (2, 2), (-2, 2), (2, -2), (-2, -2)):
        B.chain(hx + dx, hz + dz, int(ys(16) - rs(16)) + 1, 10)
    camp_x0, camp_x1, camp_z0, camp_z1 = hx - 8, hx + 18, 7, 24
    for x in range(camp_x0, camp_x1 + 1):
        for z in range(camp_z0, camp_z1 + 1):
            if abs(x - hx) <= 2 and abs(z - hz) <= 2:
                continue  # pit under the heart: the lava shows through
            edge = x in (camp_x0, camp_x1) or z in (camp_z0, camp_z1)
            B.set(x, 2, z, S('stripped_crimson_hyphae', axis='y') if edge else plank)
            if edge and (x + z) % 2 == 0:
                B.set(x, 3, z, S('crimson_fence'))
            if (x - camp_x0) % 6 == 0 and (z - camp_z0) % 8 == 1:
                for y in range(FOUND, 2):
                    B.set(x, y, z, S('basalt', axis='y') if y > 1 or y < -1 else S('magma_block'))
    for x in range(hx - 3, hx + 4):
        for z in range(hz - 3, hz + 4):
            if max(abs(x - hx), abs(z - hz)) == 3:
                B.set(x, 2, z, S('polished_blackstone'))
                B.set(x, 3, z, S('polished_blackstone_wall'))
    B.set(hx + 5, 3, hz + 5, S('soul_campfire', lit='true', facing='south', signal_fire='false', waterlogged='false'))
    B.set(hx + 9, 3, 21, S('chest', facing='west', type='single', waterlogged='false'))
    B.set(hx + 9, 3, 11, S('chest', facing='west', type='single', waterlogged='false'))
    for (x, z) in ((hx + 11, 22), (hx + 11, 10), (hx - 6, 22), (hx - 6, 10)):
        B.set(x, 3, z, S('barrel', facing='up', open='false'))
        B.set(x, 4, z, S('lantern', hanging='false', waterlogged='false'))
    B.set(hx + 5, 3, 23, S('smithing_table'))
    B.set(hx + 6, 3, 23, S('crafting_table'))
    # switchback stair hanging between two ribs (z 5..8), spine walkway -> camp deck (y 2)
    x0 = int(round(xs(7)))
    top_y = int(math.floor(ys(7) + rs(7) * 0.85))
    flights = []
    y, x, d, zz = top_y, x0 + 2, 1, (5, 6)
    while y > 3:
        n = min(8, y - 3)
        flights.append((x, y, d, zz, n))
        for i in range(n):
            xx = x + d * i
            for z in zz:
                B.set(xx, y - i, z, S('crimson_stairs', facing='west' if d > 0 else 'east', half='bottom', shape='straight', waterlogged='false'))
                B.set(xx, y - i - 1, z, S('crimson_planks'))
                for k in range(1, 4):
                    B.clear(xx, y - i + k, z)
        xe = x + d * n
        y = y - n
        # landing spanning both lanes
        for z in (5, 6, 7, 8):
            for xx in (xe, xe + d):
                B.set(xx, y, z, S('crimson_planks'))
                for k in range(1, 4):
                    B.clear(xx, y + k, z)
            B.set(xe + 2 * d, y + 1, z, S('crimson_fence'))
        B.chain(xe + d, 8, int(ys(7) - rs(7)), y + 1)
        B.set(xe, y - 1, 8, S('iron_chain', axis='y'))
        B.set(xe, y - 2, 8, S('lantern', hanging='true', waterlogged='false'))
        zz = (7, 8) if zz == (5, 6) else (5, 6)
        x, d = xe - d, -d
        y -= 1
    for z in range(4, 10):
        for xx in range(x - 2, x + 3):
            B.set(xx, 2, z, plank)
    # ---------------- approach pier at the tail tip
    for z in range(72, 96):
        for xx in range(-2, 3):
            B.set(xx, 0, z, S('crimson_planks') if abs(xx) < 2 else S('stripped_crimson_hyphae', axis='z'))
            for yy in range(1, 4):
                B.clear(xx, yy, z)
        if z % 5 == 0:
            for xx in (-2, 2):
                for yy in range(FOUND, 0):
                    B.set(xx, yy, z, S('crimson_stem', axis='y'))
                B.set(xx, 1, z, S('crimson_fence'))
                B.set(xx, 2, z, S('lantern', hanging='false', waterlogged='false') if z % 10 == 0 else S('crimson_fence'))
    # bone totems at the landing
    for xx in (-4, 4):
        B.line((xx, -2, 93), (xx, 7, 93), bone('y'), r=0.6)
        B.line((xx, 7, 93), (xx * 1.4, 10, 95), bone('y'), r=0.5)
        B.set(xx, 8, 93, S('skeleton_skull', rotation=8))
    # ---------------- charring at the lava line, calcite weathering
    _weather(B)

    # ---------------- views
    B.view('b-01-far-approach', 'far', (40, 9, 70), (0, 14, 0), 'Approach from the south-east near the fog limit: tail, ribcage, skull in depth')
    B.view('b-02-far-side', 'far', (68, 36, 0), (0, 12, -8), 'Elevated side view of the skeleton silhouette (~72 blocks)')
    B.view('b-03-mid-tail', 'mid', (18, 5, 76), (0, 14, 20), 'Mid-distance at the tail landing')
    B.view('b-04-route-spine', 'route', (int(round(xs(34))), int(ys(34) + rs(34)) + 1, 36), (int(round(xs(-10))), 18, -10), 'Walking the spine between the dorsal spikes')
    B.view('b-05-interior-heart', 'interior', (hx + 12, 3, 19), (hx, 7, 15), 'Chest-cavity camp under the smouldering heart')
    B.view('b-06-interior-skull', 'interior', (int(round(xs(-34))) + 4, 11, -40), (int(round(xs(-34))), 11, -50), 'Treasure chamber inside the skull between the eye sockets')
    B.mark('reward_main', [int(round(xs(-34))), 11, -50])
    B.mark('reward_mid', [hx + 9, 3, 16])
    B.mark('entrance', [0, 1, 95])
    return B


def _limb(B, shoulder, elbow, wrist, fingers):
    B.line(shoulder, elbow, bone(axis_of(*[elbow[k] - shoulder[k] for k in range(3)])), r=1.6)
    B.line(elbow, wrist, bone(axis_of(*[wrist[k] - elbow[k] for k in range(3)])), r=1.4)
    B.ellipsoid(*elbow, 2.2, 2.2, 2.2, bone('y'))
    B.ellipsoid(*wrist, 2.0, 1.8, 2.0, bone('y'))
    for f in fingers:
        mid = tuple(wrist[k] + (f[k] - wrist[k]) * 0.55 + (2.0 if k == 1 else 0) for k in range(3))
        B.line(wrist, mid, bone(axis_of(*[mid[k] - wrist[k] for k in range(3)])), r=0.9)
        B.line(mid, f, bone(axis_of(*[f[k] - mid[k] for k in range(3)])), r=0.7)
        tip = (f[0] + (f[0] - wrist[0]) * 0.15, f[1] - 2.5, f[2] + (f[2] - wrist[2]) * 0.15)
        B.line(f, tip, S('blackstone'), r=0.55)


def _skull(B, plank):
    kx = int(round(xs(-34)))
    shell = lambda x, y, z: S('calcite') if h3(x, y, z, 11) < 0.12 else bone('y')
    # cranium, snout (upper jaw), mandible
    B.ellipsoid(kx, 15, -45, 11, 9, 11.5, shell, hollow=0.22)
    B.ellipsoid(kx, 13, -59, 7.5, 5.5, 10.5, shell, hollow=0.32, clip=lambda x, y, z: y >= 9)
    B.ellipsoid(kx, 15, -45, 9.2, 7.2, 9.7, AIR)  # keep the cranium hollow after the snout union
    B.ellipsoid(kx, 3, -56, 7.5, 3.0, 13.0, shell, hollow=0.45, clip=lambda x, y, z: y <= 5)
    # brow ridge and cheek bones
    for sgn in (-1, 1):
        B.line((kx + sgn * 3, 22, -53), (kx + sgn * 10, 20, -48), bone('x'), r=1.3)
        B.line((kx + sgn * 10, 14, -46), (kx + sgn * 7, 4, -50), bone('y'), r=1.4)
    # teeth: upper fangs down from y 17, lower teeth up from y 13
    for i in range(-5, 6):
        a = i / 5.5 * math.pi * 0.45
        tx = kx + 6.2 * math.sin(a)
        tz = -59 - 9.5 * math.cos(a)
        L = 3 if abs(i) in (3, 4) else 2
        for y in range(9 - L, 9):
            B.set(round(tx), y, round(tz), bone('y'))
        if i % 2 == 0:
            for y in (5, 6):
                B.set(round(kx + 6.6 * math.sin(a)), y, round(-56 - 11.5 * math.cos(a)), bone('y'))
    # eye sockets with a glowing core behind each
    for sgn in (-1, 1):
        B.ellipsoid(kx + sgn * 9.5, 17, -51, 2.2, 2.6, 2.6, AIR)
        B.ellipsoid(kx + sgn * 6.6, 17, -51, 1.1, 1.5, 1.4, S('shroomlight'))
    # nostrils
    for sgn in (-1, 1):
        B.ellipsoid(kx + sgn * 2, 17, -67, 1.0, 1.0, 1.5, AIR)
    # horns: dark keratin sweeping back and up
    horn = mix([(S('polished_basalt', axis='y'), 50), (S('blackstone'), 30), (S('basalt', axis='y'), 20)], 9)
    for sgn in (-1, 1):
        pts = [(kx + sgn * 7, 22, -40), (kx + sgn * 11, 27, -33), (kx + sgn * 14, 34, -28),
               (kx + sgn * 14, 40, -29), (kx + sgn * 11, 44, -34)]
        for i, (a, b) in enumerate(zip(pts, pts[1:])):
            B.line(a, b, horn, r=2.0 - i * 0.38)
        B.set(kx + sgn * 10, 45, -35, S('gilded_blackstone'))
    # sagittal crest and occipital frill of radiating spikes
    B.line((kx, 24.5, -37), (kx, 25.5, -58), bone('z'), r=1.3)
    for i in range(9):
        a = math.pi * (0.08 + 0.84 * i / 8)
        bx, by = kx + 10.5 * math.cos(a), 15 + 9.0 * math.sin(a)
        L = 7 + 3 * math.sin(a)
        tx, ty = kx + (10.5 + L) * math.cos(a), 15 + (9.0 + L) * math.sin(a)
        B.line((bx, by, -36), ((bx + tx) / 2, (by + ty) / 2, -32), bone('y'), r=1.1)
        B.line(((bx + tx) / 2, (by + ty) / 2, -32), (tx, ty, -29), bone('y'), r=0.6)
    # dark nasal cavity
    B.ellipsoid(kx, 17, -66, 2.2, 2.6, 3.0, AIR)
    B.ellipsoid(kx, 15.5, -64, 1.6, 1.6, 2.0, S('blackstone'))
    # foramen entrance at the back of the skull where the walkway arrives (y ~24)
    gy = int(math.floor(ys(-34) + rs(-34) * 0.85))
    for z in range(-38, -32):
        for x in range(kx - 1, kx + 2):
            for y in range(gy + 1, gy + 4):
                B.clear(x, y, z)
            B.set(x, gy, z, plank)
    # chamber floor and treasure
    for x in range(kx - 8, kx + 9):
        for z in range(-54, -36):
            if ((x - kx) / 9.2) ** 2 + ((10 - 15) / 7.2) ** 2 + ((z + 45) / 9.7) ** 2 <= 1.0:
                B.set(x, 10, z, S('polished_blackstone') if (x + z) % 2 else S('blackstone'))
    # steps from the foramen down to the chamber floor
    for i, y in enumerate(range(gy, 10, -1)):
        for x in range(kx - 1, kx + 2):
            B.set(x, y, -38 - i, S('polished_blackstone_brick_stairs', facing='south', half='bottom', shape='straight', waterlogged='false'))
            B.set(x, y - 1, -38 - i, S('polished_blackstone_bricks'))
            for k in range(1, 4):
                B.clear(x, y + k, -38 - i)
    B.set(kx, 11, -50, S('vault', facing='south', ominous='false', vault_state='inactive'))
    B.box(kx - 1, 10, -51, kx + 1, 10, -49, S('gold_block'))
    for dx in (-3, 3):
        B.set(kx + dx, 11, -49, S('chest', facing='south', type='single', waterlogged='false'))
        B.set(kx + dx, 11, -47, S('raw_gold_block'))
    for (dx, dz) in ((-5, -44), (5, -44)):
        B.set(kx + dx, 11, dz, S('barrel', facing='up', open='false'))
    for (dx, dz) in ((0, -44), (-4, -50), (4, -50)):
        B.hanging_lantern(kx + dx, 22, dz, length=3, soul=True)


def _weather(B):
    char = mix([(S('basalt', axis='y'), 40), (S('blackstone'), 35), (S('magma_block'), 25)], 13)
    for p, s in list(B.b.items()):
        if 'bone_block' in s or 'calcite' in s:
            x, y, z = p
            if y <= -1:
                B.b[p] = char(x, y, z)
            elif y <= 1 and h3(x, y, z, 17) < 0.7:
                B.b[p] = char(x, y, z)
            elif y <= 3 and h3(x, y, z, 19) < 0.25:
                B.b[p] = S('smooth_basalt')
