"""Candidate C — 가라앉는 대장간 도시 (The Sinking Forgeworks).

A piglin foundry town built on a raft of blackstone piers. The northern half still stands: a great foundry hall with
a lava crucible, three smoking chimney stacks and a gantry crane. The southern half has broken at a hinge and is
sliding into the lava at a tilt; its assay house (the strongroom) is half below the lava line, its walls the only
thing holding the lava back. The approach is a long jetty on the west side.
"""
import math

from st11_lib import AIR, Build, S, mix, paste_rotated

FOUND = -12
DECK = 3   # deck block layer; walkable at y 4

NB = S('nether_bricks')
RNB = S('red_nether_bricks')
PB = S('polished_blackstone')
PBB = S('polished_blackstone_bricks')
GOLD = S('gilded_blackstone')


def stairs(name, facing, half='bottom'):
    return S(name, facing=facing, half=half, shape='straight', waterlogged='false')


def build(tilt=True):
    """tilt=False (owner request 2026-12-16, variant `c_forgeworks_level`): the southern district is set level with the
    northern deck on its own piers instead of being broken at the hinge and slid into the lava. The default build is
    unchanged."""
    B = Build('c_forgeworks', '가라앉는 대장간 도시 (The Sinking Forgeworks)')
    nb = mix([(NB, 78), (S('cracked_nether_bricks'), 18), (RNB, 4)], 21)
    blk = mix([(S('blackstone'), 50), (PB, 30), (S('basalt', axis='y'), 20)], 22)
    lavaline = mix([(S('magma_block'), 50), (S('blackstone'), 30), (S('basalt', axis='y'), 20)], 23)

    # ---------------- intact deck (north half): x -36..36, z -46..4
    _deck(B, -36, 36, -46, 4, blk, lavaline)
    _foundry(B, nb)
    _chimney(B, -15, -37, 44, nb)
    _chimney(B, 0, -40, 52, nb)
    _chimney(B, 15, -37, 40, nb)
    _crane(B)
    _yard(B)

    # ---------------- tilted district (south half), built flat then rotated about the hinge (z 5, y DECK)
    T = Build('tmp', 'tilted')
    _deck(T, -36, 36, 6, 42, blk, lavaline, piers=not tilt)
    _strongroom(T)
    _houses(T, nb)
    # leaning chimney on the tilted part
    _chimney(T, -25, 34, 24, nb, smoke=False)
    if tilt:
        paste_rotated(B, T, pivot=(0, DECK, 5), pitch=15.0, roll=-5.0)
    else:
        for (x, y, z), st in T.b.items():
            B.set(x, y, z, st)
    # hinge crack bridged by planks
    for x in range(-3, 4):
        B.set(x, DECK, 5, S('crimson_planks'))
        B.set(x, DECK + 1, 5, AIR)
    for x in (-4, 4):
        B.set(x, DECK + 1, 5, S('crimson_fence'))
    # submerged piers under the tilted slab (broken stubs)
    for (x, z) in (((-30, 14), (-12, 22), (12, 18), (30, 26), (-24, 36), (20, 40)) if tilt else ()):
        top = -1 - int((z - 5) * 0.12)
        for y in range(FOUND, top + 1):
            B.set(x, y, z, lavaline if y >= -1 else S('blackstone'))

    # ---------------- west jetty (approach) from the deck corner to the landing at z 74
    for z in range(-10, 75):
        for x in range(-43, -38):
            edge = x in (-43, -39)
            B.set(x, DECK, z, S('stripped_crimson_hyphae', axis='z') if edge else S('crimson_planks'))
            for y in range(DECK + 1, DECK + 4):
                B.clear(x, y, z)
            if edge:
                B.set(x, DECK + 1, z, S('nether_brick_fence'))
        if z % 6 == 0:
            for x in (-43, -39):
                for y in range(FOUND, DECK):
                    B.set(x, y, z, lavaline if y in (-1, 0, 1) else S('blackstone'))
                B.set(x, DECK + 1, z, S('nether_bricks'))
                B.set(x, DECK + 2, z, S('lantern', hanging='false', waterlogged='false') if z % 12 == 0 else S('nether_brick_fence'))
    for x in range(-39, -35):
        for z in range(-10, -4):
            B.set(x, DECK, z, S('crimson_planks'))
    # landing arch with banner-like red brick lintel
    for x in (-44, -38):
        B.box(x, DECK + 1, 72, x, DECK + 9, 73, RNB)
    for x in range(-44, -37):
        B.set(x, DECK + 10, 72, GOLD if x == -41 else RNB)
        B.set(x, DECK + 10, 73, RNB)
    B.set(-41, DECK + 9, 72, S('iron_chain', axis='y'))
    B.set(-41, DECK + 8, 72, S('lantern', hanging='true', waterlogged='false'))
    # drifting broken deck fragments east of the jetty
    for i, (ox, oz, yaw, pitch, roll) in enumerate(((-24, 56, 20, 9, -6), (-8, 64, -35, -7, 8), (10, 58, 60, 12, 5))):
        F = Build('frag', 'frag')
        for x in range(-4, 5):
            for z in range(-3, 4):
                if abs(x) + abs(z) <= 6:
                    F.set(x, 0, z, S('crimson_planks') if (x + z) % 3 else PB)
                    F.set(x, -1, z, blk)
        F.set(2, 1, 1, S('barrel', facing='up', open='false'))
        F.set(-2, 1, -1, S('anvil', facing='north'))
        paste_rotated(B, F, pivot=(0, 0, 0), yaw=yaw, pitch=pitch, roll=roll, offset=(ox, 0, oz), carve=False)

    # ---------------- views
    B.view('c-01-far-approach', 'far', (30, 12, 68), (0, 20, -8), 'Approach from the south-east near the fog limit: smoke stacks, crane and the sinking half')
    B.view('c-02-far-aerial', 'far', (-48, 44, 46), (0, 10, -6), 'Elevated view of both halves and the tilt line (~75 blocks)')
    B.view('c-03-mid-jetty', 'mid', (-41, 5, 46), (-4, 10, 6), 'Mid-distance from the west jetty')
    B.view('c-04-route-tilt', 'route', (0, 5, 0), (0, 0, 24), 'At the hinge, looking down the tilted street to the strongroom')
    B.view('c-05-interior-foundry', 'interior', (12, 4, -21), (-4, 8, -34), 'Foundry hall with the lava crucible')
    B.view('c-06-interior-strongroom', 'interior', (0, 1, 21), (0, -2, 31), 'Inside the half-sunken strongroom, below the lava line')
    B.mark('reward_main', 'strongroom vault (south end, below lava line)')
    B.mark('reward_mid', [0, 4, -24])
    B.mark('entrance', [-41, 4, 74])
    return B


