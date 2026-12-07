#!/usr/bin/env bash
# ST-06 rendered-client capture of naturally generated palaces (xvfb + software GL), run in GitHub Actions.
set -euo pipefail
seed="${1:-10079}"
out="$PWD/build/st06-sky-palace/captures"
mkdir -p "$out"
python3 - <<'PY'
import json
from pathlib import Path
p = Path('src/gametest/resources/fabric.mod.json')
d = json.loads(p.read_text())
d['entrypoints']['fabric-client-gametest'] = ['dev.itzgamesgd.moreminecrafts.endpalace.St06SkyPalaceClientCapture']
p.write_text(json.dumps(d, indent=2) + '\n')
PY
export LIBGL_ALWAYS_SOFTWARE=1 MESA_LOADER_DRIVER_OVERRIDE=llvmpipe
export JAVA_TOOL_OPTIONS="-Xmx4G -Dmm.st06.client=true -Dmm.st06.client.seed=$seed -Dmm.st06.client.max=1 -Dmm.st06.client.out=$out"
icd=$(find /usr/share/vulkan/icd.d -name 'lvp_icd*.json' -print -quit || true)
if [[ -n "$icd" ]]; then export VK_ICD_FILENAMES="$icd"; fi
xvfb-run -a -s '-screen 0 1600x1000x24 +extension GLX +render -noreset' bash -euo pipefail -c '
  openbox --sm-disable > build/st06-sky-palace/captures/openbox.log 2>&1 &
  trap "kill $! 2>/dev/null || true" EXIT
  timeout 3300 ./gradlew runClientGameTest --args="--width 1280 --height 720" --no-daemon --max-workers=2 2>&1 | tee build/st06-sky-palace/captures/client.log
'
grep -Eq 'ST06_CLIENT_CAPTURE_COMPLETE [0-9]+' "$out/client.log"
python3 - "$out" <<'PY'
import json, sys
from pathlib import Path
from PIL import Image
out = Path(sys.argv[1])
m = json.loads((out / 'manifest.json').read_text())
assert m['status'] == 'PASS' and m['targets'], m
for t in m['targets']:
    assert t['pieces'] == 16 and t['cells_checked'] == 197371, t
    if not t['vanilla_end_city_overlap']:
        assert t['non_air_mismatch'] == 0, t['mismatch_samples']
assert len(m['captures']) >= 9
for c in m['captures']:
    with Image.open(out / c['file']) as im:
        assert im.size == (1280, 720), (c['file'], im.size)
    assert c['position_reached'], c
    assert c['palace_chunks_loaded_on_client'] and c['client_look_target_loaded'] and c['client_look_target_block'] != 'minecraft:void_air', ('client chunk not loaded', c)
print('PASS: %d screenshots of %d natural ST-06 palaces' % (len(m['captures']), len(m['targets'])))
PY
