#!/usr/bin/env bash
set -euo pipefail
seed="${1:?seed required}"
full="${2:-true}"
if [ "$full" = "false" ] || [ "$full" = "flood" ]; then
  exec bash tools/st03-natural-v2/run_flood.sh "$seed"
fi
out="$PWD/build/st03-natural/results/$seed"
run_dir="$PWD/build/st03-natural/run"
mkdir -p "$out" "$run_dir"
echo 'eula=true' > "$run_dir/eula.txt"
cat > "$run_dir/server.properties" <<PROPS
level-name=world
level-seed=$seed
online-mode=false
server-port=25575
view-distance=2
simulation-distance=2
spawn-monsters=false
spawn-animals=false
spawn-protection=0
max-tick-time=-1
sync-chunk-writes=false
enable-status=false
PROPS
scan_option=''
trace_option=''
mode_option=''
if [ "${ST03_NATURAL_MODE:-}" = stability ]; then
  mode_option='-Dmm.st03.natural.mode=stability'
fi
if [ "$seed" = 10148 ]; then trace_option='-Dmm.st03.terrain.trace=true'; fi
if [ -d build/st03-natural/source-download ]; then
 scan=$(find "$PWD/build/st03-natural/source-download" -name scan.json -print -quit)
 test -n "$scan"
 scan_option="-Dmm.st03.natural.scan=$scan"
fi
JAVA_TOOL_OPTIONS="-Xmx4G -Dmm.st03.natural.out=$out -Dmm.st03.natural.scanOnly=$([ "$full" = true ] && echo false || echo true) $scan_option $trace_option $mode_option" timeout 6600 ./gradlew runSt03NaturalProbe --no-daemon --max-workers=2 2>&1 | tee "$out/probe.log"
python3 - "$out/result.json" <<'PY'
import json,sys
p=json.load(open(sys.argv[1]));assert p['status']=='PASS',p.get('error')
if p.get('mode')=='stability':
 assert p['search_passed'] and p['generation_passed'] and p['unload_confirmed']
 assert len(p['call_ms'])==8 and 'reload_match=true' in p['stability_log']
 sys.exit(0)
assert p['valid_starts']==len(p['starts'])
assert p['spacing']==66 and p['separation']==22
assert p['potential_candidates']==2601
if p.get('scope')=='actual_start_scan_only':
 assert p['full_generation_status']=='NOT RUN'
 print('PASS: actual start survey; full generation NOT RUN')
 sys.exit(0)
assert len(p['full_generation'])>=2
for hq in p['full_generation']:
 assert hq['actual_start_valid'] and hq['assembly_pieces']==34 and hq['total_pieces']==35
 assert hq['unsupported_columns']==0 and hq['wet_column_ratio_pct']<=15.0 and hq['water_samples_169']<=25
 assert hq['completion_record_created'] and hq['defenders_first_proximity']==40
 assert hq['max_chunk_radius']<=8
 assert hq['actual_columns_checked']==9216 and hq['actual_max_cut']<=10 and hq['actual_max_skirt']<=12 and hq['actual_max_footing_fill']<=16
print('PASS: actual starts, unchanged templates, full chunks and support plane')
PY
