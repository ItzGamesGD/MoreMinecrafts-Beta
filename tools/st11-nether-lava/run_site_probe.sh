#!/usr/bin/env bash
# ST-11 site-rule probe: the real St11LavaStructure site rule with the real Nether base columns over 5 seeds x 16,384
# chunks; weighted-pick shares, spacing for the target density, grid simulation (exclusion, overlaps) and timing.
# Output: build/st11-worldgen/site-probe/result.json (workflow artifact; not committed).
set -euo pipefail
out="$PWD/build/st11-worldgen/site-probe"
run_dir="$PWD/build/st11-worldgen/site-run"
mkdir -p "$out" "$run_dir"
echo 'eula=true' > "$run_dir/eula.txt"
cat > "$run_dir/server.properties" <<PROPS
level-name=world
level-seed=1101
generate-structures=true
online-mode=false
server-port=25577
view-distance=2
simulation-distance=2
spawn-monsters=false
max-tick-time=-1
sync-chunk-writes=false
enable-status=false
PROPS
JAVA_TOOL_OPTIONS="-Xmx6G -Dmm.st11.site_probe.out=$out" timeout 5400 ./gradlew runSt11SiteProbe --no-daemon --max-workers=2 2>&1 | tee "$out/probe.log" || true
python3 - "$out/result.json" <<'PY'
import json, sys
r = json.load(open(sys.argv[1]))
assert r['status'] == 'PASS', (r.get('error'), r.get('stack', '')[:2000])
print('q (single set, any build fits a placement chunk):', r['q_single_set'], ' large set:', r['q_large_set'], ' small set:', r['q_small_set'])
for s in r['structures']:
    print('%-24s pass %.4f  rotations %s  moved %.2f  mean lava %.3f' % (s['id'], s['pass_rate'], s['rotations'], s['moved_share'], s['mean_lava_share']))
print('A ceiling:', r['a_ceiling'])
for k, v in r['single_set_plans'].items():
    print('plan %-22s score %.4f within6-20 %s weights %s' % (k, v['score'], v['others_within_6_20'], list(v['weights'].values())))
    print('     shares', v['shares'])
print('best single-set plan:', r['single_set_best_plan'])
for k, v in r['split_sets'].items():
    print('split', k, 'combined', v['combined_shares_same_spacing'], 'score', v['score_same_spacing'])
print('pick:', r['single_set_pick'])
for mode in ('cold', 'in_chunk'):
    t = r['timing'][mode]
    print('timing', mode, 'all calls ms', t['all_calls_ms'], ' all eight per chunk ms', t['all_eight_per_chunk_ms'])
    for k, v in t['per_structure_ms'].items():
        print('   ', k, v)
PY
