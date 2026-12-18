"""Final H — 피글린 물물교환 계량소, 적벽돌 팔레트 (st11_barter_exchange), from h_barter_exchange_p2.

Routes: unchanged (storehouse and the domed treasury were reachable).
Interior (follow the goods and the gold)
  * Dock -> customs -> hall: a cargo chain rail runs from the east pier through the customs door and over the
    inspection tables, with crates hanging on hooks; customs gets balance scales, a seized-goods cage and a tally
    shelf.
  * Gold chain lift: a chain hoist shaft rises from the storehouse corner through the clerks' office to a winch in
    the counting house, so the gold taken in below goes straight up to be counted.
  * Clerks' gallery: supervision posts along the rail (tally desks, a muster bell, ledgers, a lookout post).
  * Counting house: a gold line between the counting tables (balance scales, ingot piles, ledger desks) leading to
    the dome vault, which is the treasure room.
Rewards: dome treasury main chest (old vault spot) + 2 side chests; storehouse 2 mid chests.
Guards: crimson_nether_golem before the dome vault, a piglin_bastion_executioner in the counting house and two on
the quay.
"""
from st11_lib import AIR, S
import st11_variants as V
import cand_h_barter_exchange as H
import final_kit as K

FINAL_ID = 'st11_barter_exchange'
TITLE = '피글린 물물교환 계량소, 적벽돌 (최종)'
G, M, C = H.G, H.M, H.C
CHY = S('iron_chain', axis='y')


def _shelf(facing):
    return S('crimson_shelf', facing=facing, powered='false', side_chain='unconnected', waterlogged='false')


def _slab_top():
    return S('crimson_slab', type='top', waterlogged='false')


def build():
    B = V.H_P2_V.build()
    orig = B.bounds()
    B.source_cid = B.cid
    K.setup(B, FINAL_ID, TITLE)
    K.drop_vaults(B)
    B.entrance = (0, 3, 17)
    goals = {'main': (0, C + 1, -23), 'mid': (-12, G + 1, -18), 'mid2': (12, G + 1, -18)}
    K.protect_routes(B, B.entrance, goals)
    # ---------------- rewards
    K.chest(B, (0, C + 1, -23), 'south', 'main_barter_exchange', 'main', 'treasury under the dome (old vault spot)')
    K.chest(B, (-2, C + 1, -22), 'south', 'mid', 'side', 'treasury')
    K.chest(B, (2, C + 1, -22), 'south', 'mid', 'side', 'treasury')
    K.chest(B, (-12, G + 1, -18), 'south', 'mid', 'mid', 'storehouse')
    K.chest(B, (12, G + 1, -18), 'south', 'mid', 'mid', 'storehouse')
    # ---------------- interior
    _cargo(B)
    _lift(B)
    _gallery(B)
    _counting(B)
    _polish(B)
    # ---------------- rooms
    K.room(B, 'barter hall', '계량 홀', 'core', (-15, -12, 15, 6), G)
    K.room(B, 'counting house', '계수실', 'room', (-12, -25, 12, -14), C, lambda x, z: not B.in_octo(x, z + 20, 4.2))
    K.room(B, 'treasury', '금고(돔 아래)', 'reward', (-4, -24, 4, -16), C, lambda x, z: B.in_octo(x, z + 20, 3.2))
    K.room(B, 'clerks gallery', '서기 회랑', 'room', (-15, -12, 15, -1), M,
           lambda x, z: x <= -13 or z <= -10 or (x >= 13 and z <= -5))
    K.room(B, 'customs', '세관 검사실', 'room', (18, -8, 27, 5), G)
    K.room(B, 'storehouse', '창고', 'reward', (-15, -25, 15, -14), G)
    # ---------------- guards
    K.guard_first(B, 'moreminecrafts:crimson_nether_golem', 'counting house',
                  [(0, C + 1, -14), (1, C + 1, -14), (-1, C + 1, -14), (0, C + 1, -15), (5, C + 1, -15)], 'before the dome vault')
    K.guard_first(B, 'moreminecrafts:piglin_bastion_executioner', 'counting house',
                  [(6, C + 1, -21), (-6, C + 1, -21), (6, C + 1, -17), (-6, C + 1, -17)], 'counting tables')
    K.guard_first(B, 'moreminecrafts:piglin_bastion_executioner', 'quay', [(-2, G + 1, 12), (-3, G + 1, 13), (-2, G + 1, 14)], 'landing stage')
    K.guard_first(B, 'moreminecrafts:piglin_bastion_executioner', 'quay', [(2, G + 1, 12), (3, G + 1, 13), (2, G + 1, 14)], 'landing stage')
    # ---------------- views
    K.rename_views(B, 'fh')
    B.views = [v for v in B.views if v['name'] not in ('fh-08-interior-storehouse', 'fh-09-interior-reward')]
    B.view('fh-09-interior-reward', 'interior', (0, C + 2, -16), (0, C + 3, -23), 'Dome treasury: strongboxes, tribute piles with candles, the gold chandelier')
    B.view('fh-08-interior-storehouse', 'interior', (14, G + 2, -14), (-8, G + 1, -24), 'Storehouse: barrel rows with goods on top, shelf wall, lamps over the aisles')
    B.view('fh-10-interior-counting', 'interior', (-10, C + 2, -15), (2, C + 1, -22), 'Counting house gold line and the dome vault door')
    B.view('fh-11-interior-customs', 'interior', (26, G + 2, 4), (19, G + 2, -6), 'Customs: cargo chain rail from the pier, scales, seized-goods cage')
    B.mark('reward_main', [0, C + 1, -23])
    B.mark('reward_mid', [-12, G + 1, -18])
    return B, orig


