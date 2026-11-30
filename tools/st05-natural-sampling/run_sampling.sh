#!/usr/bin/env bash
# ST-05 natural generation: reservation sampling over many seeds (Stage 3 of the staged handoff).
# Usage: run_sampling.sh <seed>...        env: GRID (default 3, GRID x GRID regions scanned), SETTLE (default 90 s with no new record), MAX_WAIT (default 3600 s)
# Runs the normal dedicated server (runServer, NOT a gametest/probe server) with virtual players (-Dmm.st05.natural.focus) at the centres of a GRID x GRID block of
# 256-block ownership regions, waits until the per-region decision records stop changing, stops the server and copies the records.
# Output: build/st05-natural-sampling/<seed>/records/r_*.txt and server.log. Aggregate with aggregate.py. Requires JAVA_HOME = JDK 25.
# STATUS: written but NOT yet validated end to end (see docs/st05/ST05_NATURAL_SAMPLING_PLAN.md).
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
grid=${GRID:-3}; settle=${SETTLE:-90}; max_wait=${MAX_WAIT:-3600}
run="$root/build/st05-natural-sampling/run"
[ $# -ge 1 ] || { echo "usage: $0 <seed>..."; exit 2; }
focus=""
half=$((grid / 2))
for ((i = -half; i < grid - half; i++)); do for ((j = -half; j < grid - half; j++)); do
  focus+="$((i * 256 + 128)),$((j * 256 + 128));"; done; done
focus=${focus%;}
trap 'pkill -TERM -f "fabric.dli.config=.*loom-cache" || true' EXIT   # never leave an orphan server behind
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
  fifo="$out/stdin.fifo"; mkfifo "$fifo"
  ( cd "$root" && JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:-} -Dmm.st05.natural.focus=$focus" ./gradlew --no-daemon -q runSt05NaturalSampling < "$fifo" > "$out/server.log" 2>&1 ) &
  gpid=$!
  exec 3> "$fifo"
  rec="$run/world/data/moreminecrafts-st05/natural/regions"
  waited=0; last=-1; stable=0
  while kill -0 "$gpid" 2>/dev/null && [ "$waited" -lt "$max_wait" ]; do
    sleep 10; waited=$((waited + 10))
    n=$( (find "$rec" -name 'r_*.txt' 2>/dev/null || true) | wc -l)   # the record dir does not exist yet at first: must not trip pipefail/set -e
    if [ "$n" -ge $((grid * grid)) ] && [ "$n" -eq "$last" ]; then stable=$((stable + 10)); else stable=0; fi
    last=$n
    [ "$stable" -ge "$settle" ] && break
  done
  # Loom's runServer does not forward stdin to the server, so stop it with SIGTERM (Minecraft's shutdown hook saves the world).
  exec 3>&-
  pkill -TERM -f "fabric.dli.config=.*loom-cache" || true
  wait "$gpid" 2>/dev/null || true
  cp -r "$rec"/. "$out/records/" 2>/dev/null || echo "seed $seed: NO RECORDS (see $out/server.log)"
  rm -f "$fifo"; echo "seed $seed: $(find "$out/records" -name 'r_*.txt' | wc -l) region records, waited ${waited}s"
done
