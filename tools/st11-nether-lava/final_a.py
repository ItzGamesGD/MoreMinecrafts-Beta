"""Final A — 사슬 현수 성채 (st11_chainhold), from cand_a_chainhold.

Route fix: the stair to the upper hall ran its last steps under the upper floor with no head room (the floor
opening was one block short), so the upper hall was cut off. The opening is lengthened by one block and railed.
Interior (the keep hangs from its chains, and the garrison keeps them tight)
  * Core room: the main hall became the chain winch room. Four winch drums on blackstone frames stand against the
    walls, each paying its chain up to a pulley block on the ceiling beams; the beams carry chain runs across the
    hall to the pylon side. Tension check stations (a weight hung on a chain beside a log desk) and coiled spare
    chain, grease and tools fill the wall side; the star inlay in the middle stays open.
  * Keel chain lock: at the foot of the spiral stair, before the treasury, the four keel chains come down into a
    lock frame (iron blocks, bars, a lever) that holds the keel.
  * The upper hall chest (old dressing) becomes the middle reward, with the garrison's log desk beside it.
Rewards: keel treasury main chest (old vault spot) + 2 side chests; upper hall mid chest.
Guards: crimson_pyre_executioner in the winch hall, piglin_bastion_executioners on the causeway and the ramp.
"""
import math

from st11_lib import AIR, S
import cand_a_chainhold as A
import final_kit as K

FINAL_ID = 'st11_chainhold'
TITLE = '사슬 현수 성채 (최종)'
F1, F2, R = A.F1, A.F2, A.R
CHY = S('iron_chain', axis='y')
WALL = A.WALL
STEM_X = S('stripped_crimson_stem', axis='x')
STEM_Z = S('stripped_crimson_stem', axis='z')


def build():
    B = A.build()
    orig = B.bounds()
    B.source_cid = B.cid
    K.setup(B, FINAL_ID, TITLE)
    B.clear(-11, F2, 2)                                    # stair opening one block longer (head room)
    for z in (1, 2, 3):
        B.set(-10, F2 + 1, z, WALL)
    K.drop_vaults(B)
    B.entrance = (0, 2, 92)
    goals = {'main': (0, 14, -5), 'mid': (0, F2 + 1, -12)}
    K.protect_routes(B, B.entrance, goals)
    K.protect_box(B, -4, F1 + 1, -4, 4, F1 + 3, 4)         # stairwell ring and its landing stay clear
    K.protect_box(B, -1, F1 + 1, 4, 1, F1 + 3, R + 1)       # door -> stairwell axis
    # ---------------- rewards
    K.chest(B, (0, 14, -5), 'south', 'main_chainhold', 'main', 'keel treasury (old vault spot)')
    K.chest(B, (-2, 14, -5), 'south', 'mid', 'side', 'keel treasury')
    K.chest(B, (2, 14, -5), 'south', 'mid', 'side', 'keel treasury')
    K.chest(B, (0, F2 + 1, -12), 'south', 'mid', 'mid', 'upper hall, garrison store')
    # ---------------- interior
    _winch_hall(B)
    _keel_lock(B)
    _upper_hall(B)
    # ---------------- rooms
    K.room(B, 'winch hall', '권양기 본당', 'core', (-R + 1, -R + 1, R - 1, R - 1), F1, lambda x, z: B.in_octo(x, z, R - 1))
    K.room(B, 'treasury', '용골 보물고', 'reward', (-9, -9, 9, 9), 13, lambda x, z: B.in_octo(x, z, A.keel_r(14) - 2.2))
    K.room(B, 'upper hall', '상층 홀', 'room', (-R + 1, -R + 1, R - 1, R - 1), F2, lambda x, z: B.in_octo(x, z, R - 1))
    # ---------------- guards
    K.guard_first(B, 'moreminecrafts:crimson_pyre_executioner', 'winch hall',
                  [(-5, F1 + 1, -8), (5, F1 + 1, -8), (-6, F1 + 1, -6), (6, F1 + 1, -6), (0, F1 + 1, -8)],
                  'winch hall, before the north winches')
    K.guard_first(B, 'moreminecrafts:piglin_bastion_executioner', 'causeway', [(0, 2, 78), (1, 2, 78), (0, 2, 79)], 'causeway')
    K.guard_first(B, 'moreminecrafts:piglin_bastion_executioner', 'causeway', [(0, 2, 66), (-1, 2, 66), (0, 2, 67)], 'causeway, foot of the ramp')
    z = 38
    K.guard_first(B, 'moreminecrafts:piglin_bastion_executioner', 'ramp', [(0, _ramp_y(z), z), (0, _ramp_y(z) + 1, z),
                  (0, _ramp_y(z + 1), z + 1), (0, _ramp_y(z + 1) + 1, z + 1)], 'chain ramp')
    # ---------------- views
    K.rename_views(B, 'fa')
    B.view('fa-07-interior-winches', 'interior', (0, F1 + 2, 10), (-9, F1 + 3, -7), 'Winch hall: drums, chains to the ceiling pulleys, tension stations')
    B.view('fa-08-interior-lock', 'interior', (3, 15, 3), (0, 15, -3), 'Keel chain lock at the foot of the spiral stair')
    B.mark('reward_main', [0, 14, -5])
    B.mark('reward_mid', [0, F2 + 1, -12])
    return B, orig


