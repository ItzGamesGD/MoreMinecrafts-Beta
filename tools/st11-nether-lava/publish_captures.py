"""Copy an ST-11 client capture run into docs/design as JPEGs plus one contact sheet per candidate.

usage: python3 -I tools/st11-nether-lava/publish_captures.py [build/st11-nether-lava/captures]
"""
import json
import shutil
import sys
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
DEST = ROOT / 'docs/design/st11-nether-lava/captures'


def main():
    src = Path(sys.argv[1]) if len(sys.argv) > 1 else ROOT / 'build/st11-nether-lava/captures'
    manifest = json.loads((src / 'manifest.json').read_text())
    if manifest.get('status') != 'PASS':
        sys.exit('capture manifest status is not PASS')
    if DEST.exists():
        shutil.rmtree(DEST)
    DEST.mkdir(parents=True)
    for cand in manifest['candidates']:
        cid = cand['id']
        (DEST / cid).mkdir()
        tiles = []
        for cap in cand['captures']:
            name = cap['name'][len('st11-'):]
            with Image.open(src / cap['file']) as im:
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
