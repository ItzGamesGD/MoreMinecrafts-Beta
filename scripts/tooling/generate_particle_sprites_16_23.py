#!/usr/bin/env python3
"""Generate 32x32 custom Minecraft particle sprite sequences (#16-#23).

Produces:
- 32 RGBA 32x32 PNG frames (<name>_0.png .. <name>_3.png) with crisp hard pixel edges
  under src/main/resources/assets/moreminecrafts/textures/particle/
- 8 Minecraft particle definition JSONs (<name>.json)
  under src/main/resources/assets/moreminecrafts/particles/
- Optional 8-row x 4-column labeled contact-sheet preview PNG on #0D0E14 background.
"""

from __future__ import annotations

import argparse
import json
import math
from pathlib import Path
from typing import Dict, Iterable, List, Tuple

from PIL import Image, ImageDraw, ImageFont

MOD_ID = "moreminecrafts"
FRAME_SIZE = 32
BG_PREVIEW = (0x0D, 0x0E, 0x14, 255)

RGBA = Tuple[int, int, int, int]

# ---------------------------------------------------------------------------
# Palettes matched to IMG_1501.jpeg (#16-#19) and IMG_1503.jpeg (#20-#23)
# ---------------------------------------------------------------------------

# Magenta-Violet Rift family (#16-#19)
RIFT_WHITE: RGBA = (255, 255, 255, 255)
RIFT_PINK_WHITE: RGBA = (255, 214, 255, 255)
RIFT_LAVENDER: RGBA = (232, 168, 255, 255)
RIFT_MAGENTA_BRIGHT: RGBA = (242, 92, 255, 255)
RIFT_MAGENTA: RGBA = (214, 56, 245, 255)
RIFT_VIOLET: RGBA = (164, 34, 224, 255)
RIFT_PURPLE_DEEP: RGBA = (108, 20, 168, 255)
RIFT_OBSIDIAN_MID: RGBA = (66, 14, 110, 255)
RIFT_OBSIDIAN_DARK: RGBA = (36, 8, 64, 255)
RIFT_STEAM_CORE: RGBA = (244, 228, 255, 255)
RIFT_STEAM_MID: RGBA = (204, 152, 244, 255)
RIFT_STEAM_EDGE: RGBA = (146, 80, 208, 255)
RIFT_STEAM_DARK: RGBA = (92, 36, 150, 255)
RIFT_SPARK_HOT: RGBA = (255, 84, 232, 255)

# Cyan Soul-Fire & Hydro family (#20-#23)
SOUL_WHITE: RGBA = (255, 255, 255, 255)
SOUL_PALE: RGBA = (202, 255, 250, 255)
SOUL_BRIGHT: RGBA = (118, 255, 244, 255)
SOUL_CYAN: RGBA = (0x30, 0xE8, 0xD8, 255)  # #30E8D8
SOUL_TEAL: RGBA = (22, 178, 186, 255)
SOUL_DEEP: RGBA = (14, 112, 134, 255)
SOUL_DARK: RGBA = (10, 68, 92, 255)

HYDRO_WHITE: RGBA = (255, 255, 255, 255)
HYDRO_PALE: RGBA = (196, 255, 248, 255)
HYDRO_RIM: RGBA = (0x3A, 0xF0, 0xD8, 255)  # #3AF0D8
HYDRO_MID: RGBA = (34, 198, 192, 255)
HYDRO_DEEP: RGBA = (18, 132, 142, 255)
HYDRO_TINT: RGBA = (24, 138, 148, 72)


def new_frame() -> Image.Image:
    return Image.new("RGBA", (FRAME_SIZE, FRAME_SIZE), (0, 0, 0, 0))


def px(img: Image.Image, x: int, y: int, color: RGBA) -> None:
    if 0 <= x < FRAME_SIZE and 0 <= y < FRAME_SIZE:
        img.putpixel((x, y), color)


def paint_pattern(
    img: Image.Image,
    pattern: List[str],
    palette: Dict[str, RGBA],
    ox: int = 0,
    oy: int = 0,
) -> None:
    for row_idx, row in enumerate(pattern):
        for col_idx, ch in enumerate(row):
            if ch in palette:
                px(img, ox + col_idx, oy + row_idx, palette[ch])


def draw_disk(
    img: Image.Image,
    cx: float,
    cy: float,
    r: float,
    color: RGBA,
) -> None:
    r2 = r * r
    for y in range(FRAME_SIZE):
        for x in range(FRAME_SIZE):
            if (x - cx) ** 2 + (y - cy) ** 2 <= r2:
                px(img, x, y, color)


def draw_ellipse_ring(
    img: Image.Image,
    cx: float,
    cy: float,
    r_inner: float,
    r_outer: float,
    color: RGBA,
) -> None:
    ri2 = r_inner * r_inner
    ro2 = r_outer * r_outer
    for y in range(FRAME_SIZE):
        for x in range(FRAME_SIZE):
            d2 = (x - cx) ** 2 + (y - cy) ** 2
            if ri2 <= d2 <= ro2:
                px(img, x, y, color)


