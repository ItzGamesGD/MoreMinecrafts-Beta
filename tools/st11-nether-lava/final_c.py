"""Final C — 대장간 도시, 평지형 (st11_forgeworks), from the c_forgeworks_level variant.

Route fixes
  * West jetty -> deck: the jetty ran into the deck's corner fence, so the whole town was cut off from the landing.
    The jetty's last fence is cleared and a crimson fence gate opens onto the deck (x -36, z -9..-6).
  * Hinge: the fences at both edges of the plank bridge (z 4 and z 6) blocked the street to the strongroom; they
    are cleared where the street crosses (x -3..3).
Interior (one casting, in order of work)
  * Core room: the foundry hall became a process line. Ore intake by the west stack (ore heaps, a hopper chute) ->
    the crucible, now hung from the ceiling crane rail on chains -> a covered floor channel east -> mould racks ->
    the forge and bellows by the east stack -> quench troughs -> a slag outlet through the east wall -> finished
    goods racks by the great door. A ceiling crane rail runs the length of the hall over the crucible, and a
    catwalk with a ladder runs along the north wall over the anvil line.
  * Strongroom -> assay room: sample table, balance scales, ingot shelves and a touchstone bench around the hoard.
Rewards: strongroom main chest (old vault spot) + 2 side chests; foundry mid chest (old dressing chest).
Guards: magma_core_siege_golem in the foundry, piglin_bastion_executioners on the deck.
"""
from st11_lib import AIR, S, is_full as lib_is_full
import st11_variants as V
import cand_c_forgeworks as C
import final_kit as K

FINAL_ID = 'st11_forgeworks'
TITLE = '대장간 도시, 평지형 (최종)'
DECK = C.DECK
F = DECK + 1                     # first air layer on the deck
TOP = 16
CHY = S('iron_chain', axis='y')
CHX = S('iron_chain', axis='x')


def _shelf(facing):
    return S('crimson_shelf', facing=facing, powered='false', side_chain='unconnected', waterlogged='false')


def build():
    B = V.build_c_level()
    orig = B.bounds()
    B.source_cid = B.cid
    K.setup(B, FINAL_ID, TITLE)
    # ---------------- route fixes
    for z in range(-9, -5):
        B.clear(-39, F, z)
        B.set(-36, F, z, S('crimson_fence_gate', facing='east', in_wall='false', open='false', powered='false'))
    for x in (-3, -2, -1, 1, 2, 3):
        B.clear(x, F, 4)
    for x in range(-3, 4):
        B.clear(x, F, 6)
    _clear_hall(B)                                              # the old process line goes; walls, stacks and crucible stay
    K.drop_vaults(B)
    B.entrance = (-41, 4, 74)
    goals = {'main': (0, F, 33), 'mid': (0, F, -24)}
    K.protect_routes(B, B.entrance, goals)
    K.protect_box(B, -3, F, -27, 3, F + 2, -17)                 # door -> crucible apron
    for sx in (-1, 1):                                          # golem plazas
        K.protect_box(B, 7 * sx, F, -25, 9 * sx, F + 2, -23)
    # ---------------- rewards
    K.chest(B, (0, F, 33), 'north', 'main_forgeworks', 'main', 'strongroom / assay room (old vault spot)')
    K.chest(B, (-3, F, 33), 'north', 'mid', 'side', 'assay room')
    K.chest(B, (3, F, 33), 'north', 'mid', 'side', 'assay room')
    K.chest(B, (0, F, -24), 'north', 'mid', 'mid', 'foundry, by the great door')
    # ---------------- interior
    _foundry(B)
    _assay(B)
    # ---------------- rooms
    K.room(B, 'foundry hall', '주조장', 'core', (-19, -42, 19, -18), DECK)
    K.room(B, 'assay room', '시금실(금고)', 'reward', (-8, 18, 8, 34), DECK)
    # ---------------- guards
    K.guard_first(B, 'moreminecrafts:magma_core_siege_golem', 'foundry hall',
                  [(-8, F, -24), (8, F, -24), (-9, F, -22), (9, F, -22), (-10, F, -26)], 'foundry floor, before the crucible')
    K.guard_first(B, 'moreminecrafts:piglin_bastion_executioner', 'deck', [(-26, F, -8), (-25, F, -8), (-26, F, -7), (-28, F, -2)], 'deck by the jetty gate')
    K.guard_first(B, 'moreminecrafts:piglin_bastion_executioner', 'deck', [(6, F, 0), (7, F, -1), (8, F, 1), (5, F, -2)], 'deck at the hinge')
    # ---------------- views
    K.rename_views(B, 'fc')
    B.view('fc-07-interior-forge', 'interior', (-16, 12, -19), (6, F, -36), 'Foundry: crucible, lava troughs, furnace banks, pours, gallery, rails')
    B.view('fc-08-interior-assay', 'interior', (0, F + 1, 19), (0, F, 33), 'Assay room: sample table, scales, ingot shelves, the hoard')
    B.view('fc-09-interior-east', 'interior', (16, 12, -19), (-6, F, -36), 'Foundry from the east stair: goods yard, branch, banks, ladle, hearth pour')
    B.view('fc-10-interior-pour', 'interior', (0, F + 2, -19), (0, F + 2, -40), 'Foundry from the great door: crucible and the hearth pour')
    B.mark('reward_main', [0, F, 33])
    B.mark('reward_mid', [0, F, -24])
    return B, orig


