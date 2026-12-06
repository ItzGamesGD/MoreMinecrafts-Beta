#!/usr/bin/env bash
set -euo pipefail

# Mob model capture: same client/Xvfb harness as capture_client.sh, but no progression UI journey.
# Usage: capture_mob_models.sh <results dir> <server address> <username> <output png name> [player x y z]
RESULTS_DIR="${1:-visual-validation-results}"
SERVER_ADDRESS="${2:-127.0.0.1:25565}"
VISUAL_USERNAME="${3:-MobCapture}"
OUTPUT_NAME="${4:-mob-capture.png}"
PLAYER_POS="${5:-0.5 64 12.5}"
mkdir -p "$RESULTS_DIR"

xvfb-run -a -s "-screen 0 1280x720x24 +extension GLX +render -noreset" env VISUAL_OUTPUT_NAME="$OUTPUT_NAME" VISUAL_PLAYER_POS="$PLAYER_POS" VISUAL_RESULTS_DIR="$RESULTS_DIR" VISUAL_SERVER_ADDRESS="$SERVER_ADDRESS" VISUAL_USERNAME="$VISUAL_USERNAME" bash -euo pipefail -c '
  results_dir="$VISUAL_RESULTS_DIR"
  server_address="$VISUAL_SERVER_ADDRESS"
  username="$VISUAL_USERNAME"
  client_log="$results_dir/client.log"
  source scripts/visual_validation/x11_input.sh
  export LIBGL_ALWAYS_SOFTWARE=1
  export MESA_LOADER_DRIVER_OVERRIDE=llvmpipe
  vulkan_icd=""
  if [ -d /usr/share/vulkan/icd.d ]; then
    vulkan_icd="$(find /usr/share/vulkan/icd.d -maxdepth 1 -name "lvp_icd*.json" -print -quit)"
  fi
  if [ -n "$vulkan_icd" ]; then
    export VK_ICD_FILENAMES="$vulkan_icd"
  fi
  export MOREMINECRAFTS_VISUAL_VALIDATION=1
  export MOREMINECRAFTS_VISUAL_SERVER_ADDRESS="$server_address"
  # The 26.3 SDL client creates an x11 top-level window. Physical OS-input testing is opt-in
  # (MOREMINECRAFTS_VISUAL_SELECTOR_PHYSICAL=1) and runs as its own session; otherwise the in-client
  # Screen callback journey captures the progression screens.

  openbox --sm-disable > "$results_dir/openbox.log" 2>&1 &
  window_manager_pid=$!
  sleep 2
  echo "Xvfb display=$DISPLAY window_manager_pid=$window_manager_pid" | tee -a "$client_log"

  setsid timeout "${MOREMINECRAFTS_CLIENT_TIMEOUT:-240}s" ./gradlew -I scripts/visual_validation/visual-validation.init.gradle runClient --args="--width 1280 --height 720 --username $username" > "$client_log" 2>&1 &
  client_pid=$!

  stop_client() {
    kill -TERM -- "-$client_pid" 2>/dev/null || true
    wait "$client_pid" 2>/dev/null || true
    kill "$window_manager_pid" 2>/dev/null || true
    wait "$window_manager_pid" 2>/dev/null || true
  }
  # Which X server and windows the live client JVM actually uses (any map state), for runners where the
  # client window is missing from this Xvfb.
  describe_client_x11() {
    local jvm_pid jvm_args
    echo "Client JVM X11 state (DISPLAY=$DISPLAY):"
    for jvm_pid in $(pgrep -x java 2>/dev/null || true); do
      jvm_args="$(tr "\0" " " < "/proc/$jvm_pid/cmdline" 2>/dev/null || true)"
      case "$jvm_args" in *KnotClient*|*devlaunchinjector*) ;; *) continue ;; esac
      echo "client_jvm pid=$jvm_pid env: $(tr "\0" "\n" < "/proc/$jvm_pid/environ" 2>/dev/null | grep -E "^(DISPLAY|XAUTHORITY|WAYLAND_DISPLAY|XDG_SESSION_TYPE|XDG_RUNTIME_DIR|SDL_[A-Z_]*)=" | tr "\n" " ")"
      echo "client_jvm pid=$jvm_pid windows_any_state: $(xdotool search --pid "$jvm_pid" 2>/dev/null | tr "\n" " ")"
    done
    echo "X11 sockets: $(ls /tmp/.X11-unix 2>&1 | tr "\n" " ") locks: $(ls /tmp/.X*-lock 2>&1 | tr "\n" " ")"
    ps -eo pid,ppid,args | grep -E "[X]vfb|[o]penbox" || true
  }

  collect_x11_diagnostics() {
    for screenshot in run/screenshots/*.png; do
      if [ -s "$screenshot" ]; then cp "$screenshot" "$results_dir/$(basename "$screenshot")"; fi
    done
    if command -v xwininfo >/dev/null 2>&1; then
      xwininfo -root -tree > "$results_dir/x11-window-tree.txt" 2>&1 || true
    fi
    {
      echo "DISPLAY=$DISPLAY"
      echo "X11 root:"
      xwininfo -root -int 2>&1 || true
      echo "Active window: $(xdotool getactivewindow 2>&1 || true)"
      echo "Focused window: $(xdotool getwindowfocus 2>&1 || true)"
      echo "Root active property: $(xprop -root _NET_ACTIVE_WINDOW 2>&1 || true)"
      echo "Visible X11 windows (id, name, WM_CLASS, PID, process, geometry):"
      for candidate in $(xdotool search --onlyvisible --name ".*" 2>/dev/null || true); do
        candidate_name="$(xdotool getwindowname "$candidate" 2>&1 || true)"
        candidate_class="$(x11_window_property "$candidate" WM_CLASS)"
        candidate_pid="$(x11_window_property "$candidate" _NET_WM_PID)"
        candidate_process="$(ps -p "$candidate_pid" -o comm= 2>/dev/null || true)"
        candidate_geometry="$(xdotool getwindowgeometry --shell "$candidate" 2>&1 || true)"
        printf "id=%s name=%q wm_class=%q pid=%q process=%q geometry=%q\n" \
          "$candidate" "$candidate_name" "$candidate_class" "$candidate_pid" "$candidate_process" "$candidate_geometry"
      done
      describe_client_x11
      echo "Recent Minecraft client log:"
      tail -n 160 "$client_log" 2>&1 || true
    } > "$results_dir/x11-input-diagnostics.txt" 2>&1
    if command -v glxinfo >/dev/null 2>&1; then
      glxinfo -B > "$results_dir/graphics-backend.txt" 2>&1 || true
    fi
    if command -v vulkaninfo >/dev/null 2>&1; then
      vulkaninfo --summary > "$results_dir/vulkan-backend.txt" 2>&1 || true
    fi
  }
  trap "collect_x11_diagnostics; stop_client" EXIT

  fail_selector_input() {
    echo "SELECTOR_PHYSICAL_INPUT_FAILED reason=$*" | tee -a "$client_log"
    collect_x11_diagnostics
    cat "$results_dir/x11-input-diagnostics.txt"
    exit 1
  }

  joined=0
  for attempt in $(seq 1 90); do
    if grep -Fq "VISUAL_VALIDATION_PLAYER_JOINED" "$client_log"; then
      joined=1
      break
    fi
    if ! kill -0 "$client_pid" 2>/dev/null; then
      cat "$client_log"
      echo "Minecraft client exited before the test-world readiness signal."
      exit 1
    fi
    sleep 2
  done
  if [ "$joined" -ne 1 ]; then
    cat "$client_log"
    echo "Timed out waiting for the client to join the test world."
    exit 1
  fi

  python3 scripts/visual_validation/rcon.py \
    "gamemode creative $username" \
    "tp $username $VISUAL_PLAYER_POS"

  ready=0
  for attempt in $(seq 1 60); do
    if grep -Fq "VISUAL_VALIDATION_WORLD_READY" "$client_log"; then
      ready=1
      break
    fi
    sleep 2
  done
  if [ "$ready" -ne 1 ]; then
    cat "$client_log"
    echo "Timed out waiting for the test-world readiness signal after teleport."
    exit 1
  fi

  capture_done=0
  for attempt in $(seq 1 90); do
    if grep -Fq "VISUAL_CAPTURE_WRITTEN" "$client_log"; then
      capture_done=1
      break
    fi
    if grep -Fq "VISUAL_CAPTURE_FAILED" "$client_log"; then
      cat "$client_log"
      echo "Minecraft native screenshot capture reported failure."
      exit 1
    fi
    if ! kill -0 "$client_pid" 2>/dev/null; then
      cat "$client_log"
      echo "Minecraft client exited before native screenshot capture completed."
      exit 1
    fi
    sleep 1
  done
  if [ "$capture_done" -ne 1 ]; then
    collect_x11_diagnostics
    cat "$client_log"
    echo "Timed out waiting for VISUAL_CAPTURE_WRITTEN or VISUAL_CAPTURE_FAILED."
    exit 1
  fi

  screenshot="$(sed -n "s/.*VISUAL_CAPTURE_WRITTEN path=//p" "$client_log" | tail -n 1 | sed "s/ bytes=.*//")"
  if [ -z "$screenshot" ] || [ ! -s "$screenshot" ]; then
    cat "$client_log"
    echo "Client-reported native screenshot path does not exist: $screenshot"
    exit 1
  fi
  cp "$screenshot" "$results_dir/$VISUAL_OUTPUT_NAME"
  printf "Minecraft native Screenshot.grab via mainRenderTarget\nsource=%s\n" "$screenshot" > "$results_dir/capture-source.txt"
  echo "Copied native Minecraft screenshot from $screenshot" | tee -a "$client_log"
  describe_client_x11 | tee -a "$results_dir/x11-client-state.txt"


  collect_x11_diagnostics
  stop_client
  trap - EXIT
'
