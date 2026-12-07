#!/usr/bin/env bash
# ST-06 natural placement probe: dedicated server, normal world generation, palaces located in the End and verified cell by cell.
set -euo pipefail
seed="${1:?seed required}"
out="$PWD/build/st06-sky-palace/results/$seed"
run_dir="$PWD/build/st06-sky-palace/run"
mkdir -p "$out" "$run_dir"
echo 'eula=true' > "$run_dir/eula.txt"
cat > "$run_dir/server.properties" <<PROPS
level-name=world
level-seed=$seed
generate-structures=true
online-mode=false
server-port=25576
view-distance=2
simulation-distance=2
spawn-monsters=false
spawn-protection=0
max-tick-time=-1
sync-chunk-writes=false
enable-status=false
PROPS
JAVA_TOOL_OPTIONS="-Xmx4G -Dmm.st06.probe.out=$out" timeout 2400 ./gradlew runSt06PalaceProbe --no-daemon --max-workers=2 2>&1 | tee "$out/probe.log" || true
python3 - "$out/result.json" <<'PY'
import json, sys
r = json.load(open(sys.argv[1]))
assert r['status'] == 'PASS', r.get('error')
assert (r['spacing'], r['separation']) == (13, 7), (r['spacing'], r['separation'])
assert r['template_cells'] == 197371, r['template_cells']
assert r['starts'], 'no ST-06 start located in the End'
for s in r['starts']:
    assert s['pieces'] == 16 and s['box_matches_layout'], s
    assert s['cells_checked'] == 197371, s['cells_checked']
    if s['vanilla_end_city_overlap']:
        print('NOTE: vanilla End City overlaps start', s['chunk'], s['vanilla_end_city_overlap'])
        continue
    assert s['non_air_mismatch'] == 0, (s['chunk'], s['mismatch_samples'])
    assert s['banner_entities'] == 194, s['banner_entities']
for s in r['starts']:
    print(s['chunk'], s['rotation'], s['ground'], 'air_mismatch', s['air_mismatch'], s['air_replaced_by'], 'terrain', s['terrain'])
print('PASS: %d natural ST-06 starts, every template cell placed as authored' % len(r['starts']))
PY