# ---------------------------------------------------------------------------
# Row 1 / #16: rift_spark (magenta-violet 4-point star spark)
# ---------------------------------------------------------------------------
def make_rift_spark() -> List[Image.Image]:
    cx, cy = 16, 16
    frames: List[Image.Image] = []

    # Frame 0: tiny bright white-magenta flash
    f0 = new_frame()
    for d in range(1, 5):
        col = RIFT_PINK_WHITE if d <= 1 else (RIFT_MAGENTA_BRIGHT if d == 2 else (RIFT_VIOLET if d == 3 else RIFT_PURPLE_DEEP))
        px(f0, cx, cy - d, col)
        px(f0, cx, cy + d, col)
        if d <= 4:
            px(f0, cx - d, cy, col)
            px(f0, cx + d, cy, col)
    for dx, dy in [(-1, -1), (1, -1), (-1, 1), (1, 1)]:
        px(f0, cx + dx, cy + dy, RIFT_PINK_WHITE)
        px(f0, cx + 2 * dx, cy + 2 * dy, RIFT_VIOLET)
    px(f0, cx, cy, RIFT_WHITE)
    frames.append(f0)

    # Frame 1: full sharp 4-point cross spark (matches #16 reference)
    f1 = new_frame()
    # Cardinal outer violet shoulders
    for d in range(1, 13):
        # Vertical arm (longer, up to 12px each side)
        if d <= 2:
            col = RIFT_WHITE
        elif d <= 4:
            col = RIFT_PINK_WHITE
        elif d <= 7:
            col = RIFT_MAGENTA_BRIGHT
        elif d <= 10:
            col = RIFT_VIOLET
        else:
            col = RIFT_PURPLE_DEEP
        px(f1, cx, cy - d, col)
        px(f1, cx, cy + d, col)
        if d <= 5:
            side_col = RIFT_PINK_WHITE if d <= 2 else (RIFT_MAGENTA if d <= 3 else RIFT_PURPLE_DEEP)
            px(f1, cx - 1, cy - d, side_col)
            px(f1, cx + 1, cy - d, side_col)
            px(f1, cx - 1, cy + d, side_col)
            px(f1, cx + 1, cy + d, side_col)

    # Horizontal arm (up to 10px each side)
    for d in range(1, 11):
        if d <= 2:
            col = RIFT_WHITE
        elif d <= 4:
            col = RIFT_PINK_WHITE
        elif d <= 6:
            col = RIFT_MAGENTA_BRIGHT
        elif d <= 8:
            col = RIFT_VIOLET
        else:
            col = RIFT_PURPLE_DEEP
        px(f1, cx - d, cy, col)
        px(f1, cx + d, cy, col)
        if d <= 4:
            side_col = RIFT_PINK_WHITE if d <= 2 else (RIFT_MAGENTA if d == 3 else RIFT_PURPLE_DEEP)
            px(f1, cx - d, cy - 1, side_col)
            px(f1, cx - d, cy + 1, side_col)
            px(f1, cx + d, cy - 1, side_col)
            px(f1, cx + d, cy + 1, side_col)

    # 4 diagonal rays with crisp pixel taper + outer detached glint
    for sx in (-1, 1):
        for sy in (-1, 1):
            for d in (1, 2, 3, 4, 5, 6, 8):
                if d == 1:
                    col = RIFT_WHITE
                elif d == 2:
                    col = RIFT_PINK_WHITE
                elif d == 3:
                    col = RIFT_MAGENTA_BRIGHT
                elif d == 4:
                    col = RIFT_MAGENTA
                elif d == 5:
                    col = RIFT_VIOLET
                else:
                    col = RIFT_PURPLE_DEEP
                px(f1, cx + sx * d, cy + sy * d, col)
    # Bright 3x3 core
    for dy in (-1, 0, 1):
        for dx in (-1, 0, 1):
            px(f1, cx + dx, cy + dy, RIFT_WHITE if abs(dx) + abs(dy) <= 1 else RIFT_PINK_WHITE)
    frames.append(f1)

    # Frame 2: thinner fading tips
    f2 = new_frame()
    for d in range(1, 11):
        if d in (9,):
            continue  # slight break near outer tip
        col = RIFT_PINK_WHITE if d <= 2 else (RIFT_MAGENTA if d <= 5 else (RIFT_VIOLET if d <= 7 else RIFT_PURPLE_DEEP))
        px(f2, cx, cy - d, col)
        px(f2, cx, cy + d, col)
    for d in range(1, 9):
        if d == 7:
            continue
        col = RIFT_PINK_WHITE if d <= 2 else (RIFT_MAGENTA if d <= 4 else (RIFT_VIOLET if d <= 6 else RIFT_PURPLE_DEEP))
        px(f2, cx - d, cy, col)
        px(f2, cx + d, cy, col)
    for sx in (-1, 1):
        for sy in (-1, 1):
            px(f2, cx + sx * 2, cy + sy * 2, RIFT_MAGENTA)
            px(f2, cx + sx * 4, cy + sy * 4, RIFT_VIOLET)
            px(f2, cx + sx * 6, cy + sy * 6, RIFT_PURPLE_DEEP)
    px(f2, cx, cy, RIFT_WHITE)
    for dx, dy in [(-1, 0), (1, 0), (0, -1), (0, 1)]:
        px(f2, cx + dx, cy + dy, RIFT_PINK_WHITE)
    frames.append(f2)

    # Frame 3: 4 tiny dissipating purple pixel embers
    f3 = new_frame()
    for dx, dy in [(0, -8), (0, 8), (-7, 0), (7, 0)]:
        px(f3, cx + dx, cy + dy, RIFT_MAGENTA_BRIGHT)
        step_x = 1 if dx > 0 else (-1 if dx < 0 else 0)
        step_y = 1 if dy > 0 else (-1 if dy < 0 else 0)
        px(f3, cx + dx + step_x, cy + dy + step_y, RIFT_VIOLET)
        px(f3, cx + dx - step_x, cy + dy - step_y, RIFT_PURPLE_DEEP)
    frames.append(f3)

    return frames


