#!/usr/bin/env python3
"""ST-11 Nether lava-sea structures: FINAL builds of the eight adopted designs (owner decision 2026-12-16), with
interiors, fixed walking routes, reward chests (loot tables) and guard mobs placed in the templates.

Each final build starts from the adopted candidate's generator (byte-identical originals stay in st11_candidates/ on
the design branch), then applies, in order: route fixes -> interior pass -> reward chests -> guards.

Worldgen (owner decisions 2026-12-19): `install` cuts every final build into 32x32 column tiles (full height) and writes
them to the MAIN source set, structure/st11/<final_id>/tile_NN.nbt (tile index = xi * tile_columns_z + zi over the
authored x/z frame, like ST-06). The whole-structure templates are no longer written anywhere: `build` keeps the
manifest (gametest source set) and pins each build's bytes by the sha256 recorded there. Since the fire proofing of
2026-12-19 (owner decision on PR #394: flammable blocks within lava's reach become non-flammable look-alikes, kept
functional blocks and reward chests get the lava cells under them filled; decoration next to open air at any height,
where world lava above the sea can stand, gets the look-alike too) a build differs from the design-branch
template at 2bc7e0f8 exactly by the cells listed in its manifest entry `fire_proofing` (install --original checks it).

    python3 -I tools/st11-nether-lava/st11_final.py build [--only st11_basalt_hamlet] [--report blocks.json] [--check]
    python3 -I tools/st11-nether-lava/st11_final.py install [--check] [--original DIR]   # worldgen tiles
    python3 -I tools/st11-nether-lava/st11_final.py loot [--check]     # write/check the chest loot tables
    python3 -I tools/st11-nether-lava/st11_final.py plans --textures DIR [--only ID]

Pass criteria recorded per structure in the manifest (ST11_INTERIOR_PROMPT_2026-12-16 section 5):
  every reward chest reachable on foot from the entrance; at least one core room with non-air share >= 0.036,
  equipment tile coverage >= 0.5 and floor >= 200 cells (or a stated reason); equipment on >= 2 height layers;
  authored bounds identical to the adopted candidate (no exterior growth), height <= 70 above the lava.
"""
import argparse, json, sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

import st11_lib as lib  # noqa: E402
import st11_metrics as metrics  # noqa: E402
import final_kit as K  # noqa: E402
import final_loot  # noqa: E402
import importlib
import re  # noqa: E402

ROOT = HERE.parents[1]
TILE_DIR = ROOT / 'src/main/resources/data/moreminecrafts/structure/st11'
TILE = 32
MANIFEST = ROOT / 'src/gametest/resources/data/moreminecrafts-gametest/st11_final/manifest.json'
RULES = ROOT / 'src/gametest/resources/data/moreminecrafts-gametest/st11_final/test_rules.json'
LOOT_DIR = ROOT / 'src/main/resources/data/moreminecrafts/loot_table/chests/st11'
PLAN_DIR = ROOT / 'docs/design/st11-nether-lava/final/plans'
PREVIEW_DIR = ROOT / 'docs/design/st11-nether-lava/final/previews'
# adoption order of the owner's decision (ST11_VARIANTS_2026-12-16.md)
FINAL_MODULES = ['final_d', 'final_g', 'final_b', 'final_a', 'final_e', 'final_c', 'final_h', 'final_i']
FINALS = [importlib.import_module(m) for m in FINAL_MODULES]
CORE_MIN, COVER_MIN, FLOOR_MIN, HEIGHT_MAX = 0.036, 0.5, 200, 70


def retire_loose_chests(B):
    """Chests left over from the candidate build carry no loot table; every chest in a final build must hold an st11
    table (GameTest), so a leftover becomes a barrel facing the same way (decoration only, empty)."""
    keep = {tuple(c['pos']) for c in B.chests}
    moved = []
    for pos, s in list(B.b.items()):
        if pos in keep or s == lib.AIR or lib.short(s) not in ('chest', 'trapped_chest'):
            continue
        facing = re.search(r'facing=(\w+)', s)
        B.set(*pos, lib.S('barrel', facing=facing.group(1) if facing else 'up', open='false'))
        moved.append(list(pos))
    return moved


