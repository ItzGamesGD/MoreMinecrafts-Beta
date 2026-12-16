#!/usr/bin/env python3
"""Reproducible Minecraft 26.3 U-01 boss arena templates (id/properties NBT schema).

Generates:
  - src/main/resources/data/moreminecrafts/structure/boss_arenas/nether_forgemaster_arena.nbt
  - src/main/resources/data/moreminecrafts/structure/boss_arenas/deep_ocean_poseidon_temple.nbt
"""
import argparse
from collections import Counter
import gzip
import io
import json
import math
from pathlib import Path
import sys

import nbtlib
from nbtlib import Compound, Int, List, String

ROOT = Path(__file__).resolve().parents[3]
OUT_DIR = ROOT / "src/main/resources/data/moreminecrafts/structure/boss_arenas"
NETHER_OUT = OUT_DIR / "nether_forgemaster_arena.nbt"
OCEAN_OUT = OUT_DIR / "deep_ocean_poseidon_temple.nbt"

DATA_VERSION = 5023
SIZE_XZ = 33
CENTER = 16  # 0-indexed (16, 16) == 1-indexed (17, 17)

SOLID_FOR_WALLS = {
    "polished_blackstone",
    "polished_blackstone_bricks",
    "gilded_blackstone",
    "nether_bricks",
    "basalt",
    "polished_basalt",
    "magma_block",
    "gold_block",
    "crying_obsidian",
    "dark_prismarine",
    "prismarine",
    "prismarine_bricks",
    "oxidized_copper",
    "oxidized_cut_copper",
    "sea_lantern",
}


class ArenaBuilder:
    def __init__(self, width: int, height: int, depth: int):
        self.size = (width, height, depth)
        self.blocks: dict[tuple[int, int, int], tuple[str, tuple[tuple[str, str], ...]]] = {}

    def put(self, x: int, y: int, z: int, name: str, props: dict[str, str] | None = None):
        assert 0 <= x < self.size[0] and 0 <= y < self.size[1] and 0 <= z < self.size[2], (
            f"Out of bounds: {(x, y, z)} for size {self.size} ({name})"
        )
        self.blocks[(x, y, z)] = (name, tuple(sorted((props or {}).items())))

    def get(self, x: int, y: int, z: int) -> str | None:
        entry = self.blocks.get((x, y, z))
        return entry[0] if entry else None

    def put_4way(self, dx: int, y: int, dz: int, name: str, props: dict[str, str] | None = None):
        """Place a block with exact 4-way 90-degree rotational symmetry around (CENTER, CENTER)."""
        for rx, rz in ((dx, dz), (-dz, dx), (-dx, -dz), (dz, -dx)):
            self.put(CENTER + rx, y, CENTER + rz, name, props)

    def put_8way(self, dx: int, y: int, dz: int, name: str, props: dict[str, str] | None = None):
        """Place a block with 8-way dihedral symmetry around (CENTER, CENTER)."""
        for sx, sz in ((dx, dz), (dz, dx)):
            self.put_4way(sx, y, sz, name, props)

    def stairs(self, x: int, y: int, z: int, name: str, facing: str, half: str = "bottom", waterlogged: bool = False):
        self.put(
            x,
            y,
            z,
            name,
            {
                "facing": facing,
                "half": half,
                "shape": "straight",
                "waterlogged": "true" if waterlogged else "false",
            },
        )

    def slab(self, x: int, y: int, z: int, name: str, kind: str = "bottom", waterlogged: bool = False):
        self.put(
            x,
            y,
            z,
            name,
            {
                "type": kind,
                "waterlogged": "true" if waterlogged else "false",
            },
        )

    def finish_walls(self, waterlogged: bool = False):
        """Compute wall connection states for every *_wall block."""
        wl = "true" if waterlogged else "false"
        for (x, y, z), (name, _) in list(self.blocks.items()):
            if not name.endswith("_wall"):
                continue

            def side(dx: int, dz: int) -> str:
                other = self.blocks.get((x + dx, y, z + dz))
                if other and (other[0].endswith("_wall") or other[0] in SOLID_FOR_WALLS):
                    above = self.blocks.get((x, y + 1, z))
                    has_solid_above = above is not None and above[0] not in ("air", "water")
                    return "tall" if has_solid_above else "low"
                return "none"

            states = {
                "north": side(0, -1),
                "south": side(0, 1),
                "east": side(1, 0),
                "west": side(-1, 0),
            }
            straight = (
                states["north"] != "none"
                and states["south"] != "none"
                and states["east"] == "none"
                and states["west"] == "none"
            ) or (
                states["east"] != "none"
                and states["west"] != "none"
                and states["north"] == "none"
                and states["south"] == "none"
            )
            above = self.blocks.get((x, y + 1, z))
            has_solid_above = above is not None and above[0] not in ("air", "water")
            up = "false" if (straight and not has_solid_above) else "true"
            self.blocks[(x, y, z)] = (
                name,
                tuple(sorted(dict(states, up=up, waterlogged=wl).items())),
            )

    def to_nbt_bytes(self) -> bytes:
        palette: list[Compound] = []
        lookup: dict[tuple[str, tuple[tuple[str, str], ...]], int] = {}
        entries: list[Compound] = []

        for pos, (name, properties) in sorted(self.blocks.items()):
            key = (name, properties)
            if key not in lookup:
                lookup[key] = len(palette)
                state = Compound({"id": String("minecraft:" + name)})
                if properties:
                    state["properties"] = Compound({k: String(v) for k, v in properties})
                palette.append(state)
            entries.append(Compound({"pos": List[Int](pos), "state": Int(lookup[key])}))

        structure = nbtlib.File(
            {
                "DataVersion": Int(DATA_VERSION),
                "size": List[Int](self.size),
                "palette": List[Compound](palette),
                "blocks": List[Compound](entries),
                "entities": List[Compound]([]),
            },
            root_name="",
        )
        raw = io.BytesIO()
        structure.write(raw)
        out = io.BytesIO()
        with gzip.GzipFile(filename="", mode="wb", fileobj=out, mtime=0) as gz:
            gz.write(raw.getvalue())
        return out.getvalue()


