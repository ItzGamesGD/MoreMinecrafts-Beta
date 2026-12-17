"""Quick isometric / elevation previews of ST-11 candidates (tool renders, NOT in-game captures).

Needs Pillow and a folder of vanilla block textures (assets/minecraft/textures/block) for colours; falls back to
grey without it. Used to iterate on shapes before running the rendered-client capture.
"""
import math
from pathlib import Path

from st11_lib import AIR, is_full, short

EMISSIVE = ('shroomlight', 'lava', 'magma', 'glowstone', 'lantern', 'campfire', 'crying_obsidian', 'respawn_anchor',
            'fire', 'ochre_froglight', 'pearlescent_froglight', 'verdant_froglight', 'jack_o_lantern', 'sea_lantern')
SUFFIXES = [('_brick_stairs', '_bricks'), ('_brick_slab', '_bricks'), ('_brick_wall', '_bricks'),
            ('_stairs', ''), ('_slab', ''), ('_wall', ''), ('_fence', '_planks'), ('_trapdoor', '_trapdoor')]
ALIASES = {'nether_brick': 'nether_bricks', 'red_nether_brick': 'red_nether_bricks', 'crimson': 'crimson_planks',
           'warped': 'warped_planks', 'polished_blackstone_brick': 'polished_blackstone_bricks', 'iron_chain': 'iron_chain',
           'basalt': 'basalt_side', 'polished_basalt': 'polished_basalt_side', 'bone_block': 'bone_block_side',
           'nether_brick_fence': 'nether_bricks', 'crimson_fence': 'crimson_planks', 'warped_fence': 'warped_planks',
           'lava': 'lava_still', 'magma_block': 'magma', 'iron_bars': 'iron_bars', 'blast_furnace': 'blast_furnace_front_on',
           'soul_campfire': 'soul_campfire_log_lit', 'campfire': 'campfire_log_lit', 'quartz_bricks': 'quartz_bricks',
           'respawn_anchor': 'respawn_anchor_top', 'gold_block': 'gold_block', 'raw_gold_block': 'raw_gold_block',
           'vault': 'vault_front_on', 'chest': 'oak_planks', 'barrel': 'barrel_side', 'crimson_hyphae': 'crimson_stem',
           'stripped_crimson_hyphae': 'stripped_crimson_stem', 'warped_hyphae': 'warped_stem', 'smooth_quartz': 'quartz_block_bottom',
           'quartz_block': 'quartz_block_side', 'smooth_basalt': 'smooth_basalt', 'hay_block': 'hay_block_side'}


