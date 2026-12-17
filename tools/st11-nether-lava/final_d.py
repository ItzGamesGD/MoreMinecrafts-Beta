"""Final D — 현무암 기둥 군락 (st11_basalt_hamlet), from cand_d_basalt_hamlet.

Route fixes
  * P1 -> P9 bridge: the dock ramp around P1 had carved the bridge's first planks (x 6..7, z 29..31, y 11) away, so
    the east loop (P9 -> P8 -> P7 herder's cache) was cut off. Crimson bottom slabs put the step back.
  * Eyrie: the internal spiral's last quarter ran under the summit floor (y 50) with no head room. The stair hole in
    the summit floor is widened from -15..95 deg to -70..95 deg and railed.
Interior (herders' day: pen -> fodder -> saddle -> ride out)
  * Core room: the strider stable on the lava-level dock (lava-basin pens with troughs and gates, hitching posts,
    a feed-chain line on a crossbeam frame overhead, saddle shelves under the eaves).
  * One purpose per stilt house: dock master (P1), fodder store (P2), saddlery (P3), bunkhouse (P4), smokehouse (P5),
    fungus nursery (P8), signal post (P9); the herder's cache (P7) is the middle reward.
Rewards: eyrie summit main chest (old vault spot) + 2 side chests; herder's cache 2 mid chests.
Guards: magma_wyrm_guard in the eyrie summit, ember_blaze_hounds on three stacks, striders by the dock.
"""
import math

from st11_lib import AIR, S
import cand_d_basalt_hamlet as D
import final_kit as K

FINAL_ID = 'st11_basalt_hamlet'
TITLE = '현무암 기둥 군락 (최종)'
FENCE = S('crimson_fence')
STEM = S('stripped_crimson_stem', axis='y')


def _gate(facing):
    return S('crimson_fence_gate', facing=facing, in_wall='false', open='false', powered='false')


def _shelf(facing):
    return S('crimson_shelf', facing=facing, powered='false', side_chain='unconnected', waterlogged='false')


def build():
    B = D.build()
    orig = B.bounds()
    B.source_cid = B.cid
    K.setup(B, FINAL_ID, TITLE)
    # ---------------- route fixes
    for x in (6, 7):
        for z in (29, 30, 31):
            B.set(x, 11, z, D.SLAB_B)
    cx, cz, summit = 0, -12, 50
    hole = []
    for x in range(cx - 4, cx + 5):
        for z in range(cz - 4, cz + 5):
            d = math.hypot(x - cx, z - cz)
            ang = math.degrees(math.atan2(z - cz, x - cx))
            if 1.2 <= d <= 3.7 and -70 <= ang < -15:
                B.clear(x, summit, z)
            if B.get(x, summit, z) == AIR and d <= 4.0:
                hole.append((x, z))
    K.drop_vaults(B)
    _stable(B)                      # the dock aisle (x -1..1) is laid out by hand, before the route is protected
    B.entrance = (0, 2, 46)
    goals = {'main': (0, 51, -15), 'mid': (21, 25, -14)}
    K.protect_routes(B, B.entrance, goals)
    # ---------------- rewards
    K.chest(B, (0, 51, -15), 'south', 'main_basalt_hamlet', 'main', 'eyrie hoard (old vault spot)')
    K.chest(B, (-2, 51, -14), 'east', 'mid', 'side', 'eyrie hoard')
    K.chest(B, (-3, 51, -12), 'east', 'mid', 'side', 'eyrie hoard')
    K.chest(B, (21, 25, -14), 'south', 'mid', 'mid', "herder's cache pavilion (P7)")
    K.chest(B, (23, 25, -14), 'south', 'mid', 'mid', "herder's cache pavilion (P7)")
    # ---------------- interior
    _eyrie(B, hole)
    _houses(B)
    # ---------------- rooms
    K.room(B, 'strider stable', '스트라이더 마구간', 'core', (-4, 35, 4, 46), 1,
           note='dock deck, 108 cells: D has no floor of 200 cells (the stacks carry 7x7 pavilions)')
    K.room(B, 'eyrie hoard room', '독수리둥지 보물방', 'reward', (-4, -16, 4, -8), 50,
           lambda x, z: math.hypot(x, z + 12) <= 4.0)
    K.room(B, "herder's cache pavilion", '목동 은닉 정자', 'room', (19, -15, 25, -9), 24)
    B.core_floor_note = ('기둥 위 정자가 7x7이라 200칸 바닥이 없다. 핵심 방은 선착장 마구간(108칸)으로 정했다. '
                         '200칸을 만들려면 새 건물이 필요해 외관이 바뀐다.')
    # ---------------- guards
    K.guard_first(B, 'moreminecrafts:magma_wyrm_guard', 'eyrie hoard room',
                  [(-1, 51, -12), (-1, 51, -13), (-1, 51, -11)], 'eyrie summit, in front of the hoard')
    for pos in ((0, 37, -31), (-22, 28, -14), (22, 19, 12)):
        K.guard_first(B, 'moreminecrafts:ember_blaze_hound', 'stacks', [pos, (pos[0] + 1, pos[1], pos[2]), (pos[0], pos[1], pos[2] + 1),
                                                                       (pos[0] - 1, pos[1], pos[2]), (pos[0], pos[1], pos[2] - 2)],
                      'on a stack top')
    for pos in ((-7, 1, 41), (7, 1, 38), (-6, 1, 46)):
        K.guard(B, 'minecraft:strider', pos, 'dock', 'environment: strider by the stable', on_lava=True)
    # ---------------- views
    K.rename_views(B, 'fd')
    B.view('fd-07-interior-stable', 'interior', (0, 3, 47), (0, 2, 39), 'Strider stable on the dock: pens, troughs, feed line')
    B.view('fd-08-interior-hoard', 'interior', (-2, 52, -9), (0, 51, -15), 'Eyrie hoard room with the railed stair hole')
    B.mark('reward_main', [0, 51, -15])
    B.mark('reward_mid', [21, 25, -14])
    return B, orig


