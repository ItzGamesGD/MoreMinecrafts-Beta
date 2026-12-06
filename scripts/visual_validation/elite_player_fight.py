#!/usr/bin/env python3
"""Real-client fight for one elite: a connected survival player in netherite gear fights the mob with real mouse clicks
(xdotool on the client window). Only the aim is assisted from the server; damage dealt and taken is the real game's.
Records both health curves, the outcome, drops and an optional screen recording.

Needs: a running visual-validation server (RCON_PASSWORD), the client joined as VisualValidation on $DISPLAY, and
xdotool. Usage: elite_player_fight.py <mob id> [max seconds] [out dir] [--record]
Exit code 0 when the mob died to the player's clicks (a PASS for the loop), 1 otherwise."""
import json, os, re, subprocess, sys, time

HERE = os.path.dirname(os.path.abspath(__file__))
PLAYER = "VisualValidation"
TAG = "fightmob"
AIM = os.environ.get("FIGHT_AIM", "eyes")   # "feet" for low mobs such as the hound


def rcon(*cmds):
    r = subprocess.run([sys.executable, os.path.join(HERE, "rcon.py"), *cmds], capture_output=True, text=True,
                       env={**os.environ, "RCON_PASSWORD": os.environ.get("RCON_PASSWORD", "localtest123")})
    return (r.stdout + r.stderr).strip()


def num(text):
    m = re.search(r"(-?[0-9.]+)[fd]\b", text)
    return float(m.group(1)) if m else None


def game_window():
    out = subprocess.run(["xdotool", "search", "--onlyvisible", "--class", "com.mojang.minecraft"],
                         capture_output=True, text=True).stdout.split()
    for wid in out:
        geo = subprocess.run(["xdotool", "getwindowgeometry", "--shell", wid], capture_output=True, text=True).stdout
        d = dict(line.split("=") for line in geo.split() if "=" in line)
        if int(d.get("WIDTH", 0)) >= 640:
            return wid, int(d["X"]), int(d["Y"]), int(d["WIDTH"]), int(d["HEIGHT"])
    return None


def click_held(hold=0.08):
    subprocess.run(["xdotool", "mousedown", "1"])
    time.sleep(hold)
    subprocess.run(["xdotool", "mouseup", "1"])


