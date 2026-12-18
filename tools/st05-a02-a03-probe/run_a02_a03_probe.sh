#!/usr/bin/env bash
# ST-05 isolated A02/A03 feasibility probe runner.
# Runs four independent MC 26.3 JVMs per seed:
#   1. a02-order   (fresh world; plan-time getBaseColumn in 4 traversal orders)
#   2. a03-prepare (fresh world; SHA-256 plan-before-write + fault fixtures)
#   3. a03-restart (second JVM on a03-prepare world; recovery, quarantine, idempotent replay, A02 digest)
#   4. a03-reload  (third JVM on saved world; zero-write reload, fluid observability, A02 digest)
#
# Usage:
#   bash tools/st05-a02-a03-probe/run_a02_a03_probe.sh "<comma-separated-seeds>" [region_radius] [min_separation]
set -euo pipefail

SEEDS_CSV="${1:-7001,7002,7003}"
REGION_RADIUS="${2:-1}"
MIN_SEPARATION="${3:-256}"
# Q09 measurement profile (A = current design values; B/C = relaxation candidates). Results go to results/<profile>/<seed>.
PROFILE="${PROFILE:-A}"
case "$PROFILE" in A|B|C|D|E) ;; *) echo "ERROR: PROFILE must be A, B, C, D or E (got $PROFILE)" >&2; exit 2 ;; esac

if [ "$MIN_SEPARATION" -lt 256 ]; then
  echo "ERROR: Minimum separation must never be relaxed below 256 blocks (got $MIN_SEPARATION)" >&2
  exit 2
fi

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
RUN_DIR="$ROOT/build/st05-a02-a03-probe/run"
RES_ROOT="$ROOT/build/st05-a02-a03-probe/results/$PROFILE"
LOG_ROOT="$ROOT/build/st05-a02-a03-probe/logs/$PROFILE"
mkdir -p "$RUN_DIR" "$RES_ROOT" "$LOG_ROOT"
printf 'eula=true\n' > "$RUN_DIR/eula.txt"

write_props() {
  local seed="$1"
  local level_name="$2"
  cat > "$RUN_DIR/server.properties" <<PROPS
level-name=$level_name
level-seed=$seed
online-mode=false
server-port=$((25000 + RANDOM % 15000))
view-distance=2
simulation-distance=2
spawn-monsters=false
spawn-animals=false
max-tick-time=-1
enable-status=false
PROPS
}

run_jvm() {
  local seed="$1"
  local mode="$2"
  local level_name="$3"
  local out_file="$RES_ROOT/$seed/$mode.json"
  local store_dir="$RES_ROOT/$seed/a03-journal"
  local log_file="$LOG_ROOT/$seed-$mode.log"
  mkdir -p "$RES_ROOT/$seed"
  write_props "$seed" "$level_name"

  (
    cd "$ROOT"
    JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:-} -Dmm.st05.a02a03.out=$out_file -Dmm.st05.a02a03.mode=$mode -Dmm.st05.a02a03.regionRadius=$REGION_RADIUS -Dmm.st05.a02a03.minSeparation=$MIN_SEPARATION -Dmm.st05.a02a03.store=$store_dir -Dmm.st05.a02a03.profile=$PROFILE" \
      timeout "${PROBE_TIMEOUT:-1800}" ./gradlew --no-daemon ${GRADLE_ARGS:-} runSt05A02A03Probe -q > "$log_file" 2>&1
  ) || {
    echo "FAILED seed=$seed mode=$mode (see $log_file)" >&2
    tail -n 40 "$log_file" >&2 || true
    exit 1
  }
  test -s "$out_file"
}

RUN_STAMP="$(date +%s)"
IFS=',' read -r -a SEED_LIST <<< "$SEEDS_CSV"
for raw_seed in "${SEED_LIST[@]}"; do
  seed="$(echo "$raw_seed" | tr -d '[:space:]')"
  [ -z "$seed" ] && continue
  echo "=== Running ST-05 A02/A03 isolated probe for seed=$seed profile=$PROFILE (region_radius=$REGION_RADIUS, min_separation=$MIN_SEPARATION) ==="
  run_jvm "$seed" "a02-order"   "world_${seed}_a02_${RUN_STAMP}"
  a03_world="world_${seed}_a03_${RUN_STAMP}"
  run_jvm "$seed" "a03-prepare" "$a03_world"
  run_jvm "$seed" "a03-restart" "$a03_world"
  run_jvm "$seed" "a03-reload"  "$a03_world"
done

echo "All seeds completed: $SEEDS_CSV"
