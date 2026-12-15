#!/usr/bin/env bash
# Video sequences (frames + MP4) of the Phase 3/4 bosses in the real client: Crying Obsidian Rift-Weaver,
# Soul-Lantern Ferryman and the Hydrothermal Prismarine Sea Dragon (skeleton/swim only). Each skill is started with
# the operator-only /mmmob command against an immobile, very durable iron golem that the boss is provoked to target.
# The viewer is a spectator. Boss stats are provisional test values; these clips show motion and effects only.
set -euo pipefail
OUT=${OUT:-phase34-boss-results}
export OUT
EV="$OUT/sequence-events.log"
V=MobViewer
G='@e[type=minecraft:iron_golem,tag=mob_target,limit=1]'
rcon() { python3 scripts/visual_validation/rcon.py "$@" >> "$EV"; }
mark() { printf '%s %s\n' "$(date -u +%Y-%m-%dT%H:%M:%S.%NZ)" "$*" >> "$EV"; }
record() { mark "BEGIN $1"; python3 scripts/three-mob-video/sequence_frames.py "$1" "$2"; rm -f "$OUT/sequences/$1"/frame-*.png; mark "END $1"; }
cam() { # cam x y z target_x target_y target_z
  read -r yaw pitch < <(python3 -c "import math;dx=$4-($1);dz=$6-($3);dy=$5-($2+1.62);print(f'{math.degrees(math.atan2(-dx,dz)):.1f} {math.degrees(-math.atan2(dy,math.hypot(dx,dz))):.1f}')")
  rcon "tp $V $1 $2 $3 $yaw $pitch"
}
clear_scene() {
  rcon 'kill @e[type=moreminecrafts:crying_obsidian_rift_weaver]' 'kill @e[type=moreminecrafts:soul_lantern_ferryman]' \
    'kill @e[type=moreminecrafts:hydrothermal_prismarine_sea_dragon]' 'kill @e[type=moreminecrafts:rift_weaver_arm]' \
    'kill @e[type=moreminecrafts:ferryman_skull]' 'kill @e[type=moreminecrafts:sea_dragon_orb]' 'kill @e[type=minecraft:iron_golem]' 'kill @e[type=minecraft:skeleton]' \
    'kill @e[type=moreminecrafts:abyssal_diving_bell_automaton]' 'kill @e[type=moreminecrafts:coral_crested_harpooner]' 'kill @e[type=minecraft:cow]' \
    'kill @e[type=minecraft:pig]' 'kill @e[type=minecraft:enderman]' 'kill @e[type=minecraft:item]' \
    'kill @e[type=minecraft:experience_orb]'
  sleep 1.5
}
golem() { # golem x z
  rcon "summon minecraft:iron_golem $1 64 $2 {NoAI:1b,PersistenceRequired:1b,Silent:1b,Tags:[\"mob_target\"]}" \
    "attribute $G minecraft:max_health base set 1000" "data merge entity $G {Health:1000.0f}" \
    "attribute $G minecraft:knockback_resistance base set 1"
}
boss() { # boss <id> x z yaw
  rcon "summon moreminecrafts:$1 $2 64 $3 {PersistenceRequired:1b,Rotation:[$4f,0f],Tags:[\"boss_seq\"]}"
  sleep 0.5
  rcon "execute positioned $2 64 $3 run mmmob scripted true"
}
B='@e[tag=boss_seq,limit=1]'
provoke() { mark PROVOKE; rcon "damage $B 0.5 minecraft:mob_attack by $G"; sleep 0.5; }
skill() { # skill <name> (aimed at the golem)
  mark "SKILL $1"; rcon "execute at $G run mmmob skill $1"
}

rcon "gamemode spectator $V" 'time set noon' 'weather clear' 'fill -24 64 -24 24 90 24 minecraft:air' \
  'fill -24 63 -24 24 63 24 minecraft:polished_blackstone'
clear_scene

# ---------------------------------------------------------------- Crying Obsidian Rift-Weaver (8.6 blocks)
boss crying_obsidian_rift_weaver 0.5 -4.5 0; golem 0.5 4.5; provoke
cam 13.0 70 6.0 0.5 68 -2.0; sleep 2; record rift-idle-three-quarter 4
cam 16.0 68 0.0 0.5 67 0.0; sleep 1
skill attack_arm_strike; record rift-arm-strike 3
sleep 1; skill skill_arm_lasers; record rift-arm-lasers 5.5
sleep 1; skill skill_eye_laser; record rift-eye-laser 3.5
cam 14.0 74 14.0 0.5 66 0.5; sleep 1
skill skill_teleport_barrage; record rift-teleport-barrage-and-blast 10
rcon "tp $B 0.5 64 -4.5"; sleep 1
cam 16.0 68 0.0 0.5 67 0.0; sleep 1
skill skill_blink; record rift-blink 2.5
rcon "tp $B 0.5 64 -4.5"; sleep 1
rcon 'summon minecraft:pig 3.5 64 2.5 {NoAI:1b,Silent:1b}' 'summon minecraft:pig -2.5 64 3.5 {NoAI:1b,Silent:1b}' \
  'summon minecraft:enderman 4.5 64 -1.5 {NoAI:1b,Silent:1b,PersistenceRequired:1b}'