# ---------------------------------------------------------------------------
# Row 2 / #17: crying_obsidian_drop (glowing purple-magenta crystal droplet)
# ---------------------------------------------------------------------------
def _render_droplet(
    cx: float,
    top_y: int,
    height: int,
    max_rx: float,
    shimmer_phase: int,
    trailing_pip: bool = False,
) -> Image.Image:
    img = new_frame()
    mask = [[False] * FRAME_SIZE for _ in range(FRAME_SIZE)]

    for y in range(top_y, top_y + height + 1):
        if not (0 <= y < FRAME_SIZE):
            continue
        t = (y - top_y) / max(1, height)  # 0 at tip, 1 at bottom
        if t < 0.64:
            # Classic smooth crystal teardrop profile (pointed tip swelling smoothly to bulb)
            u = t / 0.64
            half_w = max_rx * (u ** 0.88)
        else:
            # Full rounded bulbous crystal base
            u = (t - 0.64) / 0.36
            half_w = max_rx * math.sqrt(max(0.0, 1.0 - u * u))
        if t <= 0.05:
            half_w = 0.45
        for x in range(FRAME_SIZE):
            if abs(x - cx) <= half_w:
                mask[y][x] = True

    # Determine outline vs interior
    for y in range(FRAME_SIZE):
        for x in range(FRAME_SIZE):
            if not mask[y][x]:
                continue
            neighbors = 0
            for dx, dy in [(-1, 0), (1, 0), (0, -1), (0, 1)]:
                nx, ny = x + dx, y + dy
                if 0 <= nx < FRAME_SIZE and 0 <= ny < FRAME_SIZE and mask[ny][nx]:
                    neighbors += 1
            t = (y - top_y) / max(1, height)
            dx_rel = (x - cx) / max(1.0, max_rx)

            if neighbors < 4:
                # Glowing magenta-purple rim (brighter at lower bulb and top tip)
                if t > 0.70 or t < 0.12:
                    col = RIFT_MAGENTA_BRIGHT
                elif dx_rel < -0.45:
                    col = RIFT_VIOLET
                else:
                    col = RIFT_MAGENTA
                px(img, x, y, col)
            else:
                # Faceted dark obsidian-purple crystal body
                if dx_rel < -0.15 and 0.20 <= t <= 0.76:
                    col = RIFT_OBSIDIAN_MID
                elif dx_rel > 0.25 and 0.35 <= t <= 0.68:
                    col = RIFT_OBSIDIAN_DARK
                elif t > 0.74:
                    col = RIFT_PURPLE_DEEP
                else:
                    col = RIFT_OBSIDIAN_DARK
                px(img, x, y, col)

    # Inner purple-magenta crystal glow along lower-right curve & base
    bottom_y = top_y + height
    for y in range(top_y + int(height * 0.56), bottom_y):
        for x in range(FRAME_SIZE):
            if not mask[y][x]:
                continue
            dx_rel = (x - cx) / max(1.0, max_rx)
            t = (y - top_y) / max(1, height)
            if 0.20 <= dx_rel <= 0.78 and 0.66 <= t <= 0.86:
                px(img, x, y, RIFT_VIOLET)
            if -0.25 <= dx_rel <= 0.68 and 0.80 <= t <= 0.92:
                px(img, x, y, RIFT_MAGENTA)

    # Shimmering bright lavender-white specular highlight on upper-left facet
    shift = [0, 1, 2, 1][shimmer_phase]
    hx = int(round(cx - max_rx * 0.36))
    hy = top_y + int(height * 0.42) + shift
    px(img, hx + 1, hy - 2, RIFT_LAVENDER)
    px(img, hx, hy - 1, RIFT_PINK_WHITE)
    px(img, hx + 1, hy - 1, RIFT_WHITE)
    px(img, hx, hy, RIFT_WHITE)
    px(img, hx + 1, hy, RIFT_PINK_WHITE if shimmer_phase in (1, 2) else RIFT_LAVENDER)
    px(img, hx, hy + 1, RIFT_WHITE if shimmer_phase in (1, 2) else RIFT_LAVENDER)
    px(img, hx, hy + 2, RIFT_MAGENTA_BRIGHT)

    # Lower-right curved bounce highlight
    rx = int(round(cx + max_rx * 0.48))
    ry = top_y + int(height * 0.76)
    if shimmer_phase == 0:
        px(img, rx, ry, RIFT_LAVENDER)
        px(img, rx - 1, ry + 1, RIFT_MAGENTA_BRIGHT)
    elif shimmer_phase == 1:
        px(img, rx, ry, RIFT_WHITE)
        px(img, rx - 1, ry + 1, RIFT_LAVENDER)
        px(img, rx - 2, ry + 1, RIFT_MAGENTA_BRIGHT)
    elif shimmer_phase == 2:
        px(img, rx, ry - 1, RIFT_LAVENDER)
        px(img, rx, ry, RIFT_WHITE)
        px(img, rx - 1, ry + 1, RIFT_PINK_WHITE)
        px(img, int(round(cx)), top_y, RIFT_LAVENDER)
    else:
        px(img, rx, ry, RIFT_PINK_WHITE)
        px(img, rx - 1, ry + 1, RIFT_LAVENDER)

    if trailing_pip:
        px(img, int(round(cx)), top_y - 2, RIFT_VIOLET)
        px(img, int(round(cx)), top_y - 3, RIFT_PURPLE_DEEP)

    return img


def make_crying_obsidian_drop() -> List[Image.Image]:
    # Slight vertical elongation and bright lavender highlight shimmer across frames 0-3
    return [
        _render_droplet(cx=16.0, top_y=8, height=15, max_rx=5.6, shimmer_phase=0, trailing_pip=False),
        _render_droplet(cx=16.0, top_y=7, height=17, max_rx=5.4, shimmer_phase=1, trailing_pip=False),
        _render_droplet(cx=16.0, top_y=7, height=19, max_rx=5.0, shimmer_phase=2, trailing_pip=False),
        _render_droplet(cx=16.0, top_y=8, height=19, max_rx=4.7, shimmer_phase=3, trailing_pip=True),
    ]


