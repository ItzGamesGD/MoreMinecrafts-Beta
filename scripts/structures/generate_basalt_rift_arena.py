#!/usr/bin/env python3
"""Deterministic generator for the Basalt Rift Arena NBT structure (Basalt Rift Marauder arena)."""

from __future__ import annotations

import gzip
import math
import struct
from pathlib import Path
from typing import Dict, List, Tuple

DATA_VERSION = 5023
SIZE_X, SIZE_Y, SIZE_Z = 37, 24, 37
CX, CZ = SIZE_X // 2, SIZE_Z // 2
FLOOR_Y = 6


# ------------------------------------------------------------------ minimal NBT writer
def _tag_str(s: str) -> bytes:
    b = s.encode("utf-8")
    return struct.pack(">H", len(b)) + b


def _named(tag_type: int, name: str, payload: bytes) -> bytes:
    return bytes([tag_type]) + _tag_str(name) + payload


def nbt_int(name: str, val: int) -> bytes:
    return _named(3, name, struct.pack(">i", val))


def nbt_string(name: str, val: str) -> bytes:
    return _named(8, name, _tag_str(val))


def nbt_compound(name: str, fields: List[bytes]) -> bytes:
    return _named(10, name, b"".join(fields) + b"\x00")


def nbt_list(name: str, elem_type: int, elements: List[bytes]) -> bytes:
    return _named(9, name, bytes([elem_type]) + struct.pack(">i", len(elements)) + b"".join(elements))


def write_structure_nbt(path: Path, blocks: Dict[Tuple[int, int, int], Tuple[str, Dict[str, str]]]) -> None:
    palette_map: Dict[Tuple[str, Tuple[Tuple[str, str], ...]], int] = {}
    palette_list: List[Tuple[str, Tuple[Tuple[str, str], ...]]] = []

    def state_id(name: str, props: Dict[str, str]) -> int:
        key = (name, tuple(sorted(props.items())))
        if key not in palette_map:
            palette_map[key] = len(palette_list)
            palette_list.append(key)
        return palette_map[key]

    block_tags: List[bytes] = []
    for (x, y, z) in sorted(blocks.keys()):
        name, props = blocks[(x, y, z)]
        sid = state_id(name, props)
        pos_list = nbt_list("pos", 3, [struct.pack(">i", x), struct.pack(">i", y), struct.pack(">i", z)])
        block_tags.append(pos_list + nbt_int("state", sid) + b"\x00")

    palette_tags: List[bytes] = []
    for name, props_tuple in palette_list:
        fields = [nbt_string("Name", name)]
        if props_tuple:
            prop_fields = [nbt_string(k, v) for k, v in props_tuple]
            fields.append(nbt_compound("Properties", prop_fields))
        palette_tags.append(b"".join(fields) + b"\x00")

    size_list = nbt_list("size", 3, [struct.pack(">i", SIZE_X), struct.pack(">i", SIZE_Y), struct.pack(">i", SIZE_Z)])
    root = nbt_compound(
        "",
        [
            size_list,
            nbt_list("entities", 10, []),
            nbt_list("blocks", 10, block_tags),
            nbt_list("palette", 10, palette_tags),
            nbt_int("DataVersion", DATA_VERSION),
        ],
    )
    path.parent.mkdir(parents=True, exist_ok=True)
    with gzip.open(path, "wb") as f:
        f.write(root)


def hash_noise(x: int, y: int, z: int) -> int:
    n = (x * 73856093) ^ (y * 19349663) ^ (z * 83492791)
    return abs(n) % 100