# ---------------------------------------------------------------- foundry hall (2026-12-17 redesign)
LAVA = S('lava', level=0)
NB = S('nether_bricks')
PBB = S('polished_blackstone_bricks')
GRATE = S('waxed_copper_grate', waterlogged='false')
PIPE = S('waxed_copper_block')
BEAM_X = S('stripped_crimson_stem', axis='x')
BEAM_Z = S('stripped_crimson_stem', axis='z')
POST = S('stripped_crimson_stem', axis='y')
PLANK = S('crimson_planks')
FENCE = S('crimson_fence', east='false', north='false', south='false', west='false', waterlogged='false')
X0, X1, Z0, Z1 = -19, 19, -42, -18                         # hall interior
DIRS = {'north': (0, -1), 'south': (0, 1), 'east': (1, 0), 'west': (-1, 0)}


def _structural(x, y, z):
    if -2 <= x <= 2 and -42 <= z <= -38:                    # great chimney
        return True
    if 13 <= abs(x) <= 17 and -39 <= z <= -35:              # side stacks
        return True
    if y == F and -3 <= x <= 3 and -34 <= z <= -28 and (abs(x) == 3 or z in (-34, -28)):
        return True                                         # crucible ring
    return False


def _clear_hall(B):
    for x in range(X0, X1 + 1):
        for z in range(Z0, Z1 + 1):
            for y in range(F, TOP + 1):
                if not _structural(x, y, z) and B.get(x, y, z) not in (None, AIR):
                    B.clear(x, y, z)


def _fence(B, x, y, z, st=FENCE):
    B.set(x, y, z, st)


def _lava_net(B, cells, flues=()):
    """Raised troughs: lava at the walk layer over a nether-brick bed, every open side closed by a curb."""
    lava = set(cells)
    for (x, z) in lava:
        assert (x, F, z) not in B.protect, (x, z)
        B.set(x, F, z, LAVA)
        B.set(x, DECK, z, NB)
    for (x, z) in sorted(lava):
        for dx, dz in DIRS.values():
            nx, nz = x + dx, z + dz
            if (nx, nz) in lava:
                continue
            cur = B.get(nx, F, nz)
            if cur in (None, AIR):
                B.set(nx, F, nz, NB)
            elif not cur.startswith('minecraft:lava'):
                assert lib_is_full(cur), ('lava next to a partial block', nx, nz, cur)
    for (x, z) in flues:                                     # the branch runs on under the floor, seen through copper grates
        B.set(x, DECK, z, GRATE)
        B.set(x, DECK - 1, z, LAVA)
    return lava


def _pour(B, x, z, y_src, y_land=F):
    """A falling lava stream from a sealed source cell at y_src down to the trough below."""
    B.set(x, y_src, z, LAVA)
    for y in range(y_land + 1, y_src):
        B.set(x, y, z, S('lava', level=8))


