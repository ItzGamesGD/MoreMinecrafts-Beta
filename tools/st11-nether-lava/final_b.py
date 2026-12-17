"""Final B — 거신의 유골 (st11_ossuary), from cand_b_ossuary.

Routes: unchanged (camp and skull chamber were reachable).
Interior (bone-hunters' day: cut -> dry -> sort and store -> haul)
  * Core room: the ribcage camp is split by low bone-and-fence partitions between the ribs into three working
    zones east of the heart pit (dismantling yard north, drying racks in the middle, sorted stores south) and a
    sleeping and tool corner west of the pit. Chains, hoist hooks and drying racks reach head height, so the gear
    stands on two layers.
  * A bone transport rail runs under the spine across the ribcage, with hoist loads hanging off it and a drop
    chain to the dismantling yard.
  * A guard post stands where the steps reach the skull chamber floor (weapon rack, brazier, bell, stool).
Rewards: skull chamber main chest (old vault spot) + 2 side chests; ribcage camp 2 mid chests.
Guards: basalt_colossus_golem in the camp, ember_blaze_hounds on the spine, wither skeletons at the skull entrance.
"""
import math

from st11_lib import AIR, S
import cand_b_ossuary as C
import final_kit as K

FINAL_ID = 'st11_ossuary'
TITLE = '거신의 유골 (최종)'
CHY = S('iron_chain', axis='y')
FENCE = S('crimson_fence')
BONE = S('bone_block', axis='y')


def _shelf(facing):
    return S('crimson_shelf', facing=facing, powered='false', side_chain='unconnected', waterlogged='false')


def build():
    B = C.build()
    orig = B.bounds()
    B.source_cid = B.cid
    K.setup(B, FINAL_ID, TITLE)
    hx = int(round(C.xs(16)))
    kx = int(round(C.xs(-34)))
    K.drop_vaults(B)
    B.entrance = (0, 1, 95)
    goals = {'main': (kx, 11, -50), 'mid1': (hx + 9, 3, 21), 'mid2': (hx + 9, 3, 11)}
    K.protect_routes(B, B.entrance, goals)
    # keep the camp's cross aisles open (fire -> chests -> stair foot)
    K.protect_box(B, hx + 3, 2, 20, hx + 15, 5, 21)
    K.protect_box(B, hx + 3, 2, 11, hx + 15, 5, 12)
    K.protect_box(B, hx + 9, 2, 8, hx + 10, 5, 23)
    # ---------------- rewards
    K.chest(B, (kx, 11, -50), 'south', 'main_ossuary', 'main', 'skull chamber (old vault spot)')
    K.chest(B, (kx - 3, 11, -49), 'south', 'mid', 'side', 'skull chamber')
    K.chest(B, (kx + 3, 11, -49), 'south', 'mid', 'side', 'skull chamber')
    K.chest(B, (hx + 9, 3, 21), 'west', 'mid', 'mid', 'ribcage camp, stores')
    K.chest(B, (hx + 9, 3, 11), 'west', 'mid', 'mid', 'ribcage camp, dismantling yard')
    # ---------------- interior
    _camp(B, hx)
    _rail(B, hx)
    _guard_post(B, kx)
    _skull_hoard(B, kx)
    # ---------------- rooms
    K.room(B, 'ribcage camp', '갈비뼈 야영지', 'core', (hx - 7, 8, hx + 17, 23), 2)
    K.room(B, 'skull chamber', '두개골 보물방', 'reward', (kx - 8, -58, kx + 8, -38), 10,
           lambda x, z: ((x - kx) / 7.6) ** 2 + ((z + 45) / 8.0) ** 2 <= 1.0)
    # ---------------- guards
    K.guard_first(B, 'moreminecrafts:basalt_colossus_golem', 'ribcage camp',
                  [(hx + 13, 3, 16), (hx + 14, 3, 15), (hx + 12, 3, 17), (hx + 15, 3, 18)], 'camp, by the drying racks')
    for z in (34, 2, -18):
        y = _walk_y(z)
        x = int(round(C.xs(z)))
        K.guard_first(B, 'moreminecrafts:ember_blaze_hound', 'spine walk',
                      [(x, y, z), (x, y + 1, z), (x, y, z + 1), (x, y + 1, z + 1), (x, y, z - 1), (x, y + 1, z - 1)],
                      'on the spine walkway')
    K.guard_first(B, 'minecraft:wither_skeleton', 'skull entrance',
                  [(kx - 1, 18, -35), (kx - 1, 18, -36), (kx + 1, 18, -34)], 'skull foramen')
    K.guard_first(B, 'minecraft:wither_skeleton', 'skull chamber',
                  [(kx + 3, 11, -42), (kx - 3, 11, -42), (kx + 4, 11, -41)], 'guard post at the foot of the steps')
    # ---------------- views
    K.rename_views(B, 'fb')
    B.view('fb-07-interior-yard', 'interior', (hx - 1, 4, 9), (hx + 14, 3, 17), 'Camp: dismantling yard, drying racks and stores between the ribs')
    B.view('fb-08-interior-guardpost', 'interior', (kx + 4, 12, -39), (kx - 1, 11, -51), 'Guard post at the foot of the skull steps, the hoard behind')
    B.mark('reward_main', [kx, 11, -50])
    B.mark('reward_mid', [hx + 9, 3, 16])
    return B, orig