# ---------------------------------------------------------------------------
# Row 3 / #18: gravity_rune (neon violet diamond rune glyph)
# ---------------------------------------------------------------------------
def _draw_diamond_rune(
    outer_r: int,
    outer_col: RGBA,
    mid_col: RGBA,
    corner_col: RGBA,
    inner_col: RGBA,
    core_col: RGBA,
    broken: bool = False,
    outer_sparks: bool = False,
    bloom_core: bool = False,
) -> Image.Image:
    img = new_frame()
    cx, cy = 16, 16

    for y in range(FRAME_SIZE):
        for x in range(FRAME_SIZE):
            md = abs(x - cx) + abs(y - cy)
            if md == outer_r:
                if broken and ((x + y) % 2 == 0 or (abs(x - cx) == 3)):
                    continue
                px(img, x, y, outer_col)
            elif md == outer_r - 1:
                if broken and ((x * 3 + y) % 3 != 0):
                    continue
                px(img, x, y, mid_col)
            elif md == outer_r - 2 and not broken:
                px(img, x, y, RIFT_OBSIDIAN_MID)

    # Corner highlights on the 4 diamond vertices
    for dx, dy in [(0, -outer_r), (0, outer_r), (-outer_r, 0), (outer_r, 0)]:
        px(img, cx + dx, cy + dy, corner_col)
        if not broken:
            sx = -1 if dx > 0 else (1 if dx < 0 else 0)
            sy = -1 if dy > 0 else (1 if dy < 0 else 0)
            px(img, cx + dx + sx, cy + dy + sy, RIFT_WHITE if bloom_core else corner_col)

    # Inner diamond / cross core
    if bloom_core:
        for dy in range(-2, 3):
            for dx in range(-2, 3):
                d = abs(dx) + abs(dy)
                if d == 0:
                    px(img, cx + dx, cy + dy, RIFT_WHITE)
                elif d == 1:
                    px(img, cx + dx, cy + dy, RIFT_PINK_WHITE)
                elif d == 2:
                    px(img, cx + dx, cy + dy, inner_col)
    elif not broken:
        px(img, cx, cy, core_col)
        for dx, dy in [(-1, 0), (1, 0), (0, -1), (0, 1)]:
            px(img, cx + dx, cy + dy, inner_col)
    else:
        px(img, cx, cy, core_col)

    if outer_sparks:
        for dx, dy in [(0, -(outer_r + 2)), (0, outer_r + 2), (-(outer_r + 2), 0), (outer_r + 2, 0)]:
            px(img, cx + dx, cy + dy, RIFT_MAGENTA_BRIGHT)

    return img


def make_gravity_rune() -> List[Image.Image]:
    # Frames 0-3: pulse brightness from dim violet to bright magenta core and fade out
    f0 = _draw_diamond_rune(
        outer_r=6,
        outer_col=RIFT_PURPLE_DEEP,
        mid_col=RIFT_VIOLET,
        corner_col=RIFT_VIOLET,
        inner_col=RIFT_PURPLE_DEEP,
        core_col=RIFT_MAGENTA,
    )
    # Frame 1: reference #18 neon violet diamond rune
    f1 = _draw_diamond_rune(
        outer_r=7,
        outer_col=RIFT_VIOLET,
        mid_col=RIFT_MAGENTA_BRIGHT,
        corner_col=RIFT_LAVENDER,
        inner_col=RIFT_MAGENTA_BRIGHT,
        core_col=RIFT_WHITE,
    )
    # Frame 2: peak bright magenta-white core pulse
    f2 = _draw_diamond_rune(
        outer_r=7,
        outer_col=RIFT_MAGENTA,
        mid_col=RIFT_PINK_WHITE,
        corner_col=RIFT_WHITE,
        inner_col=RIFT_MAGENTA_BRIGHT,
        core_col=RIFT_WHITE,
        outer_sparks=True,
        bloom_core=True,
    )
    # Frame 3: fading out broken violet rune
    f3 = _draw_diamond_rune(
        outer_r=8,
        outer_col=RIFT_PURPLE_DEEP,
        mid_col=RIFT_VIOLET,
        corner_col=RIFT_MAGENTA,
        inner_col=RIFT_PURPLE_DEEP,
        core_col=RIFT_VIOLET,
        broken=True,
    )
    return [f0, f1, f2, f3]


# ---------------------------------------------------------------------------
# Row 4 / #19: rift_steam (purple-white swirling arcane steam wisp with magenta sparks)
# ---------------------------------------------------------------------------
def _render_steam_curve(
    points: List[Tuple[float, float, float]],
    sparks: List[Tuple[int, int, RGBA]],
) -> Image.Image:
    """Render a crisp pixel-art swirling ribbon from (x, y, radius) control points."""
    img = new_frame()
    samples: List[Tuple[float, float, float]] = []
    for i in range(len(points) - 1):
        x0, y0, r0 = points[i]
        x1, y1, r1 = points[i + 1]
        steps = 14
        for s in range(steps + 1):
            t = s / steps
            # Smoothstep interpolation for organic S-curls
            st = t * t * (3.0 - 2.0 * t)
            samples.append((x0 + (x1 - x0) * st, y0 + (y1 - y0) * t, r0 + (r1 - r0) * t))

    for y in range(FRAME_SIZE):
        for x in range(FRAME_SIZE):
            best = 999.0
            for sx, sy, sr in samples:
                if sr <= 0.1:
                    continue
                d = math.hypot(x - sx, y - sy) / sr
                if d < best:
                    best = d
            if best <= 1.0:
                if best <= 0.28:
                    col = RIFT_WHITE
                elif best <= 0.56:
                    col = RIFT_STEAM_CORE
                elif best <= 0.80:
                    col = RIFT_STEAM_MID
                else:
                    col = RIFT_STEAM_EDGE
                px(img, x, y, col)

    for sx, sy, scol in sparks:
        px(img, sx, sy, scol)

    return img


