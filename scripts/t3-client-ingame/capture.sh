#!/usr/bin/env bash
# T3 in-game test through a real client (T3ClientInGameTest) with screenshots and a screen recording cut into one
# clip per weapon. Used by .github/workflows/t3-client-ingame.yml; also runs locally (needs xvfb, openbox, ffmpeg).
# Output: t3-client-results/ (client.log, screenshots/*.png, full.mp4, clips/<weapon>.mp4, summary.txt).
set -euo pipefail
OUT="${OUT:-t3-client-results}"
WIDTH="${WIDTH:-1280}"
HEIGHT="${HEIGHT:-720}"
rm -rf build/run/clientGameTest/screenshots
mkdir -p "$OUT/screenshots" "$OUT/clips"
OUT="$(cd "$OUT" && pwd)"

# Only this client test runs (the other client tests have their own workflows); the file is restored on exit.
MOD_JSON=src/gametest/resources/fabric.mod.json
cp "$MOD_JSON" "$OUT/fabric.mod.json.orig"
restore() { cp "$OUT/fabric.mod.json.orig" "$MOD_JSON"; rm -f "$OUT/fabric.mod.json.orig"; }
trap restore EXIT
python3 - "$MOD_JSON" <<'PY'
import json, sys
p = sys.argv[1]
d = json.load(open(p))
d['entrypoints']['fabric-client-gametest'] = ['dev.itzgamesgd.moreminecrafts.special.t3.T3ClientInGameTest']
open(p, 'w').write(json.dumps(d, indent=2) + '\n')
PY

export LIBGL_ALWAYS_SOFTWARE=1 MESA_LOADER_DRIVER_OVERRIDE=llvmpipe
export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:-} -Dmoreminecrafts.t3.client=true -Dmm.st05.natural=false"
icd=$(find /usr/share/vulkan/icd.d -name 'lvp_icd*.json' -print -quit 2>/dev/null || true)
if [[ -n "$icd" ]]; then export VK_ICD_FILENAMES="$icd"; fi
export OUT WIDTH HEIGHT
status=0
xvfb-run -a -s "-screen 0 ${WIDTH}x${HEIGHT}x24 +extension GLX +render -noreset" bash -euo pipefail -c '
  if command -v openbox >/dev/null; then openbox --sm-disable > "$OUT/openbox.log" 2>&1 & fi
  date +%s%3N > "$OUT/recording-start-ms"
  ffmpeg -nostdin -loglevel error -y -f x11grab -framerate 20 -video_size "${WIDTH}x${HEIGHT}" -i "$DISPLAY" \
    -c:v libx264 -preset veryfast -pix_fmt yuv420p "$OUT/full.mp4" > "$OUT/ffmpeg.log" 2>&1 &
  ffmpeg_pid=$!
  set +e
  timeout "${CLIENT_TIMEOUT:-1800}" ./gradlew runClientGameTest --args="--width $WIDTH --height $HEIGHT" --no-daemon --max-workers=2 > "$OUT/client.log" 2>&1
  code=$?
  set -e
  kill -INT "$ffmpeg_pid" 2>/dev/null || true
  wait "$ffmpeg_pid" 2>/dev/null || true
  exit $code
' || status=$?

{ find build/run -path '*/screenshots/*t3-*.png' -print 2>/dev/null || true; } \
  | while read -r f; do cp "$f" "$OUT/screenshots/"; done

# One clip per weapon from the wall-clock markers the test prints.
start_ms=$(cat "$OUT/recording-start-ms" 2>/dev/null || echo 0)
if [[ -s "$OUT/full.mp4" ]]; then
  { grep -o 'T3_CLIENT_SEGMENT_START [a-z_]* [0-9]*' "$OUT/client.log" || true; } | while read -r _ weapon begin; do
    end=$({ grep -o "T3_CLIENT_SEGMENT_END $weapon [0-9]*" "$OUT/client.log" || true; } | awk '{print $3}' | head -1)
    [[ -z "$end" ]] && end=$((begin + 120000))
    ss=$(awk -v b="$begin" -v s="$start_ms" 'BEGIN{v=(b-s)/1000-1; if(v<0)v=0; printf "%.2f", v}')
    dur=$(awk -v b="$begin" -v e="$end" 'BEGIN{printf "%.2f", (e-b)/1000+2}')
    ffmpeg -nostdin -loglevel error -y -ss "$ss" -i "$OUT/full.mp4" -t "$dur" -c:v libx264 -preset veryfast \
      -pix_fmt yuv420p "$OUT/clips/$weapon.mp4" || true
  done
fi

{
  echo "exit=$status"
  grep -E 'T3_CLIENT_(SKILL_OK|DAMAGE_OK|WEAPON_OK|INGAME_COMPLETE|SERVER_CLOCK)' "$OUT/client.log" || true
  echo "screenshots=$(find "$OUT/screenshots" -name '*.png' | wc -l)"
  echo "clips=$(find "$OUT/clips" -name '*.mp4' | wc -l)"
} | tee "$OUT/summary.txt"
[[ $status -eq 0 ]] && grep -q T3_CLIENT_INGAME_COMPLETE "$OUT/client.log"
