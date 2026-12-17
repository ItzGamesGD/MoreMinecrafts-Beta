"""ST-11 owner-requested variants after round 2 (2026-12-16). Design review only, like every other candidate here.

1. c_forgeworks_level — candidate C with its southern district standing level on its own piers instead of broken at
   the hinge and slid 15 degrees into the lava. Asked by the owner to see the forgeworks "exactly as laid out", without
   the sinking. Same generator (cand_c_forgeworks.build(tilt=False)); the original C template is unchanged.
2. Palette variants of H (barter exchange) and I (scriptorium abbey). The owner passed both silhouettes and failed
   their colours, so the block layout is kept cell for cell and only block ids are swapped (block properties such as
   facing, half, axis and wall connections carry over). Two palettes each:
     h_barter_exchange_p1  흑암·금       dark polished-blackstone body, red nether brick trim, gold dome kept
     h_barter_exchange_p2  적벽돌·흑암   red nether brick body, polished-blackstone trim, gold dome kept
     i_scriptorium_abbey_p1 흑암·뒤틀린 목재  polished-blackstone body, warped wood roofs and frames, soul lanterns
     i_scriptorium_abbey_p2 적벽돌·진홍 목재  red nether brick body, nether brick trim, crimson wood
   The plinth (blackstone, basalt, magma), equipment, rewards and fittings are untouched.

Variants carry no section cut (their sections are those of the originals) and their views are renamed with their own
prefix (cl-, h1-, h2-, i1-, i2-) so capture files never collide with the originals'.
"""
from st11_lib import AIR, parse_state, state_str
import cand_c_forgeworks
import cand_h_barter_exchange
import cand_i_scriptorium_abbey

H_P1 = {
    'mud_bricks': 'polished_blackstone_bricks',
    'packed_mud': 'cracked_polished_blackstone_bricks',
    'resin_bricks': 'red_nether_bricks',
    'chiseled_resin_bricks': 'gilded_blackstone',
    'resin_block': 'gold_block',
    'resin_brick_stairs': 'red_nether_brick_stairs',
    'resin_brick_slab': 'red_nether_brick_slab',
    'resin_brick_wall': 'red_nether_brick_wall',
}
H_P2 = {
    'mud_bricks': 'red_nether_bricks',
    'packed_mud': 'nether_bricks',
    'resin_bricks': 'polished_blackstone_bricks',
    'chiseled_resin_bricks': 'chiseled_polished_blackstone',
    'resin_block': 'gold_block',
    'resin_brick_stairs': 'polished_blackstone_brick_stairs',
    'resin_brick_slab': 'polished_blackstone_brick_slab',
    'resin_brick_wall': 'polished_blackstone_brick_wall',
}
_WARPED = {
    'dark_oak_planks': 'warped_planks',
    'dark_oak_stairs': 'warped_stairs',
    'dark_oak_slab': 'warped_slab',
    'dark_oak_log': 'warped_stem',
    'dark_oak_fence': 'warped_fence',
    'dark_oak_trapdoor': 'warped_trapdoor',
}
I_P1 = dict(_WARPED, **{
    'tuff_bricks': 'polished_blackstone_bricks',
    'polished_tuff': 'polished_blackstone',
    'tuff': 'blackstone',
    'chiseled_tuff_bricks': 'chiseled_polished_blackstone',
    'tuff_brick_stairs': 'polished_blackstone_brick_stairs',
    'tuff_brick_slab': 'polished_blackstone_brick_slab',
    'tuff_brick_wall': 'polished_blackstone_brick_wall',
})
I_P2 = {
    'tuff_bricks': 'red_nether_bricks',
    'polished_tuff': 'nether_bricks',
    'tuff': 'cracked_nether_bricks',
    'chiseled_tuff_bricks': 'chiseled_nether_bricks',
    'tuff_brick_stairs': 'red_nether_brick_stairs',
    'tuff_brick_slab': 'red_nether_brick_slab',
    'tuff_brick_wall': 'red_nether_brick_wall',
    'dark_oak_planks': 'crimson_planks',
    'dark_oak_stairs': 'crimson_stairs',
    'dark_oak_slab': 'crimson_slab',
    'dark_oak_log': 'crimson_stem',
    'dark_oak_fence': 'crimson_fence',
    'dark_oak_trapdoor': 'crimson_trapdoor',
}


def recolor(B, mapping):
    out = {}
    for p, st in B.b.items():
        if st == AIR:
            out[p] = st
            continue
        name, props = parse_state(st)
        ns, n = name.split(':', 1)
        out[p] = state_str(ns + ':' + mapping[n], props) if n in mapping else st
    B.b = out
    return B


def _rename(B, cid, title, prefix):
    B.base_cid, B.cid, B.title = B.cid, cid, title
    for v in B.views:
        v['name'] = prefix + v['name'][v['name'].index('-'):]
    B.section = None
    return B


def _palette(module, cid, title, prefix, mapping, legend):
    def build(stage=5):
        B = recolor(module.build(stage), mapping)
        B.palette_note = legend
        return _rename(B, cid, title, prefix)
    return build


def build_c_level():
    B = cand_c_forgeworks.build(tilt=False)
    _rename(B, 'c_forgeworks_level', '가라앉지 않은 대장간 도시 (The Forgeworks, level)', 'cl')
    for v in B.views:
        if v['name'] == 'cl-04-route-tilt':
            v.update(name='cl-04-route-street', look=[0, 4, 24],
                     note='At the hinge, looking down the level street to the strongroom')
        elif v['name'] == 'cl-06-interior-strongroom':
            v.update(eye=[0, 5, 21], look=[0, 4, 31], note='Inside the strongroom, now standing on the deck')
        elif v['name'] == 'cl-02-far-aerial':
            v['note'] = 'Elevated view of both halves standing level (~75 blocks)'
        elif v['name'] == 'cl-01-far-approach':
            v['note'] = 'Approach from the south-east near the fog limit: smoke stacks, crane and the level south district'
    B.mark('reward_main', 'strongroom vault (south end, on the deck)')
    return B


class _Variant:
    """Module-like handle so st11_candidates can treat each variant as one more candidate module."""
    def __init__(self, fn, round_):
        self.build, self.round = fn, round_


C_LEVEL = _Variant(lambda stage=5: build_c_level(), 1)
H_P1_V = _Variant(_palette(cand_h_barter_exchange, 'h_barter_exchange_p1', '피글린 물물교환 계량소 — 팔레트 1 흑암·금',
                           'h1', H_P1, '흑암·금'), 2)
H_P2_V = _Variant(_palette(cand_h_barter_exchange, 'h_barter_exchange_p2', '피글린 물물교환 계량소 — 팔레트 2 적벽돌·흑암',
                           'h2', H_P2, '적벽돌·흑암'), 2)
I_P1_V = _Variant(_palette(cand_i_scriptorium_abbey, 'i_scriptorium_abbey_p1', '필사 수도원 — 팔레트 1 흑암·뒤틀린 목재',
                           'i1', I_P1, '흑암·뒤틀린 목재'), 2)
I_P2_V = _Variant(_palette(cand_i_scriptorium_abbey, 'i_scriptorium_abbey_p2', '필사 수도원 — 팔레트 2 적벽돌·진홍 목재',
                           'i2', I_P2, '적벽돌·진홍 목재'), 2)
VARIANTS = [C_LEVEL, H_P1_V, H_P2_V, I_P1_V, I_P2_V]
