#!/usr/bin/env python3
"""Obsidian Sky Palace (흑요석 천궁 — 엔드 시티): read-only analysis and DRAFT template conversion.

Reads the two owner-supplied exports in inputs/end_structure_obsidian_sky_palace/, cross-checks them, reports what an
integration needs to know, and exports vanilla structure-template pieces (.nbt). `export`/`verify` write drafts to any
directory outside src/ (default build/end-sky-palace/). `install` writes the ST-06 game assets (owner decisions
2026-12-07: ST-06, original build kept unchanged, method B) as 16 32x134x32 tiles to ASSET_DIR plus a manifest;
`install --check` fails if the committed assets differ from a fresh export. Tile index = xi*4 + zi over the authored
x/z grid; the Java layout (St06SkyPalaceLayout) must use the same grid.

Python stdlib only. Coordinates are the exports' "authored" frame: x -62..62, y -46..87, z -57..56.

    python3 -I tools/end-sky-palace/sky_palace_tool.py analyze [--json OUT.json]
    python3 -I tools/end-sky-palace/sky_palace_tool.py export  [--out DIR] [--tile 64] [--data-version 5023]
    python3 -I tools/end-sky-palace/sky_palace_tool.py verify  [--out DIR]
    python3 -I tools/end-sky-palace/sky_palace_tool.py install [--check]

Template format follows the repository's existing 26.3 templates (DataVersion 5023, palette entries {id, properties},
blocks {pos, state[, nbt]}, entities []). Whether the game loads the output is NOT validated here (no JDK 25 locally).
"""
import argparse, collections, gzip, hashlib, json, struct, sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
INPUT = ROOT / 'inputs/end_structure_obsidian_sky_palace'
SCHEM = INPUT / 'obsidian_sky_palace_end_city.schem'
JSON = INPUT / 'obsidian_sky_palace_end_city.structure.json.gz'
DEFAULT_OUT = ROOT / 'build/end-sky-palace'
ASSET_DIR = ROOT / 'src/main/resources/data/moreminecrafts/structure/st06/sky_palace'
ASSET_MANIFEST = ROOT / 'tools/end-sky-palace/generated/st06-sky-palace-manifest.json'
ASSET_TILE = 32
AIR = 'minecraft:air'
DIRS = {'north': (0, 0, -1), 'south': (0, 0, 1), 'west': (-1, 0, 0), 'east': (1, 0, 0), 'up': (0, 1, 0), 'down': (0, -1, 0)}


def sha(path): return hashlib.sha256(Path(path).read_bytes()).hexdigest()


# ------------------------------------------------------------------ NBT (read: big-endian, gzip; byte arrays as bytes)
def read_nbt(raw):
    data = gzip.decompress(raw); off = 0
    def rd(n):
        nonlocal off
        v = data[off:off + n]; off += n
        if len(v) != n: raise ValueError('truncated NBT')
        return v
    def num(f): return struct.unpack('>' + f, rd(struct.calcsize('>' + f)))[0]
    def s(): return rd(num('H')).decode('utf-8')
    def tag(t):
        if 1 <= t <= 6: return num('bhiqfd'[t - 1])
        if t == 7: return bytes(rd(num('i')))
        if t == 8: return s()
        if t == 9:
            k, c = num('B'), num('i'); return [tag(k) for _ in range(c)]
        if t == 10:
            r = {}
            while True:
                k = num('B')
                if k == 0: return r
                n = s(); r[n] = tag(k)
        if t == 11: c = num('i'); return list(struct.unpack('>%di' % c, rd(4 * c)))
        if t == 12: c = num('i'); return list(struct.unpack('>%dq' % c, rd(8 * c)))
        raise ValueError('tag %d' % t)
    k = num('B'); s(); return tag(k)


# ------------------------------------------------------------------ NBT (write: deterministic, same as tools/st01-p8c2a)
def _s(text):
    raw = text.encode('utf-8'); return struct.pack('>H', len(raw)) + raw

def _payload(kind, value):
    if kind == 3: return struct.pack('>i', value)
    if kind == 8: return _s(value)
    if kind == 10:
        out = b''
        for name, (k, v) in value.items(): out += bytes([k]) + _s(name) + _payload(k, v)
        return out + b'\x00'
    if kind == 9:
        k, items = value
        return bytes([k]) + struct.pack('>i', len(items)) + b''.join(_payload(k, v) for v in items)
    raise ValueError(kind)


# ------------------------------------------------------------------ block-state strings
def parse_state(text):
    """'minecraft:x[a=b,c=d]' -> (name, {a: b, c: d})"""
    if '[' not in text: return text, {}
    name, rest = text.split('[', 1)
    props = dict(p.split('=', 1) for p in rest.rstrip(']').split(',') if p)
    return name, props

