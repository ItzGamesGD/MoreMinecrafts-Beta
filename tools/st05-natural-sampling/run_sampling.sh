#!/usr/bin/env bash
# ST-05 natural generation sampling over many seeds.
# Usage: run_sampling.sh <seed>...
# env:   GRID (default 3: GRID x GRID ownership regions are scanned), SETTLE (default 90 s without a new record), MAX_WAIT (default 3600 s),
#        DIAG=1 (default 0): the server logs unresolved groups and the roll value of each candidate per scan (measurement only, no decision changes),
#        WAIT_RETRIES=1 (default 0): phase A also waits until every retry of BLOCKED_BY_UNRESOLVED decisions has finished,
#        BUILD=1 (default 0): after the scan, restart on the same world with virtual players at every reservation so the driver builds the arenas (phase B),
#        then restart again (phase C) to check that a restart rebuilds nothing and changes no record.
# Runs the normal dedicated server (runSt05NaturalSampling, NOT a gametest/probe server). The driver is activated by virtual players (-Dmm.st05.natural.focus).
# Output per seed in build/st05-natural-sampling/<seed>/: records/r_*.txt, server_<A|B|C>.log, st05_<A|B|C>.log (ST05 lines only), metrics.txt, restart.txt.
# Requires JAVA_HOME = JDK 25. The server is stopped with SIGTERM (Loom's runServer does not forward stdin).
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
grid=${GRID:-3}; settle=${SETTLE:-90}; max_wait=${MAX_WAIT:-3600}; build=${BUILD:-0}
run="$root/build/st05-natural-sampling/run"
natural="$run/world/data/moreminecrafts-st05/natural"
[ $# -ge 1 ] || { echo "usage: $0 <seed>..."; exit 2; }
trap 'pkill -TERM -f "fabric.dli.config=.*loom-cache" || true' EXIT   # never leave an orphan server behind

stop_server() { pkill -TERM -f "fabric.dli.config=.*loom-cache" || true; wait "$1" 2>/dev/null || true; }
rss_kb() { ps -o rss= -p "$(pgrep -f 'fabric.dli.config=.*loom-cache' | head -1)" 2>/dev/null | tr -d ' ' || true; }
# hash of every file below a directory (order independent of mtime)
tree_hash() { (cd "$1" 2>/dev/null && find . -type f -print0 | sort -z | xargs -0 -r sha256sum | sha256sum | cut -c1-16) || echo none; }
# launch <focus> <logfile>: starts the server in the background, sets $gpid
launch() {
  ( cd "$root" && JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:-} -Dmm.st05.natural.focus=$1$([ "${DIAG:-0}" = "1" ] && echo ' -Dmm.st05.natural.diag=true')" ./gradlew --no-daemon -q runSt05NaturalSampling < /dev/null > "$2" 2>&1 ) &
  gpid=$!
}

focus=""
half=$((grid / 2))
for ((i = -half; i < grid - half; i++)); do for ((j = -half; j < grid - half; j++)); do
  focus+="$((i * 256 + 128)),$((j * 256 + 128));"; done; done
focus=${focus%;}

failed_seeds=()
for seed in "$@"; do
  out="$root/build/st05-natural-sampling/$seed"; rm -rf "$out" "$run"; mkdir -p "$out/records" "$run"
  echo "eula=true" > "$run/eula.txt"
  cat > "$run/server.properties" <<PROPS
level-name=world
level-seed=$seed
online-mode=false
server-port=$((20000 + RANDOM % 20000))
view-distance=2
simulation-distance=2
spawn-monsters=false
spawn-animals=false
max-tick-time=-1
pause-when-empty-seconds=-1
enable-status=false
PROPS
  : > "$out/metrics.txt"; : > "$out/restart.txt"

  # ---- phase A: scan GRID x GRID regions, reserve, wait for the records to settle (one retry when the server produced no records at all: an infrastructure failure, not a result)
  for attempt in 1 2; do
    rm -rf "$run/world"; : > "$out/metrics.txt"
    t0=$(date +%s); launch "$focus" "$out/server_A.log"
    rec="$natural/regions"; waited=0; last=-1; stable=0; maxrss=0
    while kill -0 "$gpid" 2>/dev/null && [ "$waited" -lt "$max_wait" ]; do
      sleep 10; waited=$((waited + 10))
      n=$( (find "$rec" -name 'r_*.txt' 2>/dev/null || true) | wc -l)   # the record dir does not exist yet at first: must not trip pipefail/set -e
      # WAIT_RETRIES=1: also wait until the retries of BLOCKED_BY_UNRESOLVED decisions (rescans with a larger universe) are finished.
      # A retry rewrites an existing record, so the record count alone does not show it: count scan start/done lines in the server log instead.
      if [ "${WAIT_RETRIES:-0}" = "1" ]; then
        st=$( (grep -c 'ST05-NATURAL\] scan start' "$out/server_A.log" 2>/dev/null || true)); dn=$( (grep -cE 'ST05-NATURAL\] scan (done|failed)' "$out/server_A.log" 2>/dev/null || true))
        act="$n/${st:-0}/${dn:-0}"
        if [ "$n" -ge $((grid * grid)) ] && [ "${st:-0}" -eq "${dn:-0}" ] && [ "$act" = "$last" ]; then stable=$((stable + 10)); else stable=0; fi
        last=$act
      else
        if [ "$n" -ge $((grid * grid)) ] && [ "$n" -eq "$last" ]; then stable=$((stable + 10)); else stable=0; fi
        last=$n
      fi
      r=$(rss_kb); [ -n "${r:-}" ] && [ "$r" -gt "$maxrss" ] && maxrss=$r
      [ "$stable" -ge "$settle" ] && break
    done
    stop_server "$gpid"
    rm -rf "$out/records"; mkdir -p "$out/records"
    cp -r "$rec"/. "$out/records/" 2>/dev/null || true
    nrec=$(find "$out/records" -name 'r_*.txt' | wc -l)
    echo "phase=A attempt=$attempt seconds=$(( $(date +%s) - t0 )) max_rss_kb=$maxrss regions=$nrec timed_out=$([ "$waited" -ge "$max_wait" ] && echo true || echo false) scan_start=$( (grep -c 'ST05-NATURAL\] scan start' "$out/server_A.log" || true)) scan_done=$( (grep -c 'ST05-NATURAL\] scan done' "$out/server_A.log" || true)) retries=$( (grep -c 'retry of blocked decisions' "$out/server_A.log" || true))" >> "$out/metrics.txt"
    [ "$nrec" -gt 0 ] && break
    tail -n 60 "$out/server_A.log" > "$out/server_A.tail" 2>/dev/null || true
    echo "seed $seed: attempt $attempt produced no records (see server_A.tail)"
  done
  [ "${KEEP_CONSTRUCTION:-0}" = "1" ] && cp -r "$natural/construction" "$out/construction" 2>/dev/null || true   # local diagnosis only: journals and plans are not uploaded by CI
  if [ "$nrec" -eq 0 ]; then echo "seed $seed: FAILED, no records after two attempts" >&2; failed_seeds+=("$seed"); continue; fi

  # ---- phase B / C: build every reservation, then prove that a restart changes nothing
  reserved=$( (cat "$out"/records/r_*.txt 2>/dev/null || true) | grep -c '^RES ' || true)
  built_a=$( (grep -c 'construction id=' "$out/server_A.log" 2>/dev/null || true))
  need_b=$((reserved - ${built_a:-0})); [ "$need_b" -lt 0 ] && need_b=0
  if [ "$build" = "1" ] && [ "$reserved" -gt 0 ]; then
    # Reservations within 192 blocks of a phase-A virtual player were already built in phase A; only the others need phase B.
    bfocus=$( (cat "$out"/records/r_*.txt | awk '/^RES /{printf "%s%s,%s", (n++?";":""), $3, $4}') )
    if [ "$need_b" -gt 0 ]; then
      t0=$(date +%s); launch "$bfocus" "$out/server_B.log"; waited=0; maxrss=0
      while kill -0 "$gpid" 2>/dev/null && [ "$waited" -lt "${BUILD_WAIT:-600}" ]; do
        sleep 10; waited=$((waited + 10))
        r=$(rss_kb); [ -n "${r:-}" ] && [ "$r" -gt "$maxrss" ] && maxrss=$r
        done_n=$( (grep -c 'construction id=' "$out/server_B.log" 2>/dev/null || true))
        [ "${done_n:-0}" -ge "$need_b" ] && break
      done
      sleep 5; stop_server "$gpid"
      echo "phase=B seconds=$(( $(date +%s) - t0 )) max_rss_kb=$maxrss reserved=$reserved built_in_A=$built_a need_B=$need_b constructions_logged=$( (grep -c 'construction id=' "$out/server_B.log" || true))" >> "$out/metrics.txt"
    else
      echo "phase=B skipped reserved=$reserved built_in_A=$built_a need_B=0" >> "$out/metrics.txt"
    fi
    hb_con=$(tree_hash "$natural/construction")
    # Records that exist after phase B: a restart may ADD records (the driver scans regions near its virtual players) but must not lose a reservation or change an existing record.
    (cd "$natural/regions" && sha256sum r_*.txt) > "$out/regions_B.sha" 2>/dev/null || : > "$out/regions_B.sha"
    (cat "$natural"/regions/r_*.txt 2>/dev/null || true) | grep '^RES ' | sort -u > "$out/res_B.txt" || true

    t0=$(date +%s); launch "$bfocus" "$out/server_C.log"; waited=0
    while kill -0 "$gpid" 2>/dev/null && [ "$waited" -lt 90 ]; do sleep 10; waited=$((waited + 10)); done
    stop_server "$gpid"
    hc_con=$(tree_hash "$natural/construction")
    changed=$( (cd "$natural/regions" && sha256sum -c "$out/regions_B.sha" 2>/dev/null | grep -vc ': OK$') || true)
    (cat "$natural"/regions/r_*.txt 2>/dev/null || true) | grep '^RES ' | sort -u > "$out/res_C.txt" || true
    lost=$(comm -23 "$out/res_B.txt" "$out/res_C.txt" | wc -l)
    added=$(comm -13 "$out/res_B.txt" "$out/res_C.txt" | wc -l)
    new_files=$(( $(find "$natural/regions" -name 'r_*.txt' | wc -l) - $(wc -l < "$out/regions_B.sha") ))
    echo "phase=C seconds=$(( $(date +%s) - t0 ))" >> "$out/metrics.txt"
    {
      echo "constructions_logged_after_restart=$( (grep -c 'construction id=' "$out/server_C.log" || true))"
      echo "existing_records_changed=${changed:-0} reservations_lost_after_restart=$lost reservations_added_after_restart=$added new_records_after_restart=$new_files"
      echo "construction_hash_equal=$([ "$hb_con" = "$hc_con" ] && echo true || echo false)"
    } >> "$out/restart.txt"
  fi
  for p in A B C; do [ -f "$out/server_$p.log" ] && grep -h 'ST05-NATURAL' "$out/server_$p.log" > "$out/st05_$p.log" || true; done
  echo "seed $seed: $(find "$out/records" -name 'r_*.txt' | wc -l) region records, reserved=$reserved built_in_A=${built_a:-0}"
done
[ "${#failed_seeds[@]}" -eq 0 ] || { echo "seeds without records: ${failed_seeds[*]}" >&2; exit 1; }
