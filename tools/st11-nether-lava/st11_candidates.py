#!/usr/bin/env python3
"""ST-11 Nether lava-sea structure: DESIGN CANDIDATES A-E (round 1), F-J (round 2) and owner-requested variants
(st11_variants: C level, H and I palettes), mock-up templates for visual
review only.

Nothing here registers worldgen. The templates are installed into the GAMETEST source set only
(src/gametest/resources/data/moreminecrafts-gametest/structure/st11_candidates/), where the opt-in client capture
St11CandidateClientCapture places them over a real Nether lava sea and takes screenshots.

    python3 -I tools/st11-nether-lava/st11_candidates.py build [--only a_chainhold] [--report blocks.json]
                                                           [--preview-textures DIR] [--check]

--report     vanilla blocks.json (java -DbundlerMainClass=net.minecraft.data.Main -jar server.jar --reports) to
             validate every block id/property; omitted -> not validated (reported as NOT RUN).
--check      fail if the committed templates/manifest differ from a fresh build.

    python3 -I tools/st11-nether-lava/st11_candidates.py plans --textures DIR [--only f_quartz_lift]

plans        per-floor plans (all ten) and cut sections (F-J, plus their stage-3 plans) as tool renders into
             docs/design/st11-nether-lava/plans/.

The manifest also records the round-2 interior checks for every candidate: a walking route from the entrance to each
reward (st11_metrics.walk_check) and per-room density (non-air share and equipment blocks 1-4 above the floor).
The core-room density threshold is PROVISIONAL (임시값): twice the round-1 C foundry hall's non-air share.
"""
import argparse, json, sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

import math  # noqa: E402
import st11_lib as lib  # noqa: E402
import st11_metrics as metrics  # noqa: E402
import round1_rooms  # noqa: E402
import cand_a_chainhold, cand_b_ossuary, cand_c_forgeworks, cand_d_basalt_hamlet, cand_e_beacon_harbor  # noqa: E402
import cand_f_quartz_lift, cand_g_penal_galley, cand_h_barter_exchange, cand_i_scriptorium_abbey  # noqa: E402
import cand_j_blaze_observatory  # noqa: E402
import st11_variants  # noqa: E402

ROOT = HERE.parents[1]
ASSET_DIR = ROOT / 'src/gametest/resources/data/moreminecrafts-gametest/structure/st11_candidates'
MANIFEST = ROOT / 'src/gametest/resources/data/moreminecrafts-gametest/st11_candidates/manifest.json'
PREVIEW_DIR = ROOT / 'docs/design/st11-nether-lava/previews'
# design-review copy of the same template bytes, kept next to the evaluation document
MOCKUP_DIR = ROOT / 'docs/design/st11-nether-lava/mockups'
PLAN_DIR = ROOT / 'docs/design/st11-nether-lava/plans'
ROUND1 = [cand_a_chainhold, cand_b_ossuary, cand_c_forgeworks, cand_d_basalt_hamlet, cand_e_beacon_harbor]
ROUND2 = [cand_f_quartz_lift, cand_g_penal_galley, cand_h_barter_exchange, cand_i_scriptorium_abbey, cand_j_blaze_observatory]
# owner-requested variants after round 2 (2026-12-16): C level (no sinking), H and I palettes. See st11_variants.
VARIANTS = st11_variants.VARIANTS
MODULES = ROUND1 + ROUND2 + VARIANTS
# core-room density threshold (provisional, 임시값): CORE_FACTOR x the non-air share of this round-1 room
CORE_BASELINE = ('c_forgeworks', 'foundry hall')
CORE_FACTOR = 2.0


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


def interior(B):
    """Rooms (with their floor cells), plan levels, rewards and entrance of an exported Build. Round 2 candidates carry
    them (st11_kit.reg_room); round 1 candidates are annotated after the fact (round1_rooms, generators untouched)."""
    if getattr(B, 'rooms', None):
        rooms = [dict(r, cells=metrics.mask_rect(B.b, *r['rect'], r['floor_y'], r['test'])) for r in B.rooms]
        rewards = {k: tuple(v) for k, v in sorted(B.markers.items()) if k.startswith('reward')}
        return {'round': 2, 'rooms': rooms, 'floors': B.floors, 'rewards': rewards, 'entrance': tuple(B.markers['entrance']),
                'inhabitant': B.inhabitant, 'crop': B.plan_crop}
    a = round1_rooms.annotate(B)
    return dict(a, round=1, inhabitant=[], crop=None)


def interior_checks(B, it):
    """Walking route entrance -> rewards and room density, for the manifest. Returns (entry, walk result)."""
    w = metrics.walk_check(B.b, it['entrance'], it['rewards'])
    walk = {'start_cell': list(w['start']) if w['start'] else None, 'visited_cells': w['visited']}
    for g in sorted(it['rewards']):
        walk[g] = {'target': list(it['rewards'][g]), 'reachable': w[g]['reachable'], 'steps': w[g]['steps']}
    rooms = metrics.room_metrics(B.b, it['rooms'])
    return {'round': it['round'], 'walk': walk, 'rooms': rooms}, w