cam 13.0 69 9.0 0.5 66 1.0; sleep 1
skill skill_gravity_warp; record rift-gravity-warp-lift 6.5
# Hitting the detached arms lowers the shared gauge (particle burst + glass sound at each of the 3 stages).
cam 9.0 69 -2.0 0.5 68 -4.5; sleep 1
( for i in 1 2 3; do sleep 0.8; mark "ARM_HIT $i"; rcon "damage @e[type=moreminecrafts:rift_weaver_arm,limit=1,sort=random] 25 minecraft:mob_attack by $G"; done ) & act=$!
record rift-arm-gauge-stages 3.5; wait "$act"
cam 13.0 70 6.0 0.5 68 -2.0; sleep 1
( sleep 0.5; mark DEATH; rcon "damage $B 10000 minecraft:generic" ) & act=$!
record rift-death 4; wait "$act"
clear_scene

# ---------------------------------------------------------------- Soul-Lantern Ferryman (2.3 blocks, hovering)
boss soul_lantern_ferryman 0.5 -2.5 0; golem 0.5 4.5; provoke
cam 5.0 66 2.5 0.5 65.5 -2.5; sleep 2; record ferryman-idle-three-quarter 4
cam 7.5 66 1.0 0.5 65.5 1.0; sleep 1
rcon "tp $B 0.5 64.6 2.0"; sleep 0.5
skill attack_soul_scythe; record ferryman-soul-scythe 2.5
rcon "tp $B 0.5 64.6 -2.5"; sleep 1
cam 6.0 67 -6.0 0.5 66 0.0; sleep 1
skill skill_skull_volley; record ferryman-skull-volley 5
cam 7.0 68 -5.0 0.5 64 -1.0; sleep 1
skill skill_minion_summon; record ferryman-minion-summon 4
rcon 'kill @e[type=minecraft:skeleton]'
cam 9.0 74 9.0 0.5 64 0.0; sleep 1
skill skill_spiral_lasers; record ferryman-spiral-circles-and-lasers 6.5
cam 7.0 70 9.0 0.5 64 4.5; sleep 1
skill skill_soul_core; record ferryman-soul-core-lock-and-fall 4.5
cam 5.0 68 -9.5 0.5 64.5 -2.5; sleep 1
skill skill_soul_wave_ring; record ferryman-soul-wave-ring 6.5
cam 5.0 66 2.5 0.5 65.5 -2.5; sleep 1
( for i in 1 2; do sleep 0.7; mark "FIRE_HIT $i"; rcon "damage $B 3 minecraft:on_fire"; done ) & act=$!
record ferryman-fire-weakness 2.5; wait "$act"
( sleep 0.5; mark DEATH; rcon "damage $B 10000 minecraft:generic" ) & act=$!
record ferryman-death 3.5; wait "$act"
clear_scene

