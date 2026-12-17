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
from st11_lib import AIR, S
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
    K.drop_vaults(B)
    B.entrance = (-41, 4, 74)
    goals = {'main': (0, F, 33), 'mid': (0, F, -24)}
    K.protect_routes(B, B.entrance, goals)
    K.protect_box(B, -3, F, -27, 3, F + 2, -17)                 # door -> crucible apron
    # ---------------- rewards
    K.chest(B, (0, F, 33), 'north', 'main_forgeworks', 'main', 'strongroom / assay room (old vault spot)')
    K.chest(B, (-3, F, 33), 'north', 'mid', 'side', 'assay room')
    K.chest(B, (3, F, 33), 'north', 'mid', 'side', 'assay room')
    K.chest(B, (0, F, -24), 'north', 'mid', 'mid', 'foundry, by the great door')
    # ---------------- interior
    _process_line(B)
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
    B.view('fc-07-interior-line', 'interior', (-17, F + 2, -20), (10, F + 1, -34), 'Foundry process line: intake, hung crucible, channel, moulds, forge')
    B.view('fc-08-interior-assay', 'interior', (0, F + 1, 19), (0, F, 33), 'Assay room: sample table, scales, ingot shelves, the hoard')
    B.mark('reward_main', [0, F, 33])
    B.mark('reward_mid', [0, F, -24])
    return B, orig


def _process_line(B):
    cx, cz = 0, -31
    # ceiling crane rail along the hall over the crucible, a trolley and the crucible chains
    for x in range(-18, 19):
        if B.get(x, TOP - 1, cz) in (None, AIR):
            B.set(x, TOP - 1, cz, CHX)
    B.set(-1, TOP - 1, cz, S('iron_block'))
    B.set(1, TOP - 1, cz, S('iron_block'))
    for (x, z) in ((-3, -34), (3, -34), (-3, -28), (3, -28)):    # crucible hung at its ring corners
        for y in range(F + 1, TOP):
            if B.get(x, y, z) in (None, AIR):
                B.set(x, y, z, CHY)
    # 1 intake: ore heaps and a hopper chute by the west stack
    for (x, z, st) in ((-18, -33, S('raw_iron_block')), (-18, -32, S('raw_gold_block')), (-17, -33, S('raw_iron_block')),
                       (-18, -30, S('blackstone')), (-17, -30, S('raw_gold_block'))):
        K.put(B, x, F, z, st)
    K.put(B, -18, F + 1, -33, S('raw_iron_block'))
    K.put(B, -10, F, -31, S('hopper', enabled='true', facing='east'))
    for y in range(F + 1, F + 4):
        K.put(B, -10, y, -31, CHY)
    K.put(B, -9, F, -31, S('polished_blackstone_slab', type='bottom', waterlogged='false'))
    # 2 floor channel east of the crucible (covered with iron trapdoors), 3 mould racks at its end
    B.set(3, F, cz, AIR)
    B.set(5, F, cz, AIR)
    B.set(5, F + 1, cz, AIR)
    for x in range(3, 11):
        B.set(x, DECK, cz, S('lava'))
        B.set(x, DECK - 1, cz, S('polished_blackstone'))
        if B.get(x, F, cz) in (None, AIR):
            B.set(x, F, cz, S('iron_trapdoor', facing='north', half='bottom', open='false', powered='false', waterlogged='false'))
    for z in (-33, -32, -30, -29):
        K.put(B, 11, F, z, S('polished_blackstone_slab', type='top', waterlogged='false'))
        K.put(B, 11, F + 1, z, S('iron_trapdoor', facing='west', half='bottom', open='false', powered='false', waterlogged='false'))
        K.put(B, 12, F, z, _shelf('west'))
        K.put(B, 12, F + 1, z, _shelf('west'))
    # 4 forge and bellows south of the east stack
    K.put(B, 10, F, -37, S('blast_furnace', facing='south', lit='true'))
    K.put(B, 11, F, -37, S('smoker', facing='south', lit='true'))
    K.put(B, 9, F, -37, S('brown_wool'))
    K.put(B, 9, F + 1, -37, S('crimson_trapdoor', facing='south', half='bottom', open='false', powered='false', waterlogged='false'))
    K.put(B, 10, F, -35, S('anvil', facing='east'))
    K.put(B, 11, F, -35, S('grindstone', face='floor', facing='east'))
    # 5 quench troughs, 6 slag outlet through the east wall
    for z in (-27, -26, -25):
        K.put(B, 16, F, z, S('cauldron'))
    K.put(B, 17, F, -26, S('cauldron'))
    B.set(20, F, -29, S('hopper', enabled='true', facing='east'))
    for (x, z) in ((18, -29), (18, -30), (17, -29)):
        K.put(B, x, F, z, S('magma_block') if (x + z) % 2 else S('basalt', axis='y'))
    # 7 finished goods by the great door
    for x in (8, 9, 10, 12, 13):
        K.put(B, x, F, -19, _shelf('south'))
        K.put(B, x, F + 1, -19, _shelf('south'))
    K.put(B, 15, F, -19, S('iron_block'))
    K.put(B, 15, F + 1, -19, S('anvil', facing='south'))
    # catwalk along the north wall over the anvil line, ladder at the west end
    for x in range(-18, 19):
        if B.get(x, F + 5, -42) in (None, AIR):
            B.set(x, F + 5, -42, S('crimson_slab', type='top', waterlogged='false'))
        if x % 2 == 0 and B.get(x, F + 6, -41) in (None, AIR):
            B.set(x, F + 6, -41, S('nether_brick_fence'))
    for y in range(F, F + 6):
        K.put(B, -19, y, -40, S('ladder', facing='east', waterlogged='false'))
    # the rest of the floor: tool racks, hooks off the crane rail, moulds, coal and flux
    def hook(B, x, fy, z, h):
        if not all(K.free(B, x, y, z) for y in range(fy + 1, fy + 4)):
            return False
        ys = [y for y in range(fy + 4, TOP) if B.get(x, y, z) in (None, AIR)]
        if len(ys) < 4 or any((x, y, z) in B.protect for y in ys):
            return False
        for y in ys:
            B.set(x, y, z, CHY)
        return True
    kit = [K.stack(S('nether_brick_fence'), S('tripwire_hook', attached='false', facing='south', powered='false')),
           K.one(S('smithing_table')), hook, K.stack(S('coal_block')), K.one(S('grindstone', face='floor', facing='north')),
           K.stack(S('polished_blackstone_slab', type='top', waterlogged='false'), S('iron_trapdoor', facing='north', half='bottom', open='false', powered='false', waterlogged='false')),
           hook, K.one(S('stonecutter', facing='north')), K.stack(_shelf('north'))]
    r = {'rect': [-19, -42, 19, -18], 'floor_y': DECK, 'test': None}
    K.fill_tiles(B, r, kit, seed=61, share=0.62)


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
