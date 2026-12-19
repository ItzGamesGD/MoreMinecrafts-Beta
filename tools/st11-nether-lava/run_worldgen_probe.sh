#!/usr/bin/env bash
# ST-11 natural placement probe: dedicated server, normal world generation; ST-11 starts located in the Nether, generated
# and verified (cells, lava line, ceiling, entrance, supports, contents, overlaps, fire risk).
# Asserts checks 1, 2, 3, 5, 6, 7; checks 4 (entrance) and 8 (fire) are reported as warnings.
set -euo pipefail
seed="${1:?seed required}"
out="$PWD/build/st11-worldgen/results/$seed"
run_dir="$PWD/build/st11-worldgen/run"
mkdir -p "$out" "$run_dir"
rm -rf "$run_dir/world"
echo 'eula=true' > "$run_dir/eula.txt"
cat > "$run_dir/server.properties" <<PROPS
level-name=world
level-seed=$seed
generate-structures=true
online-mode=false
server-port=25578
view-distance=2
simulation-distance=2
spawn-monsters=false
spawn-protection=0
max-tick-time=-1
sync-chunk-writes=false
enable-status=false
PROPS
JAVA_TOOL_OPTIONS="-Xmx5G -Dmm.st11.worldgen_probe.out=$out" timeout 3000 ./gradlew runSt11WorldgenProbe --no-daemon --max-workers=2 2>&1 | tee "$out/probe.log" || true
python3 - "$out/result.json" "$out/probe.log" <<'PY'
import json, re, sys
r = json.load(open(sys.argv[1]))
assert r['status'] == 'PASS', (r.get('error'), r.get('stack', '')[:2000])
log = open(sys.argv[2], errors='replace').read()
save_failures = len(re.findall(r'Failed to save chunk', log))
be_save_errors = len(re.findall(r'at .*BlockEntity\.save(?:WithoutMetadata|Additional|WithFullMetadata)', log))
print('chunk save: saveAllChunks=%s, "Failed to save chunk" lines %d, block-entity save stack frames %d'
      % (r.get('chunks_saved'), save_failures, be_save_errors))
assert r.get('chunks_saved') is not None, 'chunks were not saved'
assert save_failures == 0 and be_save_errors == 0, 'chunk save failures in the probe log'
for sid, p in r['per_structure'].items():
    assert p['found'] >= 1, ('no start found for', sid)
    if p['found'] < p['wanted']:
        print('NOTE: %s found %d of %d wanted' % (sid, p['found'], p['wanted']))
blocked = 0
for s in r['starts']:
    tag = '%s %s %s %s' % (s['letter'], s['chunk'], s['rotation'], s['biome'])
    assert s['pieces'] == s['tiles'] and s['box_matches_layout'], (tag, 'pieces/box')
    assert s['ground_y'] == 31, (tag, 'ground', s['ground_y'])
    assert s['non_air_mismatch'] == 0, (tag, s['non_air_replaced'], s['mismatch_samples'])          # 1
    assert s['original_rule_pass'] and s['original_open_lava_share'] >= 0.7, (tag, 'lava', s['original_open_lava_share'])  # 2
    assert s['original_ceiling_ok'], (tag, 'ceiling (site rule on the original terrain)')                   # 3
    if s['supports_extended']:                                                                       # 5
        assert s['support_columns_floating'] == 0, (tag, 'floating supports', s['support_floating_samples'])
    else:
        assert s['box_min_y_is_authored_bottom'], (tag, 'G/B box extends below the build')
    assert s['chests_ok'] == s['chests_expected'], (tag, s['chest_problems'])                         # 6
    if s.get('guards_nearer_a_neighbour'):
        print('NOTE: guards nearer a neighbouring ST-11 build (not counted)', tag, s['guards_nearer_a_neighbour'], s['neighbour_st11_pieces_within_48'])
    assert s['guards_match'] and s['guard_duplicates'] == 0, (tag, s['guards_expected'], s['guards_found'], s.get('neighbour_st11_pieces_within_48'), s.get('guard_samples'))
    assert not s['st11_overlaps'], (tag, 'ST-11 overlap', s['st11_overlaps'])                         # 7
    if s['entrance_blocked']:                                                                          # 4 (warning)
        blocked += 1
        print('WARNING: entrance blocked', tag, s['entrance_blocked_by'], 'cause', s['entrance_blocked_cause'])
    if s['flammable_near_world_lava']:                                                                 # 8 (warning)
        print('WARNING: fire risk', tag, s['flammable_near_world_lava'], s['flammable_near_world_lava_by_block'])
    if s['cells_with_non_build_blocks_above_top']:
        print('WARNING: cells with non-build blocks within 2 above the top after generation', tag,
              s['cells_with_non_build_blocks_above_top'], s['above_top_non_build_by_block'])
    if s['non_persistent_same_kind']:
        print('NOTE: natural spawns of a guard kind inside the box (not counted as guards)', tag, s['non_persistent_same_kind'])
    print(tag, 'lava %.3f' % s['original_open_lava_share'], 'air_mismatch', s['air_mismatch'], s['air_replaced_by'],
          'supports', {k: s[k] for k in s if k.startswith('support_columns')}, 'complexes', s['nether_complex_overlaps'])
print('entrance blocked: %d of %d starts' % (blocked, len(r['starts'])))
print('PASS: %d natural ST-11 starts verified (seed %s)' % (len(r['starts']), r['seed']))
PY
