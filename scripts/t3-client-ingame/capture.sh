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

start_ms=$(cat "$OUT/recording-start-ms" 2>/dev/null || echo 0)

# Caption in the top-left corner: weapon and skill name from each T3_CLIENT_LABEL marker until the next caption or
# the end of the weapon's segment (owner 2026-12-17). The captions are burnt into full.mp4, so the clips carry them too.
# Needs a font with Hangul glyphs (fonts-noto-cjk in CI); without one the video stays uncaptioned.
font="${CAPTION_FONT:-$(fc-match -f '%{file}' ':lang=ko' 2>/dev/null || true)}"
if [[ -s "$OUT/full.mp4" && -n "$font" && -f "$font" ]] && grep -q 'T3_CLIENT_LABEL ' "$OUT/client.log"; then
  mkdir -p "$OUT/captions"
  python3 - "$OUT/client.log" "$start_ms" "$OUT/captions" "$font" > "$OUT/captions/filter.txt" <<'PY'
import re, sys
log, start, folder, font = sys.argv[1], int(sys.argv[2]), sys.argv[3], sys.argv[4]
labels, ends = [], []
for line in open(log, encoding='utf-8', errors='replace'):
    m = re.search(r'T3_CLIENT_LABEL (\d+) (.+)$', line)
    if m:
        labels.append((int(m.group(1)), m.group(2).strip()))
    m = re.search(r'T3_CLIENT_SEGMENT_END [a-z_]+ (\d+)', line)
    if m:
        ends.append(int(m.group(1)))
filters = []
for i, (at, text) in enumerate(labels):
    stops = [e for e in ends if e > at] + ([labels[i + 1][0]] if i + 1 < len(labels) else [])
    until = min(stops) if stops else at + 60000
    path = f'{folder}/{i:02d}.txt'
    open(path, 'w', encoding='utf-8').write(text)
    a, b = (at - start) / 1000, (until - start) / 1000
    filters.append(f"drawtext=fontfile='{font}':textfile='{path}':x=16:y=16:fontsize=30:fontcolor=white"
                   f":box=1:boxcolor=black@0.55:boxborderw=8:enable='between(t,{a:.2f},{b:.2f})'")
print(',\n'.join(filters) if filters else 'null')
PY
  if ffmpeg -nostdin -loglevel error -y -i "$OUT/full.mp4" -filter_script:v "$OUT/captions/filter.txt" \
      -c:v libx264 -preset veryfast -pix_fmt yuv420p "$OUT/full-captioned.mp4"; then
    mv "$OUT/full-captioned.mp4" "$OUT/full.mp4"
  else
    echo "captions failed; video left uncaptioned" | tee -a "$OUT/ffmpeg.log"
  fi
fi

# One clip per weapon from the wall-clock markers the test prints.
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
  echo "captions=$(find "$OUT/captions" -name '*.txt' ! -name filter.txt 2>/dev/null | wc -l)"
} | tee "$OUT/summary.txt"
[[ $status -eq 0 ]] && grep -q T3_CLIENT_INGAME_COMPLETE "$OUT/client.log"
