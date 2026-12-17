"""Final I — 필사 수도원, 적벽돌 팔레트 (st11_scriptorium_abbey), from i_scriptorium_abbey_p2.

Routes: unchanged (relic store and the tower reliquary were reachable). Palette unchanged (red nether brick, crimson).
Interior (how a record is made: fish out -> receive and tag -> copy -> shelve -> lift -> ring the bell)
  * Stack hall: the free-standing stacks no longer repeat the same bookcase block down the hall. Two rows became
    scriptoria desks (lectern, desk, ink pot, candle, record bundles), one row became salvage sorting tables with
    tags and pots, and the remaining stacks alternate height; every gallery gets a ladder on a rail along its shelving.
  * Book lift: each tier has a receiving shelf and a pull handle at the lift, and a lantern so the landing reads.
  * Receiving room and dormitory: tags, scales and a tally on the intake table; bundles, candles and a washstand
    by the cots.
  * Bell rope from the tower bell down through the bell-chamber floor into the reliquary.
  * Tower reliquary: a relic altar under the west windows (pots, a gilded reliquary block with candles, relic
    shelves), a red runner to the strongboxes and a lamp by the bell rope.
Rewards: tower reliquary main chest (old vault spot) + 2 side chests; relic store 2 mid chests.
Guards: basalt_colossus_golem at the tower door on the upper gallery, wither skeletons in the hall and galleries,
ember_blaze_hounds on the galleries.
"""
from st11_lib import AIR, S
import st11_variants as V
import cand_i_scriptorium_abbey as I
import final_kit as K

FINAL_ID = 'st11_scriptorium_abbey'
TITLE = '필사 수도원, 적벽돌 (최종)'
G, M, U, R, BELL = I.G, I.M, I.U, I.R, I.BELL
CHY = S('iron_chain', axis='y')
SLAB_T = S('red_nether_brick_slab', type='top', waterlogged='false')
CANDLE = S('candle', candles='2', lit='true', waterlogged='false')


def _shelf(facing):
    return S('crimson_shelf', facing=facing, powered='false', side_chain='unconnected', waterlogged='false')