def _walk_y(z):
    h = max(0.0, C.ys(z) + C.rs(z) * 0.85)
    hi = int(math.floor(h))
    return hi + (2 if (h - hi) >= 0.5 else 1)


def _sub(rect, fy=2):
    return {'rect': list(rect), 'floor_y': fy, 'test': None}


def _camp(B, hx):
    # partitions between the ribs: low bone walls with a fence top, gaps kept for the aisles
    for z in (13, 19):
        for x in range(hx + 4, hx + 18):
            if x in (hx + 9, hx + 10):
                continue
            if K.put(B, x, 3, z, BONE if x % 3 else S('crimson_fence')):
                if x % 3 == 0:
                    K.put(B, x, 4, z, S('crimson_fence'))
    # dismantling yard (north): bone saw, grindstones, an anvil, cut bones stacked, hoist hooks overhead
    yard = [K.one(S('stonecutter', facing='south')), K.one(S('grindstone', face='floor', facing='east')),
            K.stack(BONE, BONE), K.one(S('anvil', facing='east')), K.overhead(CHY, 4, 2),
            K.stack(S('bone_block', axis='x'), S('crimson_fence'), S('tripwire_hook', attached='false', facing='south', powered='false')),
            K.one(S('smithing_table'))]
    K.fill_tiles(B, _sub((hx + 4, 8, hx + 17, 12)), yard, seed=11, share=0.9)
    # drying racks (middle): post-and-pole racks with hides and wart hung to dry
    racks = [K.stack(FENCE, FENCE, S('stripped_crimson_stem', axis='x')),
             K.stack(FENCE, S('iron_chain', axis='y'), S('nether_wart_block')),
             K.overhead(S('nether_wart_block'), 4, 1), K.stack(FENCE, FENCE, S('brown_wool')),
             K.overhead(CHY, 4, 2)]
    K.fill_tiles(B, _sub((hx + 4, 14, hx + 17, 18)), racks, seed=12, share=0.9)
    # sorted stores (south): shelves of tagged bones, pots, skulls on display
    stores = [K.stack(_shelf('north'), _shelf('north')), K.one(S('decorated_pot', facing='north', cracked='false', waterlogged='false')),
              K.stack(BONE, S('skeleton_skull', rotation='8')), K.one(S('composter', level='0')),
              K.stack(S('crimson_planks'), _shelf('west'))]
    K.fill_tiles(B, _sub((hx + 4, 20, hx + 17, 23)), stores, seed=13, share=0.9)
    # west corner (sleeping and tools) and the strip around the pit
    west = [K.stack(S('red_wool')), K.one(S('cauldron')), K.one(S('lectern', facing='east', has_book='false', powered='false')),
            K.one(S('brown_wool')), K.stack(FENCE, S('tripwire_hook', attached='false', facing='east', powered='false')),
            K.overhead(CHY, 4, 2), K.one(S('loom', facing='east'))]
    K.fill_tiles(B, _sub((hx - 7, 8, hx + 3, 23)), west, seed=14, share=0.7)