def _eyrie(B, hole):
    hs = set(hole)
    # rail around the stair hole (only where the walking route leaves room)
    for (x, z) in hole:
        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            p = (x + dx, z + dz)
            if p not in hs and B.get(p[0], 50, p[1]) not in (None, AIR):
                K.put(B, p[0], 51, p[1], S('polished_blackstone_wall'))
    # hoard dressing: herders' trophies (saddles on shelves, coiled chains, gold)
    K.put(B, 2, 51, -15, _shelf('south'))
    K.put(B, -3, 51, -10, S('gold_block'))
    K.put(B, -1, 51, -16, S('raw_gold_block'))
    K.put(B, 1, 51, -16, S('raw_gold_block'))
    K.put(B, -3, 52, -10, S('lantern', hanging='false', waterlogged='false'))
    for (x, z) in ((-4, -12), (-3, -14)):
        K.put(B, x, 54, z, S('iron_chain', axis='y'))
        K.put(B, x, 53, z, S('iron_chain', axis='y'))


def _stable(B):
    # pens: two rows of lava-basin stalls off the central aisle (x -1..1 stays open)
    for side in (-1, 1):
        xo, xi = 3 * side, 2 * side          # outer (basin) and inner (trough / gate) columns
        for zp in (39, 42, 45):
            if zp == 45:                      # last bay: a saddle and tack corner instead of a pen
                K.put(B, xo, 2, zp, _shelf('east' if side < 0 else 'west'))
                K.put(B, xi, 2, zp, S('smithing_table') if side < 0 else S('grindstone', face='floor', facing='north'))
                continue
            for z in (zp, zp + 1):
                if (xo, 1, z) not in B.protect:
                    B.set(xo, 1, z, S('lava'))
            K.put(B, xi, 2, zp, S('lava_cauldron'))
            K.put(B, xi, 2, zp + 1, _gate('east' if side < 0 else 'west'))
            # partitions with a hitching post on the aisle side
            for x in (4 * side, 3 * side, 2 * side):
                K.put(B, x, 2, zp - 1, FENCE)
            K.put(B, 2 * side, 3, zp - 1, FENCE)
            K.put(B, 2 * side, 4, zp - 1, S('iron_chain', axis='y'))
    # feed line: post-and-beam frame over the aisle, a chain run carrying fodder bales
    for z in (38, 42, 46):
        for x in (-4, 4):
            for y in range(2, 6):
                if B.get(x, y, z) in (None, AIR) or 'fence' in B.get(x, y, z) or 'lantern' in B.get(x, y, z):
                    B.set(x, y, z, STEM)
        for x in range(-3, 4):
            K.put(B, x, 5, z, S('stripped_crimson_stem', axis='x'))
    for z in range(39, 46):
        if z not in (42,):
            K.put(B, 0, 5, z, S('iron_chain', axis='z'))
    for (x, z) in ((-3, 40), (3, 40), (-3, 43), (3, 43)):
        K.put(B, x, 5, z, S('warped_wart_block'))
        K.put(B, x, 4, z, S('iron_chain', axis='y'))
    # fodder heap and water... lava trough at the dock head, a strider call bell
    K.put(B, -3, 2, 36, S('warped_wart_block'))
    K.put(B, -3, 3, 36, S('warped_wart_block'))
    K.put(B, -2, 2, 36, S('nether_wart_block'))
    K.put(B, 3, 2, 46, S('bell', attachment='floor', facing='north', powered='false'))