def _cargo(B):
    # rail from the east pier through the customs door, over the inspection tables, to the hall side door
    x = 21
    for z in range(-6, 21):
        if B.get(x, G + 5, z) in (None, AIR):
            B.set(x, G + 5, z, S('iron_chain', axis='z'))
    for (z, n, load) in ((14, 2, S('barrel', facing='up', open='false')), (2, 1, S('decorated_pot', facing='south', cracked='false', waterlogged='false')),
                         (-4, 2, S('barrel', facing='up', open='false'))):
        for k in range(1, n + 1):
            if B.get(x, G + 5 - k, z) in (None, AIR) and (x, G + 5 - k, z) not in B.protect:
                B.set(x, G + 5 - k, z, CHY)
        if B.get(x, G + 4 - n, z) in (None, AIR) and (x, G + 4 - n, z) not in B.protect:
            B.set(x, G + 4 - n, z, load)
    # customs: scales on the tables' ends, seized-goods cage, tally shelf
    K.put(B, 19, G + 1, -2, _slab_top())
    K.put(B, 19, G + 2, -2, S('heavy_weighted_pressure_plate', power='0'))
    K.put(B, 26, G + 2, -2, S('light_weighted_pressure_plate', power='0'))
    for (cx, cz) in ((25, 3), (26, 3), (25, 4), (26, 4)):
        K.put(B, cx, G + 1, cz, S('barrel', facing='up', open='false') if (cx + cz) % 2 else S('raw_gold_block'))
    for z in (2, 3, 4, 5):
        K.put(B, 24, G + 1, z, S('iron_bars'))
        K.put(B, 24, G + 2, z, S('iron_bars'))
    K.put(B, 27, G + 2, -4, _shelf('west'))
    K.put(B, 27, G + 3, -4, _shelf('west'))
    K.put(B, 19, G + 1, -7, S('cartography_table'))


def _lift(B):
    """Chain hoist from the storehouse (12, -15) up to a winch in the counting house."""
    x, z = 12, -15
    for y in range(G + 2, C + 4):
        if (x, y, z) in B.protect:
            continue
        cur = B.get(x, y, z)
        if cur in (None, AIR) or y in (M, C):
            B.set(x, y, z, CHY)
    K.put(B, x, G + 1, z, S('iron_block'))                       # the gold cage at the bottom
    for (dx, dz, st) in ((0, 0, S('iron_block')),):
        B.set(x + dx, C + 4, z + dz, st)
    K.put(B, x - 1, C + 4, z, S('stripped_crimson_stem', axis='x'))
    K.put(B, x - 2, C + 4, z, S('stripped_crimson_stem', axis='x'))
    K.put(B, x - 2, C + 1, z, S('crimson_fence'))
    K.put(B, x - 2, C + 2, z, S('crimson_fence'))
    K.put(B, x - 2, C + 3, z, CHY)
    K.put(B, x - 1, C + 1, z, S('lever', face='floor', facing='west', powered='false'))


def _gallery(B):
    for x in (-10, -4, 4, 10):
        if K.put(B, x, M + 1, -12, S('lectern', facing='south', has_book='false', powered='false')):
            K.put(B, x + 1, M + 1, -12, _slab_top())
    K.put(B, -15, M + 1, -6, S('bell', attachment='floor', facing='east', powered='false'))
    for z in (-11, -8, -5, -2):
        K.put(B, -15, M + 2, z, _shelf('east'))
    K.put(B, 15, M + 1, -10, S('crimson_fence'))
    K.put(B, 15, M + 2, -10, S('lightning_rod', facing='up', powered='false', waterlogged='false'))
    K.put(B, 15, M + 1, -8, S('cartography_table'))