def inward_facing(dx: int, dz: int) -> str:
    """Facing direction pointing toward the center (0, 0)."""
    if abs(dx) >= abs(dz):
        return "west" if dx > 0 else "east"
    return "north" if dz > 0 else "south"


def outward_facing(dx: int, dz: int) -> str:
    """Facing direction pointing away from the center (0, 0)."""
    if abs(dx) >= abs(dz):
        return "east" if dx > 0 else "west"
    return "south" if dz > 0 else "north"


def build_nether_forgemaster_arena() -> ArenaBuilder:
    """33x28x33 circular Nether Boss Arena (Lava Forgemaster)."""
    height = 28
    b = ArenaBuilder(SIZE_XZ, height, SIZE_XZ)

    floor_y = 10

    # 1. Clear interior air above the circular footprint for open combat clearance
    for x in range(SIZE_XZ):
        for z in range(SIZE_XZ):
            dx, dz = x - CENTER, z - CENTER
            r = math.hypot(dx, dz)
            if r <= 16.25:
                for y in range(floor_y + 1, height):
                    b.put(x, y, z, "air")

    # 2. Tapered understructure belly & glowing magma under-lip (Y = 7..9)
    for x in range(SIZE_XZ):
        for z in range(SIZE_XZ):
            dx, dz = x - CENTER, z - CENTER
            r = math.hypot(dx, dz)
            if r <= 15.8:
                # Y = 9: solid under-deck with magma outer rim
                if 14.3 <= r <= 15.8:
                    b.put(x, 9, z, "magma_block" if (x + z) % 2 == 0 else "polished_blackstone_bricks")
                else:
                    b.put(x, 9, z, "polished_blackstone_bricks")
            if r <= 13.8:
                b.put(x, 8, z, "polished_blackstone_bricks" if r > 11.5 else "nether_bricks")
            if r <= 9.5:
                b.put(x, 7, z, "polished_blackstone_bricks")
            if r <= 6.2:
                b.put(x, 6, z, "polished_blackstone_bricks")

    # 3. Eight vertical polished_blackstone_bricks support pillars descending underneath (Y = 0..9)
    # 4 cardinal at distance 12, 4 diagonal at (9, 9) -> distance ~12.7
    pillar_centers = [
        (0, -12),
        (0, 12),
        (-12, 0),
        (12, 0),
        (-9, -9),
        (9, -9),
        (-9, 9),
        (9, 9),
    ]
    for pcx, pcz in pillar_centers:
        for ox in (-1, 0, 1):
            for oz in (-1, 0, 1):
                if abs(ox) == 1 and abs(oz) == 1:
                    # Corner chamfer only at capital (Y=8..9) and foot (Y=0)
                    for y in (0, 8, 9):
                        b.put(CENTER + pcx + ox, y, CENTER + pcz + oz, "polished_blackstone_bricks")
                else:
                    for y in range(0, 10):
                        block = "polished_blackstone" if y in (0, 9) else "polished_blackstone_bricks"
                        b.put(CENTER + pcx + ox, y, CENTER + pcz + oz, block)

    # 4. Hanging iron_chain accents descending from outer rim (16 symmetric points)
    chain_offsets = [
        (4, 14),
        (14, 4),
        (10, 11),
        (11, 10),
    ]
    for cdx, cdz in chain_offsets:
        for rx, rz in ((cdx, cdz), (-cdz, cdx), (-cdx, -cdz), (cdz, -cdx)):
            chain_len = 6 if (abs(cdx) + abs(cdz)) % 2 == 0 else 4
            for y in range(9 - chain_len, 9):
                b.put(CENTER + rx, y, CENTER + rz, "iron_chain", {"axis": "y", "waterlogged": "false"})

    # 5. Main radial combat floor (Y = 10)
    for x in range(SIZE_XZ):
        for z in range(SIZE_XZ):
            dx, dz = x - CENTER, z - CENTER
            r = math.hypot(dx, dz)
            if r > 15.8:
                continue
            # Radial/concentric pattern of polished_blackstone and nether_bricks
            if r >= 14.2:
                block = "polished_blackstone_bricks"
            elif 11.4 <= r <= 13.6 and abs(dx) >= 3 and abs(dz) >= 3:
                # 4 glowing crescent magma accents in intercardinal quadrants
                block = "magma_block"
            elif 10.5 <= r < 11.4 or 5.8 <= r < 6.8:
                block = "nether_bricks"
            elif abs(dx) == abs(dz) and 5 <= abs(dx) <= 10:
                block = "nether_bricks"
            else:
                block = "polished_blackstone" if (abs(dx) + abs(dz)) % 2 == 0 else "nether_bricks"
            b.put(x, floor_y, z, block)

    # 6. Four recessed 1-block-deep lava floor channels pointing to center along N/S/E/W
    for dist in range(5, 13):
        # Channel interior (Y=10 lava, Y=9 magma_block bed)
        b.put_4way(0, floor_y - 1, -dist, "magma_block")
        b.put_4way(0, floor_y, -dist, "lava", {"level": "0"})
        # Channel curbing along sides
        for side in (-1, 1):
            curb = "gilded_blackstone" if dist in (6, 9, 12) else "polished_blackstone_bricks"
            b.put_4way(side, floor_y, -dist, curb)

    # 7. Notched crenellated battlement perimeter wall (Y = 11..13)
    for x in range(SIZE_XZ):
        for z in range(SIZE_XZ):
            dx, dz = x - CENTER, z - CENTER
            r = math.hypot(dx, dz)
            if 14.8 <= r <= 16.1:
                # Base parapet (Y = 11)
                if (abs(dx) + abs(dz)) % 4 == 0:
                    b.put(x, floor_y + 1, z, "gilded_blackstone")
                else:
                    b.put(x, floor_y + 1, z, "polished_blackstone_bricks")

                # Crenellation pattern using symmetric octant angle
                angle_deg = (math.degrees(math.atan2(dz, dx)) + 360.0) % 90.0
                # Merlons at symmetric angular intervals, notched gaps in between
                merlon = int(angle_deg / 11.25) % 2 == 0
                if merlon:
                    b.put(x, floor_y + 2, z, "polished_blackstone")
                    if r >= 15.3:
                        b.stairs(x, floor_y + 3, z, "polished_blackstone_stairs", inward_facing(dx, dz))
                else:
                    b.put(x, floor_y + 2, z, "polished_blackstone_wall")

    # 8. Four Cardinal Towering Square Furnace Pillars (N, S, E, W) at distance 14
    # Build North pillar (dx=0, dz=-14) and rotate 4 ways
    directions = [
        ("north", 0, -1, "south"),  # pillar at (0, -14), faces south toward center
        ("east", 1, 0, "west"),     # pillar at (+14, 0), faces west toward center
        ("south", 0, 1, "north"),   # pillar at (0, +14), faces north toward center
        ("west", -1, 0, "east"),    # pillar at (-14, 0), faces east toward center
    ]
    for out_dir, ux, uz, in_dir in directions:
        # Perpendicular unit vector (px, pz)
        px, pz = -uz, ux
        base_x = CENTER + ux * 14
        base_z = CENTER + uz * 14

        # 3x3 tower shaft from Y=10..18 (extending down to Y=9 for solid footing)
        for across in (-1, 0, 1):
            for depth in (-1, 0, 1):  # depth=-1 is inner (toward center), depth=+1 is outer
                tx = base_x + px * across + ux * depth
                tz = base_z + pz * across + uz * depth
                for y in range(floor_y - 1, floor_y + 9):
                    is_corner = abs(across) == 1 and abs(depth) == 1
                    if is_corner:
                        block = "basalt" if y % 2 == 1 else "polished_blackstone"
                        props = {"axis": "y"} if block == "basalt" else None
                        b.put(tx, y, tz, block, props)
                    elif depth == 1 and across == 0:
                        # Outer face: gold/gilded slit matching reference
                        if floor_y + 2 <= y <= floor_y + 6:
                            b.put(tx, y, tz, "gold_block" if y == floor_y + 6 else "gilded_blackstone")
                        else:
                            b.put(tx, y, tz, "polished_blackstone_bricks")
                    elif depth == -1 and across == 0:
                        # Inner face: recessed lava chute pouring from Y=floor_y+6 down to floor_y+1
                        if floor_y + 1 <= y <= floor_y + 6:
                            b.put(tx, y, tz, "lava", {"level": "0" if y == floor_y + 6 else "8"})
                        elif y == floor_y:
                            b.put(tx, y, tz, "lava", {"level": "0"})
                        else:
                            b.put(tx, y, tz, "polished_blackstone")
                    elif depth == 0 and across == 0:
                        # Furnace core behind lava vent
                        if floor_y + 1 <= y <= floor_y + 6:
                            b.put(tx, y, tz, "magma_block")
                        else:
                            b.put(tx, y, tz, "polished_blackstone")
                    else:
                        # Side walls containing the lava chute
                        b.put(tx, y, tz, "polished_blackstone_bricks")

        # Furnace crown (Y = floor_y + 9 = 19)
        for across in (-1, 0, 1):
            for depth in (-1, 0, 1):
                tx = base_x + px * across + ux * depth
                tz = base_z + pz * across + uz * depth
                if across == 0 and depth == 0:
                    b.put(tx, floor_y + 9, tz, "crying_obsidian")
                elif abs(across) == 1 and abs(depth) == 1:
                    b.slab(tx, floor_y + 9, tz, "polished_blackstone_slab", "bottom")
                else:
                    face = in_dir if depth == 1 else out_dir if depth == -1 else (
                        "west" if px * across > 0 else "east" if px * across < 0 else (
                            "north" if pz * across > 0 else "south"
                        )
                    )
                    b.stairs(tx, floor_y + 9, tz, "polished_blackstone_stairs", face)

        # Flanking low buttress walls at across = ±2, depth = 0..1
        for side in (-2, 2):
            for depth in (0, 1):
                tx = base_x + px * side + ux * depth
                tz = base_z + pz * side + uz * depth
                for y in range(floor_y + 1, floor_y + 4):
                    b.put(tx, y, tz, "polished_blackstone_bricks")
                b.slab(tx, floor_y + 4, tz, "polished_blackstone_slab", "bottom")

    # 9. Central Core (16, 16) — Raised Octagonal Dais + Anvil-Shaped Dark Altar
    for dx in range(-4, 5):
        for dz in range(-4, 5):
            manhattan = abs(dx) + abs(dz)
            cheb = max(abs(dx), abs(dz))
            if manhattan > 6 or cheb > 4:
                continue
            x, z = CENTER + dx, CENTER + dz
            # Solid base under dais
            b.put(x, floor_y, z, "polished_blackstone")
            # Y = 11: Raised octagonal dais
            if manhattan == 6 or cheb == 4:
                b.slab(x, floor_y + 1, z, "polished_blackstone_slab", "bottom")
            elif manhattan == 5 or cheb == 3:
                # Bright gold octagonal ring matching reference image
                b.put(x, floor_y + 1, z, "gold_block" if (dx + dz) % 2 == 0 else "gilded_blackstone")
            else:
                b.put(x, floor_y + 1, z, "polished_blackstone")

    # Anvil-shaped dark altar at exact center (16, 16), Y = 12..14
    # Y = 12: 3x3 altar plinth (crying_obsidian core + polished_blackstone)
    for dx in (-1, 0, 1):
        for dz in (-1, 0, 1):
            block = "crying_obsidian" if (dx == 0 and dz == 0) else "polished_blackstone"
            if abs(dx) == 1 and abs(dz) == 1:
                b.slab(CENTER + dx, floor_y + 2, CENTER + dz, "polished_blackstone_slab", "bottom")
            else:
                b.put(CENTER + dx, floor_y + 2, CENTER + dz, block)

    # Y = 13: Narrow anvil waist (crying_obsidian center + inverted stairs creating anvil silhouette)
    b.put(CENTER, floor_y + 3, CENTER, "crying_obsidian")
    b.stairs(CENTER - 1, floor_y + 3, CENTER, "polished_blackstone_stairs", "east", half="top")
    b.stairs(CENTER + 1, floor_y + 3, CENTER, "polished_blackstone_stairs", "west", half="top")
    b.stairs(CENTER, floor_y + 3, CENTER - 1, "polished_blackstone_stairs", "south", half="top")
    b.stairs(CENTER, floor_y + 3, CENTER + 1, "polished_blackstone_stairs", "north", half="top")

    # Y = 14: Wide anvil crown with gold_block center inlay (4-way symmetric)
    for dx in (-1, 0, 1):
        for dz in (-1, 0, 1):
            if dx == 0 and dz == 0:
                b.put(CENTER, floor_y + 4, CENTER, "gold_block")
            elif abs(dx) + abs(dz) == 1:
                b.put(CENTER + dx, floor_y + 4, CENTER + dz, "polished_blackstone")
            else:
                b.slab(CENTER + dx, floor_y + 4, CENTER + dz, "polished_blackstone_slab", "bottom")

    b.finish_walls(waterlogged=False)
    return b