def _rail_path(B, cells, powered=()):
    cells = list(cells)
    for i, (x, z) in enumerate(cells):
        ds = set()
        for j in (i - 1, i + 1):
            if 0 <= j < len(cells):
                px, pz = cells[j]
                ds.add({(0, -1): 'north', (0, 1): 'south', (1, 0): 'east', (-1, 0): 'west'}[(px - x, pz - z)])
        if ds <= {'north', 'south'}:
            shape = 'north_south'
        elif ds <= {'east', 'west'}:
            shape = 'east_west'
        else:
            shape = '_'.join(sorted(ds, key=lambda d: ('north', 'south', 'east', 'west').index(d)))
        if i in powered and shape in ('north_south', 'east_west'):
            st = S('powered_rail', powered='false', shape=shape, waterlogged='false')
        else:
            st = S('rail', shape=shape, waterlogged='false')
        B.set(x, F, z, st)


def _gallery(B, sx):
    """Timber mezzanine along the side wall (sx = -1 west, +1 east) and the north wall, reached by a stair."""
    wx = 19 * sx
    deck = F + 6                                             # planks at y 10, walk at y 11
    # side run: x wall..wall-2, z -42..-28 ; north run: z -42..-40, x wall..+-3
    cells = [(wx - sx * i, z) for i in range(3) for z in range(-42, -27)]
    cells += [(x, z) for x in range(3 * sx, wx + sx, sx) for z in range(-42, -39)]
    for (x, z) in set(cells):
        if B.get(x, deck, z) in (None, AIR):
            B.set(x, deck, z, PLANK)
    # railing on the open edges
    edge = [(wx - 2 * sx, z) for z in range(-40, -27)] + [(x, -40) for x in range(3 * sx, wx - 2 * sx, sx)]
    for i, (x, z) in enumerate(edge):
        if B.get(x, deck, z) == PLANK and B.get(x, deck + 1, z) in (None, AIR):
            B.set(x, deck + 1, z, S('iron_bars', east='false', north='false', south='false', west='false', waterlogged='false')
                  if i % 4 == 2 else FENCE)
    # posts with corbels under the edge
    for (x, z) in ((wx - 2 * sx, -28), (wx - 2 * sx, -32), (wx - 2 * sx, -40), (6 * sx, -40), (11 * sx, -40)):
        for y in range(F, deck):
            B.set(x, y, z, POST)
    for (x, z, f) in ((wx - 2 * sx, -29, 'south'), (wx - 2 * sx, -33, 'south'), (wx - 2 * sx, -31, 'north'),
                      (5 * sx, -40, 'east' if sx < 0 else 'west'), (7 * sx, -40, 'west' if sx < 0 else 'east'),
                      (10 * sx, -40, 'east' if sx < 0 else 'west'), (12 * sx, -40, 'west' if sx < 0 else 'east')):
        if B.get(x, deck - 1, z) in (None, AIR):
            B.set(x, deck - 1, z, S('crimson_stairs', facing=f, half='top', shape='straight', waterlogged='false'))
    # stair up along the side wall, from z -21 (floor) to z -27 (deck)
    for k in range(7):
        z = -21 - k
        for i in range(3):
            x = wx - sx * i
            B.set(x, F + k, z, S('crimson_stairs', facing='north', half='bottom', shape='straight', waterlogged='false'))
            for y in range(F, F + k):
                B.set(x, y, z, NB if (y + z) % 3 else PBB)
    # lanterns under the deck
    for (x, z) in ((wx - sx, -30), (wx - sx, -36), (wx - sx, -41), (8 * sx, -41), (14 * sx, -41)):
        if B.get(x, deck - 1, z) in (None, AIR):
            B.set(x, deck - 1, z, S('lantern', hanging='true', waterlogged='false'))
    # stores on the deck: barrels, crimson crates, chain coils
    up = deck + 1
    store = [(wx, -29, S('barrel', facing='up', open='false')), (wx, -30, S('barrel', facing='up', open='false')),
             (wx, -31, PLANK), (wx, -33, S('barrel', facing=('east' if sx < 0 else 'west'), open='false')),
             (wx - sx, -42, S('barrel', facing='up', open='false')), (wx, -42, S('barrel', facing='up', open='false')),
             (wx, -41, S('crimson_trapdoor', facing='south', half='bottom', open='false', powered='false', waterlogged='false')),
             (9 * sx, -42, S('barrel', facing='south', open='false')), (8 * sx, -42, PLANK), (7 * sx, -42, S('grindstone', face='floor', facing='south')),
             (5 * sx, -42, S('iron_chain', axis='x')), (14 * sx, -42, S('barrel', facing='up', open='false'))]
    for (x, z, st) in store:
        if B.get(x, up, z) in (None, AIR):
            B.set(x, up, z, st)
    B.set(wx, up + 1, -29, S('barrel', facing='up', open='false'))
    B.set(wx, up, -31, PLANK)
    B.set(wx, up + 1, -31, S('crimson_trapdoor', facing='south', half='bottom', open='false', powered='false', waterlogged='false'))


