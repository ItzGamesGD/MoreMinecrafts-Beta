#!/usr/bin/env python3
"""Play-loop probe for one elite: it fights a non-player victim until the victim dies, then the mob is killed and must
drop its table items. Passes only if the fight deals damage, the mob dies, and at least one drop appears.
Needs a running test server (pause-when-empty-seconds=-1) and RCON_PASSWORD.
Usage: elite_loop_probe.py [mob id] [fight seconds]"""
import os, re, subprocess, sys, time
HERE = os.path.dirname(os.path.abspath(__file__))

def rcon(*cmds):
    r = subprocess.run([sys.executable, os.path.join(HERE, "rcon.py"), *cmds], capture_output=True, text=True)
    return (r.stdout + r.stderr).strip()

def health(sel):
    m = re.search(r"([0-9.]+)f", rcon(f"data get entity {sel} Health"))
    return float(m.group(1)) if m else None

def main():
    mob = sys.argv[1] if len(sys.argv) > 1 else "basalt_colossus_golem"
    secs = int(sys.argv[2]) if len(sys.argv) > 2 else 20
    rcon("time set noon", "forceload add -16 -16 16 24", "fill -16 63 -16 16 63 24 minecraft:smooth_stone",
         "fill -16 64 -16 16 80 24 minecraft:air", "kill @e[type=!minecraft:player]", "kill @e[type=minecraft:item]")
    time.sleep(2)
    rcon(f"summon moreminecrafts:{mob} 0.5 64 0.5 {{PersistenceRequired:1b,Rotation:[0f,0f],Tags:[loopmob]}}",
         "summon minecraft:iron_golem 0.5 64 8.5 {NoAI:1b,Silent:1b,Tags:[loopvictim],PersistenceRequired:1b,Attributes:[{id:\"minecraft:max_health\",base:2000},{id:\"minecraft:knockback_resistance\",base:1}],Health:2000f}")
    time.sleep(1)
    sel = "@e[type=minecraft:iron_golem,tag=loopvictim,limit=1]"
    rcon(f"attribute {sel} minecraft:max_health base set 2000", f"data merge entity {sel} {{Health:2000f}}")
    rcon("mmelite target @e[type=moreminecrafts:" + mob + ",tag=loopmob,limit=1] @e[type=minecraft:iron_golem,tag=loopvictim,limit=1]")
    start = health("@e[type=minecraft:iron_golem,tag=loopvictim,limit=1]")
    time.sleep(secs)
    dealt = (start or 0) - (health("@e[type=minecraft:iron_golem,tag=loopvictim,limit=1]") or 0)
    # finish the fight: the victim's own hits are not needed, the mob is killed by a mob attack from the victim
    rcon("damage @e[type=moreminecrafts:" + mob + ",tag=loopmob,limit=1] 1000 minecraft:mob_attack by @e[type=minecraft:iron_golem,tag=loopvictim,limit=1]")
    time.sleep(5)
    dead = rcon("execute if entity @e[type=moreminecrafts:" + mob + ",tag=loopmob]") == "Test failed"
    drops = rcon("execute if entity @e[type=item]") == "Test passed. Count: 1" or "Test passed" in rcon("execute if entity @e[type=item]")
    ok = dealt > 0 and dead and drops
    print(f"{mob}: dealt {dealt:.1f} in {secs}s | dead={dead} | drops={drops} | {'PASS' if ok else 'FAIL'}")
    rcon("kill @e[type=!minecraft:player]", "kill @e[type=minecraft:item]")
    sys.exit(0 if ok else 1)

if __name__ == "__main__":
    main()