def _pav(B, name):
    x, z, top, r, roof = D.COLUMNS[name]
    return x, top + 1, z


def _houses(B):
    # P1 dock master: ledger and a chart of the stacks
    x, y, z = _pav(B, 'P1')
    K.put(B, x - 2, y, z - 2, S('lectern', facing='south', has_book='false', powered='false'))
    K.put(B, x + 2, y, z + 2, S('cartography_table'))
    # P2 fodder store: wart bales and fungus sacks
    x, y, z = _pav(B, 'P2')
    for (dx, dz, h) in ((-2, -2, 2), (-1, -2, 1), (2, 2, 2), (2, 1, 1)):
        for k in range(h):
            K.put(B, x + dx, y + k, z + dz, S('warped_wart_block') if (dx + k) % 2 else S('nether_wart_block'))
    # P3 saddlery: tack shelves, leather work, a whetstone
    x, y, z = _pav(B, 'P3')
    K.put(B, x - 2, y, z - 2, _shelf('south'))
    K.put(B, x - 1, y, z - 2, S('loom', facing='south'))
    K.put(B, x + 2, y, z + 2, S('grindstone', face='floor', facing='west'))
    K.put(B, x + 2, y, z + 1, _shelf('west'))
    # P4 bunkhouse: bedrolls and a footlocker
    x, y, z = _pav(B, 'P4')
    for dz in (-2, -1):
        K.put(B, x - 2, y, z + dz, S('red_wool'))
    for dx in (1, 2):
        K.put(B, x + dx, y, z + 2, S('brown_wool'))
    # P5 smokehouse: smoker and a hanging rack
    x, y, z = _pav(B, 'P5')
    K.put(B, x - 2, y, z - 2, S('smoker', facing='south', lit='true'))
    K.put(B, x - 1, y, z - 2, S('cauldron'))
    K.put(B, x + 2, y, z + 2, S('smoker', facing='west', lit='false'))
    # P8 fungus nursery: nylium beds with fungi
    x, y, z = _pav(B, 'P8')
    for (dx, dz, ny, fg) in ((-2, -2, 'crimson_nylium', 'crimson_fungus'), (-1, -2, 'warped_nylium', 'warped_fungus'),
                             (2, 2, 'crimson_nylium', 'crimson_roots'), (2, 1, 'warped_nylium', 'warped_roots')):
        if K.put(B, x + dx, y, z + dz, S(ny)):
            K.put(B, x + dx, y + 1, z + dz, S(fg))
    # P9 signal post: bell and a target to sight the stacks
    x, y, z = _pav(B, 'P9')
    K.put(B, x - 2, y, z - 2, S('bell', attachment='floor', facing='south', powered='false'))
    K.put(B, x + 2, y, z + 2, S('target', power='0'))
    # P7 herder's cache: decorated pots and a tally lectern next to the chests
    x, y, z = _pav(B, 'P7')
    K.put(B, x - 2, y, z + 2, S('decorated_pot', facing='north', cracked='false', waterlogged='false'))
    K.put(B, x - 2, y, z - 1, S('lectern', facing='east', has_book='false', powered='false'))
