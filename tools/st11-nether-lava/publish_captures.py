"""Copy an ST-11 client capture run into docs/design as JPEGs plus one contact sheet per candidate.

usage: python3 -I tools/st11-nether-lava/publish_captures.py [build/st11-nether-lava/captures] [--dest captures-round2]
                                                             [--merge build/st11-nether-lava/<later run> ...]

--dest   folder name under docs/design/st11-nether-lava (default: captures, the round-1 set). Only that folder is
         replaced, so a round-2 run published with --dest captures-round2 leaves the round-1 captures as they are.
--merge  a later capture run (repeatable): its candidates replace the same ids of the first run, in order. The
         manifest keeps the first run's header and lists every merged run under "merged_runs".
"""
import json
import shutil
import sys
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
DOCS = ROOT / 'docs/design/st11-nether-lava'


def main():
    args = sys.argv[1:]
    dest_name = 'captures'
    if '--dest' in args:
        i = args.index('--dest')
        dest_name = args[i + 1]
        del args[i:i + 2]
    if '/' in dest_name or dest_name in ('', '.', '..'):
        sys.exit('--dest must be a plain folder name')
    DEST = DOCS / dest_name
    merges = []
    while '--merge' in args:
        i = args.index('--merge')
        merges.append(Path(args[i + 1]))
        del args[i:i + 2]
    src = Path(args[0]) if args else ROOT / 'build/st11-nether-lava/captures'
    manifest = json.loads((src / 'manifest.json').read_text())
    if manifest.get('status') != 'PASS':
        sys.exit('capture manifest status is not PASS')
    srcs = {c['id']: src for c in manifest['candidates']}
    for mdir in merges:
        later = json.loads((mdir / 'manifest.json').read_text())
        if later.get('status') != 'PASS':
            sys.exit('capture manifest status is not PASS: %s' % mdir)
        ids = []
        for cand in later['candidates']:
            pos = [k for k, c in enumerate(manifest['candidates']) if c['id'] == cand['id']]
            if pos:
                manifest['candidates'][pos[0]] = cand
            else:
                manifest['candidates'].append(cand)
            srcs[cand['id']] = mdir
            ids.append(cand['id'])
        manifest.setdefault('merged_runs', []).append({k: later.get(k) for k in (
            'seed', 'search_radius', 'reserved_sites', 'excluded_biomes', 'client')} | {'run': mdir.name, 'candidates': ids})
    if DEST.exists():
        shutil.rmtree(DEST)
    DEST.mkdir(parents=True)
    for cand in manifest['candidates']:
        cid = cand['id']
        (DEST / cid).mkdir()
        tiles = []
        for cap in cand['captures']:
            name = cap['name'][len('st11-'):]
            with Image.open(srcs[cid] / cap['file']) as im:
                im = im.convert('RGB')
                out = DEST / cid / (name + '.jpg')
                im.save(out, 'JPEG', quality=85, optimize=True, progressive=True)
                cap['published'] = str(out.relative_to(ROOT))
                tiles.append((name, im.resize((640, 360), Image.LANCZOS)))
        cols = 3
        rows = -(-len(tiles) // cols)
        sheet = Image.new('RGB', (640 * cols, 360 * rows), (16, 8, 8))
        draw = ImageDraw.Draw(sheet)
        for i, (name, tile) in enumerate(tiles):
            x, y = (i % cols) * 640, (i // cols) * 360
            sheet.paste(tile, (x, y))
            draw.rectangle((x, y, x + 8 + 7 * len(name), y + 18), fill=(0, 0, 0))
            draw.text((x + 4, y + 3), name, fill=(255, 230, 200))
        out = DEST / (cid + '-sheet.jpg')
        sheet.save(out, 'JPEG', quality=82, optimize=True, progressive=True)
        cand['contact_sheet'] = str(out.relative_to(ROOT))
    (DEST / 'capture-manifest.json').write_text(json.dumps(manifest, indent=2, ensure_ascii=False) + '\n')
    total = sum(p.stat().st_size for p in DEST.rglob('*') if p.is_file())
    print('published %d candidates, %.1f MB' % (len(manifest['candidates']), total / 1e6))


if __name__ == '__main__':
    main()