def _rail(B, hx):
    """Bone transport rail under the spine across the ribcage (x = hx + 5, y 18, z 6..25) with hangers up to the
    spine, hoist loads off it and a drop chain to the dismantling yard."""
    x, y = hx + 5, 18
    for z in range(6, 26):
        if B.get(x, y, z) in (None, AIR):
            B.set(x, y, z, S('iron_chain', axis='z'))
    for z in (6, 12, 18, 24):
        yy = y + 1
        while yy < y + 6 and B.get(x, yy, z) in (None, AIR):
            B.set(x, yy, z, CHY)
            yy += 1
    for (z, n) in ((9, 3), (15, 2), (21, 4)):       # loads in transit
        for k in range(1, n + 1):
            if B.get(x, y - k, z) in (None, AIR):
                B.set(x, y - k, z, CHY)
        if B.get(x, y - n - 1, z) in (None, AIR):
            B.set(x, y - n - 1, z, BONE)
    for yy in range(6, y):                          # drop chain to the yard
        if B.get(x, yy, 10) in (None, AIR) and (x, yy, 10) not in B.protect:
            B.set(x, yy, 10, CHY)


def _guard_post(B, kx):
    K.put(B, kx - 4, 11, -42, S('crimson_fence'))
    K.put(B, kx - 4, 12, -42, S('tripwire_hook', attached='false', facing='east', powered='false'))
    K.put(B, kx - 5, 11, -41, S('soul_campfire', lit='true', facing='east', signal_fire='false', waterlogged='false'))
    K.put(B, kx + 4, 11, -41, S('bell', attachment='floor', facing='west', powered='false'))
    K.put(B, kx + 5, 11, -42, S('crimson_slab', type='bottom', waterlogged='false'))
    K.put(B, kx + 5, 11, -40, S('lectern', facing='west', has_book='false', powered='false'))


def _skull_hoard(B, kx):
    """Skull chamber: the hoard heaped round the strongbox, bone pedestals with skulls and candles in a ring,
    soul lamps hung from the vault of the skull."""
    def skull(rot, wither=True):
        return S('wither_skeleton_skull' if wither else 'skeleton_skull', powered='false', rotation=str(rot))
    for (dx, st) in ((-1, S('gold_block')), (1, S('gold_block')), (-2, S('raw_gold_block')), (2, S('raw_gold_block'))):
        if K.put(B, kx + dx, 11, -51, st):
            K.put(B, kx + dx, 12, -51, S('candle', candles=str(3 if abs(dx) == 1 else 2), lit='true', waterlogged='false'))
    for (dx, dz, rot) in ((-6, -49, 4), (6, -49, 12), (-7, -45, 4), (7, -45, 12), (-5, -52, 2), (5, -52, 14)):
        if K.put(B, kx + dx, 11, dz, S('bone_block', axis='y')):
            K.put(B, kx + dx, 12, dz, skull(rot, wither=(dx + dz) % 2 == 0))
    for (dx, dz) in ((-4, -47), (4, -47), (-4, -50), (4, -50)):
        K.put(B, kx + dx, 11, dz, S('candle', candles='4', lit='true', waterlogged='false')) if 'barrel' in B.get(kx + dx, 10, dz) else \
            K.put(B, kx + dx, 11, dz, S('decorated_pot', cracked='true', facing='south', waterlogged='false'))
    K.put(B, kx, 11, -53, skull(0))
    for (dx, dz) in ((-3, -46), (3, -46), (0, -48)):
        top = next((y for y in range(14, 24) if B.get(kx + dx, y, dz) not in (None, AIR)), None)
        if top is not None and all(K.free(B, kx + dx, y, dz) for y in range(14, top)):
            for y in range(15, top):
                B.set(kx + dx, y, dz, CHY)
            B.set(kx + dx, 14, dz, S('soul_lantern', hanging='true', waterlogged='false'))