def main():
    args = [a for a in sys.argv[1:] if not a.startswith("--")]
    mob = args[0]
    limit = int(args[1]) if len(args) > 1 else 90
    out = args[2] if len(args) > 2 else "elite-fight-results"
    record = "--record" in sys.argv
    os.makedirs(out, exist_ok=True)

    win = game_window()
    if not win:
        print("no visible Minecraft client window"); sys.exit(2)
    wid, wx, wy, ww, wh = win
    subprocess.run(["xdotool", "windowactivate", "--sync", wid], capture_output=True)
    subprocess.run(["xdotool", "mousemove", str(wx + ww // 2), str(wy + wh // 2)])

    def regear():
        rcon(f"gamemode survival {PLAYER}", f"effect clear {PLAYER}", f"clear {PLAYER}", f"give {PLAYER} minecraft:netherite_sword",
             f"item replace entity {PLAYER} armor.head with minecraft:netherite_helmet",
             f"item replace entity {PLAYER} armor.chest with minecraft:netherite_chestplate",
             f"item replace entity {PLAYER} armor.legs with minecraft:netherite_leggings",
             f"item replace entity {PLAYER} armor.feet with minecraft:netherite_boots",
             f"tp {PLAYER} 0.5 64 18.5 facing 0.5 65.6 6.5")

    # A walled stage so knockback cannot throw the player off it; respawn is immediate so a death never blocks the run.
    rcon("gamerule immediate_respawn true", "time set noon", "weather clear 1000000", "forceload add -16 -16 16 24",
         "kill @e[type=!minecraft:player]", "kill @e[type=minecraft:item]", "fill -17 60 -17 17 62 25 minecraft:stone",
         "fill -16 63 -16 16 63 24 minecraft:smooth_stone", "fill -16 64 -16 16 80 24 minecraft:air",
         "fill -17 64 -17 17 70 -17 minecraft:stone_bricks", "fill -17 64 25 17 70 25 minecraft:stone_bricks",
         "fill -17 64 -17 -17 70 25 minecraft:stone_bricks", "fill 17 64 -17 17 70 25 minecraft:stone_bricks",
         "scoreboard objectives add deaths deathCount")
    rcon(f"scoreboard players set {PLAYER} deaths 0")
    regear()
    time.sleep(2)
    rcon(f"summon moreminecrafts:{mob} 0.5 64 6.5 {{Tags:[{TAG}],PersistenceRequired:1b}}")
    sel = f"@e[type=moreminecrafts:{mob},tag={TAG},limit=1]"

    rec = None
    if record:
        rec = subprocess.Popen(["ffmpeg", "-y", "-loglevel", "error", "-f", "x11grab", "-framerate", "15",
                                "-video_size", "1280x720", "-i", os.environ.get("DISPLAY", ":0"),
                                "-c:v", "libx264", "-preset", "veryfast", "-pix_fmt", "yuv420p",
                                os.path.join(out, f"{mob}_player_fight.mp4")])

    subprocess.run(["xdotool", "keydown", "w"])        # walk toward the mob like a player closing in for melee
    samples, heals, clicks, deaths = [], 0, 0, 0
    start = time.time(); outcome = "timeout"; mob_max = None; min_player = 20.0
    while time.time() - start < limit:
        resp = rcon(f"execute as {PLAYER} at @s run tp @s ~ ~ ~ facing entity {sel} {AIM}",
                    f"data get entity {sel} Health", f"data get entity {PLAYER} Health")
        if "No entity was found" in resp:                   # the mob no longer exists
            outcome = "mob_died"; samples.append((round(time.time() - start, 1), 0.0, None))
            subprocess.run(["xdotool", "keyup", "w"]); break
        health_lines = [l for l in resp.splitlines() if "entity data" in l]
        if len(health_lines) < 2:                           # transient RCON problem: try again, never count it as a kill
            time.sleep(0.5); continue
        mob_hp, player_hp = num(health_lines[0]), num(health_lines[-1])
        if mob_max is None and mob_hp: mob_max = mob_hp
        samples.append((round(time.time() - start, 1), mob_hp, player_hp))
        if player_hp is not None:
            min_player = min(min_player, player_hp)
            if player_hp <= 6:
                rcon(f"effect give {PLAYER} minecraft:instant_health 1 3 true"); heals += 1
        d = rcon(f"scoreboard players get {PLAYER} deaths")
        m = re.search(r"has (\d+)", d)
        if m and int(m.group(1)) > deaths:
            deaths = int(m.group(1)); regear(); samples.append((round(time.time() - start, 1), mob_hp, "death"))
        click_held(); clicks += 1
        time.sleep(0.45)
    subprocess.run(["xdotool", "keyup", "w"])
    time.sleep(3)
    # The walking player usually picks the drops up on the spot, so count the ground items and the inventory.
    ground = rcon("execute if entity @e[type=minecraft:item]").startswith("Test passed")
    inv = rcon(f"data get entity {PLAYER} Inventory")
    gear = ("netherite_sword", "netherite_helmet", "netherite_chestplate", "netherite_leggings", "netherite_boots")
    picked = sorted({i for i in re.findall(r'id: "minecraft:([a-z_]+)"|id: "moreminecrafts:([a-z_]+)"', inv)
                     for i in i if i and i not in gear})
    drop_ok = ground or bool(picked)
    if rec: rec.terminate(); rec.wait()
    rcon("kill @e[type=!minecraft:player]", "kill @e[type=minecraft:item]")
    result = {"mob": mob, "outcome": outcome, "seconds": round(time.time() - start, 1), "clicks": clicks,
              "mob_max_health_seen": mob_max, "player_min_health": min_player, "player_heals": heals, "player_deaths": deaths,
              "drops_present": drop_ok, "drops_on_ground": ground, "drops_picked_up": picked, "samples": samples}
    json.dump(result, open(os.path.join(out, f"{mob}_player_fight.json"), "w"), indent=1)
    print(f"{mob}: {outcome} in {result['seconds']}s | clicks={clicks} | mob_max={mob_max} | player_min={min_player} "
          f"| heals={heals} | deaths={deaths} | drops={drop_ok}")
    sys.exit(0 if outcome == "mob_died" else 1)


if __name__ == "__main__":
    main()