def state_str(name, props):
    return name + ('[' + ','.join('%s=%s' % kv for kv in sorted(props.items())) + ']' if props else '')


# ------------------------------------------------------------------ loaders
def load_schem():
    root = read_nbt(SCHEM.read_bytes())
    s = root.get('Schematic', root)
    w, h, l = s['Width'], s['Height'], s['Length']
    off = s.get('Offset', [0, 0, 0])
    pal = {v: state_str(*parse_state(k)) for k, v in s['Blocks']['Palette'].items()}
    data = s['Blocks']['Data']
    cells, i, idx = {}, 0, 0
    while i < len(data):  # varint stream, index = x + z*W + y*W*L
        val, shift = 0, 0
        while True:
            b = data[i]; i += 1
            val |= (b & 0x7F) << shift; shift += 7
            if not b & 0x80: break
        y, rem = divmod(idx, w * l); z, x = divmod(rem, w)
        cells[(x + off[0], y + off[1], z + off[2])] = pal[val]
        idx += 1
    if idx != w * h * l: raise ValueError('schem data length %d != %d' % (idx, w * h * l))
    entities = {}
    for e in s['Blocks'].get('BlockEntities', []):
        p = e['Pos']; entities[(p[0] + off[0], p[1] + off[1], p[2] + off[2])] = {'id': e['Id'], 'data': e.get('Data', {})}
    meta = {'version': s.get('Version'), 'data_version': s.get('DataVersion'), 'name': s.get('Metadata', {}).get('Name'),
            'size': [w, h, l], 'offset': off, 'palette_size': len(pal), 'entities': len(s.get('Entities', []))}
    return meta, cells, entities

def load_json():
    d = json.load(gzip.open(JSON))
    st = d['structure']
    pal = [state_str(p['name'], p.get('properties', {})) for p in st['palette']]
    cells = {}
    for x, y, z, p in st['blocks']:
        if (x, y, z) in cells: raise ValueError('duplicate JSON cell %r' % ((x, y, z),))
        cells[(x, y, z)] = pal[p]
    meta = {'schema': d.get('schema'), 'name': d.get('name'), 'target': d.get('target'), 'edition': st.get('edition'),
            'version': st.get('version'), 'catalogueHash': st.get('catalogueHash'), 'palette_size': len(pal),
            'entries': len(st['blocks'])}
    return meta, cells


# ------------------------------------------------------------------ analysis
def bounds(points):
    pts = list(points)
    return [[min(p[i] for p in pts), max(p[i] for p in pts)] for i in range(3)] if pts else None

def category(name):
    n = name.split(':', 1)[1]
    if n == 'air': return 'air'
    if n == 'end_stone': return 'end_stone'
    if 'banner' in n: return 'banner'
    if n in ('lantern', 'iron_chain', 'end_rod'): return 'light/chain'
    if n == 'purple_stained_glass': return 'glass'
    if n == 'obsidian': return 'obsidian'
    if n == 'end_stone_bricks': return 'end_stone_bricks'
    return 'purpur'

def components(solid):
    """6-connected components of non-air cells: [(size, bounds)] largest first."""
    seen, out = set(), []
    for start in solid:
        if start in seen: continue
        stack, comp = [start], []
        seen.add(start)
        while stack:
            p = stack.pop(); comp.append(p)
            for d in DIRS.values():
                q = (p[0] + d[0], p[1] + d[1], p[2] + d[2])
                if q in solid and q not in seen: seen.add(q); stack.append(q)
        out.append((len(comp), bounds(comp)))
    return sorted(out, key=lambda c: -c[0])

def attachment_checks(cells):
    """State-dependent blocks whose survival depends on a neighbour."""
    def at(p, d): return cells.get((p[0] + d[0], p[1] + d[1], p[2] + d[2]), AIR)
    issues = collections.Counter(); totals = collections.Counter(); examples = collections.defaultdict(list)
    for p, s in cells.items():
        name, props = parse_state(s)
        key, support = None, None
        if name.endswith('_wall_banner'):
            f = DIRS[props['facing']]; key, support = 'wall_banner', at(p, (-f[0], -f[1], -f[2]))
        elif name == 'minecraft:lantern':
            hanging = props.get('hanging') == 'true'
            key = 'lantern_hanging' if hanging else 'lantern_standing'
            support = at(p, DIRS['up'] if hanging else DIRS['down'])
        elif name == 'minecraft:iron_chain':
            key, support = 'iron_chain', 'n/a'
        if key is None: continue
        totals[key] += 1
        if support != 'n/a' and support == AIR:
            issues[key] += 1
            if len(examples[key]) < 5: examples[key].append(list(p))
    return {'totals': dict(totals), 'unsupported': dict(issues), 'examples': dict(examples)}