def build_deep_ocean_poseidon_temple() -> ArenaBuilder:
    """33x24x33 circular Deep Ocean Boss Temple (Deep-Sea Poseidon)."""
    height = 24
    b = ArenaBuilder(SIZE_XZ, height, SIZE_XZ)

    floor_y = 2

    # 1. Fill interior underwater column with water (level=0) for clean underwater placement
    for x in range(SIZE_XZ):
        for z in range(SIZE_XZ):
            dx, dz = x - CENTER, z - CENTER
            r = math.hypot(dx, dz)
            if r <= 16.25:
                for y in range(floor_y + 1, height):
                    b.put(x, y, z, "water", {"level": "0"})

    # 2. Multi-layered circular platform (Y = 0..2)
    for x in range(SIZE_XZ):
        for z in range(SIZE_XZ):
            dx, dz = x - CENTER, z - CENTER
            r = math.hypot(dx, dz)
            if r <= 16.2:
                b.put(x, 0, z, "dark_prismarine")
            if r <= 15.9:
                b.put(x, 1, z, "dark_prismarine")
            if r <= 15.6:
                # Inner mosaic floor at Y = 2
                if r >= 14.5:
                    block = "dark_prismarine"
                elif 13.5 <= r < 14.5:
                    block = "oxidized_copper" if (abs(dx) + abs(dz)) % 2 == 0 else "dark_prismarine"
                elif 10.2 <= r < 11.2:
                    block = "dark_prismarine"
                elif 6.2 <= r < 7.0:
                    block = "oxidized_copper"
                else:
                    block = "prismarine_bricks" if (abs(dx) + abs(dz)) % 2 == 0 else "prismarine"
                b.put(x, floor_y, z, block)

    # Scattered symmetric magma_block vents in the 4 intercardinal quadrants
    for mdx, mdz in ((7, 7), (9, 8), (8, 9), (11, 6), (6, 11)):
        b.put_4way(mdx, floor_y, mdz, "magma_block")

    # 3. Four straight flush sea_lantern floor conduits covered with cyan_stained_glass (N, S, E, W)
    for dist in range(5, 14):
        b.put_4way(0, floor_y - 1, -dist, "sea_lantern")
        b.put_4way(0, floor_y, -dist, "cyan_stained_glass")
        for side in (-1, 1):
            b.put_4way(side, floor_y, -dist, "dark_prismarine")

    # 4. Open circular colonnade perimeter (Y = 3..9)
    # 16 evenly spaced columns around radius ~15.0, skipping the 4 exact cardinal points (occupied by spires)
    for idx in range(16):
        if idx % 4 == 0:
            continue
        angle = math.radians(idx * 22.5)
        cx = round(CENTER + 15.0 * math.cos(angle))
        cz = round(CENTER + 15.0 * math.sin(angle))
        for y in range(floor_y + 1, floor_y + 6):  # Y = 3..7
            block = "dark_prismarine" if y in (floor_y + 1, floor_y + 5) else "prismarine"
            b.put(cx, y, cz, block)

    # Low outer curb ring (Y = 3) and continuous upper lintel ring (Y = 8..9)
    for x in range(SIZE_XZ):
        for z in range(SIZE_XZ):
            dx, dz = x - CENTER, z - CENTER
            r = math.hypot(dx, dz)
            if 14.5 <= r <= 15.7:
                # Upper lintel at Y = 8 (floor_y + 6)
                b.put(x, floor_y + 6, z, "oxidized_cut_copper" if (abs(dx) + abs(dz)) % 2 == 0 else "dark_prismarine")
                # Slab cap at Y = 9 (floor_y + 7)
                b.slab(x, floor_y + 7, z, "prismarine_brick_slab", "bottom", waterlogged=True)
            if 15.1 <= r <= 15.7 and b.get(x, floor_y + 1, z) == "water":
                # Subtle low outer curb along the very rim
                b.slab(x, floor_y + 1, z, "dark_prismarine_slab", "bottom", waterlogged=True)

    # 5. Four Cardinal Ornate Trident-Shaped Resonance Spires (N, S, E, W) at distance 14
    directions = [
        (0, -1),  # North
        (1, 0),   # East
        (0, 1),   # South
        (-1, 0),  # West
    ]
    for ux, uz in directions:
        px, pz = -uz, ux  # tangential axis perpendicular to radius
        base_x = CENTER + ux * 14
        base_z = CENTER + uz * 14

        # Base pedestal (3x3, Y = 3..8) with glowing sea_lantern archway on inner face
        for across in (-1, 0, 1):
            for depth in (-1, 0, 1):
                tx = base_x + px * across + ux * depth
                tz = base_z + pz * across + uz * depth
                for y in range(floor_y + 1, floor_y + 7):  # Y = 3..8
                    if depth == -1 and across == 0 and y in (floor_y + 1, floor_y + 2):
                        # Glowing sea_lantern portal on inner face connecting to conduit
                        b.put(tx, y, tz, "sea_lantern")
                    elif abs(across) == 1 and abs(depth) == 1:
                        b.put(tx, y, tz, "dark_prismarine")
                    elif y == floor_y + 6:
                        b.put(tx, y, tz, "oxidized_cut_copper")
                    else:
                        b.put(tx, y, tz, "prismarine_bricks" if y % 2 == 1 else "prismarine")

        # Tapered spire shaft (Y = 9..13)
        for y in range(floor_y + 7, floor_y + 12):  # Y = 9..13
            b.put(base_x, y, base_z, "oxidized_copper" if y in (floor_y + 8, floor_y + 11) else "dark_prismarine")
            if y <= floor_y + 8:
                for side in (-1, 1):
                    b.put(base_x + px * side, y, base_z + pz * side, "prismarine_wall")

        # Trident crossbar at Y = 14 (floor_y + 12), width 5 along tangential axis
        cross_y = floor_y + 12
        for across in (-2, -1, 0, 1, 2):
            tx = base_x + px * across
            tz = base_z + pz * across
            block = "oxidized_cut_copper" if across == 0 else "dark_prismarine" if abs(across) == 2 else "prismarine"
            b.put(tx, cross_y, tz, block)

        # Trident 3 prongs (Y = 15..18) with glowing sea_lantern tips
        # Outer prongs at across = -2, +2 (height 3: Y = 15..17)
        for across in (-2, 2):
            tx = base_x + px * across
            tz = base_z + pz * across
            b.put(tx, cross_y + 1, tz, "prismarine_wall")
            b.put(tx, cross_y + 2, tz, "prismarine_wall")
            b.put(tx, cross_y + 3, tz, "sea_lantern")

        # Center prong at across = 0 (height 4: Y = 15..18)
        b.put(base_x, cross_y + 1, base_z, "oxidized_copper")
        b.put(base_x, cross_y + 2, base_z, "prismarine")
        b.put(base_x, cross_y + 3, base_z, "prismarine_wall")
        b.put(base_x, cross_y + 4, base_z, "sea_lantern")

    # 6. Central Core (16, 16) — Stepped Circular Ritual Dais + Golden Conch-Shell Altar
    # Lower dais step (Y = 3, r <= 5.2)
    for dx in range(-5, 6):
        for dz in range(-5, 6):
            r = math.hypot(dx, dz)
            if r > 5.25:
                continue
            x, z = CENTER + dx, CENTER + dz
            if r >= 4.2:
                b.stairs(x, floor_y + 1, z, "dark_prismarine_stairs", inward_facing(dx, dz), waterlogged=True)
            elif (abs(dx) == 0 and abs(dz) == 3) or (abs(dz) == 0 and abs(dx) == 3):
                b.put(x, floor_y + 1, z, "gold_block")
            else:
                b.put(x, floor_y + 1, z, "prismarine_bricks")

    # Upper dais step (Y = 4, r <= 3.1)
    for dx in range(-3, 4):
        for dz in range(-3, 4):
            r = math.hypot(dx, dz)
            if r > 3.15:
                continue
            x, z = CENTER + dx, CENTER + dz
            if r >= 2.2:
                if abs(dx) == 2 and abs(dz) == 2:
                    b.put(x, floor_y + 2, z, "raw_gold_block")
                else:
                    b.stairs(x, floor_y + 2, z, "dark_prismarine_stairs", inward_facing(dx, dz), waterlogged=True)
            else:
                b.put(x, floor_y + 2, z, "dark_prismarine")

    # Golden Conch-Shell Altar pedestal & crest centered at (16, 16), Y = 5..8
    # Y = 5: 3x3 altar base (sea_lantern heart + dark_prismarine + oxidized_copper)
    for dx in (-1, 0, 1):
        for dz in (-1, 0, 1):
            if dx == 0 and dz == 0:
                b.put(CENTER, floor_y + 3, CENTER, "sea_lantern")
            elif abs(dx) == 1 and abs(dz) == 1:
                b.put(CENTER + dx, floor_y + 3, CENTER + dz, "dark_prismarine")
            else:
                b.put(CENTER + dx, floor_y + 3, CENTER + dz, "oxidized_copper")

    # Y = 6: Golden crown table
    for dx in (-1, 0, 1):
        for dz in (-1, 0, 1):
            if dx == 0 and dz == 0:
                b.put(CENTER, floor_y + 4, CENTER, "gold_block")
            elif abs(dx) + abs(dz) == 1:
                b.put(CENTER + dx, floor_y + 4, CENTER + dz, "raw_gold_block")
            else:
                b.slab(CENTER + dx, floor_y + 4, CENTER + dz, "dark_prismarine_slab", "top", waterlogged=True)

    # Y = 7..8: Sculptural conch-shell core (4-way symmetric golden spiral/dome)
    b.put(CENTER, floor_y + 5, CENTER, "sea_lantern")
    for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        b.put(CENTER + dx, floor_y + 5, CENTER + dz, "gold_block")
    b.put(CENTER, floor_y + 6, CENTER, "raw_gold_block")

    # 7. Inner-floor decorative coral & sea pickle clusters (symmetric in all 4 quadrants, outside combat core)
    coral_clusters = [
        (8, 10, "tube_coral_block", 2),
        (9, 10, "tube_coral_block", 1),
        (10, 8, "brain_coral_block", 2),
        (10, 9, "bubble_coral_block", 1),
        (11, 7, "bubble_coral_block", 1),
        (7, 11, "brain_coral_block", 1),
    ]
    for cdx, cdz, coral, h in coral_clusters:
        for y in range(floor_y + 1, floor_y + 1 + h):
            b.put_4way(cdx, y, cdz, coral)
        if h == 1:
            b.put_4way(cdx, floor_y + 2, cdz, "sea_pickle", {"pickles": "3", "waterlogged": "true"})

    b.finish_walls(waterlogged=True)
    return b