def _foundry(B):
    # ------------------------------------------------ the lava network
    for x in range(-2, 3):                                   # crucible filled to the brim
        for z in range(-33, -28):
            B.set(x, F, z, LAVA)
    trunk = [(x, -31) for x in range(-14, 15) if abs(x) >= 3]
    trunk += [(sx * 14, z) for sx in (-1, 1) for z in (-32, -33, -34)]       # into the side stacks
    hearth = [(0, -37), (0, -36), (0, -35), (0, -34)]                        # spillway from the chimney hearth
    branches = [(sx * 12, z) for sx in (-1, 1) for z in range(-30, -22)]     # south to the forge stations
    _lava_net(B, trunk + hearth + branches, flues=[(sx * 12, z) for sx in (-1, 1) for z in (-21, -20, -19)])
    for x in range(-2, 3):                                   # re-seal the crucible rim after the net closed it
        for z in range(-33, -28):
            B.set(x, F, z, LAVA)
    # the hearth pour: a sealed spout in the chimney face, the stream falls into the spillway
    B.set(0, 9, -39, NB)
    B.set(0, 9, -38, LAVA)
    B.set(0, 9, -37, S('lava', level=1))
    for y in range(F + 1, 9):
        B.set(0, y, -37, S('lava', level=8))
    B.set(0, 10, -37, S('waxed_cut_copper_slab', type='top', waterlogged='false'))
    for sx in (-1, 1):
        B.set(sx, 10, -37, S('waxed_cut_copper_stairs', facing=('east' if sx < 0 else 'west'), half='top', shape='straight', waterlogged='false'))
    # ------------------------------------------------ furnace banks along the trunk, hoods above
    for sx in (-1, 1):
        for i, x in enumerate(range(5 * sx, 10 * sx, sx)):
            n_st = S('blast_furnace', facing='north', lit='true') if i % 2 == 0 else S('smoker', facing='north', lit='true')
            s_st = S('blast_furnace', facing='south', lit='true') if i % 2 == 1 else NB
            B.set(x, F, -32, n_st)
            B.set(x, F, -30, s_st)
            B.set(x, F + 1, -32, PBB)
            B.set(x, F + 2, -32, S('polished_blackstone_brick_slab', type='bottom', waterlogged='false'))
            B.set(x, F + 1, -30, S('polished_blackstone_brick_wall', east='low' if i < 4 else 'none', north='none', south='none',
                                   up='true' if i in (0, 4) else 'false', waterlogged='false', west='low' if i > 0 else 'none')
                  if sx > 0 else S('polished_blackstone_brick_wall', west='low' if i < 4 else 'none', north='none', south='none',
                                   up='true' if i in (0, 4) else 'false', waterlogged='false', east='low' if i > 0 else 'none'))
    # ------------------------------------------------ overhead: crucible frame, gantry, ladle, pipes
    for (x, z) in ((-3, -34), (3, -34), (-3, -28), (3, -28)):
        B.set(x, F + 1, z, S('polished_blackstone_wall', east='none', north='none', south='none', up='true', waterlogged='false', west='none'))
        for y in range(F + 2, 13):
            B.set(x, y, z, S('iron_chain', axis='y'))
    for x in range(-3, 4):
        B.set(x, 13, -34, BEAM_X)
        B.set(x, 13, -28, BEAM_X)
    for z in range(-33, -28):
        B.set(-3, 13, z, BEAM_Z)
        B.set(3, 13, z, BEAM_Z)
    for sx in (-1, 1):                                       # runway beams wall to wall
        for z in range(Z0, Z1 + 1):
            if B.get(7 * sx, 14, z) in (None, AIR):
                B.set(7 * sx, 14, z, BEAM_Z)
    for x in range(-6, 7):                                   # bridge over the crucible
        B.set(x, 14, -31, BEAM_X)
    B.set(0, 13, -31, S('iron_block'))
    B.set(-1, 13, -31, S('iron_trapdoor', facing='east', half='top', open='true', powered='false', waterlogged='false'))
    B.set(1, 13, -31, S('iron_trapdoor', facing='west', half='top', open='true', powered='false', waterlogged='false'))
    for y in range(9, 13):
        B.set(0, y, -31, S('iron_chain', axis='y'))
    B.set(0, 8, -31, S('lava_cauldron'))                     # the ladle
    for sx in (-1, 1):                                       # second hoist on each runway, over the anvil islands
        for y in range(9, 14):
            B.set(7 * sx, y, -37, S('iron_chain', axis='y'))
        B.set(7 * sx, 8, -37, S('heavy_core', waterlogged='false'))
        # copper pipes: out of the side stack, along the ceiling, down to a sealed spout over the trunk
        px = 10 * sx
        run = [(x, 12, -37) for x in range(12 * sx, px - sx, -sx)] + [(px, 12, z) for z in range(-36, -30)]
        for (x, y, z) in run:
            B.set(x, y, z, PIPE)
        B.set(px, 11, -31, PIPE)
        for (dx, dz) in DIRS.values():
            B.set(px + dx, 10, -31 + dz, S('waxed_copper_grate', waterlogged='false'))
        _pour(B, px, -31, 10)
        B.set(px, 13, -34, S('waxed_copper_bulb', lit='true', powered='false'))
        B.set(11 * sx, 12, -36, S('lightning_rod', facing=('east' if sx > 0 else 'west'), powered='false', waterlogged='false'))
        B.set(px, 11, -35, S('waxed_copper_grate', waterlogged='false'))
        # copper lanterns on the runway
        for z in (-41, -26, -20):
            B.set(7 * sx, 13, z, S('iron_chain', axis='y'))
            B.set(7 * sx, 12, z, S('iron_chain', axis='y'))
            B.set(7 * sx, 11, z, S('waxed_copper_lantern', hanging='true', waterlogged='false'))
    # ------------------------------------------------ the aisle: a paved runner, lamp posts, a copper hood over each bank
    for z in range(-27, -17):
        for x in range(-2, 3):
            B.set(x, DECK, z, S('chiseled_polished_blackstone') if abs(x) == 2 and z % 3 == 0 else
                  (S('polished_blackstone') if abs(x) == 2 else PBB))
    for sx in (-1, 1):
        for z in (-26, -20):
            K.put(B, 4 * sx, F, z, S('polished_blackstone_wall', east='none', north='none', south='none', up='true', waterlogged='false', west='none'))
            K.put(B, 4 * sx, F + 1, z, S('lantern', hanging='false', waterlogged='false'))
        for x in range(5 * sx, 10 * sx, sx):                 # hood over the north bank, flue up into the copper main
            B.set(x, F + 3, -32, S('waxed_cut_copper_slab', type='top', waterlogged='false'))
        for y in range(F + 4, 12):
            B.set(7 * sx, y, -32, PIPE)
        for x in (7 * sx, 8 * sx, 9 * sx):
            B.set(x, 12, -32, PIPE)
        B.set(5 * sx, F + 4, -32, S('waxed_copper_bulb', lit='true', powered='false'))
        for z in (-22,):                                     # lamps on the branch caps and the trunk corners
            B.set(12 * sx, F + 1, z, S('lantern', hanging='false', waterlogged='false'))
        B.set(15 * sx, F + 1, -30, S('lantern', hanging='false', waterlogged='false'))
        B.set(4 * sx, F + 1, -30, S('lantern', hanging='false', waterlogged='false'))
    # ------------------------------------------------ galleries
    _gallery(B, -1)
    _gallery(B, 1)
    # ------------------------------------------------ rails: ore yard (north-west / north-east) to the goods yard
    for sx in (-1, 1):
        path = [(16 * sx, z) for z in range(-33, -21)] + [(16 * sx, -21)] + [(x, -21) for x in range(15 * sx, 6 * sx, -sx)]
        _rail_path(B, path, powered=(3, 7, 15))
        B.set(16 * sx, F, -34, S('polished_blackstone_wall', east='none', north='none', south='none', up='true', waterlogged='false', west='none'))
        B.set(6 * sx, F, -21, S('polished_blackstone_wall', east='none', north='none', south='none', up='true', waterlogged='false', west='none'))
    _yards(B)