# ------------------------------------------------------------------ fire proofing (owner decision 2026-12-19, PR #394)
# A template block lava can set alight (BlockState.ignitedByLava) is "exposed" when a position within 1 block
# horizontally and 0-3 blocks below it can hold world lava: at or under the lava top (y <= 0) and not a template cell, or
# a template lava block (same reach as St11NaturalCheck.fireRisk and lava's random tick). St11FireproofGameTests checks
# the result against the game's own ignitedByLava flags.
FIRE_REDSTONE_WORDS = ('door', 'note_block', 'lamp', 'piston', 'dispenser', 'dropper', 'rail', 'tnt', 'bell', 'repeater',
                       'comparator', 'redstone', 'hopper', 'observer', 'fence_gate', 'target', 'crafter')
# functional blocks (and reward chests, which never move): kept, the lava cells under them are filled instead
FIRE_KEEP = ('chest', 'trapped_chest', 'smithing_table', 'crafting_table', 'loom', 'composter', 'lectern', 'campfire',
             'soul_campfire', 'note_block', 'cartography_table', 'fletching_table', 'beehive', 'jukebox')
FIRE_FILL = 'minecraft:blackstone'


def fire_exposure(cells, pos):
    x, y, z = pos
    out = []
    for dx in (-1, 0, 1):
        for dz in (-1, 0, 1):
            for dy in range(0, 4):
                q = (x + dx, y - dy, z + dz)
                st = cells.get(q)
                if (q[1] <= 0 and st is None) or (st is not None and lib.short(st) == 'lava'):
                    out.append(q)
    return out


def open_exposure(cells, pos):
    """Cells outside the build (no template block, explicit air included as a template block) within lava's reach of
    pos: world lava above the lava sea (falls, pockets) can stand there at any height."""
    x, y, z = pos
    return [(x + dx, y - dy, z + dz) for dx in (-1, 0, 1) for dz in (-1, 0, 1) for dy in range(0, 4)
            if (x + dx, y - dy, z + dz) not in cells]


def fire_replacement(cells, pos, state):
    """The look-alike that lava cannot set alight, or None for a block that is kept (FIRE_KEEP) or not flammable."""
    name, props = lib.parse_state(state)
    n = name.split(':', 1)[1]
    if n.endswith('_wool'):
        return lib.S(n[:-len('_wool')] + '_concrete')                      # same colour, same full block
    if n.endswith('_carpet'):
        x, y, z = pos
        near = [cells.get((x + dx, y + dy, z + dz)) for dx in range(-2, 3) for dy in range(-2, 3) for dz in range(-2, 3)]
        quiet = not any(st and st != lib.AIR and any(w in lib.short(st) for w in FIRE_REDSTONE_WORDS) for st in near)
        below = cells.get((x, y - 1, z))
        if quiet and lib.is_full(below):
            return lib.S('crimson_pressure_plate', powered='false')        # thin, reddish-brown, not flammable
        return lib.AIR
    if n == 'barrel':
        axis = {'up': 'y', 'down': 'y', 'north': 'z', 'south': 'z', 'east': 'x', 'west': 'x'}[props.get('facing', 'up')]
        return lib.S('stripped_crimson_stem', axis=axis)                   # round wooden cask look, crimson wood
    if n in ('chiseled_bookshelf', 'bookshelf'):
        return lib.S('chiseled_nether_bricks')
    if n.endswith('_shelf'):
        return lib.S('crimson_trapdoor', facing=props.get('facing', 'north'), half='top', open='false', powered='false',
                     waterlogged='false')                                  # a thin board where the shelf was
    return None


def fire_candidate(n):
    """Block names the pass looks at: the lava-flammable blocks the eight builds use (checked by St11FireproofGameTests)."""
    return n.endswith(('_wool', '_carpet', 'bookshelf', '_shelf')) or n == 'barrel' or n in FIRE_KEEP


