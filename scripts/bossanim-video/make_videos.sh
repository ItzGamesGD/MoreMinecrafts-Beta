#!/usr/bin/env bash
# Offline 60 fps before/after clip videos (no game). Usage:
#   scripts/bossanim-video/make_videos.sh <model-id> <before-git-ref> <outdir> [clip ...]
# Needs: node + playwright (global), three@0.160.0 (npm i three@0.160.0 in $THREE_DIR), ffmpeg.
# Left half of every video = <before-git-ref>, right half = the working tree; each half shows a 3/4 and a side view.
set -euo pipefail
MODEL=${1:?model id, e.g. piglin_forgemaster}; REF=${2:?git ref for "before"}; OUT=${3:?output dir}; shift 3
ROOT=$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)
THREE_DIR=${THREE_DIR:-$ROOT/node_modules}
export THREE_MIN=${THREE_MIN:-$THREE_DIR/three/build/three.min.js}
export FRAMES_FPS=${FRAMES_FPS:-60}
SRC=tools/bbmodel/source/$MODEL.bbmodel
mkdir -p "$OUT/before" "$OUT/after"
git -C "$ROOT" show "$REF:$SRC" > "$OUT/before.bbmodel"
node "$ROOT/tools/bbmodel/preview_animations.js" "$OUT/before.bbmodel" "$OUT/before" "$@"
node "$ROOT/tools/bbmodel/preview_animations.js" "$ROOT/$SRC" "$OUT/after" "$@"
for dir in "$OUT"/after/*/; do
  clip=$(basename "$dir")
  [ -d "$OUT/before/$clip" ] || continue
  ffmpeg -y -loglevel error -framerate "$FRAMES_FPS" -i "$OUT/before/$clip/%05d.png" -framerate "$FRAMES_FPS" -i "$OUT/after/$clip/%05d.png" \
    -filter_complex "[0:v]drawbox=x=0:y=0:w=iw:h=24:color=black@0.6:t=fill,drawbox=x=0:y=0:w=2:h=ih:color=white@0.3:t=fill[a];[1:v]drawbox=x=0:y=0:w=iw:h=24:color=black@0.6:t=fill[b];[a][b]hstack=inputs=2,format=yuv420p" \
    -c:v libx264 -crf 20 "$OUT/${MODEL}_${clip}_before_after.mp4"
done
echo "wrote $OUT/*_before_after.mp4 (left: before, right: after)"