def _yards(B):
    # ---- north bench rows under the gallery (anvils, grindstones, smithing tables, stonecutters), tool walls above
    for sx in (-1, 1):
        row = [(4, S('stonecutter', facing='south')), (5, S('anvil', facing='east')), (6, None), (7, S('grindstone', face='floor', facing='south')),
               (8, S('smithing_table')), (9, S('chipped_anvil', facing='east')), (10, S('smithing_table')), (11, None),
               (12, S('anvil', facing='east')), (13, S('grindstone', face='floor', facing='south')), (14, S('smithing_table')),
               (16, S('raw_iron_block')), (17, S('raw_copper_block')), (18, S('raw_iron_block'))]
        for (ax, st) in row:
            if st is not None:
                K.put(B, ax * sx, F, -42, st)
        for ax in (5, 9, 12):
            K.put(B, ax * sx, F + 2, -42, S('lightning_rod', facing='south', powered='false', waterlogged='false'))
        for ax in (7, 8, 13, 14):
            K.put(B, ax * sx, F + 2, -42, S('tripwire_hook', attached='false', facing='south', powered='false'))
        for ax in (10, 11):
            K.put(B, ax * sx, F + 3, -42, S('iron_bars', east='true', north='false', south='false', west='true', waterlogged='false'))
            K.put(B, ax * sx, F + 2, -42, S('decorated_pot', cracked='false', facing='south', waterlogged='false'))
        # anvil island between the stack, the chimney and the trunk
        isle = [((8, -37), S('lava_cauldron')), ((9, -37), S('anvil', facing='north')), ((7, -37), S('anvil', facing='north')),
                ((8, -36), S('water_cauldron', level='3')), ((8, -38), S('grindstone', face='floor', facing='north')),
                ((10, -38), S('blast_furnace', facing='south', lit='true')), ((11, -38), S('blast_furnace', facing='south', lit='true')),
                ((10, -39), PBB), ((11, -39), PBB), ((5, -37), S('stonecutter', facing='east')), ((5, -36), S('chipped_anvil', facing='south'))]
        for ((ax, z), st) in isle:
            K.put(B, ax * sx, F, z, st)
        K.put(B, 10 * sx, F + 1, -38, S('polished_blackstone_brick_slab', type='bottom', waterlogged='false'))
        K.put(B, 11 * sx, F + 1, -38, S('polished_blackstone_brick_slab', type='bottom', waterlogged='false'))
        K.put(B, 10 * sx, F + 1, -39, PBB)
        K.put(B, 11 * sx, F + 1, -39, S('waxed_copper_grate', waterlogged='false'))
        # quench tubs beside the forge branch, an anvil pair between trunk and plaza
        for z in (-29, -28):
            K.put(B, 10 * sx, F, z, S('water_cauldron', level='3'))
        K.put(B, 10 * sx, F, -27, S('cauldron'))
        K.put(B, 7 * sx, F, -28, S('anvil', facing='north'))
        K.put(B, 6 * sx, F, -28, S('grindstone', face='floor', facing='north'))
        K.put(B, 5 * sx, F, -28, S('anvil', facing='south'))
        # branch-side forge stations south of the plaza
        K.put(B, 10 * sx, F, -22, S('anvil', facing='north'))
        K.put(B, 10 * sx, F, -23, S('chipped_anvil', facing='north'))
        K.put(B, 14 * sx, F, -24, S('grindstone', face='floor', facing='east'))
        K.put(B, 14 * sx, F, -27, S('stonecutter', facing='east'))
        K.put(B, 14 * sx, F, -28, S('anvil', facing='south'))
        # the far yards under the gallery: ore heaps (west) / finished stock (east)
        heap = ([S('raw_iron_block'), S('raw_gold_block'), S('raw_copper_block'), S('coal_block'), S('deepslate_iron_ore'), S('nether_gold_ore'),
                 S('gilded_blackstone'), S('raw_iron_block')] if sx < 0 else
                [S('iron_block'), S('gold_block'), S('iron_block'), S('waxed_copper_block'), S('iron_block'), S('iron_block'),
                 S('gold_block'), S('iron_block')])
        spots = [(19, -34), (18, -34), (19, -33), (18, -32), (19, -31), (19, -30), (18, -29), (19, -28)]
        for i, (ax, z) in enumerate(spots):
            K.put(B, ax * sx, F, z, heap[i])
        for (ax, z) in ((19, -34), (19, -31), (19, -30)):
            K.put(B, ax * sx, F + 1, z, heap[(ax + z) % len(heap)])
        K.put(B, 19 * sx, F + 2, -31, S('blackstone_slab', type='bottom', waterlogged='false'))
        for (ax, z) in ((18, -33), (18, -30), (18, -31)):
            K.put(B, ax * sx, F, z, S('blackstone_slab', type='bottom', waterlogged='false'))
        # goods yard by the door: crimson crates, shelves, barrels away from the lava
        crates = [(15, -27), (15, -26), (14, -26), (15, -25), (15, -23), (14, -23)]
        for (ax, z) in crates:
            K.put(B, ax * sx, F, z, PLANK)
        K.put(B, 15 * sx, F + 1, -26, PLANK)
        K.put(B, 15 * sx, F + 2, -26, S('crimson_trapdoor', facing='south', half='bottom', open='false', powered='false', waterlogged='false'))
        K.put(B, 14 * sx, F + 1, -26, S('crimson_trapdoor', facing='south', half='bottom', open='false', powered='false', waterlogged='false'))
        for (ax, z) in ((19, -18), (18, -18), (19, -19), (17, -18), (19, -20)):
            K.put(B, ax * sx, F, z, S('barrel', facing='up', open='false'))
        K.put(B, 19 * sx, F + 1, -18, S('barrel', facing='up', open='false'))
        K.put(B, 18 * sx, F + 1, -18, PLANK)
        for ax in range(8, 16):
            K.put(B, ax * sx, F, -18, _shelf('north'))
            K.put(B, ax * sx, F + 1, -18, _shelf('north'))
        for ax in (9, 13):
            K.put(B, ax * sx, F + 2, -18, S('lantern', hanging='false', waterlogged='false'))
        # quench by the door: water, a smoking signal fire, and the trough's last anvil
        K.put(B, 5 * sx, F, -19, S('water_cauldron', level='3'))
        K.put(B, 6 * sx, F, -19, S('campfire', facing='north', lit='true', signal_fire='true', waterlogged='false'))
        K.put(B, 5 * sx, F, -18, S('water_cauldron', level='3'))
        K.put(B, 6 * sx, F, -18, S('smithing_table'))


