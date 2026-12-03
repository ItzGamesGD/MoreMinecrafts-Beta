#!/usr/bin/env python3
"""Server validation probe for the 6 Sea/Nether elites via RCON."""

from __future__ import annotations

import os
import re
import sys
import time
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import rcon  # noqa: E402

ELITES = [
    "basalt_colossus_golem",
    "abyssal_crab_juggernaut",
    "magma_wyrm_guard",
    "crimson_pyre_executioner",
    "abyssal_trident_guard",
    "magma_core_siege_golem",
]


def parse_locate_coords(resp: str) -> tuple[int, int, int] | None:
    m = re.search(r"\[(-?\d+),\s*(-?\d+|~),\s*(-?\d+)\]", resp)
    if not m:
        return None
    x = int(m.group(1))
    y = 64 if m.group(2) == "~" else int(m.group(2))
    z = int(m.group(3))
    return x, y, z


def run_cmd(sock, cmd: str, req_id: list[int]) -> str:
    req_id[0] += 1
    rcon.send_packet(sock, req_id[0], 2, cmd)
    _, _, body = rcon.read_packet(sock)
    return body


def main() -> int:
    password = os.environ.get("RCON_PASSWORD", "")
    if not password:
        print("ERROR: RCON_PASSWORD environment variable is required", file=sys.stderr)
        return 2

    sock = rcon.connect()
    req_id = [10]
    try:
        print("[setup] difficulty hard & doMobSpawning true")
        print(run_cmd(sock, "difficulty hard", req_id))
        print(run_cmd(sock, "gamerule doMobSpawning true", req_id))

        targets = [
            ("minecraft:overworld", "minecraft:deep_ocean"),
            ("minecraft:the_nether", "minecraft:basalt_deltas"),
            ("minecraft:the_nether", "minecraft:crimson_forest"),
        ]

        for dim, biome in targets:
            resp = run_cmd(sock, f"execute in {dim} run locate biome {biome}", req_id)
            print(f"[locate] {dim} {biome} -> {resp}")
            coords = parse_locate_coords(resp)
            if coords:
                x, _, z = coords
                x1, z1 = x - 64, z - 64
                x2, z2 = x + 64, z + 64
                fl = run_cmd(sock, f"execute in {dim} run forceload add {x1} {z1} {x2} {z2}", req_id)
                print(f"[forceload] {dim} ({x1},{z1})..({x2},{z2}) -> {fl}")

        print("[tick] sprinting 1200 ticks for natural spawns...")
        print(run_cmd(sock, "tick sprint 1200", req_id))
        time.sleep(5)

        print("[count] checking elite entities:")
        total_found = 0
        for elite in ELITES:
            res = run_cmd(sock, f"execute if entity @e[type=moreminecrafts:{elite}]", req_id)
            print(f"  {elite}: {res}")
            if "Test passed" in res or "count:" in res.lower():
                total_found += 1

        print(f"[summary] elites_detected_types={total_found}/{len(ELITES)}")
    finally:
        sock.close()
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
