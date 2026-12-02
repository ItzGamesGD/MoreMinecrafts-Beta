#!/usr/bin/env python3
"""AI probe: each elite (AI enabled) is made to fight an iron golem 7 blocks away for 20 s. Reports golem damage taken.
Needs a running test server with pause-when-empty-seconds=-1 and RCON_PASSWORD. Usage: elite_ai_probe.py [mob id ...]"""
import os, re, subprocess, sys, time
HERE = os.path.dirname(os.path.abspath(__file__))
MOBS = ["abyssal_trident_guard", "abyssal_crab_juggernaut", "basalt_colossus_golem", "crimson_pyre_executioner",
        "magma_wyrm_guard", "magma_core_siege_golem", "coral_crested_harpooner", "ember_blaze_hound", "armored_leviathan_lamprey"]

def rcon(*cmds):
    r = subprocess.run([sys.executable, os.path.join(HERE, "rcon.py"), *cmds], capture_output=True, text=True)
    return r.stdout + r.stderr

def golem_health():
    m = re.search(r"([0-9.]+)f", rcon("data get entity @e[type=minecraft:iron_golem,tag=victim,limit=1] Health"))
    return float(m.group(1)) if m else 0.0

def main():
    rcon("time set noon", "forceload add -16 -16 16 24", "fill -16 63 -16 16 63 24 minecraft:smooth_stone",
         "fill -16 64 -16 16 80 24 minecraft:air", "difficulty normal")
    time.sleep(2)
    bad = []
    for mob in (sys.argv[1:] or MOBS):
        rcon("kill @e[type=!minecraft:player]", "kill @e[type=minecraft:item]",
             f"summon moreminecrafts:{mob} 0.5 64 0.5 {{PersistenceRequired:1b,Silent:1b,Rotation:[0f,0f]}}",
             "summon minecraft:iron_golem 0.5 64 8.5 {NoAI:1b,Silent:1b,Tags:[victim],PersistenceRequired:1b,Attributes:[{id:\"minecraft:max_health\",base:2000},{id:\"minecraft:knockback_resistance\",base:1}],Health:2000f}")
        time.sleep(1)
        vsel = "@e[type=minecraft:iron_golem,tag=victim,limit=1]"
        rcon(f"attribute {vsel} minecraft:max_health base set 2000", f"data merge entity {vsel} {{Health:2000f}}")
        rcon(f"mmelite target @e[type=moreminecrafts:{mob}] @e[type=minecraft:iron_golem,tag=victim,limit=1]")
        start = golem_health()
        time.sleep(20)
        dmg = start - golem_health()
        ok = dmg > 0
        if not ok: bad.append(mob)
        print(f"{mob:28} damage dealt in 20 s: {dmg:7.1f}  {'ok' if ok else 'NO COMBAT'}")
    rcon("kill @e[type=!minecraft:player]", "kill @e[type=minecraft:item]")
    if bad: print("FAILED:", bad); sys.exit(1)

if __name__ == "__main__":
    main()