def _assay(B):
    # sample table and touchstone bench
    K.put(B, -2, F, 26, S('smithing_table'))
    K.put(B, -1, F, 26, S('polished_blackstone_slab', type='top', waterlogged='false'))
    K.put(B, 1, F, 26, S('polished_blackstone_slab', type='top', waterlogged='false'))
    K.put(B, 2, F, 26, S('cartography_table'))
    K.put(B, -1, F + 1, 26, S('heavy_weighted_pressure_plate', power='0'))
    K.put(B, 1, F + 1, 26, S('light_weighted_pressure_plate', power='0'))
    K.put(B, 0, F, 26, S('lectern', facing='north', has_book='false', powered='false'))
    # ingot shelves on the walls, a balance on a post
    for z in (19, 22, 25, 28, 31):
        K.put(B, -8, F + 2, z, _shelf('east'))
        K.put(B, 8, F + 2, z, _shelf('west'))
    for (x, z) in ((-4, 20), (4, 20)):
        K.put(B, x, F, z, S('polished_blackstone_wall'))
        K.put(B, x, F + 1, z, S('iron_chain', axis='x'))
        K.put(B, x, F + 2, z, S('lantern', hanging='false', waterlogged='false'))
    K.put(B, -5, F, 30, S('gold_block'))
    K.put(B, 5, F, 30, S('iron_block'))