def _counting(B):
    # the gold line: scales -> ingot piles -> ledger desks, along the aisle to the dome door
    for (x, z) in ((-6, -15), (6, -15)):
        K.put(B, x, C + 1, z, _slab_top())
        K.put(B, x, C + 2, z, S('heavy_weighted_pressure_plate', power='0'))
    for (x, z, st) in ((-7, -22, S('gold_block')), (-6, -22, S('raw_gold_block')), (7, -22, S('gold_block')),
                       (6, -22, S('raw_gold_block')), (-7, -23, S('gold_block'))):
        K.put(B, x, C + 1, z, st)
    for (x, z, f) in ((-11, -16, 'east'), (11, -16, 'west'), (-11, -22, 'east'), (11, -22, 'west')):
        K.put(B, x, C + 1, z, S('lectern', facing=f, has_book='false', powered='false'))
    kit = [K.stack(_slab_top(), S('light_weighted_pressure_plate', power='0')), K.one(S('gold_block')),
           K.stack(_shelf('south')), K.stack(S('crimson_fence'), S('lantern', hanging='false', waterlogged='false')),
           K.one(S('raw_gold_block')), K.overhead(CHY, 4, 2)]
    r = {'rect': [-12, -25, 12, -14], 'floor_y': C, 'test': lambda x, z: not B.in_octo(x, z + 20, 4.2)}
    K.fill_tiles(B, r, kit, seed=71, share=0.6)


def _hang(B, x, z, floor, lamp, lo):
    """Chain from the ceiling down to y `lo`, lamp at its end. Only when the whole drop is free."""
    top = None
    for y in range(lo + 1, floor + 14):
        if B.get(x, y, z) not in (None, AIR):
            top = y
            break
    if top is None or not all(K.free(B, x, y, z) for y in range(lo, top)):
        return False
    for y in range(lo + 1, top):
        B.set(x, y, z, CHY)
    B.set(x, lo, z, lamp)
    return True


def _polish(B):
    lamp = S('lantern', hanging='true', waterlogged='false')
    # storehouse: goods stacked on the barrel rows, lamps over the aisles, a weigh beam by each strongbox
    for x in range(-14, 15):
        if 'barrel' in B.get(x, G + 1, -24):
            K.put(B, x, G + 2, -24, (S('decorated_pot', cracked='false', facing='south', waterlogged='false'),
                                    S('brown_wool'), S('barrel', facing='up', open='false'))[(x + 15) % 3])
        if 'barrel' in B.get(x, G + 1, -21):
            K.put(B, x, G + 2, -21, S('barrel', facing='up', open='false') if x % 2 else S('brown_wool'))
        if 'barrel' in B.get(x, G + 1, -20):
            K.put(B, x, G + 2, -20, S('lantern', hanging='false', waterlogged='false') if (x + 1) % 8 == 0 else
                  S('decorated_pot', cracked='false', facing='south', waterlogged='false'))
    for x in (-12, -6, 0, 6, 12):
        for z in (-22, -17):
            _hang(B, x, z, G, lamp, G + 4)
    for sx in (-1, 1):
        K.put(B, 14 * sx, G + 1, -17, S('gold_block'))
        K.put(B, 14 * sx, G + 2, -17, S('light_weighted_pressure_plate', power='0'))
        K.put(B, 14 * sx, G + 1, -19, S('raw_gold_block'))
        K.put(B, 13 * sx, G + 1, -19, S('decorated_pot', cracked='false', facing='south', waterlogged='false'))
    # dome treasury: a gold chandelier on a long chain, tribute piles and candles round the ring
    _hang(B, 0, -20, C, S('lantern', hanging='true', waterlogged='false'), C + 4)
    for (x, z, st) in ((-3, -21, S('gold_block')), (3, -21, S('gold_block')), (-3, -19, S('raw_gold_block')),
                       (3, -19, S('raw_gold_block')), (-2, -24, S('gilded_blackstone')), (2, -24, S('gilded_blackstone'))):
        if K.put(B, x, C + 1, z, st):
            K.put(B, x, C + 2, z, S('candle', candles='3', lit='true', waterlogged='false'))
    for (x, z) in ((-3, -20), (3, -20)):
        K.put(B, x, C + 1, z, S('decorated_pot', cracked='false', facing='south', waterlogged='false'))
    # counting house: lamps over the counting tables and the gold line
    for (x, z) in ((-8, -22), (8, -22), (-8, -17), (8, -17), (-4, -15), (4, -15), (-11, -20), (11, -20)):
        _hang(B, x, z, C, lamp, C + 4)
    # customs: lamps hung off the cargo rail, crates and a tally post by the walls
    for z in (-6, 0, 5):
        if B.get(21, G + 5, z).startswith('minecraft:iron_chain') and K.free(B, 21, G + 4, z):
            B.set(21, G + 4, z, lamp)
    for (x, y, z, st) in ((18, G + 1, -8, S('barrel', facing='up', open='false')), (18, G + 2, -8, S('brown_wool')),
                          (19, G + 1, -8, S('crimson_planks')), (26, G + 1, -8, S('barrel', facing='up', open='false')),
                          (27, G + 1, -8, S('crimson_planks')), (27, G + 2, -8, S('barrel', facing='up', open='false')),
                          (27, G + 1, 0, S('crimson_shelf', facing='west', powered='false', side_chain='unconnected', waterlogged='false')),
                          (27, G + 2, 0, S('crimson_shelf', facing='west', powered='false', side_chain='unconnected', waterlogged='false')),
                          (18, G + 1, 4, S('bell', attachment='floor', facing='east', powered='false'))):
        K.put(B, x, y, z, st)