def build_arena() -> Dict[Tuple[int, int, int], Tuple[str, Dict[str, str]]]:
    blocks: Dict[Tuple[int, int, int], Tuple[str, Dict[str, str]]] = {}

    def put(x: int, y: int, z: int, name: str, **props: str) -> None:
        if 0 <= x < SIZE_X and 0 <= y < SIZE_Y and 0 <= z < SIZE_Z:
            blocks[(x, y, z)] = (name, dict(props))

    # 1. Carve clean air cylinder above floor so Nether terrain never obstructs the combat floor
    for x in range(SIZE_X):
        for z in range(SIZE_Z):
            dx, dz = x - CX, z - CZ
            r = math.hypot(dx, dz)
            if r <= 16.5:
                for y in range(FLOOR_Y + 1, SIZE_Y):
                    put(x, y, z, "minecraft:air")

    # 2. Tapered volcanic basalt/blackstone foundation skirt (y = 0..FLOOR_Y - 1)
    for y in range(0, FLOOR_Y):
        max_r = 12.2 + (y * 0.82)
        for x in range(SIZE_X):
            for z in range(SIZE_Z):
                dx, dz = x - CX, z - CZ
                r = math.hypot(dx, dz)
                if r <= max_r:
                    h = hash_noise(x, y, z)
                    if r > max_r - 1.4:
                        blk = "minecraft:basalt" if h < 55 else ("minecraft:blackstone" if h < 85 else "minecraft:polished_basalt")
                    else:
                        blk = "minecraft:blackstone" if h < 65 else "minecraft:basalt"
                    put(x, y, z, blk)

    # 3. Main flat combat floor (y = FLOOR_Y) + recessed lava moat (12.4 < r <= 14.8)
    for x in range(SIZE_X):
        for z in range(SIZE_Z):
            dx, dz = x - CX, z - CZ
            r = math.hypot(dx, dz)
            ax, az = abs(dx), abs(dz)
            h = hash_noise(x, FLOOR_Y, z)

            if r <= 12.4:
                # Central volcanic rift medallion: glowing magma/lava under dark stained glass (flat & safe)
                if r <= 2.3:
                    put(x, FLOOR_Y - 1, z, "minecraft:lava")
                    put(x, FLOOR_Y, z, "minecraft:black_stained_glass")
                elif r <= 3.4:
                    put(x, FLOOR_Y - 1, z, "minecraft:magma_block")
                    if (ax == 0 or az == 0) or (ax == 2 and az == 2):
                        put(x, FLOOR_Y, z, "minecraft:gilded_blackstone")
                    else:
                        put(x, FLOOR_Y, z, "minecraft:chiseled_polished_blackstone")
                elif ax <= 1 or az <= 1:
                    # Four cardinal avenues leading from bridges to the center
                    if ax == 0 or az == 0:
                        put(x, FLOOR_Y, z, "minecraft:polished_basalt", axis="z" if ax == 0 else "x")
                    else:
                        put(x, FLOOR_Y, z, "minecraft:polished_blackstone_bricks")
                elif 7.2 <= r <= 8.2:
                    # Mid-arena ornamental ring
                    put(x, FLOOR_Y, z, "minecraft:gilded_blackstone" if h < 22 else "minecraft:polished_blackstone")
                elif r >= 11.4:
                    # Outer combat curb
                    put(x, FLOOR_Y, z, "minecraft:polished_basalt", axis="y")
                else:
                    # Textured combat tiles
                    if h < 18:
                        put(x, FLOOR_Y, z, "minecraft:cracked_polished_blackstone_bricks")
                    elif h < 72:
                        put(x, FLOOR_Y, z, "minecraft:polished_blackstone_bricks")
                    else:
                        put(x, FLOOR_Y, z, "minecraft:polished_blackstone")

            elif r <= 14.8:
                # Lava moat around the arena, except along the 4 cardinal bridges (width 5)
                on_bridge = (ax <= 2 and az >= 11) or (az <= 2 and ax >= 11)
                if on_bridge:
                    if ax == 2 or az == 2:
                        put(x, FLOOR_Y, z, "minecraft:gilded_blackstone" if (x + z) % 2 == 0 else "minecraft:polished_blackstone")
                        put(x, FLOOR_Y + 1, z, "minecraft:polished_blackstone_brick_wall")
                    else:
                        put(x, FLOOR_Y, z, "minecraft:polished_blackstone_bricks")
                else:
                    put(x, FLOOR_Y - 2, z, "minecraft:blackstone")
                    put(x, FLOOR_Y - 1, z, "minecraft:lava")
                    put(x, FLOOR_Y, z, "minecraft:air")

            elif r <= 16.4:
                # Outer raised rim walkway & retaining wall
                on_entry = (ax <= 2 and az >= 14) or (az <= 2 and ax >= 14)
                put(x, FLOOR_Y - 1, z, "minecraft:blackstone")
                if on_entry:
                    put(x, FLOOR_Y, z, "minecraft:polished_blackstone_bricks")
                else:
                    put(x, FLOOR_Y, z, "minecraft:polished_basalt" if h < 50 else "minecraft:polished_blackstone_bricks")
                    if r >= 15.6 and (ax > 3 or az > 3):
                        put(x, FLOOR_Y + 1, z, "minecraft:polished_blackstone_brick_wall")

    # 4. Four cardinal entrance lantern posts
    for sx, sz in [(0, -1), (0, 1), (-1, 0), (1, 0)]:
        for side in (-2, 2):
            px = CX + (side if sx == 0 else sx * 15)
            pz = CZ + (side if sz == 0 else sz * 15)
            put(px, FLOOR_Y + 1, pz, "minecraft:chiseled_polished_blackstone")
            put(px, FLOOR_Y + 2, pz, "minecraft:polished_blackstone_brick_wall")
            put(px, FLOOR_Y + 3, pz, "minecraft:lantern", hanging="false")

    # 5. Four diagonal interior low braziers (glowing landmarks without blocking movement)
    for sx in (-1, 1):
        for sz in (-1, 1):
            bx, bz = CX + sx * 8, CZ + sz * 8
            put(bx, FLOOR_Y, bz, "minecraft:gilded_blackstone")
            put(bx, FLOOR_Y + 1, bz, "minecraft:magma_block")
            put(bx, FLOOR_Y + 2, bz, "minecraft:iron_bars")
            put(bx, FLOOR_Y + 3, bz, "minecraft:lantern", hanging="false")

    # 6. Eight monumental octagonal pillars around the outer rim + stepped arches between them
    pillar_coords: List[Tuple[int, int]] = []
    for i in range(8):
        ang = math.radians(22.5 + i * 45.0)
        px = CX + round(math.cos(ang) * 15.2)
        pz = CZ + round(math.sin(ang) * 15.2)
        pillar_coords.append((px, pz))

        # 3x3 stepped base plinth
        for ox in (-1, 0, 1):
            for oz in (-1, 0, 1):
                if abs(ox) + abs(oz) <= 1:
                    put(px + ox, FLOOR_Y, pz + oz, "minecraft:polished_blackstone")
                    put(px + ox, FLOOR_Y + 1, pz + oz, "minecraft:polished_blackstone_bricks")
                else:
                    put(px + ox, FLOOR_Y, pz + oz, "minecraft:basalt")
                    put(px + ox, FLOOR_Y + 1, pz + oz, "minecraft:polished_blackstone_slab", type="bottom")

        # Main shaft (y = FLOOR_Y + 2 .. FLOOR_Y + 11)
        shaft_top = FLOOR_Y + (11 if i % 2 == 0 else 10)
        for y in range(FLOOR_Y + 2, shaft_top + 1):
            is_band = (y == FLOOR_Y + 2 or y == shaft_top - 1)
            put(px, y, pz, "minecraft:gilded_blackstone" if is_band else "minecraft:polished_basalt")
            for ox, oz in [(-1, 0), (1, 0), (0, -1), (0, 1)]:
                if is_band:
                    put(px + ox, y, pz + oz, "minecraft:chiseled_polished_blackstone")
                elif y < shaft_top:
                    put(px + ox, y, pz + oz, "minecraft:polished_blackstone_brick_wall")

        # Brazier crown at top of each pillar
        put(px, shaft_top + 1, pz, "minecraft:magma_block")
        put(px, shaft_top + 2, pz, "minecraft:fire")
        for ox, oz in [(-1, 0), (1, 0), (0, -1), (0, 1)]:
            put(px + ox, shaft_top + 1, pz + oz, "minecraft:polished_blackstone_brick_slab", type="bottom")

    # Connect adjacent pillars with stepped arches and hanging chains/lanterns
    for i in range(8):
        x1, z1 = pillar_coords[i]
        x2, z2 = pillar_coords[(i + 1) % 8]
        # Leave two arches subtly ruined (broken keystone) for ancient volcanic atmosphere
        ruined = i in (2, 6)
        steps = 12
        for s in range(1, steps):
            t = s / steps
            ax = round(x1 + (x2 - x1) * t)
            az = round(z1 + (z2 - z1) * t)
            arc = math.sin(math.pi * t)
            ay = FLOOR_Y + 8 + round(arc * 4.2)
            if ruined and 0.42 <= t <= 0.58:
                continue
            put(ax, ay, az, "minecraft:polished_blackstone_bricks")
            put(ax, ay + 1, az, "minecraft:polished_blackstone_brick_slab", type="bottom")
            # Hanging chain + lantern at midpoint of intact arches
            if not ruined and s == steps // 2:
                put(ax, ay - 1, az, "minecraft:chain", axis="y")
                put(ax, ay - 2, az, "minecraft:chain", axis="y")
                put(ax, ay - 3, az, "minecraft:lantern", hanging="true")

    # 7. Natural staggered Basalt Delta spires framing the outer corners
    spire_offsets = [
        (-16, -10, 9), (-15, -12, 12), (-12, -15, 11), (-10, -16, 8),
        (16, -10, 10), (15, -12, 13), (12, -15, 9), (10, -16, 7),
        (-16, 10, 11), (-15, 12, 8), (-12, 15, 12), (-10, 16, 9),
        (16, 10, 9), (15, 12, 11), (12, 15, 8), (10, 16, 12),
    ]
    for ox, oz, height in spire_offsets:
        sx, sz = CX + ox, CZ + oz
        for y in range(FLOOR_Y - 2, FLOOR_Y + height):
            put(sx, y, sz, "minecraft:basalt" if y % 3 != 0 else "minecraft:smooth_basalt")

    return blocks


def main() -> None:
    out = Path("src/main/resources/data/moreminecrafts/structure/basalt_rift_arena/arena.nbt")
    blocks = build_arena()
    write_structure_nbt(out, blocks)
    print(f"Generated {out} ({len(blocks)} blocks, {out.stat().st_size} bytes)")


if __name__ == "__main__":
    main()