class Palette:
    def __init__(self, texdir):
        self.dir = Path(texdir) if texdir else None
        self.cache = {}

    def _avg(self, name):
        if not self.dir:
            return None
        from PIL import Image
        f = self.dir / (name + '.png')
        if not f.exists():
            return None
        im = Image.open(f).convert('RGBA')
        w, h = im.size
        im = im.crop((0, 0, w, min(h, w)))
        px = [p for p in im.getdata() if p[3] > 40]
        if not px:
            return None
        return tuple(sum(p[i] for p in px) // len(px) for i in range(3))

    def colors(self, state):
        n = short(state)
        if n in self.cache:
            return self.cache[n]
        key = n
        n = n[len('waxed_'):] if n.startswith('waxed_') else n      # waxed copper shares the unwaxed textures
        base = ALIASES.get(n, n)
        if base == n:
            for suf, rep in SUFFIXES:
                if n.endswith(suf):
                    b2 = n[: -len(suf)] + rep
                    base = ALIASES.get(b2, b2)
                    break
        top = self._avg(base + '_top') or self._avg(base) or self._avg(base + 's') or self._avg(base + '_side')
        side = self._avg(base + '_side') or self._avg(base) or top
        if top is None:
            top = side = (128, 128, 128)
        self.cache[key] = (top, side)
        return self.cache[key]


def _shade(c, f):
    return tuple(max(0, min(255, int(v * f))) for v in c)


def render(build, out_png, texdir=None, scale=4, lava_margin=14):
    from PIL import Image, ImageDraw
    pal = Palette(texdir)
    cells = {p: s for p, s in build.b.items() if s != AIR}
    (x0, y0, z0), (x1, y1, z1) = build.bounds()
    # lava sheet at y = 0 (top lava block) wherever the structure leaves it open
    lava = {}
    for x in range(x0 - lava_margin, x1 + lava_margin + 1):
        for z in range(z0 - lava_margin, z1 + lava_margin + 1):
            if (x, 0, z) not in cells and (x, 1, z) not in cells:
                lava[(x, 0, z)] = 'minecraft:lava'
    allc = dict(lava)
    allc.update(cells)
    c30, s30 = math.cos(math.radians(30)) * scale, math.sin(math.radians(30)) * scale

    def proj(x, y, z):
        return ((x - z) * c30, (x + z) * s30 - y * scale)

    xs, ys = [], []
    for (x, y, z) in [(a, b, c) for a in (x0 - lava_margin, x1 + lava_margin + 1) for b in (y0, y1 + 1)
                      for c in (z0 - lava_margin, z1 + lava_margin + 1)]:
        u, v = proj(x, y, z)
        xs.append(u); ys.append(v)
    W, H = int(max(xs) - min(xs)) + 40, int(max(ys) - min(ys)) + 40
    ox, oy = -min(xs) + 20, -min(ys) + 20
    img = Image.new('RGB', (W, H), (52, 12, 10))
    d = ImageDraw.Draw(img)
    opaque = {p for p, s in allc.items() if is_full(s) or short(s) == 'lava'}
    for (x, y, z) in sorted(allc, key=lambda p: (p[0] + p[1] + p[2], p[1])):
        st = allc[(x, y, z)]
        top, side = pal.colors(st)
        glow = any(w in short(st) for w in EMISSIVE)
        f = 1.0 if glow else 1.0

        def P(a, b, c):
            u, v = proj(a, b, c)
            return (u + ox, v + oy)
        if (x, y + 1, z) not in opaque:
            d.polygon([P(x, y + 1, z), P(x + 1, y + 1, z), P(x + 1, y + 1, z + 1), P(x, y + 1, z + 1)], fill=_shade(top, f))
        if short(st) == 'lava':
            continue
        if (x + 1, y, z) not in opaque:
            d.polygon([P(x + 1, y, z), P(x + 1, y + 1, z), P(x + 1, y + 1, z + 1), P(x + 1, y, z + 1)], fill=_shade(side, 1.0 if glow else 0.78))
        if (x, y, z + 1) not in opaque:
            d.polygon([P(x, y, z + 1), P(x + 1, y, z + 1), P(x + 1, y + 1, z + 1), P(x, y + 1, z + 1)], fill=_shade(side, 1.0 if glow else 0.6))
    img.save(out_png)
    return out_png


def elevation(build, out_png, texdir=None, scale=5, facing='south'):
    """Orthographic elevation seen from `facing` (south = looking north), depth-fogged like the Nether."""
    from PIL import Image
    pal = Palette(texdir)
    cells = {p: s for p, s in build.b.items() if s != AIR}
    (x0, y0, z0), (x1, y1, z1) = build.bounds()
    fog = (90, 22, 14)
    W, H = (x1 - x0 + 1), (y1 - y0 + 1)
    best = {}
    for (x, y, z), s in cells.items():
        key, depth = ((x, y), -z) if facing == 'south' else ((-x, y), z) if facing == 'north' else \
            ((-z, y), -x) if facing == 'east' else ((z, y), x)
        if key not in best or depth < best[key][0]:
            best[key] = (depth, s)
    ks = [k for k in best]
    u0, u1 = min(k[0] for k in ks), max(k[0] for k in ks)
    img = Image.new('RGB', (u1 - u0 + 1, H + 2), fog)
    dmin = min(v[0] for v in best.values()); dmax = max(v[0] for v in best.values())
    for (u, y), (depth, s) in best.items():
        _, side = pal.colors(s)
        t = 0.55 * (depth - dmin) / max(1, dmax - dmin)
        glow = any(w in short(s) for w in EMISSIVE)
        if glow:
            t *= 0.3
        c = tuple(int(side[i] * (1 - t) + fog[i] * t) for i in range(3))
        img.putpixel((u - u0, H - (y - y0)), c)
    # lava line
    ly = H - (0 - y0)
    for u in range(img.size[0]):
        if img.getpixel((u, ly)) == fog:
            img.putpixel((u, ly), (230, 110, 20))
        for yy in range(ly + 1, H + 2):
            if img.getpixel((u, yy)) == fog:
                img.putpixel((u, yy), (200, 80, 15))
    img = img.resize((img.size[0] * scale, img.size[1] * scale), Image.NEAREST)
    img.save(out_png)
    return out_png