def summarize(name: str, builder: ArenaBuilder, raw: bytes) -> dict:
    counts = Counter(block_name for block_name, _ in builder.blocks.values())
    non_air = sum(v for k, v in counts.items() if k not in ("air", "water"))
    return {
        "name": name,
        "size": list(builder.size),
        "center_0_indexed": [CENTER, CENTER],
        "center_1_indexed": [CENTER + 1, CENTER + 1],
        "total_cells": len(builder.blocks),
        "non_fluid_blocks": non_air,
        "bytes": len(raw),
        "top_blocks": counts.most_common(12),
    }


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--check", action="store_true", help="Verify committed .nbt files match generated output")
    args = parser.parse_args()

    targets = [
        ("nether_forgemaster_arena", NETHER_OUT, build_nether_forgemaster_arena()),
        ("deep_ocean_poseidon_temple", OCEAN_OUT, build_deep_ocean_poseidon_temple()),
    ]

    summaries = []
    for name, path, builder in targets:
        raw = builder.to_nbt_bytes()
        if args.check:
            if not path.exists():
                print(f"MISSING: {path}", file=sys.stderr)
                sys.exit(1)
            if path.read_bytes() != raw:
                print(f"DRIFT: {path} does not match generated output", file=sys.stderr)
                sys.exit(1)
        else:
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_bytes(raw)
        summaries.append(summarize(name, builder, raw))

    print(json.dumps(summaries, indent=2))


if __name__ == "__main__":
    main()
