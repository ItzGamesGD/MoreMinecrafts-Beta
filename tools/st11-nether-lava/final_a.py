"""Final A — 사슬 현수 성채 (st11_chainhold), from cand_a_chainhold.

Route fix: the stair to the upper hall ran its last steps under the upper floor with no head room (the floor
opening was one block short), so the upper hall was cut off. The opening is lengthened by one block and railed.
Interior (the keep hangs from its chains, and the garrison keeps them tight)
  * Core room: the main hall became the chain winch room. Great winch drums (iron-hooped crimson drums between
    blackstone cheeks, crank gear and lever, brake post with a lamp) stand against the walls, each paying two chains
    up to pulley blocks on the ceiling beams; the beams run to a crimson chain hub hung over the stairwell, whose
    keel chains drop into the well with lamps at their ends. Tension check stations (a weight hung on a chain beside a log desk) and coiled spare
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
    _treasury(B)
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
    B.view('fa-07-interior-winches', 'interior', (6, F1 + 5, 10), (-6, F1 + 2, -9), 'Winch hall: great winch drums paying chain up to the beams, the chain hub over the stairwell, tension stations')
    B.view('fa-08-interior-lock', 'interior', (3, 15, 3), (0, 15, -3), 'Keel chain lock at the foot of the spiral stair')
    B.mark('reward_main', [0, 14, -5])
    B.mark('reward_mid', [0, F2 + 1, -12])
    return B, orig


def _ramp_y(z):
    z0, z1 = 62, R + 2
    h = 1 + (F1 - 1) * (z0 - z) / float(z0 - z1)
    hi = int(math.floor(h))
    return hi + (2 if (h - hi) >= 0.5 else 1)


def _great_winch(B, cx, cz, axis, inward):
    """A big winch drum: blackstone cheeks, a 5-long crimson drum with iron hoops, a crank wheel, and two chains
    paid up to pulley blocks on the ceiling beam, then run toward the hub over the stairwell."""
    dx, dz = (1, 0) if axis == 'x' else (0, 1)
    drum = STEM_X if axis == 'x' else STEM_Z
    hoopax = 'x' if axis == 'x' else 'z'
    cells = []
    for k in (-3, 3):
        cells += [(cx + k * dx, F1 + 1, cz + k * dz, S('polished_blackstone_bricks')),
                  (cx + k * dx, F1 + 2, cz + k * dz, S('polished_blackstone_bricks')),
                  (cx + k * dx, F1 + 3, cz + k * dz, S('polished_blackstone_brick_slab', type='bottom', waterlogged='false'))]
    for k in (-2, -1, 0, 1, 2):
        cells.append((cx + k * dx, F1 + 2, cz + k * dz, S('iron_block') if k in (-2, 2) else drum))
        cells.append((cx + k * dx, F1 + 1, cz + k * dz, S('polished_blackstone_brick_slab', type='bottom', waterlogged='false')))
    if not K.put_all(B, cells):
        return False
    ix, iz = inward
    # crank: a grindstone gear and a lever on the outer cheek
    K.put(B, cx + 4 * dx, F1 + 2, cz + 4 * dz, S('grindstone', face='wall', facing=_face(dx, dz)))
    K.put(B, cx - 4 * dx, F1 + 1, cz - 4 * dz, S('lever', face='floor', facing='north', powered='false'))
    # chains off the drum to pulleys
    for k in (-1, 1):
        x, z = cx + k * dx, cz + k * dz
        for y in range(F1 + 3, F2 - 1):
            K.put(B, x, y, z, CHY)
        B.set(x, F2 - 1, z, S('iron_block'))
    # a brake shoe: blackstone wall stub on the inner side with a lantern
    K.put(B, cx + ix, F1 + 1, cz + iz, S('polished_blackstone_brick_wall'))
    K.put(B, cx + ix, F1 + 2, cz + iz, S('lantern', hanging='false', waterlogged='false'))
    return True


def _face(dx, dz):
    return 'east' if dx else 'south'


def _winch_hall(B):
    # ceiling beams under the upper floor: two crossing beams with chain runs and pulley blocks
    for k in range(-R + 2, R - 1):
        for (x, z, st) in ((k, -8, STEM_X), (k, 8, STEM_X), (-8, k, STEM_Z), (8, k, STEM_Z)):
            if B.in_octo(x, z, R - 1.5) and B.get(x, F2 - 1, z) in (None, AIR):
                B.set(x, F2 - 1, z, st)
    # the hub over the stairwell: a crimson ring hung from the beams, the keel chains drop from it into the well
    ring = [(x, z) for x in range(-3, 4) for z in range(-3, 4) if max(abs(x), abs(z)) == 3 and not (abs(x) == 3 and abs(z) == 3)]
    for (x, z) in ring:
        if B.get(x, F2 - 1, z) in (None, AIR):
            B.set(x, F2 - 1, z, STEM_X if abs(z) == 3 else STEM_Z)
    for (x, z) in ((0, 3), (0, -3), (3, 0), (-3, 0)):
        B.set(x, F2 - 1, z, S('iron_block'))
    for (ax, k) in (('x', 1), ('x', -1), ('z', 1), ('z', -1)):
        for d in range(4, 8):
            x, z = (k * d, 0) if ax == 'x' else (0, k * d)
            if B.get(x, F2 - 1, z) in (None, AIR):
                B.set(x, F2 - 1, z, STEM_X if ax == 'x' else STEM_Z)
            if B.get(x, F2 - 2, z) in (None, AIR) and (x, F2 - 2, z) not in B.protect:
                B.set(x, F2 - 2, z, S('iron_chain', axis=ax))
    for (x, z) in ((2, 2), (-2, 2), (2, -2), (-2, -2)):
        for y in range(F1 + 4, F2 - 1):
            if B.get(x, y, z) in (None, AIR):
                B.set(x, y, z, CHY)
        B.set(x, F1 + 4, z, S('lantern', hanging='true', waterlogged='false'))
    for (x, z) in ((0, 2), (0, -2), (2, 0), (-2, 0)):
        if B.get(x, F2 - 2, z) in (None, AIR):
            B.set(x, F2 - 2, z, CHY)
            B.set(x, F2 - 3, z, S('soul_lantern', hanging='true', waterlogged='false'))
    # chain runs across the hall toward the hub, with hanging lanterns under the beams
    for k in range(-R + 3, R - 2):
        for (x, z, st) in ((k, -7, S('iron_chain', axis='x')), (k, 7, S('iron_chain', axis='x'))):
            if B.in_octo(x, z, R - 2) and B.get(x, F2 - 2, z) in (None, AIR) and (x, F2 - 2, z) not in B.protect:
                B.set(x, F2 - 2, z, st)
    for (x, z) in ((-8, -4), (-8, 4), (8, -4), (8, 4), (-4, 8), (4, 8), (-4, -8), (4, -8)):
        if B.get(x, F2 - 2, z) in (None, AIR):
            B.set(x, F2 - 2, z, CHY)
            B.set(x, F2 - 3, z, S('lantern', hanging='true', waterlogged='false'))
    # great winches round the walls; each gets the first position that fits
    for cands in ([(0, -11, 'x', (0, 1)), (0, -12, 'x', (0, 1))],
                  [(11, -2, 'z', (-1, 0)), (12, -2, 'z', (-1, 0)), (11, 0, 'z', (-1, 0))],
                  [(-11, -6, 'z', (1, 0)), (-12, -6, 'z', (1, 0)), (-11, -5, 'z', (1, 0))],
                  [(8, -10, 'x', (0, 1)), (7, -10, 'x', (0, 1))],
                  [(-8, -10, 'x', (0, 1)), (-7, -10, 'x', (0, 1))],
                  [(11, 7, 'z', (-1, 0)), (10, 7, 'z', (-1, 0))]):
        for (cx, cz, ax, inward) in cands:
            if _great_winch(B, cx, cz, ax, inward):
                break
    # tension check stations: weight on a chain over a log desk
    for (x, z) in ((-6, -12), (6, -12), (11, 2)):
        if K.put(B, x, F1 + 1, z, S('lectern', facing='south' if z < 0 else 'west', has_book='false', powered='false')):
            for y in (F2 - 2, F2 - 3, F2 - 4):
                K.put(B, x + (1 if x < 0 else -1), y, z, CHY)
            K.put(B, x + (1 if x < 0 else -1), F2 - 5, z, S('anvil', facing='east'))
    # wall-side gear: coiled spare chain on racks, grease barrels, tool stands; lanterns on posts
    def hang(B, x, fy, z, h):
        if not all(K.free(B, x, y, z) for y in range(fy + 1, F2 - 1)):
            return False
        for y in range(fy + 3, F2 - 1):
            B.set(x, y, z, CHY)
        return True
    kit = [K.stack(S('iron_block'), S('iron_chain', axis='x'), S('iron_chain', axis='x')),
           K.one(S('grindstone', face='floor', facing='north')), hang,
           K.stack(S('polished_blackstone_bricks'), S('lantern', hanging='false', waterlogged='false')),
           K.one(S('barrel', facing='up', open='false')),
           K.one(S('smithing_table')),
           K.stack(S('crimson_shelf', facing='north', powered='false', side_chain='unconnected', waterlogged='false'),
                   S('crimson_shelf', facing='north', powered='false', side_chain='unconnected', waterlogged='false')),
           K.stack(S('iron_chain', axis='z'), S('iron_chain', axis='z')), hang, K.one(S('anvil', facing='north')),
           K.stack(S('polished_blackstone_wall'), S('polished_blackstone_wall'), S('lantern', hanging='false', waterlogged='false')),
           K.stack(S('polished_blackstone_brick_slab', type='bottom', waterlogged='false'))]
    r = {'rect': [-R + 1, -R + 1, R - 1, R - 1], 'floor_y': F1, 'test': lambda x, z: B.in_octo(x, z, R - 1)}
    K.fill_tiles(B, r, kit, seed=21, share=0.6)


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



def _treasury(B):
    """Keel treasury dressing: a tribute dais behind the strongboxes, pots and lamps along the ring."""
    dais = [S('gold_block'), S('decorated_pot', cracked='false', facing='south', waterlogged='false'), S('raw_gold_block'),
            S('gilded_blackstone'), S('raw_gold_block'), S('decorated_pot', cracked='false', facing='south', waterlogged='false'),
            S('gold_block')]
    for i, x in enumerate(range(-3, 4)):
        K.put(B, x, 14, -6, dais[i])
        if i % 2 == 0:
            K.put(B, x, 15, -6, S('candle', candles=str(2 + i % 3), lit='true', waterlogged='false'))
    for x in (-6, 6):
        K.put(B, x, 14, -2, S('decorated_pot', cracked='false', facing='south', waterlogged='false'))
        K.put(B, x, 14, 1, S('decorated_pot', cracked='true', facing='south', waterlogged='false'))
    for (x, z) in ((-4, 4), (4, 4)):
        K.put(B, x, 15, z, S('lantern', hanging='false', waterlogged='false'))

def _upper_hall(B):
    # garrison store by the mid chest: log desk, rack, lantern
    K.put(B, -2, F2 + 1, -12, S('lectern', facing='south', has_book='false', powered='false'))
    K.put(B, 2, F2 + 1, -12, S('smithing_table'))
    K.put(B, 3, F2 + 1, -12, S('polished_blackstone_wall'))
    K.put(B, 3, F2 + 2, -12, S('tripwire_hook', attached='false', facing='south', powered='false'))