def fireproof(B, orig_bounds):
    """Replace exposed flammable decoration with look-alikes; for kept blocks fill the world-lava cells in reach with
    blackstone (inside the authored bounds only). Returns the record kept in the manifest."""
    (bx0, by0, bz0), (bx1, by1, bz1) = orig_bounds
    replaced, filled, unresolved, kept_open = [], [], [], []
    for pos in sorted(B.b, key=lambda p: (p[1], p[0], p[2])):
        st = B.b[pos]
        if st == lib.AIR or not fire_candidate(lib.short(st)):
            continue
        reach = fire_exposure(B.b, pos) if pos[1] <= 3 else []
        if not reach:
            # open air at any height (owner decision 2026-12-19, PR #394: the placement probe found G's sails and H/E
            # barrels next to world lava above the lava sea): decoration with a look-alike is replaced, kept blocks are
            # listed as kept_open_air (nothing is filled outside the build)
            if open_exposure(B.b, pos):
                new = fire_replacement(B.b, pos, st)
                if new is not None:
                    B.b[pos] = new
                    replaced.append([list(pos), st, new])
                else:
                    kept_open.append([list(pos), st])
            continue
        new = fire_replacement(B.b, pos, st)
        if new is not None:
            B.b[pos] = new
            replaced.append([list(pos), st, new])
            continue
        for q in reach:
            if q in B.b:                      # template lava: cannot be filled without changing the build
                unresolved.append([list(pos), st, list(q), 'template lava'])
            elif bx0 <= q[0] <= bx1 and by0 <= q[1] <= by1 and bz0 <= q[2] <= bz1:
                B.b[q] = FIRE_FILL
                filled.append(list(q))
            else:
                unresolved.append([list(pos), st, list(q), 'outside the authored bounds'])
    left = [[list(p), s] for p, s in sorted(B.b.items())
            if s != lib.AIR and fire_candidate(lib.short(s)) and ((p[1] <= 3 and fire_exposure(B.b, p))
                                                                  or (fire_replacement(B.b, p, s) is not None and open_exposure(B.b, p)))]
    return {'replaced': replaced, 'filled_below': filled, 'unresolved': unresolved, 'exposed_after': left,
            'kept_open_air': kept_open}