def build():
    B = V.I_P2_V.build()
    orig = B.bounds()
    B.source_cid = B.cid
    K.setup(B, FINAL_ID, TITLE)
    K.drop_vaults(B)
    B.entrance = (2, 3, 13)
    goals = {'main': (-24, R + 1, -6), 'mid': (16, G + 1, 2)}
    K.protect_routes(B, B.entrance, goals)
    # ---------------- interior (stacks first: they are rebuilt in place)
    _stacks(B)
    _lift(B)
    _ladders(B)
    _rooms(B)
    _reliquary(B)
    _bell_rope(B)
    # ---------------- rewards
    K.chest(B, (-24, R + 1, -6), 'south', 'main_scriptorium_abbey', 'main', 'tower reliquary (old vault spot)')
    K.chest(B, (-23, R + 1, -6), 'south', 'mid', 'side', 'tower reliquary')
    K.chest(B, (-24, R + 1, -7), 'south', 'mid', 'side', 'tower reliquary')
    K.chest(B, (16, G + 1, 2), 'west', 'mid', 'mid', 'relic store')
    K.chest(B, (16, G + 1, 3), 'west', 'mid', 'mid', 'relic store')
    # ---------------- rooms
    K.room(B, 'stack hall', '대서고', 'core', (I.HX0, I.HZ0, I.HX1, I.HZ1), G)
    K.room(B, 'receiving room', '접수실', 'room', (-3, 0, 7, 5), G)
    K.room(B, 'relic store', '유품 보관실', 'reward', (9, 0, 19, 5), G)
    K.room(B, 'dormitory', '숙사', 'room', (-3, 0, 19, 5), M)
    K.room(B, 'reliquary', '성유물실', 'reward', (-27, -7, -23, -1), R)
    # ---------------- guards
    K.guard_first(B, 'moreminecrafts:basalt_colossus_golem', 'upper gallery',
                  [(-20, U + 1, -5), (-20, U + 1, -6), (-20, U + 1, -8), (-20, U + 1, -10), (-20, U + 1, -12)],
                  "upper gallery, before the abbot's door")
    for cands in ([(-13, G + 1, -12), (-13, G + 1, -11), (-12, G + 1, -12)],
                  [(-13, G + 1, -24), (-13, G + 1, -23), (-12, G + 1, -24)],
                  [(-20, M + 1, -14), (-20, M + 1, -13), (-19, M + 1, -15)],
                  [(-6, M + 1, -12), (-6, M + 1, -11), (-7, M + 1, -13)]):
        K.guard_first(B, 'minecraft:wither_skeleton', 'stack hall', cands, 'scribe at the desks and galleries')
    K.guard_first(B, 'moreminecrafts:ember_blaze_hound', 'galleries', [(-13, M + 1, -31), (-12, M + 1, -31), (-15, M + 1, -31)], 'middle gallery, north arm')
    K.guard_first(B, 'moreminecrafts:ember_blaze_hound', 'galleries', [(-13, U + 1, -31), (-11, U + 1, -31), (-16, U + 1, -31)], 'upper gallery, north arm')
    # ---------------- views
    K.rename_views(B, 'fi')
    B.view('fi-10-interior-desks', 'interior', (-13, G + 2, -3), (-13, G + 1, -24), 'Stack hall aisle: scriptoria desks, sorting tables, stacks, the lift')
    B.view('fi-11-interior-lift', 'interior', (-18, M + 2, -18), (-13, M + 1, -20), 'Book lift landing on the middle gallery: receiving shelf and handle')
    B.mark('reward_main', [-24, R + 1, -6])
    B.mark('reward_mid', [16, G + 1, 2])
    return B, orig


def _clear_stack(B, z):
    for x in list(range(-17, -14)) + list(range(-11, -8)):
        for y in (G + 1, G + 2, G + 3, G + 4):
            if (x, y, z) not in B.protect:
                B.set(x, y, z, AIR)


def _stacks(B):
    for z in (-22, -10):                    # scriptoria desks: lectern, desk with ink and candle, bundles
        _clear_stack(B, z)
        for x0 in (-17, -11):
            K.put(B, x0, G + 1, z, S('lectern', facing='south', has_book='false', powered='false'))
            K.put(B, x0 + 1, G + 1, z, SLAB_T)
            K.put(B, x0 + 1, G + 2, z, S('flower_pot'))
            K.put(B, x0 + 2, G + 1, z, SLAB_T)
            K.put(B, x0 + 2, G + 2, z, CANDLE)
            K.put(B, x0 + 1, G + 1, z + 1, S('crimson_stairs', facing='north', half='bottom', shape='straight', waterlogged='false'))
            K.put(B, x0 + 1, G + 1, z - 1, S('brown_carpet'))
    z = -14                                 # salvage sorting tables: tags on the table edges, pots and bundles
    _clear_stack(B, z)
    for x0 in (-17, -11):
        for dx in range(3):
            K.put(B, x0 + dx, G + 1, z, SLAB_T)
        K.put(B, x0, G + 2, z, S('decorated_pot', facing='south', cracked='false', waterlogged='false'))
        K.put(B, x0 + 1, G + 2, z, S('brown_wool'))
        K.put(B, x0 + 2, G + 2, z, S('heavy_weighted_pressure_plate', power='0'))
        for dx in range(3):
            K.put(B, x0 + dx, G + 1, z + 1, S('tripwire_hook', attached='false', facing='south', powered='false'))
    for z in (-26, -7):                     # the outer stacks drop to two shelves with a shelf of tagged scrolls on top
        for x in list(range(-17, -14)) + list(range(-11, -8)):
            if (x, G + 3, z) not in B.protect and B.get(x, G + 3, z) not in (None, AIR):
                B.set(x, G + 3, z, _shelf('south'))