def section_view(B):
    """Head-on camera for the in-game section capture: the template is placed with the removed half left out and the
    camera stands on the removed side, far enough back (FOV 70 at 16:9) to take in the whole cut face."""
    s = B.section
    axis, at, keep = s['axis'], s['at'], s['keep']
    (x0, y0, z0), (x1, y1, z1) = B.bounds()
    u0, u1 = (z0, z1) if axis == 'x' else (x0, x1)
    hu, hy = (u1 - u0 + 1) / 2 + 2, y1 / 2 + 2
    dist = int(math.ceil(max(hu / math.tan(math.radians(51.2)), hy / math.tan(math.radians(35))) * 1.05)) + 2
    uc, yc = (u0 + u1) // 2, y1 // 2
    a_eye = at - dist if keep == '+' else at + dist
    eye = [a_eye, round(yc - 1.62, 2), uc] if axis == 'x' else [uc, round(yc - 1.62, 2), a_eye]
    look = [at, yc, uc] if axis == 'x' else [uc, yc, at]
    letter = B.views[0]['name'].split('-')[0]
    side = {'x': ('west', 'east'), 'z': ('north', 'south')}[axis][0 if keep == '+' else 1]
    return {'name': '%s-10-section-cut' % letter, 'kind': 'section', 'axis': axis, 'at': at, 'keep': keep,
            'eye': eye, 'look': look,
            'note': 'Cut copy at its own site: the %s half (%s %s %d) is not placed; seen head-on from that side' %
                    (side, axis, '<' if keep == '+' else '>', at)}


def render_plans(B, it, w, tag, textures):
    import st11_plans
    info = {'title': B.title, 'rooms': it['rooms'], 'floors': it['floors'],
            'routes': {g: w[g].get('path') for g in it['rewards']},
            'markers': dict(entrance=it['entrance'], **it['rewards']), 'inhabitant': it['inhabitant'],
            'crop': it['crop'][0] if it['crop'] else None, 'crop_note': it['crop'][1] if it['crop'] else None}
    if it['round'] == 1:
        bad = [g for g in sorted(it['rewards']) if not w[g]['reachable']]
        info['note'] = ('1차 후보(사후 주석): 방 경계는 round1_rooms.py로 재구성, 거주자 일과는 1차에서 정하지 않아 표시 없음. '
                        + ('걷기 검사: %s 도달 불가 — 1차 생성기 결함(2차 문서의 범위 밖 발견 참조), 경로선 없음.'
                           % ', '.join({'reward_main': '최종 보상', 'reward_mid': '중간 보상'}[g] for g in bad) if bad
                           else '걷기 검사: 모든 보상 도달.'))
    elif tag:
        info['note'] = '3단계 시점(핵심 방 설비까지, 외관·기타 방 골격 전): 내부 동선을 먼저 확정한 단계의 평면'
    PLAN_DIR.mkdir(parents=True, exist_ok=True)
    out = [st11_plans.plans(B.b, info, PLAN_DIR / ('%s%s-plans.png' % (B.cid, tag)), textures)]
    if B.__dict__.get('section'):
        sct = B.section
        out.append(st11_plans.section(B.b, info, PLAN_DIR / ('%s%s-section.png' % (B.cid, tag)), textures,
                                      axis=sct['axis'], at=sct['at'], keep=sct['keep']))
    return out


def plans_cmd(a):
    for m in MODULES:
        B = m.build()
        if a.only and B.cid != a.only:
            continue
        export(B)
        it = interior(B)
        _, w = interior_checks(B, it)
        for p in render_plans(B, it, w, '', a.textures):
            print('wrote', Path(p).relative_to(ROOT))
        if it['round'] == 2 and m not in VARIANTS:           # the stage-3 plans: interior and core equipment only
            B3 = m.build(stage=3)
            export(B3)
            it3 = interior(B3)
            _, w3 = interior_checks(B3, it3)
            print('  stage 3 walk:', {g: (w3[g]['reachable'], w3[g]['steps']) for g in it3['rewards']})
            for p in render_plans(B3, it3, w3, '-s3', a.textures):
                print('wrote', Path(p).relative_to(ROOT))


def main():
    ap = argparse.ArgumentParser()
    sub = ap.add_subparsers(dest='cmd', required=True)
    b = sub.add_parser('build')
    b.add_argument('--only')
    b.add_argument('--report')
    b.add_argument('--preview-textures')
    b.add_argument('--no-preview', action='store_true')
    b.add_argument('--check', action='store_true')
    pl = sub.add_parser('plans')
    pl.add_argument('--textures', required=True, help='vanilla assets/minecraft/textures/block folder (colours)')
    pl.add_argument('--only')
    a = ap.parse_args()
    if a.cmd == 'plans':
        return plans_cmd(a)
    entries, errors = [], []
    for m in MODULES:
        B = m.build()
        if a.only and B.cid != a.only:
            continue
        data, entry = export(B)
        entry['interior_checks'], _ = interior_checks(B, interior(B))
        if B.__dict__.get('section'):
            entry['section_view'] = section_view(B)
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
    if a.report is None and MANIFEST.exists():
        # no vanilla report this run: keep an earlier PASS/FAIL for templates whose bytes have not changed
        prev = {c['id']: c for c in json.loads(MANIFEST.read_text())['candidates']}
        for e in entries:
            p = prev.get(e['id'])
            if p and p.get('sha256') == e['sha256'] and 'block_validation' in p:
                e['block_validation'] = p['block_validation']
    if not a.only:
        base = next(r['non_air_ratio'] for e in entries if e['id'] == CORE_BASELINE[0]
                    for r in e['interior_checks']['rooms'] if r['name'] == CORE_BASELINE[1])
        threshold = round(base * CORE_FACTOR, 3)
        for e in entries:
            for r in e['interior_checks']['rooms']:
                if r['kind'] == 'core':
                    r['meets_core_threshold'] = r['non_air_ratio'] >= threshold
        manifest = {'note': 'ST-11 candidate mock-ups (design review only; no worldgen registration).',
                    'lava_top_world_y': 31, 'data_version': lib.DATA_VERSION,
                    'core_density_threshold': {
                        'value': threshold, 'provisional': True,
                        'basis': '%.1f x non-air share 1-4 blocks above the floor of %s / %s (%.3f); 임시값' % (
                            CORE_FACTOR, CORE_BASELINE[0], CORE_BASELINE[1], base)},
                    'candidates': entries}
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