def export(B, orig_bounds):
    B.loose_chests = retire_loose_chests(B)
    sealed = B.seal_below_lava('minecraft:blackstone')
    B.connect()
    # after connect: the look-alikes carry no connection state, and neighbours keep the states they were built with
    B.fire_proofing = fireproof(B, orig_bounds)
    (x0, y0, z0), (x1, y1, z1) = B.bounds()
    size = (x1 - x0 + 1, y1 - y0 + 1, z1 - z0 + 1)
    cells = {(x - x0, y - y0, z - z0): s for (x, y, z), s in B.b.items()}
    nbt = {(c['pos'][0] - x0, c['pos'][1] - y0, c['pos'][2] - z0): {'LootTable': (8, c['table'])} for c in B.chests}
    ents = [((g['pos'][0] - x0, g['pos'][1] - y0, g['pos'][2] - z0),
             (g['block_pos'][0] - x0, g['block_pos'][1] - y0, g['block_pos'][2] - z0), g['nbt']) for g in B.guards]
    data = lib.template_bytes(cells, size, block_nbt=nbt, entities=ents)
    B.export_parts = {'cells': cells, 'size': size, 'nbt': nbt, 'ents': ents}
    solid, counts = B.stats()
    tiles_x, tiles_z = -(-size[0] // TILE), -(-size[2] // TILE)
    entry = {
        'id': B.final_id,
        'title': B.final_title,
        'source_candidate': B.source_cid,
        'leftover_chests_to_barrels': B.loose_chests,
        'template': 'moreminecrafts:st11/%s/tile_' % B.final_id,
        'tiles': {'size': TILE, 'columns_x': tiles_x, 'columns_z': tiles_z, 'count': tiles_x * tiles_z,
                  'index': 'xi * columns_z + zi'},
        'size': list(size),
        'origin_in_template': [-x0, -y0, -z0],
        'authored_bounds': [[x0, y0, z0], [x1, y1, z1]],
        'bounds_match_candidate': [[x0, y0, z0], [x1, y1, z1]] == [list(orig_bounds[0]), list(orig_bounds[1])],
        'height_above_lava': y1,
        'footprint_xz': [x1 - x0 + 1, z1 - z0 + 1],
        'solid_blocks': len(solid),
        'dry_pocket_faces_sealed': sealed,
        'fire_proofing': B.fire_proofing,
        'top_blocks': dict(list(counts.items())[:14]),
        'height_grid': height_grid(solid, x0, z0, size),
        'views': B.views,
        'markers': B.markers,
        'sha256': lib.sha256(data),
    }
    return data, entry


def height_grid(solid, x0, z0, size, grid=8):
    nu, nv = -(-size[0] // grid), -(-size[2] // grid)
    g = [[-1] * nu for _ in range(nv)]
    for (x, y, z) in solid:
        u, v = (x - x0) // grid, (z - z0) // grid
        g[v][u] = max(g[v][u], max(y, 0))
    return {'cell': grid, 'origin_xz': [x0, z0], 'rows_z': g}


def checks(B):
    goals = {}
    for c in B.chests:
        goals['%s@%d,%d,%d' % (c['role'], *c['pos'])] = tuple(c['pos'])
    w = metrics.walk_check(B.b, B.entrance, goals)
    walk = {'start_cell': w['start'], 'visited_cells': w['visited'], 'chests': {}}
    for k in sorted(goals):
        walk['chests'][k] = {'reachable': w[k]['reachable'], 'steps': w[k]['steps']}
    rooms = [dict(r, cells=metrics.mask_rect(B.b, *r['rect'], r['floor_y'], r['test'])) for r in B.fin_rooms]
    rm = metrics.room_metrics(B.b, rooms)
    for m, r in zip(rm, B.fin_rooms):
        m['note'] = r['note']
        m['equipment_layers'] = layers(B, r)
    core = [m for m in rm if m['kind'] == 'core']
    core_pass = [m for m in core if m['non_air_ratio'] >= CORE_MIN and m['equipment_tile_coverage'] >= COVER_MIN
                 and m['equipment_layers'] >= 2]
    core_full = [m for m in core_pass if m['floor_cells'] >= FLOOR_MIN]
    res = {
        'walk': walk,
        'rooms': rm,
        'all_chests_reachable': all(v['reachable'] for v in walk['chests'].values()),
        'core_room_pass': bool(core_pass),
        'core_room_floor_ok': bool(core_full),
        'core_room_floor_note': getattr(B, 'core_floor_note', ''),
        'guards_space_clear': all(g['space_clear'] and g['floor_ok'] for g in B.guards),
        'elites': sum(g['elite'] for g in B.guards),
        'elites_expected': ELITES_EXPECTED.get(B.final_id, 1),
    }
    res['pass'] = (res['all_chests_reachable'] and res['core_room_pass'] and res['guards_space_clear']
                   and res['elites'] == res['elites_expected']
                   and (res['core_room_floor_ok'] or bool(res['core_room_floor_note'])))
    return res, w


ELITES_EXPECTED = {'st11_beacon_harbor': 2}   # owner decision: one elite per structure, the harbor two


def layers(B, r):
    """Height layers (1-2 above the floor = low, 3-4 = high) holding equipment in a room."""
    fy = r['floor_y']
    cells = metrics.mask_rect(B.b, *r['rect'], fy, r['test'])
    seen = set()
    for (x, z) in cells:
        for y in range(fy + 1, fy + 5):
            st = B.b.get((x, y, z), lib.AIR)
            if st != lib.AIR and not any(w in lib.short(st) for w in metrics.DECOR_WORDS):
                seen.add('low' if y <= fy + 2 else 'high')
    return len(seen)


def build_one(mod):
    B, orig_bounds = mod.build()
    data, entry = export(B, orig_bounds)
    res, w = checks(B)
    entry['checks'] = res
    entry['chests'] = B.chests
    entry['guards'] = [{k: v for k, v in g.items() if k != 'nbt'} for g in B.guards]
    entry['notes'] = B.notes
    entry['height_ok'] = entry['height_above_lava'] <= HEIGHT_MAX
    entry['checks']['pass'] = entry['checks']['pass'] and entry['bounds_match_candidate'] and entry['height_ok']
    return B, data, entry


def cmd_build(a):
    mods = [m for m in FINALS if not a.only or m.FINAL_ID in a.only.split(',')]
    entries, states, fail = [], set(), False
    loot_names = set(final_loot.tables())
    for mod in mods:
        B, data, entry = build_one(mod)
        states.update(s for s in B.b.values())
        missing = sorted({c['table'] for c in B.chests} - {final_loot.ID + n for n in loot_names})
        if missing:
            print('  missing loot tables:', missing); fail = True
        c = entry['checks']
        cores = [m for m in c['rooms'] if m['kind'] == 'core']
        print('%-24s size %-14s chests %d/%d reachable  guards %d clear=%s  core %s  pass=%s' % (
            B.final_id, entry['size'], sum(v['reachable'] for v in c['walk']['chests'].values()), len(c['walk']['chests']),
            len(B.guards), '%s elites %d' % (c['guards_space_clear'], c['elites']),
            ', '.join('%s %.3f/%.2f/%d/L%d' % (m['name'], m['non_air_ratio'], m['equipment_tile_coverage'], m['floor_cells'],
                                             m['equipment_layers']) for m in cores), c['pass']))
        if not c['pass']:
            fail = True
            for k, v in c['walk']['chests'].items():
                if not v['reachable']:
                    print('    unreachable:', k)
            for g in B.guards:
                if not (g['space_clear'] and g['floor_ok']):
                    print('    guard blocked:', g['entity'], g['block_pos'], g['blocked_cells'], 'floor', g['floor_ok'])
        entries.append(entry)
    if a.report:
        errs = lib.validate_states(states, a.report)
        print('block-state validation:', 'PASS' if not errs else 'FAIL %d' % len(errs))
        for e in errs[:40]:
            print('  ', e)
        fail = fail or bool(errs)
    else:
        print('block-state validation: NOT RUN (no --report)')
    if not a.only:
        man = {'note': 'ST-11 final builds, worldgen registered (owner decisions 2026-12-19): templates are the 32x32 '
                       'column tiles under data/moreminecrafts/structure/st11/<id>/ (st11_final.py install); sha256 is '
                       'the whole build: the design-branch template at 2bc7e0f8 plus the fire proofing of 2026-12-19 '
                       '(owner decision, PR #394; fire_proofing lists every changed cell)',
               'lava_top_world_y': 31, 'data_version': lib.DATA_VERSION,
               'criteria': {'core_non_air_min': CORE_MIN, 'core_tile_coverage_min': COVER_MIN,
                            'core_floor_cells_min': FLOOR_MIN, 'height_above_lava_max': HEIGHT_MAX},
               'candidates': entries}
        text = json.dumps(man, indent=1, ensure_ascii=False, sort_keys=False) + '\n'
        if a.check:
            if not MANIFEST.exists() or MANIFEST.read_text() != text:
                print('  MANIFEST DIFFERS'); fail = True
        else:
            MANIFEST.parent.mkdir(parents=True, exist_ok=True)
            MANIFEST.write_text(text)
    return 1 if fail else 0


# ------------------------------------------------------------------ worldgen tiles (install)
def read_nbt(data):
    """Minimal reader for the gzip NBT templates this tool writes (and vanilla writes): returns plain Python values."""
    import gzip, struct
    raw = gzip.decompress(data)
    pos = [0]

    def take(n):
        b = raw[pos[0]:pos[0] + n]
        pos[0] += n
        return b

    def name():
        (n,) = struct.unpack('>H', take(2))
        return take(n).decode('utf-8')

    def payload(kind):
        if kind == 1: return struct.unpack('>b', take(1))[0]
        if kind == 2: return struct.unpack('>h', take(2))[0]
        if kind == 3: return struct.unpack('>i', take(4))[0]
        if kind == 4: return struct.unpack('>q', take(8))[0]
        if kind == 5: return struct.unpack('>f', take(4))[0]
        if kind == 6: return struct.unpack('>d', take(8))[0]
        if kind == 8: return name()
        if kind == 7:
            (n,) = struct.unpack('>i', take(4)); return list(take(n))
        if kind == 11:
            (n,) = struct.unpack('>i', take(4)); return list(struct.unpack('>%di' % n, take(4 * n)))
        if kind == 12:
            (n,) = struct.unpack('>i', take(4)); return list(struct.unpack('>%dq' % n, take(8 * n)))
        if kind == 9:
            k = take(1)[0]
            (n,) = struct.unpack('>i', take(4))
            return [payload(k) for _ in range(n)]
        if kind == 10:
            out = {}
            while True:
                k = take(1)[0]
                if k == 0:
                    return out
                key = name()   # the name comes before the payload
                out[key] = payload(k)
        raise ValueError('nbt tag %d' % kind)

    assert take(1)[0] == 10
    name()
    return payload(10)


def canonical(tag, shift=(0, 0, 0)):
    """{pos: (state, block nbt)} and sorted entities of a template, positions shifted by `shift` (tile -> structure)."""
    sx, sy, sz = shift
    pal = []
    for p in tag['palette']:
        props = p.get('properties') or p.get('Properties') or {}
        pal.append(lib.state_str(p.get('id') or p.get('Name'), props))
    cells = {}
    for b in tag['blocks']:
        x, y, z = b['pos']
        cells[(x + sx, y + sy, z + sz)] = (pal[b['state']], json.dumps(b.get('nbt'), sort_keys=True))
    ents = sorted((tuple(round(v + d, 6) for v, d in zip(e['pos'], shift)), tuple(v + d for v, d in zip(e['blockPos'], shift)),
                   json.dumps(e['nbt'], sort_keys=True)) for e in tag.get('entities', []))
    return cells, ents, tuple(tag['size'])


def tiles(B):
    """Cut one exported build into 32x32 column tiles (template frame): [(index, (ox, oz), size, bytes)]."""
    parts = B.export_parts
    size = parts['size']
    nx, nz = -(-size[0] // TILE), -(-size[2] // TILE)
    buckets = {}
    for xi in range(nx):
        for zi in range(nz):
            buckets[xi * nz + zi] = {'cells': {}, 'nbt': {}, 'ents': [], 'origin': (xi * TILE, zi * TILE),
                                     'size': (min(TILE, size[0] - xi * TILE), size[1], min(TILE, size[2] - zi * TILE))}

    def bucket(x, z):
        return buckets[(x // TILE) * nz + z // TILE]

    for (x, y, z), st in parts['cells'].items():
        t = bucket(x, z)
        ox, oz = t['origin']
        t['cells'][(x - ox, y, z - oz)] = st
    for (x, y, z), extra in parts['nbt'].items():
        t = bucket(x, z)
        ox, oz = t['origin']
        t['nbt'][(x - ox, y, z - oz)] = extra
    for (p, bp, nbt) in parts['ents']:
        t = bucket(bp[0], bp[2])   # an entity goes to the tile that holds its block position
        ox, oz = t['origin']
        t['ents'].append(((p[0] - ox, p[1], p[2] - oz), (bp[0] - ox, bp[1], bp[2] - oz), nbt))
    out = []
    for i in sorted(buckets):
        t = buckets[i]
        out.append((i, t['origin'], t['size'], lib.template_bytes(t['cells'], t['size'], block_nbt=t['nbt'],
                                                                   entities=t['ents'])))
    return out


def fire_diff(B, entry, o_cells, cells):
    """Differences between the design-branch original and the build that the fire-proofing record does not explain:
    a replaced cell must go from its recorded block to its recorded look-alike (same position, no block entity data),
    a filled cell must be new and blackstone, and every other cell must be identical."""
    ox, oy, oz = entry['origin_in_template']
    allowed = {}
    for pos, old, new in entry['fire_proofing']['replaced']:
        allowed[(pos[0] + ox, pos[1] + oy, pos[2] + oz)] = (old, new)
    for pos in entry['fire_proofing']['filled_below']:
        allowed[(pos[0] + ox, pos[1] + oy, pos[2] + oz)] = (None, FIRE_FILL)
    out = []
    for p in sorted(set(o_cells) | set(cells)):
        before, after = o_cells.get(p), cells.get(p)
        if before == after:
            if p in allowed:
                out.append((p, 'recorded change missing', allowed[p]))
            continue
        want = allowed.get(p)
        if want is None:
            out.append((p, before, after))
            continue
        old, new = want
        ok_before = (before is None) if old is None else (before is not None and before[0] == old)
        ok_after = after is not None and after[0] == new and after[1] == 'null'
        if not (ok_before and ok_after):
            out.append((p, before, after, 'recorded', want))
    return out


def cmd_install(a):
    """Write (or --check) the worldgen tiles of the eight final builds. --check: every tile file is byte-identical to a
    fresh cut, the tiles put back together equal the whole build cell by cell (blocks, explicit air, block entity nbt,
    entities), the whole build's sha256 equals the one pinned in the committed manifest, and with --original DIR the
    whole build equals DIR/<final_id>.nbt (the design-branch template) cell by cell except for the fire-proofing
    changes recorded in the manifest (fire_diff: listed block -> listed look-alike at the same position, listed new
    blackstone cells under kept blocks; entities identical)."""
    fail = False
    pinned = {}
    if MANIFEST.exists():
        pinned = {e['id']: e['sha256'] for e in json.loads(MANIFEST.read_text())['candidates']}
    expected_files = set()
    for mod in FINALS:
        B, data, entry = build_one(mod)
        whole_cells, whole_ents, whole_size = canonical(read_nbt(data))
        out_dir = TILE_DIR / B.final_id
        got_cells, got_ents, n = {}, [], 0
        for i, (ox, oz), size, tile_bytes in tiles(B):
            path = out_dir / ('tile_%02d.nbt' % i)
            expected_files.add(path)
            if a.check:
                if not path.exists() or path.read_bytes() != tile_bytes:
                    print('  TILE DIFFERS:', path.relative_to(ROOT)); fail = True
                    continue
                tile_bytes = path.read_bytes()
            else:
                out_dir.mkdir(parents=True, exist_ok=True)
                path.write_bytes(tile_bytes)
            cells, ents, tsize = canonical(read_nbt(tile_bytes), (ox, 0, oz))
            if tsize != size:
                print('  TILE SIZE', path.name, tsize, size); fail = True
            overlap = set(cells) & set(got_cells)
            if overlap:
                print('  TILES OVERLAP', path.name, len(overlap)); fail = True
            got_cells.update(cells)
            got_ents.extend(ents)
            n += 1
        same = got_cells == whole_cells and sorted(got_ents) == whole_ents
        sha_ok = pinned.get(B.final_id) == lib.sha256(data)
        line = '%-24s tiles %2d  cells %7d  entities %d  tiles==build %s  sha256==manifest %s' % (
            B.final_id, n, len(whole_cells), len(whole_ents), same, sha_ok)
        if a.original:
            orig_path = Path(a.original) / (B.final_id + '.nbt')
            if orig_path.exists():
                o_cells, o_ents, o_size = canonical(read_nbt(orig_path.read_bytes()))
                diff = fire_diff(B, entry, o_cells, whole_cells)
                o_same = not diff and o_ents == whole_ents and o_size == whole_size
                fp = entry['fire_proofing']
                line += '  build==original+fire-proofing %s (replaced %d, filled %d)' % (o_same, len(fp['replaced']), len(fp['filled_below']))
                for d in diff[:20]:
                    print('    unexpected difference', d)
                fail = fail or not o_same
            else:
                line += '  build==original NOT RUN (missing %s)' % orig_path
                fail = True
        print(line)
        fail = fail or not same or not sha_ok
    stray = sorted(p for p in TILE_DIR.rglob('*.nbt') if p not in expected_files) if TILE_DIR.exists() else []
    if stray:
        print('stray tiles:', [str(p.relative_to(ROOT)) for p in stray]); fail = True
    print('install', 'check' if a.check else 'write', 'FAIL' if fail else 'OK')
    return 1 if fail else 0


def cmd_loot(a):
    LOOT_DIR.mkdir(parents=True, exist_ok=True)
    fail = False
    for name, table in final_loot.tables().items():
        p = LOOT_DIR / (name + '.json')
        text = json.dumps(table, indent=2) + '\n'
        if a.check:
            if not p.exists() or p.read_text() != text:
                print('LOOT DIFFERS:', p.name); fail = True
        else:
            p.write_text(text)
    rules = json.dumps({'note': 'written by st11_final.py loot from final_loot.py; read by St11FinalGameTests',
                        'elites_expected': {m.FINAL_ID: ELITES_EXPECTED.get(m.FINAL_ID, 1) for m in FINALS},
                        'elite_ids': sorted(K.ELITES), 'tables': final_loot.expectation_rules()}, indent=2) + '\n'
    if a.check:
        if not RULES.exists() or RULES.read_text() != rules:
            print('LOOT RULES DIFFER:', RULES.name); fail = True
    else:
        RULES.write_text(rules)
    extra = sorted(p.stem for p in LOOT_DIR.glob('*.json')) if LOOT_DIR.exists() else []
    stray = [n for n in extra if n not in final_loot.tables()]
    if stray:
        print('stray loot tables:', stray); fail = True
    print('loot tables:', len(final_loot.tables()), 'FAIL' if fail else 'OK')
    return 1 if fail else 0


def final_plans(B, textures):
    """Floor plans (every room floor, with the checked walking routes to the main and first mid chest), and the iso and
    south elevation previews, for one final build."""
    import st11_plans
    import st11_preview
    res, w = checks(B)
    rooms = [dict(r, cells=metrics.mask_rect(B.b, *r['rect'], r['floor_y'], r['test'])) for r in B.fin_rooms]
    floors = []
    for r in B.fin_rooms:
        if r['floor_y'] not in [f[1] for f in floors]:
            floors.append(('y%d %s' % (r['floor_y'], r['label_ko']), r['floor_y']))
    key = {c['role']: '%s@%d,%d,%d' % (c['role'], *c['pos']) for c in reversed(B.chests)}
    routes = {'reward_main': w[key['main']].get('path')}
    if 'mid' in key:
        routes['reward_mid'] = w[key['mid']].get('path')
    markers = {'entrance': tuple(B.entrance)}
    markers.update({k: tuple(v) for k, v in B.markers.items()})
    info = {'title': B.final_title, 'rooms': rooms, 'floors': floors, 'routes': routes, 'markers': markers,
            'note': '최종(내부 설비 후): 빨강 = 최종 보상까지 걸어서 확인한 경로, 노랑 = 중간 보상 경로'}
    PLAN_DIR.mkdir(parents=True, exist_ok=True)
    PREVIEW_DIR.mkdir(parents=True, exist_ok=True)
    out = [st11_plans.plans(B.b, info, PLAN_DIR / (B.final_id + '-plans.png'), textures)]
    out.append(st11_preview.render(B, PREVIEW_DIR / (B.final_id + '-iso.png'), textures))
    out.append(st11_preview.elevation(B, PREVIEW_DIR / (B.final_id + '-elevation-south.png'), textures))
    return out


def cmd_plans(a):
    for mod in FINALS:
        if a.only and mod.FINAL_ID not in a.only.split(','):
            continue
        B, _ = mod.build()
        for p in final_plans(B, a.textures):
            print(p)
    return 0


def main():
    ap = argparse.ArgumentParser()
    sub = ap.add_subparsers(dest='cmd', required=True)
    b = sub.add_parser('build')
    b.add_argument('--only')
    b.add_argument('--report')
    b.add_argument('--check', action='store_true')
    ins = sub.add_parser('install')
    ins.add_argument('--check', action='store_true')
    ins.add_argument('--original', help='directory holding the design-branch whole templates <final_id>.nbt')
    lo = sub.add_parser('loot')
    lo.add_argument('--check', action='store_true')
    p = sub.add_parser('plans')
    p.add_argument('--textures')
    p.add_argument('--only')
    a = ap.parse_args()
    return {'build': cmd_build, 'install': cmd_install, 'loot': cmd_loot, 'plans': cmd_plans}[a.cmd](a)


if __name__ == '__main__':
    sys.exit(main())
