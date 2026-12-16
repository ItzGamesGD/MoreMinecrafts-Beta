"""Final E — 흑요석 등대 항구 (st11_beacon_harbor), from cand_e_beacon_harbor.

Route fixes
  * Lighthouse: the spiral stair reaches the keeper's floor (y 40) at its south-west quarter, but the floor opening
    only covered the west side, so the last turn ran under the floor with no head room and the keeper's vault room
    was cut off. The opening now runs from 45 to 200 degrees and is railed; the gold display moved off it.
  * Customs warehouse: its only doors faced the lava basin (for boats), so nobody on foot could get in. Each end
    wall gets a 3-wide side door to the ring quay (x +-14, z -38..-36); the outline and size are unchanged.
Interior (a harbor's day: moor -> unload -> inspect and tax -> store -> keep the light burning)
  * Core room: the customs warehouse is the unloading and inspection floor: mooring chain coils, a crane winch and
    hoist under the roof beams, a hull-repair stand with tools, an inspection desk and scales by the strongroom cage,
    sorted shelves. The middle reward is the cage's chest (confiscated cargo).
  * Lantern room: a rotation gear ring turns around the light core on chain hangers, and a soul-fire fuel trough
    feeds it from the gallery side.
Rewards: keeper's room main chest (old vault spot) + 2 side chests; customs cage mid chest.
Guards: magma_wyrm_guard on the gallery, crimson_nether_golem in the warehouse, piglin_bastion_executioners by the
two gate towers.
"""
import math

from st11_lib import AIR, S
import cand_e_beacon_harbor as E
import final_kit as K

FINAL_ID = 'st11_beacon_harbor'
TITLE = '흑요석 등대 항구 (최종)'
DECK, TOP, GALLERY = E.DECK, E.TOWER_TOP, E.GALLERY
VF = TOP - 6
CHY = S('iron_chain', axis='y')
WALLB = S('polished_blackstone_wall')


def _shelf(facing):
    return S('crimson_shelf', facing=facing, powered='false', side_chain='unconnected', waterlogged='false')


def build():
    B = E.build()
    orig = B.bounds()
    B.source_cid = B.cid
    K.setup(B, FINAL_ID, TITLE)
    # ---------------- route fixes
    hole = []
    for x in range(-6, 7):
        for z in range(-6, 7):
            ang = math.degrees(math.atan2(z, x))
            d = math.hypot(x, z)
            if 1.2 <= d <= 4.2 and 45 <= ang < 135:
                B.clear(x, VF, z)
            if 1.2 <= d <= 4.2 and B.get(x, VF, z) == AIR:
                hole.append((x, z))
    for (x, z) in hole:                          # the display that stood on the new opening
        for y in (VF + 1, VF + 2):
            if B.get(x, y, z) not in (None, AIR) and 'stairs' not in B.get(x, y, z):
                B.clear(x, y, z)
    for sx in (-1, 1):
        for z in (-38, -37, -36):
            for y in range(DECK + 1, DECK + 4):
                B.clear(14 * sx, y, z)
        B.set(14 * sx, DECK + 4, -37, S('gilded_blackstone'))
    K.drop_vaults(B)
    B.entrance = (-14, 2, 96)
    goals = {'main': (-1, VF + 1, -4), 'mid': (-10, DECK + 1, -39)}
    K.protect_routes(B, B.entrance, goals)
    K.protect_box(B, -4, DECK + 1, -38, 4, DECK + 3, -36)      # warehouse cross aisle
    K.protect_box(B, -13, DECK + 1, -38, 13, DECK + 3, -38)
    # ---------------- rewards
    K.chest(B, (-1, VF + 1, -4), 'south', 'main_beacon_harbor', 'main', "keeper's room (old vault spot)")
    K.chest(B, (1, VF + 1, -4), 'south', 'mid', 'side', "keeper's room")
    K.chest(B, (3, VF + 1, -2), 'west', 'mid', 'side', "keeper's room")
    K.chest(B, (-10, DECK + 1, -39), 'south', 'mid', 'mid', 'customs cage (confiscated cargo)')
    # ---------------- interior
    _keeper(B, hole)
    _warehouse(B)
    _lantern(B)
    # ---------------- rooms
    K.room(B, 'customs warehouse', '세관 창고', 'core', (-13, -51, 13, -36), DECK)
    K.room(B, "keeper's room", '등대지기 방', 'reward', (-6, -6, 6, 6), VF, lambda x, z: x * x + z * z <= 4.5 ** 2)
    K.room(B, 'lantern room', '등실', 'room', (-5, -5, 5, 5), GALLERY, lambda x, z: B.in_octo(x, z, 4.5))
    # ---------------- guards
    gal = []
    for k in range(0, 360, 15):
        a = math.radians(k)
        for r in (6.6, 7.0, 6.2):
            gal.append((int(round(r * math.cos(a))), GALLERY + 1, int(round(r * math.sin(a)))))
    K.guard_first(B, 'moreminecrafts:magma_wyrm_guard', 'gallery', gal, 'lantern gallery')
    K.guard_first(B, 'moreminecrafts:crimson_nether_golem', 'customs warehouse',
                  [(6, DECK + 1, -44), (5, DECK + 1, -43), (8, DECK + 1, -42), (-2, DECK + 1, -44)], 'unloading floor')
    for ang in (72, 108):
        cands = []
        for dang in (0, -3, 3, -6, 6):
            for r in (37.5, 39.5, 41.0):
                a = math.radians(ang + dang)
                cands.append((int(round(r * math.cos(a))), DECK + 1, int(round(r * math.sin(a)))))
        K.guard_first(B, 'moreminecrafts:piglin_bastion_executioner', 'gate quay', cands, 'by the gate tower')
    # ---------------- views
    K.rename_views(B, 'fe')
    B.view('fe-07-interior-customs', 'interior', (12, DECK + 2, -37), (-6, DECK + 2, -46), 'Customs warehouse: crane hoist, mooring chains, repair stand, inspection desk')
    B.view('fe-08-interior-keeper', 'interior', (2, VF + 2, 2), (-1, VF + 1, -4), "Keeper's room: railed stair opening, chests")
    B.mark('reward_main', [-1, VF + 1, -4])
    B.mark('reward_mid', [-10, DECK + 1, -39])
    return B, orig