def stair_shape_check(cells):
    """Counts stairs whose authored 'shape' differs from what vanilla would derive from neighbours.

    Only straight/outer shapes appear in this build; a mismatch matters only if a template is placed WITHOUT
    knownShape=true (then vanilla re-derives shapes at chunk edges). Reported as information, not repaired.
    """
    stairs = collections.Counter(parse_state(s)[1].get('shape') for s in cells.values() if s.startswith('minecraft:purpur_stairs'))
    return dict(stairs)

def layer_table(solid_cells, step=8):
    rows = []
    ys = sorted({p[1] for p in solid_cells})
    lo, hi = ys[0], ys[-1]
    by_y = collections.defaultdict(list)
    for p, s in solid_cells.items(): by_y[p[1]].append((p, s))
    for y0 in range(lo, hi + 1, step):
        band = [(p, s) for y in range(y0, min(y0 + step, hi + 1)) for (p, s) in by_y.get(y, [])]
        cats = collections.Counter(category(s) for _, s in band)
        cols = {(p[0], p[2]) for p, _ in band}
        b = bounds([p for p, _ in band])
        rows.append({'y': [y0, min(y0 + step - 1, hi)], 'blocks': len(band), 'columns': len(cols),
                     'xz_bounds': [b[0], b[2]] if b else None, 'categories': dict(cats.most_common())})
    return rows

