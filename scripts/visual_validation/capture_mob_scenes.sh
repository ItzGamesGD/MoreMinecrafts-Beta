#!/usr/bin/env bash
# Builds the flat stage and captures one in-game screenshot per mob (front / three-quarter / back, side by side).
# Requires a running visual-validation test server (RCON_PASSWORD exported). Usage: capture_mob_scenes.sh <results dir> [mob id...]
set -uo pipefail
RESULTS_DIR="${1:-mob-capture-results}"; shift || true
# mob id | x of the three golems | z of the mobs | z of the camera player
SPECS=(
  "basalt_colossus_golem|-3.5 0.5 4.5|8.5|13.5"
  "magma_wyrm_guard|-4.5 0.5 5.5|7.5|14.5"
  "abyssal_crab_juggernaut|-6.5 0.5 7.5|6.5|15.5"
  "crimson_pyre_executioner|-3.5 0.5 4.5|8.5|13.5"
  "abyssal_trident_guard|-3.5 0.5 4.5|8.5|13.5"
  "magma_core_siege_golem|-5 0.5 6|8.5|15"
  "coral_crested_harpooner|-3.5 0.5 4.5|8.5|13.5"
  "ember_blaze_hound|-4 0.5 5|8|14"
)
mkdir -p "$RESULTS_DIR"
python3 scripts/visual_validation/rcon.py \
  "setworldspawn 0 64 12" "forceload add -16 -16 16 20" "time set noon" "weather clear 1000000" \
  "fill -16 63 -16 16 63 20 minecraft:smooth_stone" "fill -16 64 -16 16 80 20 minecraft:air" \
  "fill -16 64 -16 16 70 -16 minecraft:stone_bricks"
sleep 3
for spec in "${SPECS[@]}"; do
  IFS='|' read -r mob xs mz pz <<< "$spec"
  if [ "$#" -gt 0 ] && [[ ! " $* " == *" $mob "* ]]; then continue; fi
  read -r x1 x2 x3 <<< "$xs"
  python3 scripts/visual_validation/rcon.py \
    "kill @e[type=!minecraft:player]" "kill @e[type=minecraft:item]" \
    "summon moreminecrafts:$mob $x1 64 $mz {NoAI:1b,PersistenceRequired:1b,Silent:1b,Rotation:[40f,0f]}" \
    "summon moreminecrafts:$mob $x2 64 $mz {NoAI:1b,PersistenceRequired:1b,Silent:1b,Rotation:[0f,0f]}" \
    "summon moreminecrafts:$mob $x3 64 $mz {NoAI:1b,PersistenceRequired:1b,Silent:1b,Rotation:[180f,0f]}"
  sleep 2
  rm -rf run/screenshots
  printf 'guiScale:2\ntutorialStep:none\nlang:en_us\n' > run/options.txt
  bash scripts/visual_validation/capture_mob_models.sh "$RESULTS_DIR" 127.0.0.1:25565 "MobCapture" "${mob}.png" "0.5 64 $pz" \
    || echo "capture failed for $mob"
done
