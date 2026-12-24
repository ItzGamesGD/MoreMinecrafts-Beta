#!/usr/bin/env bash
# ST-11 rendered-client capture of naturally generated structures (xvfb + software GL), run in GitHub Actions.
# Screenshots are workflow artifacts only; nothing is committed.
set -euo pipefail
seed="${1:-10079}"
out="$PWD/build/st11-worldgen/captures"
mkdir -p "$out"
python3 - <<'PY'
import json
from pathlib import Path
p = Path('src/gametest/resources/fabric.mod.json')
d = json.loads(p.read_text())
d['entrypoints']['fabric-client-gametest'] = ['dev.itzgamesgd.moreminecrafts.st11.St11WorldgenClientCapture']
p.write_text(json.dumps(d, indent=2) + '\n')
PY
export LIBGL_ALWAYS_SOFTWARE=1 MESA_LOADER_DRIVER_OVERRIDE=llvmpipe
export JAVA_TOOL_OPTIONS="-Xmx5G -Dmm.st11.worldgen.client=true -Dmm.st11.worldgen.client.seed=$seed -Dmm.st11.worldgen.client.out=$out"
icd=$(find /usr/share/vulkan/icd.d -name 'lvp_icd*.json' -print -quit || true)
if [[ -n "$icd" ]]; then export VK_ICD_FILENAMES="$icd"; fi
xvfb-run -a -s '-screen 0 1600x1000x24 +extension GLX +render -noreset' bash -euo pipefail -c '
  openbox --sm-disable > build/st11-worldgen/captures/openbox.log 2>&1 &
  trap "kill $! 2>/dev/null || true" EXIT
  timeout 5700 ./gradlew runClientGameTest --args="--width 1280 --height 720" --no-daemon --max-workers=2 2>&1 | tee build/st11-worldgen/captures/client.log
'
grep -Eq 'ST11_WORLDGEN_CLIENT_CAPTURE_COMPLETE [0-9]+' "$out/client.log"
python3 - "$out" <<'PY'
import json, sys
from pathlib import Path
from PIL import Image
out = Path(sys.argv[1])
m = json.loads((out / 'manifest.json').read_text())
assert m['status'] == 'PASS' and m['targets'], m
for t in m['targets']:
    assert t['non_air_mismatch'] == 0, t
ids = {t['id'] for t in m['targets']}
if len(ids) < 8:
    print('NOTE: captured %d of 8 builds: %s' % (len(ids), sorted(ids)))
for c in m['captures']:
    with Image.open(out / c['file']) as im:
        assert im.size == (1280, 720), (c['file'], im.size)
    assert c['position_reached'], c
    # the look target's chunk must be on the client; the whole box need not be (large builds reach past the
    # render distance from the far views), so that part is a note
    assert c['client_look_target_block'] != 'minecraft:void_air', ('client chunk not loaded', c)
    if not c['structure_chunks_loaded_on_client']:
        print('NOTE: %s: not every chunk of the structure box was loaded on the client' % c['name'])
# contact sheet, one row per build
shots = [c for c in m['captures']]
rows = {}
for c in shots:
    rows.setdefault(c['structure'], []).append(c)
w, h = 426, 240
sheet = Image.new('RGB', (w * 3, h * max(1, len(rows))), 'black')
for r, (sid, cs) in enumerate(sorted(rows.items())):
    for i, c in enumerate(cs[:3]):
        with Image.open(out / c['file']) as im:
            sheet.paste(im.convert('RGB').resize((w, h)), (i * w, r * h))
sheet.save(out / 'st11-worldgen-sheet.jpg', quality=85)
# fire proofing before/after (G and B, same views): one row per view, before | after
fire = m.get('fire_before_after', [])
for sid in ('st11_penal_galley', 'st11_ossuary'):
    if sid in ids:
        assert any(p['structure'] == sid for p in fire), ('no fire before/after view for', sid)
for p in fire:
    assert p['cells_reverted'] > 0, p
    for k in ('before', 'after'):
        with Image.open(out / p[k]) as im:
            assert im.size == (1280, 720), (p[k], im.size)
if fire:
    w2, h2 = 640, 360
    fs = Image.new('RGB', (w2 * 2, h2 * len(fire)), 'black')
    for r, p in enumerate(fire):
        for i, k in enumerate(('before', 'after')):
            with Image.open(out / p[k]) as im:
                fs.paste(im.convert('RGB').resize((w2, h2)), (i * w2, r * h2))
    fs.save(out / 'st11-fire-before-after.jpg', quality=88)
    print('fire before/after: %d view pairs' % len(fire))
print('PASS: %d screenshots of %d natural ST-11 structures' % (len(m['captures']), len(m['targets'])))
PY
