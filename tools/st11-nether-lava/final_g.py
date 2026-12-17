"""Final G — 사슬에 묶인 형벌 갤리선 (st11_penal_galley), from cand_g_penal_galley.

Routes: unchanged (every reward was already reachable through the oar deck and the stern stair).
Interior (a convict's voyage: chained -> rowing -> watched -> punished; what they carried goes to the store)
  * Oar deck: the 18 rowing stations per side are no longer one repeated bench. Each station is one of five kinds
    (manned bench, empty bench with open shackles, broken oar with the stump on the floor, overseer's whip post,
    lava-water barrel and ladle) in an order where the same kind never runs more than twice in a row.
  * A spare-oar rail hangs under the main deck along both sides, and the raised gangway (corsia) became the
    overseer's patrol walk: rail posts with soul lanterns, a whip rack and a muster bell at the drum platform.
  * Hold cells: each cell has its own belongings (pot, candle, bowl, rags, a carved bone), the cell doors carry
    shackle hooks; the confiscation store has a ledger desk, tagged shelves and sorted crates.
  * Chart room: chart table, lodestone, sounding chain and rolled charts; captain's cabin: desk with a candle, a
    rug, a dining table with two chairs, a chart table, a shelf wall, sea chests and lamps on chains, a compass
    bench and the strongboxes (no vault). The confiscation store's shelf rows carry tagged pots, candles and sacks.
Rewards: captain's cabin main chest (old vault spot) + 2 side chests; confiscation store 2 mid chests.
Guards: crimson_pyre_executioner in the punishment room, piglin_bastion_executioner on the corsia,
wither skeletons chained at the oars.
"""
from st11_lib import AIR, S
import cand_g_penal_galley as G
import final_kit as K

FINAL_ID = 'st11_penal_galley'
TITLE = '사슬에 묶인 형벌 갤리선 (최종)'
OAR, CORSIA, MAIN, HOLD = G.OAR, G.CORSIA, G.MAIN, G.HOLD
SOUL_F = S('soul_lantern', hanging='false', waterlogged='false')
SOUL = S('soul_lantern', hanging='true', waterlogged='false')
CHY = S('iron_chain', axis='y')

# station kinds; no kind more than twice in a row on either side
CODE = {'manned': 'M', 'empty': 'E', 'broken': 'X', 'whip': 'W', 'barrel': 'B'}
KINDS = ['manned', 'empty', 'manned', 'broken', 'whip', 'manned', 'barrel', 'empty', 'broken']


def _shelf(facing):
    return S('crimson_shelf', facing=facing, powered='false', side_chain='unconnected', waterlogged='false')