def make_rift_steam() -> List[Image.Image]:
    # Frame 0: compact curling wisp sitting slightly lower
    f0 = _render_steam_curve(
        points=[
            (15.5, 26.5, 0.9),
            (18.5, 22.5, 2.3),
            (13.2, 18.0, 2.5),
            (17.8, 13.5, 1.9),
            (15.2, 10.0, 1.0),
        ],
        sparks=[
            (11, 21, RIFT_SPARK_HOT),
            (21, 18, RIFT_MAGENTA_BRIGHT),
            (12, 13, RIFT_SPARK_HOT),
            (20, 12, RIFT_VIOLET),
        ],
    )

    # Frame 1: reference #19 full S-curve arcane steam wisp with magenta sparks
    f1 = _render_steam_curve(
        points=[
            (15.0, 26.5, 0.8),
            (14.5, 24.0, 1.4),
            (18.8, 21.0, 2.5),
            (12.8, 16.5, 2.6),
            (18.2, 12.0, 2.1),
            (15.2, 8.0, 1.1),
            (16.5, 6.0, 0.7),
        ],
        sparks=[
            (10, 19, RIFT_SPARK_HOT),
            (11, 21, RIFT_MAGENTA),
            (22, 15, RIFT_SPARK_HOT),
            (21, 16, RIFT_MAGENTA_BRIGHT),
            (23, 13, RIFT_VIOLET),
            (12, 11, RIFT_SPARK_HOT),
            (18, 25, RIFT_MAGENTA),
            (19, 8, RIFT_VIOLET),
        ],
    )

    # Frame 2: rises higher, curls tighter, thins at bottom tail
    f2 = _render_steam_curve(
        points=[
            (17.5, 22.0, 1.0),
            (13.2, 17.5, 2.1),
            (18.6, 12.5, 2.2),
            (14.5, 8.0, 1.5),
            (16.5, 5.0, 0.8),
        ],
        sparks=[
            (15, 25, RIFT_STEAM_EDGE),
            (14, 24, RIFT_VIOLET),
            (10, 16, RIFT_SPARK_HOT),
            (22, 13, RIFT_SPARK_HOT),
            (21, 11, RIFT_MAGENTA_BRIGHT),
            (11, 9, RIFT_MAGENTA),
            (19, 6, RIFT_SPARK_HOT),
            (13, 5, RIFT_VIOLET),
        ],
    )

    # Frame 3: dispersed into small pixel dots and tiny lavender/violet wisps
    f3 = new_frame()
    clusters = [
        (16, 6, RIFT_STEAM_CORE), (17, 6, RIFT_STEAM_MID), (16, 5, RIFT_STEAM_EDGE),
        (12, 9, RIFT_STEAM_MID), (13, 9, RIFT_STEAM_CORE), (12, 10, RIFT_STEAM_EDGE),
        (20, 10, RIFT_STEAM_CORE), (19, 11, RIFT_STEAM_MID), (21, 10, RIFT_SPARK_HOT),
        (14, 14, RIFT_STEAM_MID), (15, 14, RIFT_STEAM_EDGE),
        (19, 16, RIFT_STEAM_EDGE), (18, 17, RIFT_STEAM_DARK),
        (11, 15, RIFT_SPARK_HOT), (22, 14, RIFT_MAGENTA_BRIGHT),
        (15, 20, RIFT_VIOLET), (17, 22, RIFT_PURPLE_DEEP),
        (13, 6, RIFT_VIOLET), (20, 7, RIFT_SPARK_HOT), (17, 12, RIFT_STEAM_MID),
    ]
    for x, y, col in clusters:
        px(f3, x, y, col)

    return [f0, f1, f2, f3]


# ---------------------------------------------------------------------------
# Row 5 / #20: soul_ember (rising cyan soul-fire ember #30E8D8)
# ---------------------------------------------------------------------------
SOUL_PALETTE: Dict[str, RGBA] = {
    "W": SOUL_WHITE,
    "P": SOUL_PALE,
    "B": SOUL_BRIGHT,
    "C": SOUL_CYAN,
    "T": SOUL_TEAL,
    "D": SOUL_DEEP,
}


