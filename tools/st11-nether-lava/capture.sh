#!/usr/bin/env bash
# ST-11 design-round client capture: places each candidate template on a Nether lava-sea site and screenshots every
# manifest view (xvfb + software GL). Not worldgen registration. Usage: capture.sh [seed] [only-ids-comma-separated]
# Optional environment: ST11_RESERVED="x,z;x,z" (published sites new ones keep clear of), ST11_RADIUS (search radius),
# ST11_EXCLUDE_BIOMES="minecraft:a,minecraft:b" (no site origin or exterior camera in these biomes),
# ST11_OUT (output folder), ST11_TIMEOUT (seconds for the client run), ST11_VOID=true (End void on a barrier-held lava
# sheet with night vision instead of a Nether lava-sea site), ST11_SET=st11_final (capture the furnished finals instead of the
# candidates), ST11_ENTITIES=true (place template entities, frozen), ST11_SITES="id=x,z;id=x,z" (fixed sites).
set -euo pipefail
seed="${1:-1101}"
only="${2:-}"
out="${ST11_OUT:-$PWD/build/st11-nether-lava/captures}"
mkdir -p "$out"
cp src/gametest/resources/fabric.mod.json "$out/fabric.mod.json.orig"
trap 'cp "$out/fabric.mod.json.orig" src/gametest/resources/fabric.mod.json' EXIT
python3 - <<'PY'
import json
from pathlib import Path
p = Path('src/gametest/resources/fabric.mod.json')
d = json.loads(p.read_text())
d['entrypoints']['fabric-client-gametest'] = ['dev.itzgamesgd.moreminecrafts.st11.St11CandidateClientCapture']
p.write_text(json.dumps(d, indent=2) + '\n')
PY
export LIBGL_ALWAYS_SOFTWARE=1
# Mesa builds without a separate llvmpipe_dri.so (e.g. Ubuntu 24.04 mesa 25.x) reach llvmpipe through swrast_dri.so;
# forcing the llvmpipe loader name there leaves GLX without visuals.
if ls /usr/lib/*/dri/llvmpipe_dri.so >/dev/null 2>&1; then export MESA_LOADER_DRIVER_OVERRIDE=llvmpipe; fi
export XDG_RUNTIME_DIR="${XDG_RUNTIME_DIR:-$(mktemp -d)}"
export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:-} -Xmx6G -Dmm.st11.capture=true -Dmm.st11.capture.seed=$seed -Dmm.st11.capture.only=$only -Dmm.st11.capture.out=$out -Dmm.st11.capture.reserved=${ST11_RESERVED:-} -Dmm.st11.capture.radius=${ST11_RADIUS:-1536} -Dmm.st11.capture.exclude_biomes=${ST11_EXCLUDE_BIOMES:-} -Dmm.st11.capture.void=${ST11_VOID:-false} -Dmm.st11.capture.set=${ST11_SET:-st11_candidates} -Dmm.st11.capture.entities=${ST11_ENTITIES:-false} -Dmm.st11.capture.sites=${ST11_SITES:-}"
icd=$(find /usr/share/vulkan/icd.d -name 'lvp_icd*.json' -print -quit 2>/dev/null || true)
if [[ -n "$icd" ]]; then export VK_ICD_FILENAMES="$icd"; fi
export ST11_TIMEOUT="${ST11_TIMEOUT:-5400}" ST11_LOG="$out/client.log"
xvfb-run -a -s '-screen 0 1600x1000x24 +extension GLX +render -noreset' bash -euo pipefail -c '
  if command -v openbox >/dev/null; then openbox --sm-disable >/dev/null 2>&1 & trap "kill $! 2>/dev/null || true" EXIT; fi
  timeout "$ST11_TIMEOUT" ./gradlew runClientGameTest --args="--width 1280 --height 720" --no-daemon --max-workers=2 2>&1 | tee "$ST11_LOG"
'
grep -Eq 'ST11_CLIENT_CAPTURE_COMPLETE [0-9]+' "$out/client.log"
python3 - "$out" <<'PY'
import json, sys
from pathlib import Path
from PIL import Image
out = Path(sys.argv[1])
m = json.loads((out / 'manifest.json').read_text())
assert m['status'] == 'PASS' and m['candidates'], m
for c in m['candidates']:
    for cap in c['captures']:
        with Image.open(out / cap['file']) as im:
            assert im.size == (1280, 720), (cap['file'], im.size)
        assert cap['position_reached'], cap
print('PASS: %d screenshots of %d candidates' % (sum(len(c['captures']) for c in m['candidates']), len(m['candidates'])))
PY
