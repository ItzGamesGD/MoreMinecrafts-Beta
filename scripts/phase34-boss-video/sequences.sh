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
    'kill @e[type=moreminecrafts:ferryman_skull]' 'kill @e[type=minecraft:iron_golem]' 'kill @e[type=minecraft:skeleton]' \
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
cam 5.0 66 2.5 0.5 65.5 -2.5; sleep 1
( for i in 1 2; do sleep 0.7; mark "FIRE_HIT $i"; rcon "damage $B 3 minecraft:on_fire"; done ) & act=$!
record ferryman-fire-weakness 2.5; wait "$act"
( sleep 0.5; mark DEATH; rcon "damage $B 10000 minecraft:generic" ) & act=$!
record ferryman-death 3.5; wait "$act"
clear_scene

# ---------------------------------------------------------------- Sea dragon (skeleton only: swimming, no skills)
rcon 'fill -13 63 -13 13 79 13 minecraft:glass hollow' 'fill -12 64 -12 12 78 12 minecraft:water'
sleep 2
golem 0.5 0.5
rcon 'summon moreminecrafts:hydrothermal_prismarine_sea_dragon 6.5 68 0.5 {PersistenceRequired:1b,Tags:["boss_seq"]}'
sleep 1; provoke
cam -11.0 71 0.5 0.5 70 0.5; sleep 3; record dragon-swim-side 10
cam 0.5 77.5 0.6 0.5 66 0.5; sleep 1; record dragon-swim-top 8
rcon "execute as $B at @s run mmmob scripted true" "tp $B 0.5 68 6.5"
cam -7.0 71 6.5 0.5 70 6.5; sleep 2; record dragon-idle-wave-closeup 6
clear_scene
rcon 'fill -13 63 -13 13 79 13 minecraft:air'
mark SEQUENCES_DONE

# One reel per boss (all of its clips back to back) for quick review.
for b in rift ferryman dragon; do
  list="$OUT/sequences/$b-list.txt"; : > "$list"
  for f in "$OUT"/sequences/$b-*/preview.mp4; do printf "file '%s'\n" "$(realpath "$f")" >> "$list"; done
  ffmpeg -loglevel error -y -f concat -safe 0 -i "$list" -vf fps=10,scale=640:-2 -c:v libx264 -pix_fmt yuv420p "$OUT/$b-reel.mp4" || true
done