def _ramp_y(z):
    z0, z1 = 62, R + 2
    h = 1 + (F1 - 1) * (z0 - z) / float(z0 - z1)
    hi = int(math.floor(h))
    return hi + (2 if (h - hi) >= 0.5 else 1)


def _winch(B, cx, cz, axis):
    """Winch drum on two frame posts, crank lever, chain up to a pulley block under the ceiling."""
    dx, dz = (1, 0) if axis == 'x' else (0, 1)
    drum = STEM_X if axis == 'x' else STEM_Z
    cells = []
    for k in (-2, 2):                                      # frame posts
        cells += [(cx + k * dx, F1 + 1, cz + k * dz, WALL), (cx + k * dx, F1 + 2, cz + k * dz, WALL)]
    for k in (-1, 0, 1):                                   # drum
        cells.append((cx + k * dx, F1 + 2, cz + k * dz, drum))
    for k in (-1, 1):
        cells.append((cx + k * dx, F1 + 1, cz + k * dz, S('polished_blackstone_brick_slab', type='bottom', waterlogged='false')))
    if not K.put_all(B, cells):
        return False
    for y in range(F1 + 3, F2 - 1):                        # chain paid up to the pulley
        K.put(B, cx, y, cz, CHY)
    K.put(B, cx, F2 - 1, cz, S('iron_block'))
    return True


def _winch_hall(B):
    # ceiling beams under the upper floor: two crossing beams with chain runs and pulley blocks
    for k in range(-R + 2, R - 1):
        for (x, z, st) in ((k, -8, STEM_X), (k, 8, STEM_X), (-8, k, STEM_Z), (8, k, STEM_Z)):
            if B.in_octo(x, z, R - 1.5) and B.get(x, F2 - 1, z) in (None, AIR):
                B.set(x, F2 - 1, z, st)
    for k in range(-R + 3, R - 2):
        for (x, z, st) in ((k, -7, S('iron_chain', axis='x')), (k, 7, S('iron_chain', axis='x'))):
            if B.in_octo(x, z, R - 2) and B.get(x, F2 - 2, z) in (None, AIR) and (x, F2 - 2, z) not in B.protect:
                B.set(x, F2 - 2, z, st)
    # four winches against the walls (drum along the wall)
    for (cx, cz, ax) in ((-8, -11, 'x'), (8, -11, 'x'), (-12, -3, 'z'), (12, -3, 'z'), (12, 5, 'z')):
        _winch(B, cx, cz, ax)
    # tension check stations: weight on a chain over a log desk
    for (x, z) in ((-6, -12), (6, -12), (11, 2)):
        if K.put(B, x, F1 + 1, z, S('lectern', facing='south' if z < 0 else 'west', has_book='false', powered='false')):
            for y in (F2 - 2, F2 - 3, F2 - 4):
                K.put(B, x + (1 if x < 0 else -1), y, z, CHY)
            K.put(B, x + (1 if x < 0 else -1), F2 - 5, z, S('anvil', facing='east'))
    # wall-side gear: coiled spare chain, grease barrels, tools; ceiling hangers over the wall side
    def hang(B, x, fy, z, h):
        if not all(K.free(B, x, y, z) for y in range(fy + 1, fy + 4)):
            return False
        ys = list(range(fy + 3, F2 - 1))
        if not all(K.free(B, x, y, z) for y in ys):
            return False
        for y in ys:
            B.set(x, y, z, CHY)
        return True
    kit = [K.stack(S('iron_block'), CHY), K.one(S('grindstone', face='floor', facing='north')), hang,
           K.stack(S('polished_blackstone_bricks'), S('iron_chain', axis='x')), K.one(S('smithing_table')),
           K.stack(S('iron_chain', axis='x')), hang, K.one(S('anvil', facing='north')),
           K.stack(S('polished_blackstone_brick_slab', type='bottom', waterlogged='false')), hang]
    r = {'rect': [-R + 1, -R + 1, R - 1, R - 1], 'floor_y': F1, 'test': lambda x, z: B.in_octo(x, z, R - 1)}
    K.fill_tiles(B, r, kit, seed=21, share=0.66)


def _keel_lock(B):
    """At the foot of the spiral (y 14), north side: the keel chains come down into a lock frame."""
    for (x, z) in ((-2, -3), (2, -3)):
        for y in range(15, A.F1 - 1):
            K.put(B, x, y, z, CHY)
        K.put(B, x, 14, z, S('iron_block'))
    for x in (-1, 0, 1):
        K.put(B, x, 16, -3, S('iron_bars'))
    K.put(B, 0, 15, -3, S('iron_block'))
    K.put(B, 0, 14, -3, S('lever', face='floor', facing='south', powered='false'))
    for (x, z) in ((-4, -1), (4, -1)):
        K.put(B, x, 14, z, S('polished_blackstone_wall'))
        K.put(B, x, 15, z, S('iron_chain', axis='x'))


def _upper_hall(B):
    # garrison store by the mid chest: log desk, rack, lantern
    K.put(B, -2, F2 + 1, -12, S('lectern', facing='south', has_book='false', powered='false'))
    K.put(B, 2, F2 + 1, -12, S('smithing_table'))
    K.put(B, 3, F2 + 1, -12, S('polished_blackstone_wall'))
    K.put(B, 3, F2 + 2, -12, S('tripwire_hook', attached='false', facing='south', powered='false'))
