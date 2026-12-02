#!/usr/bin/env bash
# One screenshot per mob with each scripted action frozen at a progress percent, side by side (left = action 1).
# Needs a running visual-validation test server (RCON_PASSWORD exported).
# Usage: capture_mob_poses.sh <results dir> [percent] [mob id...]
set -uo pipefail
RESULTS_DIR="${1:-mob-capture-results}"; PCT="${2:-50}"; shift 2 || true
# mob id | action count | spacing | z of the mobs | z of the camera player
SPECS=(
  "basalt_colossus_golem|5|5|4|13.5"
  "magma_wyrm_guard|5|5.5|4|14"
  "abyssal_crab_juggernaut|5|6.5|4|15.5"
  "crimson_pyre_executioner|5|4|4|11"
  "abyssal_trident_guard|5|3.5|4|11"
  "magma_core_siege_golem|5|5|4|13.5"
  "coral_crested_harpooner|2|3.5|4|11"
  "ember_blaze_hound|3|4|4|11"
  "armored_leviathan_lamprey|5|4|4|12"
)
mkdir -p "$RESULTS_DIR"
python3 scripts/visual_validation/rcon.py \
  "setworldspawn 0 64 12" "forceload add -20 -20 20 24" "time set noon" "weather clear 1000000" \
  "fill -20 63 -20 20 63 24 minecraft:smooth_stone" "fill -20 64 -20 20 80 24 minecraft:air" \
  "fill -20 64 -20 20 70 -20 minecraft:stone_bricks"
sleep 3
for spec in "${SPECS[@]}"; do
  IFS='|' read -r mob n sp mz pz <<< "$spec"
  if [ "$#" -gt 0 ] && [[ ! " $* " == *" $mob "* ]]; then continue; fi
  cmds=("kill @e[type=!minecraft:player]" "kill @e[type=minecraft:item]")
  for i in $(seq 1 "$n"); do
    x="$(python3 -c "print(0.5 + $sp * ($i - 1 - ($n - 1) / 2))")"
    cmds+=("summon moreminecrafts:$mob $x 64 $mz {NoAI:1b,PersistenceRequired:1b,Silent:1b,Rotation:[50f,0f],Tags:[pose$i]}")
  done
  python3 scripts/visual_validation/rcon.py "${cmds[@]}"
  sleep 1
  cmds=()
  for i in $(seq 1 "$n"); do cmds+=("mmelite pose @e[type=moreminecrafts:$mob,tag=pose$i] $i $PCT"); done
  python3 scripts/visual_validation/rcon.py "${cmds[@]}"
  sleep 2
  rm -rf run/screenshots
  printf 'guiScale:2\ntutorialStep:none\nlang:en_us\n' > run/options.txt
  bash scripts/visual_validation/capture_mob_models.sh "$RESULTS_DIR" 127.0.0.1:25565 "MobCapture" "${mob}_poses.png" "0.5 64 $pz" \
    || echo "capture failed for $mob"
done