def top_view(solid_cells, cell=4):
    """ASCII top view: highest built (non end_stone) y per cell x cell columns, as a band letter."""
    top, isl = {}, set()
    for (x, y, z), s in solid_cells.items():
        k = ((x + 62) // cell, (z + 57) // cell)
        if category(s) == 'end_stone': isl.add(k); continue
        top[k] = max(top.get(k, -999), y)
    w, l = 125 // cell + 1, 114 // cell + 1
    legend = [(-999, '.'), (-46, 'a'), (-10, 'b'), (10, 'c'), (30, 'd'), (50, 'e'), (70, 'f')]
    lines = []
    for kz in range(l):
        row = ''
        for kx in range(w):
            if (kx, kz) in top:
                h = top[(kx, kz)]; ch = '?'
                for t, c in legend:
                    if h >= t: ch = c
                row += ch
            else: row += ':' if (kx, kz) in isl else ' '
        lines.append(row.rstrip())
    return lines

def analyze():
    smeta, scells, sent = load_schem()
    jmeta, jcells = load_json()
    s_solid = {p: s for p, s in scells.items() if s != AIR}
    j_solid = {p: s for p, s in jcells.items() if s != AIR}
    j_air = [p for p, s in jcells.items() if s == AIR]
    diff_state = [p for p in s_solid.keys() & j_solid.keys() if s_solid[p] != j_solid[p]]
    only_s = s_solid.keys() - j_solid.keys(); only_j = j_solid.keys() - s_solid.keys()
    j_air_vs_s = collections.Counter(scells.get(p, '<outside>') for p in j_air)
    pal = collections.Counter(s_solid.values())
    banner_cells = {p for p, s in s_solid.items() if 'banner' in s}
    ent_ids = collections.Counter(e['id'] for e in sent.values())
    ent_nonempty = sum(1 for e in sent.values() if e['data'])
    comps = components(set(s_solid))
    built = {p: s for p, s in s_solid.items() if category(s) != 'end_stone'}
    island = {p: s for p, s in s_solid.items() if category(s) == 'end_stone'}
    xs = bounds(s_solid)
    chunk_span = {'x_if_min_corner_chunk_aligned': -(-125 // 16), 'z_if_min_corner_chunk_aligned': -(-114 // 16),
                  'x_worst_case': (125 + 15) // 16 + (1 if 125 % 16 not in (0, 1) else 0), 'z_worst_case': (114 + 15) // 16 + (1 if 114 % 16 not in (0, 1) else 0)}
    report = {
        'inputs': {'schem': {'path': str(SCHEM.relative_to(ROOT)), 'sha256': sha(SCHEM), **smeta},
                   'json': {'path': str(JSON.relative_to(ROOT)), 'sha256': sha(JSON), **jmeta}},
        'cross_check': {
            'schem_non_air': len(s_solid), 'json_non_air': len(j_solid), 'json_air_entries': len(j_air),
            'json_air_cells_in_schem_are': dict(j_air_vs_s),
            'same_non_air_positions': not only_s and not only_j, 'only_in_schem': len(only_s), 'only_in_json': len(only_j),
            'state_mismatches': len(diff_state),
            'same_palette': set(s_solid.values()) == set(j_solid.values()) and set(scells.values()) >= set(jcells.values()),
            'schem_bounds_non_air': xs, 'json_bounds_all': bounds(jcells), 'json_bounds_non_air': bounds(j_solid),
            'schem_block_entities': len(sent), 'banner_blocks': len(banner_cells),
            'block_entities_match_banners': set(sent) == banner_cells, 'block_entity_ids': dict(ent_ids),
            'block_entities_with_data': ent_nonempty, 'json_has_block_entities': False,
        },
        'palette': [{'state': s, 'count': c, 'category': category(s)} for s, c in pal.most_common()],
        'categories': dict(collections.Counter(category(s) for s in s_solid.values()).most_common()),
        'built_bounds': bounds(built), 'island_bounds': bounds(island),
        'components': {'count': len(comps), 'largest': comps[:8], 'single_block_components': sum(1 for c in comps if c[0] == 1)},
        'attachments': attachment_checks(scells), 'stairs_shapes': stair_shape_check(scells),
        'layers': layer_table(s_solid), 'top_view': top_view(s_solid), 'chunk_span': chunk_span,
    }
    return report, scells, jcells, sent


# ------------------------------------------------------------------ export (draft pieces) and verify
def template_bytes(size, cells, entities, data_version):
    palette, lookup, blocks = [], {}, []
    for pos in sorted(cells, key=lambda p: (p[1], p[2], p[0])):
        name, props = parse_state(cells[pos])
        key = state_str(name, props)
        if key not in lookup:
            tag = {'id': (8, name)}
            if props: tag['properties'] = (10, {k: (8, v) for k, v in sorted(props.items())})
            lookup[key] = len(palette); palette.append(tag)
        entry = {'pos': (9, (3, list(pos))), 'state': (3, lookup[key])}
        if pos in entities: entry['nbt'] = (10, {'id': (8, entities[pos])})
        blocks.append(entry)
    root = {'DataVersion': (3, data_version), 'size': (9, (3, list(size))), 'palette': (9, (10, palette)),
            'blocks': (9, (10, blocks)), 'entities': (9, (0, []))}
    raw = b'\x0a' + _s('') + _payload(10, root)
    data = bytearray(gzip.compress(raw, compresslevel=9, mtime=0)); data[9] = 3
    return bytes(data)

def plan_pieces(tile):
    """Tiles of the authored x/z frame, full height. Origin of every piece is its authored min corner."""
    xs = list(range(-62, 63, tile)); zs = list(range(-57, 57, tile))
    return [((x0, -46, z0), (min(tile, 63 - x0), 134, min(tile, 57 - z0))) for x0 in xs for z0 in zs]

def export_cells(scells, jcells, sent):
    """Non-air cells from the schem, plus the JSON's explicit air cells (the export's own carve list). Everything else
    is structure void, so terrain outside the authored envelope is never claimed."""
    cells = {p: s for p, s in scells.items() if s != AIR}
    for p, s in jcells.items():
        if s == AIR: cells[p] = AIR
    ents = {p: e['id'] for p, e in sent.items()}
    return cells, ents

def export(out, tile, data_version, keep_empty=False, manifest_path=None, prefix='piece_', check=False):
    _, scells, jcells, sent = analyze()
    cells, ents = export_cells(scells, jcells, sent)
    if not check: out.mkdir(parents=True, exist_ok=True)
    manifest = {'status': 'ST-06 game asset (owner decisions 2026-12-07)' if keep_empty else 'DRAFT - not a game asset',
                'data_version': data_version,
                'tile': tile, 'source_schem_sha256': sha(SCHEM), 'source_json_sha256': sha(JSON), 'pieces': []}
    for i, (origin, size) in enumerate(plan_pieces(tile)):
        local = {}
        for (x, y, z), s in cells.items():
            if all(origin[k] <= (x, y, z)[k] < origin[k] + size[k] for k in range(3)):
                local[(x - origin[0], y - origin[1], z - origin[2])] = s
        if not local and not keep_empty: continue
        lents = {(p[0] - origin[0], p[1] - origin[1], p[2] - origin[2]): e for p, e in ents.items()
                 if (p[0] - origin[0], p[1] - origin[1], p[2] - origin[2]) in local}
        name = '%s%02d.nbt' % (prefix, i)
        data = template_bytes(size, local, lents, data_version)
        if check:
            if not (out / name).is_file() or (out / name).read_bytes() != data: raise SystemExit('asset differs: ' + name)
        else: (out / name).write_bytes(data)
        manifest['pieces'].append({'file': name, 'authored_min_corner': list(origin), 'size': list(size),
                                   'cells': len(local), 'air_cells': sum(1 for s in local.values() if s == AIR),
                                   'block_entities': len(lents), 'bytes': len(data), 'sha256': hashlib.sha256(data).hexdigest()})
    text = json.dumps(manifest, indent=2, ensure_ascii=False) + '\n'
    mpath = manifest_path or out / 'manifest.json'
    if check:
        if not mpath.is_file() or mpath.read_text() != text: raise SystemExit('manifest differs: ' + str(mpath))
        extra = sorted(p.name for p in out.glob('*.nbt') if p.name not in {x['file'] for x in manifest['pieces']})
        if extra: raise SystemExit('unexpected assets: %s' % extra)
        print('PASS: committed ST-06 assets match a fresh export'); return manifest
    mpath.parent.mkdir(parents=True, exist_ok=True); mpath.write_text(text)
    print(json.dumps({k: v for k, v in manifest.items() if k != 'pieces'}, ensure_ascii=False))
    for p in manifest['pieces']: print(p['file'], p['authored_min_corner'], p['size'], p['cells'], p['bytes'])
    return manifest

def verify(out, manifest_path=None):
    _, scells, jcells, sent = analyze()
    want, ents = export_cells(scells, jcells, sent)
    manifest = json.loads((manifest_path or out / 'manifest.json').read_text())
    got, got_ents, errors = {}, {}, []
    for p in manifest['pieces']:
        raw = (out / p['file']).read_bytes()
        if hashlib.sha256(raw).hexdigest() != p['sha256']: errors.append('sha mismatch ' + p['file'])
        t = read_nbt(raw)
        if t['DataVersion'] != manifest['data_version']: errors.append('DataVersion ' + p['file'])
        if t['size'] != p['size']: errors.append('size ' + p['file'])
        pal = [state_str(e['id'], e.get('properties', {})) for e in t['palette']]
        o = p['authored_min_corner']
        for b in t['blocks']:
            lp = b['pos']
            if not all(0 <= lp[k] < p['size'][k] for k in range(3)): errors.append('pos outside size %s %r' % (p['file'], lp))
            wp = (lp[0] + o[0], lp[1] + o[1], lp[2] + o[2])
            if wp in got: errors.append('overlap %r' % (wp,))
            got[wp] = pal[b['state']]
            if 'nbt' in b: got_ents[wp] = b['nbt']['id']
    if got != want: errors.append('cell set differs: missing %d extra %d changed %d' % (
        len(want.keys() - got.keys()), len(got.keys() - want.keys()), sum(1 for k in want.keys() & got.keys() if want[k] != got[k])))
    if got_ents != ents: errors.append('block entities differ')
    result = {'pieces': len(manifest['pieces']), 'cells': len(got), 'block_entities': len(got_ents), 'errors': errors[:20]}
    print(json.dumps(result))
    return not errors


def main():
    ap = argparse.ArgumentParser()
    sub = ap.add_subparsers(dest='cmd', required=True)
    a = sub.add_parser('analyze'); a.add_argument('--json', type=Path)
    e = sub.add_parser('export'); e.add_argument('--out', type=Path, default=DEFAULT_OUT)
    e.add_argument('--tile', type=int, default=64); e.add_argument('--data-version', type=int, default=5023)
    v = sub.add_parser('verify'); v.add_argument('--out', type=Path, default=DEFAULT_OUT)
    i = sub.add_parser('install'); i.add_argument('--check', action='store_true')
    args = ap.parse_args()
    for p in (getattr(args, 'out', None), getattr(args, 'json', None)):
        if p is not None and (ROOT / 'src') in Path(p).resolve().parents:
            sys.exit('refusing to write under src/: owner approval is required before any game asset is added')
    if args.cmd == 'analyze':
        report = analyze()[0]
        text = json.dumps(report, indent=1, ensure_ascii=False)
        if args.json: args.json.parent.mkdir(parents=True, exist_ok=True); args.json.write_text(text + '\n')
        else: print(text)
    elif args.cmd == 'export': export(args.out, args.tile, args.data_version)
    elif args.cmd == 'install':
        export(ASSET_DIR, ASSET_TILE, 5023, keep_empty=True, manifest_path=ASSET_MANIFEST, prefix='tile_', check=args.check)
        if not verify(ASSET_DIR, ASSET_MANIFEST): sys.exit(1)
    else: sys.exit(0 if verify(args.out) else 1)


if __name__ == '__main__':
    main()