def make_soul_ember() -> List[Image.Image]:
    # Hand-crafted pixel-art flame silhouettes matching #20 reference:
    # distinct flickering side licks, sinuous upper tongue, bright pale-aqua core -> single spark
    f0 = new_frame()
    paint_pattern(
        f0,
        [
            ".....C......",
            "......T.....",
            ".....T......",
            "....TC......",
            "....CTT.....",
            "....CBCT..T.",
            "...TCBCT..C.",
            "..T.CBBC.T..",
            "..TCBBBCCT..",
            ".TTCBPPBCT..",
            ".TCBPPPBCT..",
            ".TCBPWWPBCT.",
            ".TCBPWWPBCT.",
            ".TCCBPPBCCT.",
            "..TCCBBCCT..",
            "...TCCCCT...",
            "....TTTT....",
        ],
        SOUL_PALETTE,
        ox=10,
        oy=8,
    )

    f1 = new_frame()
    paint_pattern(
        f1,
        [
            "......B.....",
            "....T..T....",
            "......CT....",
            ".....CCT....",
            "...T.CBCT...",
            "...C.BBCT.T.",
            "....TCBBCT..",
            "..TTCBPPCT..",
            "..TCBPPBBCT.",
            "..TCBPWWBCT.",
            "..TCBPWWBCT.",
            "..TCCBPPBCT.",
            "...TCCBBCT..",
            "....TCCCT...",
            ".....TTT....",
        ],
        SOUL_PALETTE,
        ox=10,
        oy=7,
    )

    f2 = new_frame()
    paint_pattern(
        f2,
        [
            "....C.......",
            ".....T..T...",
            "....TC......",
            "...TCBT.....",
            "...CBPCT....",
            "..TCBWPCT...",
            "..TCBPPCT...",
            "...TCBBCT...",
            "....TCCT....",
            ".....TT.....",
            "............",
            ".....D......",
        ],
        SOUL_PALETTE,
        ox=11,
        oy=8,
    )

    # Frame 3: shrinks into a single bright cyan spark
    f3 = new_frame()
    cx, cy = 16, 12
    px(f3, cx, cy, SOUL_WHITE)
    for dx, dy in [(-1, 0), (1, 0), (0, -1), (0, 1)]:
        px(f3, cx + dx, cy + dy, SOUL_CYAN)
    px(f3, cx, cy - 2, SOUL_TEAL)
    px(f3, cx, cy + 3, SOUL_DEEP)

    return [f0, f1, f2, f3]


# ---------------------------------------------------------------------------
# Row 6 / #21: soul_ring_glyph (glowing cyan arcane ring pulse)
# ---------------------------------------------------------------------------
def _draw_soul_ring(
    radius: float,
    thickness: float,
    cardinal_dist: int | None,
    cardinal_cross: bool,
    diag_dist: int | None,
    broken: bool = False,
) -> Image.Image:
    img = new_frame()
    cx, cy = 16, 16
    r_in = radius - thickness * 0.5
    r_out = radius + thickness * 0.5

    for y in range(FRAME_SIZE):
        for x in range(FRAME_SIZE):
            d = math.hypot(x - cx, y - cy)
            if r_in <= d <= r_out:
                ang = math.atan2(y - cy, x - cx)
                if broken:
                    sector = int(((ang + math.pi) / (2 * math.pi)) * 16)
                    if sector % 2 == 1:
                        continue
                    col = SOUL_CYAN if abs(d - radius) <= 0.35 else SOUL_DEEP
                else:
                    if abs(d - radius) <= 0.35:
                        col = SOUL_PALE if radius <= 6.5 else SOUL_BRIGHT
                    elif d < radius:
                        col = SOUL_CYAN
                    else:
                        col = SOUL_TEAL
                px(img, x, y, col)

    # 4 cardinal spark dots centered identically at (16, 16)
    if cardinal_dist is not None:
        for dx, dy in [(0, -cardinal_dist), (0, cardinal_dist), (-cardinal_dist, 0), (cardinal_dist, 0)]:
            sx, sy = cx + dx, cy + dy
            if cardinal_cross:
                px(img, sx, sy, SOUL_WHITE)
                for ox, oy in [(-1, 0), (1, 0), (0, -1), (0, 1)]:
                    px(img, sx + ox, sy + oy, SOUL_CYAN)
            else:
                px(img, sx, sy, SOUL_TEAL if broken else SOUL_BRIGHT)

    # 4 tiny diagonal 1px dots at 45 degrees
    if diag_dist is not None:
        for sx_dir in (-1, 1):
            for sy_dir in (-1, 1):
                px(img, cx + sx_dir * diag_dist, cy + sy_dir * diag_dist, SOUL_DEEP if broken else SOUL_CYAN)

    return img


def make_soul_ring_glyph() -> List[Image.Image]:
    # Frame 0: small tight ring
    f0 = _draw_soul_ring(radius=4.5, thickness=1.4, cardinal_dist=7, cardinal_cross=False, diag_dist=None)
    # Frame 1: expanding thin cyan ring with 4 cardinal spark dots
    f1 = _draw_soul_ring(radius=7.5, thickness=1.35, cardinal_dist=10, cardinal_cross=False, diag_dist=7)
    # Frame 2: full reference #21 thin cyan ring with 4 cardinal cross sparks + 4 diagonal dots
    f2 = _draw_soul_ring(radius=9.0, thickness=1.35, cardinal_dist=12, cardinal_cross=True, diag_dist=9)
    # Frame 3: broken fading arc pixels
    f3 = _draw_soul_ring(radius=11.0, thickness=1.2, cardinal_dist=14, cardinal_cross=False, diag_dist=10, broken=True)
    return [f0, f1, f2, f3]