# ---------------------------------------------------------------- Sea dragon (swimming, then the five skills)
# Owner 2026-12-09 option A: it stretches out and wriggles along its path while swimming, curls back into the S-coil
# and floats when it stops. Goals are given with /mmmob swimto (forward, sideways, diagonal); the dragon is scripted so
# nothing else steers it. Cameras sit inside the pool (glass and water fog hide it from outside).
rcon 'fill -21 63 -21 21 77 21 minecraft:glass hollow' 'fill -20 64 -20 20 76 20 minecraft:water'
sleep 2
D='@e[tag=boss_seq,limit=1]'
dragon_at() { # dragon_at x y z yaw
  rcon "tp $D $1 $2 $3 $4 0"; sleep 2.5
}
swimto() { mark "SWIMTO $*"; rcon "execute positioned 0 68 0 run mmmob swimto $1 $2 $3"; }
rcon 'summon moreminecrafts:hydrothermal_prismarine_sea_dragon 0.5 67 0.5 {PersistenceRequired:1b,Rotation:[0f,0f],Tags:["boss_seq"]}'
sleep 1; rcon "execute positioned 0.5 67 0.5 run mmmob scripted true"
# 1. Idle: S-coil, floating up and down with a faint body sway.
dragon_at 0.5 67 0.5 0
cam -7.5 70 0.5 0.5 69 0.5; sleep 1; record dragon-idle-float 6
# 2. Forward: facing +x, swims straight ahead; seen from the side.
dragon_at -13.5 67 4.5 -90
cam 0.5 73 -12.5 0.5 66 4.5; sleep 0.5
swimto 14.5 67 4.5; record dragon-swim-forward-side-view 9
# 3. Sideways goal: facing +z, goal to its side (+x); it sweeps round and swims off, then curls up.
dragon_at -6.5 67 -6.5 0
cam -12.5 75 -14.5 0.5 67 0.5; sleep 0.5
swimto 10.5 67 -6.5; record dragon-turn-to-side-goal 9
# 4. Diagonal goal: facing +z, goal diagonally behind-left; a wide U-turn.
dragon_at 4.5 67 -8.5 0
cam -2.5 73 7.5 -2.5 66 -9.5; sleep 0.5
swimto -9.5 70 -12.5; record dragon-turn-to-diagonal-goal 9
# 5. High corner view (straight down is lost in water fog): a run of goals (forward, side, diagonal, back) in one take.
dragon_at -10.5 67 -10.5 0
cam -18.5 72 -18.5 0.5 66 0.5; sleep 0.5
( swimto 10.5 67 -10.5; sleep 3.2; swimto 10.5 68 10.5; sleep 3.2; swimto -10.5 67 -2.5; sleep 3.2; swimto -10.5 67 -10.5 ) & act=$!
record dragon-route-high-corner-view 14; wait "$act"
# 6. Skills (owner 2026-12-14), aimed at a durable golem on the pool floor that provoked the dragon. Each skill stops the
# dragon, which curls into its S-coil while it aims; the lunge stretches it out along the rush.
golem 6.5 0.5; dragon_at -6.5 67 0.5 -90; provoke
# Wide view from the pool side, high enough to see the dragon, the golem and the effects between them.
cam -1.5 71 -15.5 -0.5 65.5 0.5; sleep 1
skill skill_vent_bubble_pillar; record dragon-vent-bubble-pillar 3.5
dragon_at -6.5 67 0.5 -90; skill skill_pressure_breath; record dragon-pressure-breath 3.5
dragon_at -6.5 67 0.5 -90; skill skill_splitting_current_orb; record dragon-splitting-current-orb 6
dragon_at -9.5 67 0.5 -90; skill skill_predator_lunge_bite; record dragon-predator-lunge-bite 3.5
# Roar: a pig with AI floats next to the dragon so the push is visible (the golem resists knockback).
dragon_at 2.5 65 0.5 -90; rcon 'summon minecraft:pig 4.5 65 2.5 {PersistenceRequired:1b}'; sleep 0.5
cam 2.5 69 -9.5 2.5 66 0.5; sleep 0.5
skill skill_abyssal_pressure_roar; record dragon-abyssal-pressure-roar 3
clear_scene
rcon 'fill -21 63 -21 21 77 21 minecraft:air'

# ---------------------------------------------------------------- Elite follow-ups (owner 2026-12-14)
# The elites run their scripted actions through /mmelite act; both mobs and the cow they hit have no AI so only the forced
# action plays. Automaton: 3rd skill (pressure valve release, id 5). Harpooner: new melee motions (thrust id 2, sweep id 3).
elite() { # elite <type> id <cow-x>
  rcon "summon moreminecrafts:$1 0.5 64 0.5 {NoAI:1b,Silent:1b,PersistenceRequired:1b,Rotation:[-90f,0f],Tags:[\"elite_seq\"]}" \
       "summon minecraft:cow $3 64 0.5 {NoAI:1b,Silent:1b,PersistenceRequired:1b,Tags:[\"elite_victim\"]}"
  sleep 1
}
act() { mark "ACT $1 $2"; rcon "mmelite act @e[tag=elite_seq,limit=1] $2"; }
clear_scene; rcon 'fill -16 64 -16 16 78 20 minecraft:air' 'fill -16 63 -16 16 63 20 minecraft:stone'
elite abyssal_diving_bell_automaton 5 3.5
cam 0.5 66.5 -7.5 1.5 65 0.5; sleep 1
act automaton 5; record elite-automaton-pressure-valve-release 3.5
clear_scene
elite coral_crested_harpooner 2 2.2
cam 0.5 65.5 -5.0 1.2 64.8 0.5; sleep 1
act harpooner 2; record elite-harpooner-thrust 2.5
act harpooner 3; record elite-harpooner-sweep 2.5
clear_scene
mark SEQUENCES_DONE

# One reel per boss (all of its clips back to back) for quick review.
for b in rift ferryman dragon elite; do
  list="$OUT/sequences/$b-list.txt"; : > "$list"
  for f in "$OUT"/sequences/$b-*/preview.mp4; do printf "file '%s'\n" "$(realpath "$f")" >> "$list"; done
  ffmpeg -loglevel error -y -f concat -safe 0 -i "$list" -vf fps=10,scale=640:-2 -c:v libx264 -pix_fmt yuv420p "$OUT/$b-reel.mp4" || true
done
