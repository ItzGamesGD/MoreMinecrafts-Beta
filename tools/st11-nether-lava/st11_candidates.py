#!/usr/bin/env python3
"""ST-11 Nether lava-sea structure: five DESIGN CANDIDATES (mock-up templates for visual review only).

Nothing here registers worldgen. The templates are installed into the GAMETEST source set only
(src/gametest/resources/data/moreminecrafts-gametest/structure/st11_candidates/), where the opt-in client capture
St11CandidateClientCapture places them over a real Nether lava sea and takes screenshots.

    python3 -I tools/st11-nether-lava/st11_candidates.py build [--only a_chainhold] [--report blocks.json]
                                                           [--preview-textures DIR] [--check]

--report     vanilla blocks.json (java -DbundlerMainClass=net.minecraft.data.Main -jar server.jar --reports) to
             validate every block id/property; omitted -> not validated (reported as NOT RUN).
--check      fail if the committed templates/manifest differ from a fresh build.
"""
import argparse, json, sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

import st11_lib as lib  # noqa: E402
import cand_a_chainhold, cand_b_ossuary, cand_c_forgeworks, cand_d_basalt_hamlet, cand_e_beacon_harbor  # noqa: E402

ROOT = HERE.parents[1]
ASSET_DIR = ROOT / 'src/gametest/resources/data/moreminecrafts-gametest/structure/st11_candidates'
MANIFEST = ROOT / 'src/gametest/resources/data/moreminecrafts-gametest/st11_candidates/manifest.json'
PREVIEW_DIR = ROOT / 'docs/design/st11-nether-lava/previews'
# design-review copy of the same template bytes, kept next to the evaluation document
MOCKUP_DIR = ROOT / 'docs/design/st11-nether-lava/mockups'
MODULES = [cand_a_chainhold, cand_b_ossuary, cand_c_forgeworks, cand_d_basalt_hamlet, cand_e_beacon_harbor]


GRID = 8


def height_grid(solid, x0, z0, size):
    nu, nv = -(-size[0] // GRID), -(-size[2] // GRID)
    g = [[-1] * nu for _ in range(nv)]
    for (x, y, z) in solid:
        u, v = (x - x0) // GRID, (z - z0) // GRID
        g[v][u] = max(g[v][u], max(y, 0))
    return {'cell': GRID, 'origin_xz': [x0, z0], 'rows_z': g}


def export(B):
    sealed = B.seal_below_lava('minecraft:blackstone')
    B.connect()
    (x0, y0, z0), (x1, y1, z1) = B.bounds()
    size = (x1 - x0 + 1, y1 - y0 + 1, z1 - z0 + 1)
    cells = {(x - x0, y - y0, z - z0): s for (x, y, z), s in B.b.items()}
    data = lib.template_bytes(cells, size)
    solid, counts = B.stats()
    above = [p for p in solid if p[1] >= 1]
    entry = {
        'id': B.cid,
        'title': B.title,
        'template': 'moreminecrafts-gametest:st11_candidates/' + B.cid,
        'size': list(size),
        # template-frame position of the authored origin; authored y 0 = top lava block (world y 31)
        'origin_in_template': [-x0, -y0, -z0],
        'authored_bounds': [[x0, y0, z0], [x1, y1, z1]],
        'height_above_lava': y1,
        'footprint_xz': [x1 - x0 + 1, z1 - z0 + 1],
        'solid_blocks': len(solid),
        'solid_blocks_above_lava': len(above),
        'dry_pocket_faces_sealed': sealed,
        'top_blocks': dict(list(counts.items())[:14]),
        # coarse occupancy for the capture's site search: max authored y per 8x8 column cell (-1 = nothing there)
        'height_grid': height_grid(solid, x0, z0, size),
        'views': B.views,
        'markers': B.markers,
        'sha256': lib.sha256(data),
    }
    return data, entry


def main():
    ap = argparse.ArgumentParser()
    sub = ap.add_subparsers(dest='cmd', required=True)
    b = sub.add_parser('build')
    b.add_argument('--only')
    b.add_argument('--report')
    b.add_argument('--preview-textures')
    b.add_argument('--no-preview', action='store_true')
    b.add_argument('--check', action='store_true')
    a = ap.parse_args()
    entries, errors = [], []
    for m in MODULES:
        B = m.build()
        if a.only and B.cid != a.only:
            continue
        data, entry = export(B)
        if a.report:
            errs = lib.validate_states(set(B.b.values()), a.report)
            errors += ['%s: %s' % (B.cid, e) for e in errs]
            entry['block_validation'] = 'PASS' if not errs else 'FAIL'
        for out in (ASSET_DIR / (B.cid + '.nbt'), MOCKUP_DIR / (B.cid + '.nbt')):
            if a.check:
                if not out.exists() or out.read_bytes() != data:
                    errors.append('template differs from fresh build: ' + str(out.relative_to(ROOT)))
            else:
                out.parent.mkdir(parents=True, exist_ok=True)
                out.write_bytes(data)
        if not a.no_preview and not a.check:
            import st11_preview
            PREVIEW_DIR.mkdir(parents=True, exist_ok=True)
            st11_preview.render(B, PREVIEW_DIR / (B.cid + '-iso.png'), a.preview_textures)
            st11_preview.elevation(B, PREVIEW_DIR / (B.cid + '-elevation-south.png'), a.preview_textures)
        entries.append(entry)
        print('%-22s size %-15s solid %7d  above-lava %7d  sha %s' % (B.cid, entry['size'], entry['solid_blocks'],
                                                                       entry['solid_blocks_above_lava'], entry['sha256'][:12]))
    if not a.only:
        manifest = {'note': 'ST-11 candidate mock-ups (design review only; no worldgen registration).',
                    'lava_top_world_y': 31, 'data_version': lib.DATA_VERSION, 'candidates': entries}
        text = json.dumps(manifest, indent=2, ensure_ascii=False) + '\n'
        if a.check:
            def strip(d):  # block validation needs the vanilla report; compare everything else
                return [{k: v for k, v in c.items() if k != 'block_validation'} for c in d['candidates']], \
                    {k: v for k, v in d.items() if k != 'candidates'}
            if not MANIFEST.exists() or strip(json.loads(MANIFEST.read_text())) != strip(manifest):
                errors.append('manifest differs from fresh build')
        else:
            MANIFEST.parent.mkdir(parents=True, exist_ok=True)
            MANIFEST.write_text(text)
    for e in errors:
        print('ERROR', e)
    if a.report is None:
        print('block-state validation: NOT RUN (no --report)')
    sys.exit(1 if errors else 0)


if __name__ == '__main__':
    main()
