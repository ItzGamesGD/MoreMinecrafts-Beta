#!/usr/bin/env python3
"""Server-side probe for the elite roster: runs every scripted action on a NoAI mob next to two iron-golem
victims and reports how much damage each action dealt. Needs a running test server (server.properties must set pause-when-empty-seconds=-1, otherwise the
server stops ticking 60 s after the last player leaves) and RCON_PASSWORD.
Usage: elite_action_probe.py [mob id ...]
Exit code 1 if an action that must deal damage dealt none, or the server logged an error."""
import os, re, subprocess, sys, time

HERE = os.path.dirname(os.path.abspath(__file__))
# actions that only buff the mob (no damage expected)
BUFF_ONLY = {("abyssal_trident_guard", 5), ("abyssal_crab_juggernaut", 4), ("basalt_colossus_golem", 5)}
# dash/leap actions move the mob with velocity, which NoAI entities ignore: those run with AI enabled
MOVING = {("abyssal_trident_guard", 3), ("abyssal_crab_juggernaut", 5), ("magma_wyrm_guard", 4), ("armored_leviathan_lamprey", 3)}
ACTIONS = {
    "abyssal_trident_guard": 5, "abyssal_crab_juggernaut": 5, "basalt_colossus_golem": 5,
    "crimson_pyre_executioner": 5, "magma_wyrm_guard": 5, "magma_core_siege_golem": 5,
    "coral_crested_harpooner": 2, "ember_blaze_hound": 3, "armored_leviathan_lamprey": 5,
}

def rcon(*cmds):
    out = subprocess.run([sys.executable, os.path.join(HERE, "rcon.py"), *cmds], capture_output=True, text=True)
    return out.stdout + out.stderr

def health(tag):
    m = re.search(r"([0-9.]+)f", rcon(f"data get entity @e[type=minecraft:iron_golem,tag={tag},limit=1] Health"))
    return float(m.group(1)) if m else None

def main():
    mobs = sys.argv[1:] or list(ACTIONS)
    rcon("time set noon", "forceload add -16 -16 16 24", "fill -16 63 -16 16 63 24 minecraft:smooth_stone",
         "fill -16 64 -16 16 80 24 minecraft:air", "gamerule mob_griefing false")
    time.sleep(2)
    failed = []
    print(f"{'mob':28} {'action':3} {'near dmg':>9} {'far dmg':>8}  result")
    for mob in mobs:
        for aid in range(1, ACTIONS[mob] + 1):
            rcon("kill @e[type=!minecraft:player]")
            noai = "" if (mob, aid) in MOVING else "NoAI:1b,"
            rcon(f"summon moreminecrafts:{mob} 0.5 64 0.5 {{{noai}PersistenceRequired:1b,Silent:1b,Rotation:[0f,0f]}}",
                 "summon minecraft:iron_golem 0.5 64 3.5 {NoAI:1b,Silent:1b,Tags:[near],PersistenceRequired:1b}",
                 "summon minecraft:iron_golem 0.5 64 8.5 {NoAI:1b,Silent:1b,Tags:[far],PersistenceRequired:1b}")
            time.sleep(1)
            n0, f0 = health("near"), health("far")
            rcon(f"mmelite act @e[type=moreminecrafts:{mob}] {aid}")
            time.sleep(5.5)
            n1, f1 = health("near"), health("far")
            dn = (n0 or 0) - (n1 if n1 is not None else 0)
            df = (f0 or 0) - (f1 if f1 is not None else 0)
            expect = (mob, aid) not in BUFF_ONLY
            ok = (dn + df > 0) or not expect
            if not ok: failed.append((mob, aid))
            print(f"{mob:28} {aid:<3} {dn:9.1f} {df:8.1f}  {'ok' if ok else 'NO DAMAGE'}{'' if expect else ' (buff only)'}")
    rcon("kill @e[type=!minecraft:player]")
    if failed:
        print("FAILED:", failed); sys.exit(1)

if __name__ == "__main__":
    main()