def _deck(B, x0, x1, z0, z1, blk, lavaline, piers=True):
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            edge = x in (x0, x1) or z in (z0, z1)
            B.set(x, DECK, z, PBB if edge else (PB if (x * 7 + z * 3) % 11 else S('chiseled_polished_blackstone')))
            B.set(x, DECK - 1, z, blk)
            if edge:
                B.set(x, DECK + 1, z, S('nether_brick_fence'))
            if piers and (x - x0) % 8 == 0 and (z - z0) % 8 == 0:
                for y in range(FOUND, DECK - 1):
                    for dx in (0, 1):
                        for dz in (0, 1):
                            B.set(x + dx, y, z + dz, lavaline if y in (-1, 0, 1) else S('blackstone'))
    # under-deck beams
    for z in range(z0, z1 + 1, 4):
        for x in range(x0, x1 + 1):
            B.set(x, DECK - 2, z, S('polished_basalt', axis='x'))


def _foundry(B, nb):
    x0, x1, z0, z1 = -20, 20, -43, -17
    top = 16
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            wall = x in (x0, x1) or z in (z0, z1)
            for y in range(DECK + 1, top + 1):
                B.set(x, y, z, nb if wall else AIR)
            if wall and ((x - x0) % 5 == 0 and z in (z0, z1) or (z - z0) % 5 == 0 and x in (x0, x1)):
                for y in range(DECK + 1, top + 2):
                    B.set(x, y, z, RNB)
    # gable roof (ridge along x)
    half = (z1 - z0) // 2 + 1
    for i in range(half + 1):
        y = top + 1 + i
        for x in range(x0 - 1, x1 + 2):
            zs, zn = z0 - 1 + i, z1 + 1 - i
            if zs >= zn:
                B.set(x, y, zs, RNB)
                continue
            B.set(x, y, zs, stairs('nether_brick_stairs', 'south'))
            B.set(x, y, zn, stairs('nether_brick_stairs', 'north'))
            if x in (x0 - 1, x1 + 1):
                for z in range(zs + 1, zn):
                    B.set(x, y, z, nb)
    # roof lantern (clerestory) along the ridge
    for x in range(x0 + 4, x1 - 3, 4):
        B.set(x, top + half, (z0 + z1) // 2, S('shroomlight'))
    # tall arched windows on the long sides
    for x in range(x0 + 3, x1 - 2, 5):
        for z in (z0, z1):
            for y in range(DECK + 4, DECK + 10):
                for w in (0, 1):
                    B.set(x + w, y, z, S('iron_bars'))
            B.set(x, DECK + 10, z, RNB); B.set(x + 1, DECK + 10, z, RNB)
    # great door (south)
    for x in range(-3, 4):
        for y in range(DECK + 1, DECK + 8 - (1 if abs(x) == 3 else 0)):
            B.clear(x, y, z1)
    for x in range(-4, 5):
        B.set(x, DECK + 8, z1, GOLD if x == 0 else PBB)
    # floor
    for x in range(x0 + 1, x1):
        for z in range(z0 + 1, z1):
            B.set(x, DECK, z, S('polished_blackstone_bricks') if (x + z) % 2 else S('blackstone'))
    # lava crucible in the middle, ringed by blast furnaces
    cx, cz = 0, -31
    for x in range(cx - 4, cx + 5):
        for z in range(cz - 4, cz + 5):
            m = max(abs(x - cx), abs(z - cz))
            if m <= 2:
                B.set(x, DECK, z, S('lava'))
                B.set(x, DECK - 1, z, PB)
            elif m == 3:
                B.set(x, DECK + 1, z, PBB)
                B.set(x, DECK, z, PBB)
    for (x, z, f) in ((cx - 5, cz, 'east'), (cx + 5, cz, 'west'), (cx, cz - 5, 'south'), (cx - 5, cz - 3, 'east'),
                      (cx + 5, cz - 3, 'west'), (cx - 5, cz + 3, 'east'), (cx + 5, cz + 3, 'west')):
        B.set(x, DECK + 1, z, S('blast_furnace', facing=f, lit='true'))
        B.set(x, DECK + 2, z, S('blast_furnace', facing=f, lit='true'))
    # ladle hanging over the crucible
    B.chain(0, cz, top + half - 1, DECK + 8)
    B.set(0, DECK + 7, cz, S('lava_cauldron'))
    # anvils, smithing, grindstones, chests along the walls
    for x in range(x0 + 3, x1 - 2, 4):
        B.set(x, DECK + 1, z0 + 2, S('anvil', facing='east'))
        B.set(x + 1, DECK + 1, z0 + 2, S('smithing_table'))
    for z in range(z0 + 4, z1 - 3, 6):
        B.set(x0 + 2, DECK + 1, z, S('barrel', facing='up', open='false'))
        B.set(x1 - 2, DECK + 1, z, S('lava_cauldron'))
    B.set(0, DECK + 1, -24, S('chest', facing='north', type='single', waterlogged='false'))
    B.set(-2, DECK + 1, -24, S('barrel', facing='up', open='false'))
    B.set(2, DECK + 1, -24, S('barrel', facing='up', open='false'))
    for (x, z) in ((-12, -30), (12, -30), (-12, -22), (12, -22), (-12, -38), (12, -38)):
        B.hanging_lantern(x, top, z, length=3)


def _chimney(B, cx, cz, top, nb, smoke=True):
    for y in range(DECK + 1, top + 1):
        for x in range(cx - 2, cx + 3):
            for z in range(cz - 2, cz + 3):
                edge = abs(x - cx) == 2 or abs(z - cz) == 2
                corner = abs(x - cx) == 2 and abs(z - cz) == 2
                if edge:
                    B.set(x, y, z, S('polished_blackstone_bricks') if (y % 9 == 0 or corner) else (RNB if y % 9 == 4 else nb))
                else:
                    B.set(x, y, z, AIR)
    for x in range(cx - 3, cx + 4):
        for z in range(cz - 3, cz + 4):
            if max(abs(x - cx), abs(z - cz)) == 3:
                B.set(x, top, z, PBB)
                B.set(x, top - 1, z, stairs('polished_blackstone_brick_stairs', 'north' if z < cz else 'south', 'top') if abs(z - cz) == 3 else
                      stairs('polished_blackstone_brick_stairs', 'west' if x < cx else 'east', 'top'))
    if smoke:
        B.set(cx, top - 1, cz, S('hay_block', axis='y'))
        B.set(cx, top, cz, S('campfire', lit='true', facing='south', signal_fire='true', waterlogged='false'))
        for (x, z) in ((cx - 1, cz), (cx + 1, cz), (cx, cz - 1), (cx, cz + 1)):
            B.set(x, top - 1, z, S('magma_block'))
    else:
        B.set(cx, top - 1, cz, S('magma_block'))


def _crane(B):
    # A-frame towers on the east edge, boom reaching south over the sinking half
    for z in (-14, -6):
        for x in (25, 31):
            B.line((x, DECK + 1, z), (28, 30, -10), S('polished_blackstone_bricks'), r=0.7)
    B.box(26, 30, -12, 30, 31, -8, PBB)
    for z in range(-16, 36):
        B.set(28, 32, z, S('polished_blackstone_bricks'))
        B.set(28, 33, z, S('polished_blackstone_brick_wall') if z % 2 == 0 else AIR)
        if z > -8:
            B.set(27, 31, z, S('polished_blackstone_brick_slab', type='top', waterlogged='false'))
            B.set(29, 31, z, S('polished_blackstone_brick_slab', type='top', waterlogged='false'))
    B.box(26, 30, -18, 30, 34, -16, S('blackstone'))  # counterweight
    B.box(26, 35, -18, 30, 35, -16, S('raw_iron_block'))
    # operator cab with the foreman's cache
    B.box(25, 26, -14, 31, 29, -6, PBB)
    B.box(26, 27, -13, 30, 28, -7, AIR)
    B.set(28, 27, -13, S('chest', facing='south', type='single', waterlogged='false'))
    B.set(30, 27, -8, S('lantern', hanging='false', waterlogged='false'))
    for z in (-11, -9):
        B.set(25, 28, z, S('iron_bars'))
        B.set(31, 28, z, S('iron_bars'))
    # ladder of chain-hung platforms up the north leg (stair blocks)
    for i in range(22):
        y = DECK + 1 + i
        B.set(32, y, -14 + (i % 2), stairs('polished_blackstone_brick_stairs', 'north' if i % 2 == 0 else 'south'))
    # the hook: chain + ladle of molten metal over the tilt line
    B.chain(28, 30, 31, 12)
    B.set(28, 11, 30, S('lava_cauldron'))
    B.set(28, 10, 30, S('gold_block'))


def _yard(B):
    # ore and slag stockpiles, molds and a lava runnel toward the hinge
    piles = [((-30, -36), 'raw_gold_block'), ((-28, -30), 'raw_iron_block'), ((-31, -24), 'coal_block'),
             ((30, -40), 'raw_gold_block'), ((-26, -4), 'magma_block'), ((22, -2), 'gold_block')]
    for (px, pz), blk in piles:
        for x in range(px - 2, px + 3):
            for z in range(pz - 2, pz + 3):
                h = 3 - max(abs(x - px), abs(z - pz)) - (1 if (x + z) % 3 == 0 else 0)
                for y in range(DECK + 1, DECK + 1 + max(0, h)):
                    B.set(x, y, z, S(blk))
    for z in range(-16, 5):
        B.set(0, DECK, z, S('lava'))
        B.set(-1, DECK, z, PBB); B.set(1, DECK, z, PBB)
        B.set(-1, DECK + 1, z, S('polished_blackstone_brick_slab', type='bottom', waterlogged='false'))
        B.set(1, DECK + 1, z, S('polished_blackstone_brick_slab', type='bottom', waterlogged='false'))
    for (x, z) in ((-8, -8), (8, -8), (-8, 0), (8, 0)):
        B.set(x, DECK + 1, z, S('nether_bricks'))
        B.set(x, DECK + 2, z, S('nether_brick_fence'))
        B.set(x, DECK + 3, z, S('lantern', hanging='false', waterlogged='false'))
    for x in range(-34, -19, 3):
        B.set(x, DECK + 1, -12, S('anvil', facing='north'))


def _strongroom(T):
    x0, x1, z0, z1 = -9, 9, 17, 35
    top = DECK + 12
    gild = mix([(GOLD, 35), (PBB, 65)], 31)
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            wall = x in (x0, x1) or z in (z0, z1)
            T.set(x, DECK, z, PBB)
            for y in range(DECK + 1, top + 1):
                T.set(x, y, z, (gild if y in (DECK + 1, top) else PBB) if wall else AIR)
            T.set(x, top + 1, z, PBB)
            if wall and (x + z) % 2 == 0:
                T.set(x, top + 2, z, S('polished_blackstone_brick_wall'))
    for x in (x0, x1):
        for z in (z0, z1):
            for y in range(DECK, top + 4):
                T.set(x, y, z, S('polished_basalt', axis='y'))
            T.set(x, top + 4, z, S('gold_block'))
    # door on the up-slope (north) face
    for x in (-1, 0, 1):
        for y in range(DECK + 1, DECK + 4):
            T.set(x, y, z0, AIR)
    for x in (-2, 2):
        for y in range(DECK + 1, DECK + 5):
            T.set(x, y, z0 - 1, S('chiseled_polished_blackstone'))
    for x in range(-2, 3):
        T.set(x, DECK + 5, z0 - 1, GOLD)
    # interior: gold-trimmed floor, vault at the deep (south) end, ledger shelves
    for x in range(x0 + 1, x1):
        for z in range(z0 + 1, z1):
            T.set(x, DECK, z, GOLD if (x % 4 == 0 and z % 4 == 0) else S('polished_blackstone'))
    T.set(0, DECK + 1, z1 - 2, S('vault', facing='north', ominous='false', vault_state='inactive'))
    T.box(-1, DECK, z1 - 3, 1, DECK, z1 - 1, S('gold_block'))
    for x in (-3, 3):
        T.set(x, DECK + 1, z1 - 2, S('chest', facing='north', type='single', waterlogged='false'))
    for x in (-7, 7):
        for z in range(z0 + 3, z1 - 2, 3):
            T.set(x, DECK + 1, z, S('barrel', facing='up', open='false'))
            T.set(x, DECK + 2, z, S('raw_gold_block') if z % 2 else S('gold_block'))
    for (x, z) in ((0, z0 + 4), (0, z0 + 10), (-5, z1 - 4), (5, z1 - 4)):
        T.hanging_lantern(x, top, z, length=2)
    # small dome on the roof
    zc = (z0 + z1) // 2
    T.ellipsoid(0, top + 1, zc, 5.5, 6.0, 5.5, mix([(PBB, 70), (S('cracked_polished_blackstone_bricks'), 30)], 33),
                clip=lambda x, y, z: y > top + 1)
    T.ellipsoid(0, top + 1, zc, 5.6, 2.2, 5.6, GOLD, clip=lambda x, y, z: y == top + 2)
    for y in range(top + 7, top + 10):
        T.set(0, y, zc, S('gold_block') if y < top + 9 else S('lightning_rod', facing='up', powered='false', waterlogged='false'))


def _houses(T, nb):
    plank = S('crimson_planks')
    for (x0, z0, w, d, h) in ((-33, 9, 11, 9, 7), (-31, 21, 9, 8, 6), (17, 9, 12, 8, 8), (19, 21, 10, 10, 6), (-15, 37, 8, 5, 5)):
        x1, z1 = x0 + w, z0 + d
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                wall = x in (x0, x1) or z in (z0, z1)
                for y in range(DECK + 1, DECK + h + 1):
                    T.set(x, y, z, nb if wall else AIR)
                T.set(x, DECK + h + 1, z, plank)
                if wall:
                    T.set(x, DECK + h + 2, z, S('crimson_fence') if (x + z) % 2 == 0 else AIR)
        for x in range(x0 + 2, x1 - 1, 3):
            T.set(x, DECK + 3, z0, S('iron_bars'))
            T.set(x, DECK + 3, z1, S('iron_bars'))
        for y in range(DECK + 1, DECK + 3):
            T.set(x0 + w // 2, y, z0, AIR)
        T.set(x0 + 2, DECK + 1, z0 + 2, S('blast_furnace', facing='south', lit='true'))
        T.set(x1 - 2, DECK + 1, z1 - 2, S('barrel', facing='up', open='false'))
        T.hanging_lantern(x0 + w // 2, DECK + h + 1, z0 + d // 2, length=1)