def _keeper(B, hole):
    hs = set(hole)
    for (x, z) in hole:
        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            p = (x + dx, z + dz)
            if p not in hs and B.get(p[0], VF, p[1]) not in (None, AIR) and p[0] ** 2 + p[1] ** 2 <= 16:
                K.put(B, p[0], VF + 1, p[1], WALLB)
    K.put(B, -3, VF + 1, -2, S('gold_block'))
    K.put(B, -3, VF + 1, -1, S('raw_gold_block'))


def _warehouse(B):
    x0, x1, z0, z1 = -14, 14, -52, -35
    top = DECK + 12
    # crane machinery under the ridge: a beam along x with a trolley and hoist down to the floor
    for x in range(-11, 12):
        if B.get(x, top, -44) in (None, AIR):
            B.set(x, top, -44, S('stripped_crimson_stem', axis='x'))
    for x in (-11, 11):
        for y in range(DECK + 1, top):
            K.put(B, x, y, -44, S('polished_blackstone_bricks') if y < DECK + 3 else WALLB)
    for y in range(DECK + 5, top):
        K.put(B, 3, y, -44, CHY)
    K.put(B, 3, DECK + 4, -44, S('iron_block'))                # hoist block with a load
    # crane winch on the floor by the east post
    for (x, z, st) in ((10, -45, S('stripped_crimson_stem', axis='z')), (10, -43, S('stripped_crimson_stem', axis='z')),
                       (10, -44, S('iron_block'))):
        K.put(B, x, DECK + 1, z, st)
    K.put(B, 10, DECK + 2, -44, S('lever', face='floor', facing='south', powered='false'))
    # inspection and tax desk by the cage, scales and a ledger
    K.put(B, -6, DECK + 1, -40, S('lectern', facing='west', has_book='false', powered='false'))
    K.put(B, -6, DECK + 1, -42, S('cartography_table'))
    K.put(B, -6, DECK + 1, -41, S('polished_blackstone_slab', type='top', waterlogged='false'))
    K.put(B, -6, DECK + 2, -41, S('heavy_weighted_pressure_plate', power='0'))
    # rest of the floor: mooring chain coils, repair stand, sorted goods, ropes from the beams
    def rope(B, x, fy, z, h):
        if not all(K.free(B, x, y, z) for y in range(fy + 1, fy + 4)):
            return False
        ys = [y for y in range(fy + 3, top) if B.get(x, y, z) in (None, AIR)]
        if len(ys) < 3:
            return False
        for y in ys:
            if (x, y, z) in B.protect:
                return False
        for y in ys:
            B.set(x, y, z, CHY)
        return True
    kit = [K.stack(S('iron_block'), S('iron_chain', axis='x')), K.one(S('grindstone', face='floor', facing='north')), rope,
           K.stack(S('crimson_planks'), _shelf('south')), K.one(S('anvil', facing='east')), K.one(S('smithing_table')),
           K.stack(S('iron_chain', axis='z')), rope, K.one(S('loom', facing='south')),
           K.stack(S('polished_blackstone_bricks'), S('iron_chain', axis='y'), S('lantern', hanging='false', waterlogged='false')),
           K.one(S('decorated_pot', facing='south', cracked='false', waterlogged='false'))]
    r = {'rect': [x0 + 1, z0 + 1, x1 - 1, z1 - 1], 'floor_y': DECK, 'test': None}
    K.fill_tiles(B, r, kit, seed=51, share=0.66)


def _lantern(B):
    L0, L1 = GALLERY + 1, GALLERY + 9
    # rotation gear ring around the core, hung from the lantern roof
    y = L1 - 2
    for x in range(-3, 4):
        for z in range(-3, 4):
            if max(abs(x), abs(z)) == 2:
                B.set(x, y, z, S('iron_block') if (x + z) % 2 == 0 else S('polished_blackstone'))
            elif max(abs(x), abs(z)) == 3 and (x == 0 or z == 0):
                B.set(x, y, z, S('iron_block'))                # cogs
    for (x, z) in ((2, 2), (-2, 2), (2, -2), (-2, -2)):
        for yy in range(y + 1, L1):
            B.set(x, yy, z, CHY)
    # soul-fire fuel trough from the gallery door side (north of the door, along the floor)
    for (x, z) in ((-3, -1), (-3, 0), (-3, 1), (3, -1), (3, 0), (3, 1)):
        if B.get(x, L0, z) in (None, AIR):
            B.set(x, L0, z, S('soul_campfire', lit='true', facing='north', signal_fire='false', waterlogged='false'))