def build():
    B = G.build()
    orig = B.bounds()
    B.source_cid = B.cid
    K.setup(B, FINAL_ID, TITLE)
    K.drop_vaults(B)
    B.entrance = (0, 2, 24)
    goals = {'main': (-42, 15, 3), 'mid': (-25, -2, 0)}
    K.protect_routes(B, B.entrance, goals)
    # ---------------- rewards
    K.chest(B, (-42, 15, 3), 'east', 'main_penal_galley', 'main', "captain's cabin (old vault spot)")
    K.chest(B, (-42, 15, 5), 'east', 'mid', 'side', "captain's cabin strongbox")
    K.chest(B, (-42, 15, 1), 'east', 'mid', 'side', "captain's cabin strongbox")
    K.chest(B, (-25, -2, 0), 'east', 'mid', 'mid', 'confiscation store')
    K.chest(B, (-27, -2, 1), 'east', 'mid', 'mid', 'confiscation store')
    # ---------------- interior
    stations = _oar_deck(B)
    _corsia(B)
    _hold(B)
    _stern(B)
    # ---------------- rooms
    K.room(B, 'oar deck', '노 갑판', 'core', (G.X_AFT + 1, -8, G.X_FORE - 1, 8), OAR)
    K.room(B, 'hold cells', '선창 감방', 'room', (-19, -8, 20, 8), HOLD)
    K.room(B, 'confiscation store', '압수품 창고', 'reward', (-28, -8, -21, 8), HOLD)
    K.room(B, 'chart room', '해도실', 'room', (-42, -7, -30, 7), G.S2)
    K.room(B, "captain's cabin", '선장실', 'reward', (-42, -7, -30, 7), G.S3)
    K.room(B, 'punishment room', '형구실', 'room', (31, -8, 44, 8), MAIN)
    B.notes.append('oar-deck stations (south/north): ' + ' '.join(CODE[k] for k in stations[1]) + ' / '
                   + ' '.join(CODE[k] for k in stations[-1]))
    B.station_runs = max(_longest(stations[1]), _longest(stations[-1]))
    # ---------------- guards
    K.guard_first(B, 'moreminecrafts:crimson_pyre_executioner', 'punishment room',
                  [(35, 10, 0), (34, 10, 1), (35, 10, -2), (33, 10, 0), (36, 10, 2)], 'punishment room, by the racks')
    K.guard_first(B, 'moreminecrafts:piglin_bastion_executioner', 'oar deck',
                  [(8, 6, 0), (6, 6, 0), (12, 6, 0), (-4, 6, 0)], 'patrol on the corsia')
    _rowers(B, stations)
    # ---------------- views
    K.rename_views(B, 'fg')
    B.views = [v for v in B.views if v['name'] != 'fg-09-interior-reward']
    B.view('fg-09-interior-reward', 'interior', (-31, G.S3 + 2, -3), (-41, G.S3 + 1, 3), "Captain's cabin: strongboxes, desk, rug, dining table, shelf wall, lamps")
    B.view('fg-10-interior-stations', 'interior', (-6, 6, 0), (6, 5, 6), 'Corsia patrol walk: mixed rowing stations, spare-oar rail')
    B.view('fg-11-interior-store', 'interior', (-20, -1, 0), (-26, -2, 0), 'Confiscation store: ledger desk, tagged shelves, chests')
    B.mark('reward_main', [-42, 15, 3])
    B.mark('reward_mid', [-25, -2, 0])
    return B, orig


def _longest(seq):
    best = run = 0
    prev = None
    for k in seq:
        run = run + 1 if k == prev else 1
        prev = k
        best = max(best, run)
    return best


def _oar_deck(B):
    stations = {1: [], -1: []}
    xs = list(range(G.X_AFT + 3, G.X_FORE - 2, 3))
    for side in (-1, 1):
        for i, x in enumerate(xs):
            kind = KINDS[(i + (0 if side > 0 else 4)) % len(KINDS)]
            stations[side].append(kind)
            _station(B, x, side, kind)
    # spare-oar rail under the main deck: a long stem on chain hangers, both sides
    for side in (-1, 1):
        z = side * 7
        for x in range(-24, 25):
            if x % 12 in (0, 1, 2, 3, 4, 5, 6):
                if B.get(x, MAIN - 2, z) == AIR and B.get(x, MAIN - 1, z) == AIR and (x, MAIN - 2, z) not in B.protect:
                    B.set(x, MAIN - 2, z, S('stripped_warped_stem', axis='x'))
                    if x % 12 in (0, 6):
                        B.set(x, MAIN - 1, z, CHY)
    return stations


def _station(B, x, side, kind):
    sz = side
    if kind == 'manned':
        return                                     # the generator's bench, loom, thole and shackle stay as they are
    if kind == 'empty':
        B.set(x - 1, OAR + 2, sz * 4, AIR)          # shackle chain unhooked
        K.put(B, x - 1, OAR + 1, sz * 3, S('iron_chain', axis='x'))
        return
    if kind == 'broken':
        for zz in range(5, 9):                      # loom snapped at the bench; stump on the floor, port boarded
            B.set(x, OAR + 3, sz * zz, AIR)
        B.set(x, OAR + 2, sz * 8, S('warped_planks'))
        K.put(B, x + 1, OAR + 1, sz * 6, S('stripped_warped_stem', axis='z'))
        K.put(B, x + 1, OAR + 1, sz * 7, S('warped_trapdoor', facing='north', half='bottom', open='false',
                                            powered='false', waterlogged='false'))
        return
    if kind == 'whip':
        # overseer's whip post between the benches: post, hooks, a coiled lash
        for y in (OAR + 1, OAR + 2):
            K.put(B, x + 2, y, sz * 2, S('warped_fence'))
        K.put(B, x + 2, OAR + 3, sz * 2, S('tripwire_hook', attached='false', facing='north' if side > 0 else 'south',
                                         powered='false'))
        K.put(B, x + 2, OAR + 1, sz * 3, S('iron_chain', axis='z'))
        return
    if kind == 'barrel':
        # lava-water barrel and ladle (cauldron) for the rowers, a cup shelf on the hull
        K.put(B, x + 2, OAR + 1, sz * 3, S('barrel', facing='up', open='true'))
        K.put(B, x + 2, OAR + 1, sz * 4, S('cauldron'))
        K.put(B, x + 2, OAR + 3, sz * 6, _shelf('north' if side > 0 else 'south'))


