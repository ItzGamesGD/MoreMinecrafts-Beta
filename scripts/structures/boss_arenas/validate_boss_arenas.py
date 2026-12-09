#!/usr/bin/env python3
"""Validate generated U-01 33x33 boss arena NBT templates against Minecraft 26.3 & structural invariants."""
import gzip
import json
from pathlib import Path
import sys

import nbtlib

ROOT = Path(__file__).resolve().parents[3]
OUT_DIR = ROOT / "src/main/resources/data/moreminecrafts/structure/boss_arenas"
NETHER_NBT = OUT_DIR / "nether_forgemaster_arena.nbt"
OCEAN_NBT = OUT_DIR / "deep_ocean_poseidon_temple.nbt"
REF_26_3 = Path("/home/antigravity/ItzGamesGD/MoreMinecrafts-Structure-Generator/tools/structure_export/reference/minecraft-26.3.json")

DATA_VERSION = 5023
CENTER = 16  # 1-indexed (17, 17)


def load_nbt(path: Path):
    with gzip.open(path, "rb") as f:
        root = nbtlib.File.parse(f)
    size = tuple(int(v) for v in root["size"])
    palette = []
    for entry in root["palette"]:
        bid = str(entry["id"])
        props = {str(k): str(v) for k, v in entry.get("properties", {}).items()}
        palette.append((bid, props))
    grid = {}
    for blk in root["blocks"]:
        pos = tuple(int(v) for v in blk["pos"])
        grid[pos] = palette[int(blk["state"])]
    return int(root["DataVersion"]), size, palette, grid


def check_4way_symmetry(name: str, grid: dict):
    """Check exact 90-degree rotational symmetry around (CENTER, CENTER) for block IDs."""
    mismatches = 0
    for (x, y, z), (bid, _) in grid.items():
        dx, dz = x - CENTER, z - CENTER
        rx, rz = CENTER - dz, CENTER + dx
        other = grid.get((rx, y, rz))
        if other is None or other[0] != bid:
            mismatches += 1
            if mismatches <= 5:
                print(f"[{name}] Symmetry mismatch at {(x, y, z)} ({bid}) vs {(rx, y, rz)} ({other})", file=sys.stderr)
    assert mismatches == 0, f"[{name}] Found {mismatches} 4-way rotational symmetry mismatches!"


def check_registry(name: str, palette: list):
    if not REF_26_3.exists():
        return
    ref = json.loads(REF_26_3.read_text())
    blocks = ref.get("blocks", ref)
    for bid, props in palette:
        assert bid in blocks, f"[{name}] Unknown MC 26.3 block ID: {bid}"
        allowed_props = blocks[bid].get("properties", {})
        for k, v in props.items():
            assert k in allowed_props, f"[{name}] Invalid property {k} on {bid}"
            if isinstance(allowed_props[k], list):
                assert v in [str(x).lower() for x in allowed_props[k]], f"[{name}] Invalid value {k}={v} on {bid}"


def validate_nether():
    dv, size, palette, grid = load_nbt(NETHER_NBT)
    assert dv == DATA_VERSION, f"Expected DataVersion {DATA_VERSION}, got {dv}"
    assert size == (33, 28, 33), f"Expected (33, 28, 33), got {size}"
    check_registry("nether", palette)
    check_4way_symmetry("nether", grid)

    # Verify central anvil altar at (16, y, 16)
    assert grid[(CENTER, 12, CENTER)][0] == "minecraft:crying_obsidian"
    assert grid[(CENTER, 13, CENTER)][0] == "minecraft:crying_obsidian"
    assert grid[(CENTER, 14, CENTER)][0] == "minecraft:gold_block"

    # Verify open vertical clearance above altar (Y = 15..27)
    for y in range(15, 28):
        assert grid[(CENTER, y, CENTER)][0] == "minecraft:air", f"Nether center blocked at Y={y}"

    # Verify 4 cardinal lava channels at distance 8
    for dx, dz in ((0, -8), (0, 8), (-8, 0), (8, 0)):
        assert grid[(CENTER + dx, 10, CENTER + dz)][0] == "minecraft:lava"
        assert grid[(CENTER + dx, 9, CENTER + dz)][0] == "minecraft:magma_block"

    # Verify 4 cardinal forge pillars reach Y=19
    for dx, dz in ((0, -14), (0, 14), (-14, 0), (14, 0)):
        assert grid[(CENTER + dx, 19, CENTER + dz)][0] == "minecraft:crying_obsidian"

    print(f"PASS nether_forgemaster_arena: size={size}, blocks={len(grid)}, palette={len(palette)}")


def validate_ocean():
    dv, size, palette, grid = load_nbt(OCEAN_NBT)
    assert dv == DATA_VERSION, f"Expected DataVersion {DATA_VERSION}, got {dv}"
    assert size == (33, 24, 33), f"Expected (33, 24, 33), got {size}"
    check_registry("ocean", palette)
    check_4way_symmetry("ocean", grid)

    # Verify central golden conch altar at (16, y, 16)
    assert grid[(CENTER, 5, CENTER)][0] == "minecraft:sea_lantern"
    assert grid[(CENTER, 6, CENTER)][0] == "minecraft:gold_block"
    assert grid[(CENTER, 7, CENTER)][0] == "minecraft:sea_lantern"
    assert grid[(CENTER, 8, CENTER)][0] == "minecraft:raw_gold_block"

    # Verify open underwater vertical dome clearance above altar (Y = 9..23)
    for y in range(9, 24):
        assert grid[(CENTER, y, CENTER)][0] == "minecraft:water", f"Ocean center blocked at Y={y}"

    # Verify 4 cardinal sea_lantern + cyan_stained_glass conduits
    for dx, dz in ((0, -8), (0, 8), (-8, 0), (8, 0)):
        assert grid[(CENTER + dx, 1, CENTER + dz)][0] == "minecraft:sea_lantern"
        assert grid[(CENTER + dx, 2, CENTER + dz)][0] == "minecraft:cyan_stained_glass"

    # Verify 4 cardinal trident spire center tips at Y=18
    for dx, dz in ((0, -14), (0, 14), (-14, 0), (14, 0)):
        assert grid[(CENTER + dx, 18, CENTER + dz)][0] == "minecraft:sea_lantern"

    print(f"PASS deep_ocean_poseidon_temple: size={size}, blocks={len(grid)}, palette={len(palette)}")


if __name__ == "__main__":
    validate_nether()
    validate_ocean()
    print("ALL BOSS ARENA VALIDATIONS PASSED")