def _lift(B):
    for lvl in (G + 1, M, U):
        K.put(B, -12, lvl + 1, -21, _shelf('west'))                                # receiving shelf
        K.put(B, -12, lvl + 1, -19, S('lever', face='floor', facing='west', powered='false'))   # pull handle
        K.put(B, -14, lvl + 3, -21, S('lantern', hanging='false', waterlogged='false'))


def _ladders(B):
    for lvl in (M, U):
        for x, face in ((-20, 'east'), (-6, 'west')):
            for z in (-27, -15):
                wall_x = -21 if x == -20 else -5
                if B.get(wall_x, lvl + 1, z) in (None, AIR):
                    continue
                if all(K.free(B, x, y, z) for y in (lvl + 1, lvl + 2, lvl + 3)):
                    for y in (lvl + 1, lvl + 2, lvl + 3):
                        B.set(x, y, z, S('ladder', facing=face, waterlogged='false'))
            for z in range(-29, -3):            # the rail the ladders roll on
                if K.free(B, x, lvl + 4, z) and B.get(-21 if x == -20 else -5, lvl + 4, z) not in (None, AIR):
                    B.set(x, lvl + 4, z, S('iron_chain', axis='z'))


def _rooms(B):
    # receiving room: tags, scales and a tally on the intake table
    K.put(B, 0, G + 2, 1, S('heavy_weighted_pressure_plate', power='0'))
    K.put(B, 4, G + 2, 1, CANDLE)
    for x in (1, 3):
        K.put(B, x, G + 1, 2, S('tripwire_hook', attached='false', facing='south', powered='false'))
    K.put(B, -2, G + 1, 4, S('brown_wool'))
    K.put(B, -1, G + 1, 4, S('decorated_pot', facing='north', cracked='true', waterlogged='false'))
    # dormitory: bundles, candles, a washstand by the cots
    for x in (1, 7, 13):
        K.put(B, x, M + 1, 1, S('brown_carpet'))
        K.put(B, x, M + 1, 4, CANDLE)
    K.put(B, 18, M + 1, 1, S('cauldron'))
    K.put(B, 17, M + 1, 1, S('crimson_slab', type='top', waterlogged='false'))
    K.put(B, 10, M + 1, 4, S('brown_wool'))
    K.put(B, 4, M + 1, 1, S('red_wool'))


def _bell_rope(B):
    x, z = -24, -3
    for y in range(R + 3, BELL + 4):
        cur = B.get(x, y, z)
        if (x, y, z) in B.protect:
            break
        if cur in (None, AIR) or y == R + 5:
            B.set(x, y, z, CHY)


def _reliquary(B):
    """Tower reliquary: a relic altar under the west windows (pots, a gilded reliquary with candles, relic
    shelves), a red runner to the strongboxes, a lamp by the bell rope."""
    for (z, st) in ((-6, S('decorated_pot', cracked='false', facing='east', waterlogged='false')), (-5, S('gold_block')),
                    (-4, S('decorated_pot', cracked='false', facing='east', waterlogged='false'))):
        K.put(B, -27, R + 1, z, st)
    K.put(B, -27, R + 2, -5, S('candle', candles='4', lit='true', waterlogged='false'))
    for z in (-6, -4):
        K.put(B, -27, R + 3, z, S('crimson_shelf', facing='east', powered='false', side_chain='unconnected', waterlogged='false'))
    K.put(B, -27, R + 1, -7, S('gilded_blackstone'))
    K.put(B, -27, R + 2, -7, S('candle', candles='2', lit='true', waterlogged='false'))
    for z in range(-5, -1):
        K.put(B, -26, R + 1, z, S('red_carpet'))
    K.put(B, -25, R + 1, -1, S('lantern', hanging='false', waterlogged='false'))
    K.put(B, -27, R + 1, -1, S('raw_gold_block'))