def _corsia(B):
    # patrol rail along both edges of the corsia (gaps at every station for the overseer to step down)
    for x in range(G.X_AFT + 5, G.X_FORE - 1):
        for side in (-1, 1):
            if (x - G.X_AFT) % 3 == 1:
                continue
            if B.get(x, CORSIA, side * 2) in (None, AIR):
                continue
            if (x, CORSIA + 1, side * 2) in B.protect:
                continue
            if x % 6 == 0:
                K.put(B, x, CORSIA + 1, side * 2, S('warped_fence'))
                K.put(B, x, CORSIA + 2, side * 2, SOUL_F)
    # muster bell and whip rack at the drum platform; overseer's tally post
    K.put(B, G.X_AFT + 4, CORSIA + 1, 2, S('warped_fence'))
    K.put(B, G.X_AFT + 4, CORSIA + 2, 2, S('tripwire_hook', attached='false', facing='east', powered='false'))
    K.put(B, G.X_AFT + 1, CORSIA + 1, 4, _shelf('east'))
    K.put(B, G.X_AFT + 1, CORSIA + 2, 3, S('candle', candles='3', lit='true', waterlogged='false'))


def _hold(B):
    # one cell, one life: belongings differ from cell to cell
    goods = [
        [S('decorated_pot', facing='north', cracked='true', waterlogged='false'), S('candle', candles='1', lit='false', waterlogged='false')],
        [S('brown_carpet'), S('flower_pot')],
        [S('bone_block', axis='y'), S('white_candle', candles='2', lit='false', waterlogged='false')],
        [S('cauldron'), S('brown_carpet')],
        [S('red_wool'), S('decorated_pot', facing='south', cracked='false', waterlogged='false')],
    ]
    i = 0
    for side in (-1, 1):
        for x in range(-17, 20, 4):
            kit = goods[i % len(goods)]
            i += 1
            spots = [(x + 1, side * 7), (x + 2, side * 4), (x, side * 7), (x + 1, side * 3)]
            k = 0
            for (cx, cz) in spots:
                if k >= len(kit):
                    break
                if G.inside(cx, HOLD + 1, cz, 1.0) and K.put(B, cx, HOLD + 1, cz, kit[k]):
                    k += 1
            # shackle hook by the door
            K.put(B, x - 1, HOLD + 2, side * 3, S('tripwire_hook', attached='false', facing='north' if side > 0 else 'south', powered='false'))
    # confiscation store: ledger desk with the tally, tagged shelves, sorted crates
    K.put(B, -22, HOLD + 1, 2, S('cartography_table'))
    K.put(B, -22, HOLD + 1, 3, S('warped_slab', type='top', waterlogged='false'))
    for (x, z, f) in ((-27, -6, 'south'), (-26, -6, 'south'), (-27, 6, 'north'), (-26, 6, 'north')):
        K.put(B, x, HOLD + 2, z, _shelf(f))
    for (x, z) in ((-28, -3), (-28, 3), (-24, -6)):
        K.put(B, x, HOLD + 1, z, S('barrel', facing='up', open='false'))
    K.put(B, -28, HOLD + 2, -3, S('barrel', facing='up', open='false'))
    K.put(B, -24, HOLD + 3, -1, SOUL)
    # tagged goods on the shelf rows: pots, candles and seized blades on the barrels and bookshelves
    for x in range(-27, -21):
        for z in (-4, 4):
            k = (x + z) % 4
            st = (S('decorated_pot', cracked='false', facing='south' if z < 0 else 'north', waterlogged='false'),
                  S('candle', candles='2', lit='true', waterlogged='false'), S('brown_wool'), None)[k]
            if st is not None and ('barrel' in B.get(x, HOLD + 1, z) or k != 1):
                K.put(B, x, HOLD + 2, z, st)
    for (x, z) in ((-27, -5), (-25, -5), (-23, -5), (-27, 5), (-25, 5), (-23, 5)):
        K.put(B, x, HOLD + 1, z, (S('brown_wool'), S('iron_chain', axis='x'), S('crimson_planks'))[(x // 2) % 3])
    K.put(B, -26, HOLD + 3, 2, SOUL)


def _stern(B):
    S2, S3 = G.S2, G.S3
    # chart room: chart table, lodestone (compass rose), sounding chain, rolled charts on shelves
    K.put(B, -38, S2 + 1, 3, S('cartography_table'))
    K.put(B, -36, S2 + 1, 4, S('lodestone'))
    K.put(B, -36, S2 + 2, 4, S('candle', candles='2', lit='true', waterlogged='false'))
    for y in range(S2 + 1, S2 + 4):
        K.put(B, -33, y, 5, CHY)
    K.put(B, -33, S2 + 1, 6, S('iron_block'))
    K.put(B, -40, S2 + 3, 6, _shelf('north'))
    K.put(B, -39, S2 + 3, 6, _shelf('north'))
    K.put(B, -34, S2 + 3, 1, SOUL)
    # captain's cabin: desk, sea chest corner, compass bench, hanging lantern
    K.put(B, -38, S3 + 1, 5, S('warped_slab', type='top', waterlogged='false'))
    K.put(B, -38, S3 + 1, 6, S('lodestone'))
    K.put(B, -40, S3 + 1, -4, S('red_wool'))
    K.put(B, -41, S3 + 1, -4, S('red_wool'))
    K.put(B, -40, S3 + 3, 6, _shelf('north'))
    K.put(B, -37, S3 + 4, 3, SOUL)
    K.put(B, -41, S3 + 1, 6, S('gold_block'))
    # the captain's quarters, finished: a rug, a dining table with two chairs, a chart table, a shelf wall,
    # a sea chest and gold at the bed foot, a lamp over the desk and the table
    for x in range(-41, -37):
        for z in range(-1, 2):
            K.put(B, x, S3 + 1, z, S('red_carpet'))
    K.put(B, -33, S3 + 1, 4, S('warped_fence'))
    K.put(B, -33, S3 + 2, 4, S('warped_pressure_plate', powered='false'))
    K.put(B, -34, S3 + 1, 4, S('warped_stairs', facing='west', half='bottom', shape='straight', waterlogged='false'))
    K.put(B, -32, S3 + 1, 4, S('warped_stairs', facing='east', half='bottom', shape='straight', waterlogged='false'))
    K.put(B, -38, S3 + 2, 5, S('candle', candles='3', lit='true', waterlogged='false'))
    K.put(B, -31, S3 + 1, 6, S('cartography_table'))
    for x in range(-36, -31):
        K.put(B, x, S3 + 2, 6, _shelf('north'))
    K.put(B, -36, S3 + 1, 6, S('barrel', facing='up', open='false'))
    K.put(B, -39, S3 + 1, -4, S('barrel', facing='west', open='false'))
    K.put(B, -39, S3 + 1, -5, S('raw_gold_block'))
    for (x, z) in ((-33, 4), (-39, 1)):
        top = next((y for y in range(S3 + 4, S3 + 8) if B.get(x, y, z) not in (None, AIR)), None)
        if top is not None and all(K.free(B, x, y, z) for y in range(S3 + 4, top)):
            for y in range(S3 + 5, top):
                B.set(x, y, z, CHY)
            B.set(x, S3 + 4, z, S('lantern', hanging='true', waterlogged='false'))


def _rowers(B, stations):
    """Wither skeletons chained at the oars: on the floor beside a station, 2-3 per side (5 in all)."""
    want = 5
    got = 0
    xs = list(range(G.X_AFT + 3, G.X_FORE - 2, 3))
    for side in (1, -1):
        for i, x in enumerate(xs):
            if got >= want or (side == 1 and got >= 3):
                break
            if i % 3 != 1:
                continue
            cands = [(x + dx, OAR + 1, side * dz) for dx in (2, 1) for dz in (4, 5, 3, 6)]
            g = K.guard_first(B, 'minecraft:wither_skeleton', 'oar deck', cands, 'rower chained at the oar')
            if g['space_clear'] and g['floor_ok']:
                got += 1
            else:
                B.guards.pop()