# ---------------------------------------------------------------------------
# Row 7 / #22: soul_pillar_wisp (tall narrow rising cyan-teal spectral mist streak)
# ---------------------------------------------------------------------------
def _render_pillar_wisp(
    base_y: int,
    top_y: int,
    base_rx: float,
    phase: float,
    top_fade: float,
) -> Image.Image:
    img = new_frame()
    cx = 16.0
    height = max(1, base_y - top_y)

    for y in range(top_y, base_y + 1):
        if not (0 <= y < FRAME_SIZE):
            continue
        t = (base_y - y) / height  # 0 at bottom, 1 at top
        if t < 0.16:
            u = (0.16 - t) / 0.16
            half_w = base_rx * math.sqrt(max(0.0, 1.0 - 0.72 * u * u))
        else:
            u = (t - 0.16) / 0.84
            half_w = max(0.55, base_rx * ((1.0 - u) ** 1.15))

        sway = 1.8 * math.sin(t * math.pi * 2.3 + phase) * (t ** 0.65)

        for x in range(FRAME_SIZE):
            dx = abs(x - (cx + sway))
            if dx <= half_w:
                if t > top_fade and ((x + y * 2) % 2 == 0):
                    continue
                norm = dx / max(0.5, half_w)
                if t < 0.24 and norm < 0.58:
                    col = SOUL_WHITE if (t < 0.18 and norm < 0.36) else SOUL_PALE
                elif t < 0.50 and norm < 0.68:
                    col = SOUL_BRIGHT if norm < 0.35 else SOUL_CYAN
                elif t < 0.78:
                    col = SOUL_CYAN if norm < 0.48 else SOUL_TEAL
                else:
                    col = SOUL_TEAL if norm < 0.50 else SOUL_DEEP
                px(img, x, y, col)

    return img


def make_soul_pillar_wisp() -> List[Image.Image]:
    # Frame 0: compact rising wisp starting lower
    f0 = _render_pillar_wisp(base_y=28, top_y=11, base_rx=3.3, phase=0.0, top_fade=0.80)
    for sx, sy, col in [(15, 9, SOUL_TEAL), (17, 7, SOUL_DEEP)]:
        px(f0, sx, sy, col)

    # Frame 1: reference #22 tall narrow rising spectral streak
    f1 = _render_pillar_wisp(base_y=27, top_y=5, base_rx=3.2, phase=0.5, top_fade=0.72)
    for sx, sy, col in [(16, 3, SOUL_TEAL), (17, 6, SOUL_CYAN), (13, 14, SOUL_TEAL), (19, 19, SOUL_DEEP)]:
        px(f1, sx, sy, col)

    # Frame 2: stretched vertically upward, thinning at base and top
    f2 = _render_pillar_wisp(base_y=23, top_y=3, base_rx=2.4, phase=1.2, top_fade=0.60)
    for sx, sy, col in [(15, 2, SOUL_DEEP), (18, 5, SOUL_TEAL), (14, 9, SOUL_CYAN), (16, 25, SOUL_DEEP)]:
        px(f2, sx, sy, col)

    # Frame 3: dissipating cleanly at the top into narrow wispy cyan/teal streaks & rising dots
    f3 = new_frame()
    dissipate_pixels = [
        (16, 2, SOUL_DEEP),
        (15, 4, SOUL_TEAL), (16, 5, SOUL_CYAN), (17, 6, SOUL_TEAL),
        (16, 7, SOUL_CYAN), (16, 8, SOUL_TEAL), (15, 9, SOUL_CYAN),
        (15, 10, SOUL_BRIGHT), (15, 11, SOUL_CYAN), (16, 12, SOUL_TEAL),
        (16, 13, SOUL_DEEP), (14, 14, SOUL_DEEP), (17, 10, SOUL_DEEP),
        (14, 7, SOUL_DEEP), (18, 4, SOUL_DEEP),
    ]
    for sx, sy, col in dissipate_pixels:
        px(f3, sx, sy, col)

    return [f0, f1, f2, f3]


# ---------------------------------------------------------------------------
# Row 8 / #23: hydro_bubble (glowing turquoise-cyan deep-sea bubble #3AF0D8)
# ---------------------------------------------------------------------------
def _render_bubble(radius: float) -> Image.Image:
    img = new_frame()
    cx, cy = 15.5, 15.5
    r_in = radius - 1.35

    for y in range(FRAME_SIZE):
        for x in range(FRAME_SIZE):
            d = math.hypot(x - cx, y - cy)
            if d <= radius:
                if d >= r_in:
                    ang = math.atan2(y - cy, x - cx)
                    if (-2.6 <= ang <= -1.1) or (0.3 <= ang <= 1.7):
                        col = HYDRO_RIM
                    else:
                        col = HYDRO_MID
                    px(img, x, y, col)
                else:
                    px(img, x, y, HYDRO_TINT)

    # Upper-left bright white-aqua specular crescent
    for deg in range(-152, -108, 6):
        rad = math.radians(deg)
        for r_off in (radius - 2.1, radius - 2.7):
            if r_off < 1.5:
                continue
            sx = int(round(cx + math.cos(rad) * r_off))
            sy = int(round(cy + math.sin(rad) * r_off))
            px(img, sx, sy, HYDRO_WHITE if r_off > radius - 2.4 else HYDRO_PALE)

    gx = int(round(cx - radius * 0.45))
    gy = int(round(cy - radius * 0.45))
    px(img, gx, gy, HYDRO_WHITE)

    # Lower-right curved turquoise-aqua reflection arc
    for deg in range(25, 78, 7):
        rad = math.radians(deg)
        r_off = radius - 2.0
        if r_off >= 1.8:
            sx = int(round(cx + math.cos(rad) * r_off))
            sy = int(round(cy + math.sin(rad) * r_off))
            px(img, sx, sy, HYDRO_PALE if 40 <= deg <= 62 else HYDRO_RIM)

    return img


