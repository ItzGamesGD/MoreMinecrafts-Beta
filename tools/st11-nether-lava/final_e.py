"""Final E — 흑요석 등대 항구 (st11_beacon_harbor), from cand_e_beacon_harbor.

Route fixes
  * Lighthouse: the spiral stair reaches the keeper's floor (y 40) at its south-west quarter, but the floor opening
    only covered the west side, so the last turn ran under the floor with no head room and the keeper's vault room
    was cut off. The opening now runs from 45 to 200 degrees and is railed; the gold display moved off it.
  * Customs warehouse: its only doors faced the lava basin (for boats), so nobody on foot could get in. Each end
    wall gets a 3-wide side door to the ring quay (x +-14, z -38..-36); the outline and size are unchanged.
Interior (a harbor's day: moor -> unload -> inspect and tax -> store -> keep the light burning)
  * Core room: the customs warehouse is a bonded store in ordered bays. Four timber pallet racks (crimson posts,
    slab boards, goods on two tiers: barrels, crates, pots, sacks, tagged shelves) run along the long walls and
    either side of the crane aisle; a gantry crane on two runways spans the aisle with a pallet slung from its
    trolley. The front row has the inspection desk (ledger lectern, scales, chart table, clerk's bell) beside the
    strongroom cage, and a weigh and hull-repair station opposite; mooring bollards with chain flank the boat door.
    The middle reward is the cage's chest (confiscated cargo).
  * Keeper's room: a watch desk (logbook lectern between the strongboxes, chart table with candles, tally shelf),
    a spyglass stand by the stair, a rug and soul lamps; the stair opening stays railed and clear.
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
                  [(0, DECK + 1, -49), (0, DECK + 1, -42), (6, DECK + 1, -44), (5, DECK + 1, -43), (8, DECK + 1, -42), (-2, DECK + 1, -44)], 'unloading floor')
    for ang in (72, 108):
        cands = []
        for dang in (0, -3, 3, -6, 6):
            for r in (37.5, 39.5, 41.0):
                a = math.radians(ang + dang)
                cands.append((int(round(r * math.cos(a))), DECK + 1, int(round(r * math.sin(a)))))
        K.guard_first(B, 'moreminecrafts:piglin_bastion_executioner', 'gate quay', cands, 'by the gate tower')
    # ---------------- views
    K.rename_views(B, 'fe')
    B.view('fe-07-interior-customs', 'interior', (5, DECK + 4, -37), (-4, DECK + 2, -50), 'Customs warehouse: ordered pallet racks, gantry crane over the aisle, inspection desk and weigh station')
    B.view('fe-08-interior-keeper', 'interior', (2, VF + 2, 2), (-1, VF + 1, -4), "Keeper's room: watch desk with logbook and chart table, railed stair opening, strongboxes")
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
    # the keeper's watch desk: logbook between the strongboxes, chart table, a spyglass stand by the stair, a rug
    K.put(B, 0, VF + 1, -4, S('lectern', facing='south', has_book='false', powered='false'))
    K.put(B, -2, VF + 1, -3, S('cartography_table'))
    K.put(B, -2, VF + 2, -3, S('candle', candles='2', lit='true', waterlogged='false'))
    K.put(B, 2, VF + 1, -3, S('crimson_shelf', facing='south', powered='false', side_chain='unconnected', waterlogged='false'))
    K.put(B, 2, VF + 1, -1, S('lightning_rod', facing='up', powered='false', waterlogged='false'))
    K.put(B, 2, VF + 2, -1, S('lightning_rod', facing='north', powered='false', waterlogged='false'))
    for (x, z) in ((-1, -2), (0, -2), (1, -2), (0, -1), (1, -1), (-1, -1)):
        K.put(B, x, VF + 1, z, S('red_carpet'))
    for (x, z) in ((2, -2), (-2, -2)):
        if B.get(x, VF + 4, z) not in (None, AIR):
            K.put(B, x, VF + 3, z, S('soul_lantern', hanging='true', waterlogged='false'))


def _warehouse(B):
    """Bonded store in ordered bays: timber pallet racks along the long walls and either side of the crane aisle,
    an inspection desk and weigh station on the front row, a gantry crane over the middle aisle."""
    from st11_lib import h3
    POST = S('stripped_crimson_stem', axis='y')
    BOARD = S('crimson_slab', type='top', waterlogged='false')
    LID = S('crimson_trapdoor', facing='north', half='bottom', open='false', powered='false', waterlogged='false')

    def goods(x, y, z, face):
        r = h3(x, y, z, 7)
        if r < 0.22:
            return None
        if r < 0.42:
            return S('barrel', facing=('up' if r < 0.32 else face), open='false')
        if r < 0.56:
            return S('crimson_planks')
        if r < 0.66:
            return S('decorated_pot', cracked='false', facing=face, waterlogged='false')
        if r < 0.76:
            return S('brown_wool')
        if r < 0.84:
            return _shelf(face)
        if r < 0.92:
            return S('iron_chain', axis='x')
        return S('iron_block')

    racks = [((-13, -12), 'east'), ((-8, -7), None), ((7, 8), None), ((12, 13), 'west')]
    for (xs, face) in racks:
        for x in xs:
            f = face or ('west' if x == min(xs) else 'east')
            for z in range(-51, -42):
                post = z in (-51, -47, -43)
                for y in range(DECK + 1, DECK + 7):
                    if post:
                        K.put(B, x, y, z, POST)
                    elif y in (DECK + 3, DECK + 6):
                        K.put(B, x, y, z, BOARD)
                    else:
                        st = goods(x, y, z, f)
                        if st is None and y == DECK + 1:
                            st = S('crimson_planks')
                        if st is not None:
                            K.put(B, x, y, z, st)
                if not post and h3(x, 0, z, 3) < 0.35:
                    K.put(B, x, DECK + 7, z, LID if h3(x, 1, z, 3) < 0.5 else S('barrel', facing='up', open='false'))
    # lamps on every rack post so the bays read from the aisle
    for (xs, _f) in racks:
        for x in xs:
            for z in (-51, -47):
                K.put(B, x, DECK + 7, z, S('lantern', hanging='false', waterlogged='false'))
    # rack end caps toward the front row: lanterns on the posts, tally boards
    for x in (-13, -12, -8, -7, 7, 8, 12, 13):
        K.put(B, x, DECK + 7, -43, S('lantern', hanging='false', waterlogged='false') if x in (-12, -7, 7, 12) else LID)
    # gantry crane over the middle aisle: two runways, a bridge, a trolley with a slung pallet
    TOPY = DECK + 10
    for x in (-3, 3):
        for z in range(-51, -35):
            if B.get(x, TOPY, z) in (None, AIR):
                B.set(x, TOPY, z, S('stripped_crimson_stem', axis='z'))
    for x in range(-2, 3):
        B.set(x, TOPY, -46, S('stripped_crimson_stem', axis='x'))
    B.set(0, TOPY - 1, -46, S('iron_block'))
    for y in range(DECK + 6, TOPY - 1):
        B.set(-1, y, -46, CHY)
        B.set(1, y, -46, CHY)
    for x in (-1, 0, 1):
        B.set(x, DECK + 5, -46, S('crimson_slab', type='bottom', waterlogged='false'))
        B.set(x, DECK + 4, -46, S('barrel', facing='up', open='false') if x else S('crimson_planks'))
    for z in (-50, -45, -41, -37):
        for y in (TOPY - 1, TOPY - 2):
            B.set(-3, y, z, CHY)
            B.set(3, y, z, CHY)
        B.set(-3, TOPY - 3, z, S('lantern', hanging='true', waterlogged='false'))
        B.set(3, TOPY - 3, z, S('lantern', hanging='true', waterlogged='false'))
    # front row, west: the inspection desk beside the cage (ledger, scales, stamp, a bell to call the clerk)
    desk = [(-7, -41, S('polished_blackstone_slab', type='top', waterlogged='false')), (-6, -41, S('lectern', facing='south', has_book='false', powered='false')),
            (-5, -41, S('polished_blackstone_slab', type='top', waterlogged='false')), (-4, -41, S('cartography_table')),
            (-7, -42, S('crimson_shelf', facing='south', powered='false', side_chain='unconnected', waterlogged='false')),
            (-5, -42, S('crimson_shelf', facing='south', powered='false', side_chain='unconnected', waterlogged='false'))]
    for (x, z, st) in desk:
        K.put(B, x, DECK + 1, z, st)
    K.put(B, -7, DECK + 2, -41, S('heavy_weighted_pressure_plate', power='0'))
    K.put(B, -5, DECK + 2, -41, S('light_weighted_pressure_plate', power='0'))
    K.put(B, -4, DECK + 2, -41, S('candle', candles='3', lit='true', waterlogged='false'))
    K.put(B, -6, DECK + 1, -40, S('bell', attachment='floor', facing='south', powered='false'))
    # front row, east: weigh station and the hull-repair stand
    east = [(5, -41, S('smithing_table')), (6, -41, S('anvil', facing='east')), (8, -41, S('grindstone', face='floor', facing='south')),
            (9, -41, S('stonecutter', facing='south')), (11, -41, S('iron_block')), (12, -41, S('iron_block')),
            (12, -40, S('iron_chain', axis='z')), (11, -40, S('iron_chain', axis='z')), (13, -41, S('barrel', facing='up', open='false'))]
    for (x, z, st) in east:
        K.put(B, x, DECK + 1, z, st)
    K.put(B, 11, DECK + 2, -41, S('iron_chain', axis='x'))
    K.put(B, 12, DECK + 2, -41, S('iron_chain', axis='x'))
    for y in range(DECK + 2, DECK + 6):
        K.put(B, 7, y, -41, CHY)
    K.put(B, 7, DECK + 1, -41, S('heavy_weighted_pressure_plate', power='0'))
    # mooring chain coils and bollards at the boat door
    for (x, z) in ((-6, -39), (6, -39)):
        K.put(B, x, DECK + 1, z, S('polished_blackstone_wall'))
        K.put(B, x, DECK + 2, z, S('iron_chain', axis='y'))
        K.put(B, x, DECK + 3, z, S('lantern', hanging='false', waterlogged='false'))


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