def make_hydro_bubble() -> List[Image.Image]:
    # Frames 0-2: grow slightly with crisp aqua rim and white highlight
    f0 = _render_bubble(radius=5.2)
    f1 = _render_bubble(radius=6.8)
    f2 = _render_bubble(radius=8.3)

    # Frame 3: pop into 4 tiny cyan ring droplets (+ 4 crisp spray pixels)
    f3 = new_frame()
    # 4 mini 4x4 hollow bubble-ring droplets around the burst perimeter
    droplet_origins = [(8, 8), (20, 8), (8, 20), (20, 20)]
    ring_pattern = [
        ".WW.",
        "W..R",
        "R..M",
        ".RM.",
    ]
    ring_palette = {"W": HYDRO_WHITE, "R": HYDRO_RIM, "M": HYDRO_MID}
    for ox, oy in droplet_origins:
        paint_pattern(f3, ring_pattern, ring_palette, ox=ox, oy=oy)
    # 4 cardinal 1px burst spray dots
    for sx, sy in [(16, 6), (16, 25), (6, 16), (25, 16)]:
        px(f3, sx, sy, HYDRO_RIM)
    for sx, sy in [(15, 7), (17, 24), (7, 15), (24, 17)]:
        px(f3, sx, sy, HYDRO_DEEP)

    return [f0, f1, f2, f3]


# ---------------------------------------------------------------------------
# Sprite registry & output generation
# ---------------------------------------------------------------------------
SPRITE_SPECS = [
    (16, "rift_spark", make_rift_spark),
    (17, "crying_obsidian_drop", make_crying_obsidian_drop),
    (18, "gravity_rune", make_gravity_rune),
    (19, "rift_steam", make_rift_steam),
    (20, "soul_ember", make_soul_ember),
    (21, "soul_ring_glyph", make_soul_ring_glyph),
    (22, "soul_pillar_wisp", make_soul_pillar_wisp),
    (23, "hydro_bubble", make_hydro_bubble),
]


def load_font(size: int) -> ImageFont.ImageFont:
    for candidate in (
        "/usr/share/fonts/truetype/dejavu/DejaVuSansMono-Bold.ttf",
        "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
    ):
        if Path(candidate).exists():
            return ImageFont.truetype(candidate, size)
    return ImageFont.load_default()


def render_contact_sheet(
    all_frames: List[Tuple[int, str, List[Image.Image]]],
    out_path: Path,
    scale: int = 4,
) -> None:
    cell = FRAME_SIZE * scale  # 128x128
    pad = 12
    label_w = 270
    header_h = 56
    col_header_h = 28

    width = pad + label_w + 4 * (cell + pad)
    height = header_h + col_header_h + len(all_frames) * (cell + pad) + pad

    sheet = Image.new("RGBA", (width, height), BG_PREVIEW)
    draw = ImageDraw.Draw(sheet)

    font_title = load_font(18)
    font_col = load_font(14)
    font_row = load_font(14)

    draw.text((pad, 16), "32x32 Custom Particle Sprites (#16-#23) - 4x Nearest Preview", fill=(235, 240, 255, 255), font=font_title)

    for col in range(4):
        cx = pad + label_w + col * (cell + pad)
        draw.text((cx + 34, header_h + 4), f"Frame {col}", fill=(170, 182, 208, 255), font=font_col)

    for row_idx, (num, name, frames) in enumerate(all_frames):
        ry = header_h + col_header_h + row_idx * (cell + pad)
        draw.text((pad + 6, ry + cell // 2 - 10), f"#{num}  {name}", fill=(224, 232, 248, 255), font=font_row)
        for col, frame in enumerate(frames):
            cx = pad + label_w + col * (cell + pad)
            # Subtle cell border and center crosshair
            draw.rectangle([cx - 1, ry - 1, cx + cell, ry + cell], outline=(42, 48, 66, 255))
            draw.line([(cx + cell // 2, ry), (cx + cell // 2, ry + cell - 1)], fill=(24, 28, 40, 255))
            draw.line([(cx, ry + cell // 2), (cx + cell - 1, ry + cell // 2)], fill=(24, 28, 40, 255))
            scaled = frame.resize((cell, cell), resample=Image.NEAREST)
            sheet.alpha_composite(scaled, (cx, ry))

    out_path.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(out_path)


def main() -> None:
    parser = argparse.ArgumentParser(description="Generate 32x32 particle sprites #16-#23.")
    parser.add_argument(
        "--assets-dir",
        type=Path,
        default=Path("src/main/resources/assets") / MOD_ID,
        help="Target Minecraft mod assets directory (default: src/main/resources/assets/moreminecrafts)",
    )
    parser.add_argument(
        "--preview-out",
        type=Path,
        default=None,
        help="Optional output path for 8x4 labeled contact-sheet preview PNG",
    )
    args = parser.parse_args()

    tex_dir = args.assets_dir / "textures" / "particle"
    part_dir = args.assets_dir / "particles"
    tex_dir.mkdir(parents=True, exist_ok=True)
    part_dir.mkdir(parents=True, exist_ok=True)

    rendered: List[Tuple[int, str, List[Image.Image]]] = []
    for num, name, builder in SPRITE_SPECS:
        frames = builder()
        assert len(frames) == 4, f"{name} must have 4 frames"
        textures: List[str] = []
        for idx, frame in enumerate(frames):
            assert frame.size == (FRAME_SIZE, FRAME_SIZE) and frame.mode == "RGBA"
            frame_name = f"{name}_{idx}"
            frame.save(tex_dir / f"{frame_name}.png")
            textures.append(f"{MOD_ID}:{frame_name}")

        particle_def = {"textures": textures}
        (part_dir / f"{name}.json").write_text(
            json.dumps(particle_def, indent=2) + "\n",
            encoding="utf-8",
        )
        rendered.append((num, name, frames))

    if args.preview_out is not None:
        render_contact_sheet(rendered, args.preview_out)
        print(f"Wrote contact sheet: {args.preview_out}")

    print(f"Generated {len(rendered) * 4} PNG frames in {tex_dir} and {len(rendered)} JSON files in {part_dir}")


if __name__ == "__main__":
    main()
