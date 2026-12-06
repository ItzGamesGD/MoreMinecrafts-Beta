#!/usr/bin/env python3
"""Bake the rigged Basalt Colossus .bbmodel into runtime assets.

Input : basalt_colossus/basalt_colossus_rigged.bbmodel (Blockbench, group hierarchy, per-cube rotation)
Output: assets/moreminecrafts/models/entity/basalt_colossus.json   (box-UV model consumed by BbEntityModel)
        assets/moreminecrafts/textures/entity/basalt_colossus/basalt_colossus.png    (procedural, box-UV packed)
        assets/moreminecrafts/textures/entity/basalt_colossus/basalt_colossus_e.png  (emissive layer)

Vanilla ModelPart supports box UV only, so each cube is given its own box-UV rectangle and painted
from procedurally generated material tiles (basalt / obsidian / lava / lava crust / eye).
Coordinate conversion follows Blockbench's Java export: y is flipped (24 - y), rotations about x and z are negated.
Usage: python3 build_basalt_colossus.py <repo root>
"""
import hashlib, json, math, os, sys
import numpy as np
from PIL import Image

ROOT = sys.argv[1]
HERE = os.path.dirname(os.path.abspath(__file__))
d = json.load(open(os.path.join(HERE, "basalt_colossus", "basalt_colossus_rigged.bbmodel")))
els = {e["uuid"]: e for e in d["elements"]}
T = 32; N = 8
def vnoise(sz, cell, r):
    g = r.random((sz // cell + 2, sz // cell + 2))
    out = np.zeros((sz, sz))
    for y in range(sz):
        for x in range(sz):
            gx, gy = x / cell, y / cell
            x0, y0 = int(gx), int(gy); fx, fy = gx - x0, gy - y0
            fx = fx * fx * (3 - 2 * fx); fy = fy * fy * (3 - 2 * fy)
            a = g[y0, x0] * (1 - fx) + g[y0, x0 + 1] * fx
            b = g[y0 + 1, x0] * (1 - fx) + g[y0 + 1, x0 + 1] * fx
            out[y, x] = a * (1 - fy) + b * fy
    return out

def quant(v, pal):
    idx = np.clip((v * len(pal)).astype(int), 0, len(pal) - 1)
    return np.array(pal, dtype=np.uint8)[idx]

BAS = [(26, 26, 33), (38, 38, 46), (50, 50, 59), (64, 64, 73), (82, 82, 92)]
OBS = [(14, 8, 24), (26, 14, 42), (42, 24, 66), (66, 40, 98)]
LAV = [(170, 36, 8), (222, 74, 10), (250, 128, 16), (255, 188, 48), (255, 232, 120)]

def basalt(r):
    v = 0.45 * vnoise(T, 8, r) + 0.3 * vnoise(T, 4, r) + 0.25 * r.random((T, T))
    # strata
    v += 0.10 * np.sin(np.arange(T)[:, None] * 0.7 + r.random() * 6)
    v = (v - v.min()) / (v.max() - v.min() + 1e-6)
    img = quant(v * 0.98, BAS)
    for _ in range(int(r.integers(1, 4))):          # dark cracks
        x, y = int(r.integers(0, T)), int(r.integers(0, T))
        for _ in range(int(r.integers(6, 16))):
            img[y % T, x % T] = BAS[0]
            x += int(r.integers(-1, 2)); y += int(r.integers(0, 2))
    return img, None

def obsidian(r):
    v = 0.5 * vnoise(T, 10, r) + 0.2 * r.random((T, T))
    v += 0.35 * (np.sin((np.arange(T)[:, None] + np.arange(T)[None, :]) * 0.35 + r.random() * 6) > 0.8)
    v = (v - v.min()) / (v.max() - v.min() + 1e-6)
    return quant(v * 0.98, OBS), None

def lava(r):
    warp = vnoise(T, 8, r)
    v = 0.6 * vnoise(T, 6, r) + 0.4 * np.roll(vnoise(T, 3, r), (int(warp.mean() * 5), 3), (0, 1))
    v = (v - v.min()) / (v.max() - v.min() + 1e-6)
    img = quant(v * 0.98, LAV)
    return img, np.dstack([img, np.full((T, T), 255, np.uint8)])

def crust(r):
    pts = r.random((7, 2)) * T
    yy, xx = np.mgrid[0:T, 0:T]
    dists = []
    for dx in (-T, 0, T):
        for dy in (-T, 0, T):
            for p in pts:
                dists.append(np.hypot(xx - p[0] - dx, yy - p[1] - dy))
    dists = np.sort(np.stack(dists), axis=0)
    edge = dists[1] - dists[0]
    base, _ = basalt(r)
    base = (base * 0.75).astype(np.uint8)
    crack = edge < 2.2
    hot = edge < 1.0
    img = base.copy()
    img[crack] = LAV[1]; img[hot] = LAV[3]
    em = np.zeros((T, T, 4), np.uint8)
    em[crack, :3] = LAV[1]; em[hot, :3] = LAV[3]; em[crack, 3] = 255
    return img, em

def eye(r):
    yy, xx = np.mgrid[0:T, 0:T]
    rr = np.hypot(xx - T / 2 + 0.5, yy - T / 2 + 0.5) / (T / 2)
    img = np.zeros((T, T, 3), np.uint8)
    img[:] = (30, 12, 6)
    img[rr < 0.85] = LAV[1]; img[rr < 0.6] = LAV[3]; img[rr < 0.3] = LAV[4]
    em = np.dstack([img, np.where(rr < 0.85, 255, 0).astype(np.uint8)])
    return img, em


MAT = {"basalt": (basalt, 28), "obsidian": (obsidian, 10), "lava": (lava, 8), "crust": (crust, 10), "eye": (eye, 4)}
tiles = {}; tile_rgb = {}; tile_em = {}
slot = 0
for m, (fn, cnt) in MAT.items():
    tiles[m] = []
    for _ in range(cnt):
        r = np.random.default_rng(1000 + slot)
        img, em = fn(r)
        tiles[m].append(len(tile_rgb)); tile_rgb[len(tile_rgb)] = img[..., :3]
        tile_em[len(tile_em)] = em if em is not None else np.zeros((T, T, 4), np.uint8)
        slot += 1

def material(name):
    if "눈" in name and "눈썹" not in name and "눈굴" not in name: return "eye"
    if "굳은 용암 껍질" in name: return "crust"
    if "용암" in name: return "lava"
    if "흑요석" in name or "검보라" in name: return "obsidian"
    return "basalt"

BONES = {"root": "root", "왼쪽 다리": "leg_left", "오른쪽 다리": "leg_right", "몸통 · 허리 축": "body",
         "머리 · 목 축": "head", "왼쪽 어깨와 위팔": "arm_left", "왼쪽 팔꿈치와 용암 주먹": "forearm_left",
         "오른쪽 어깨와 위팔": "arm_right", "오른쪽 팔꿈치와 용암 주먹": "forearm_right"}

# ---- collect cubes in hierarchy order and allocate box-UV rectangles
cubes = []   # (element, group path)
def collect(g, path):
    for c in g["children"]:
        if isinstance(c, str): cubes.append((els[c], path))
        else: collect(c, path + [c])
collect(d["outliner"][0], [d["outliner"][0]])

def dims(e): return [e["to"][i] - e["from"][i] for i in range(3)]
def alloc_size(e):
    dx, dy, dz = dims(e)
    return int(math.ceil(2 * (dz + dx))) + 1, int(math.ceil(dz + dy)) + 1
order = sorted(range(len(cubes)), key=lambda i: -alloc_size(cubes[i][0])[1])
for SZ in (256, 512, 1024):
    pos = {}; x = y = rowh = 0; ok = True
    for i in order:
        w, h = alloc_size(cubes[i][0])
        if x + w > SZ: x = 0; y += rowh; rowh = 0
        if y + h > SZ: ok = False; break
        pos[i] = (x, y); x += w; rowh = max(rowh, h)
    if ok: break
assert ok, "texture too large"
print("cubes", len(cubes), "atlas", SZ)

atlas = np.zeros((SZ, SZ, 3), np.uint8); emis = np.zeros((SZ, SZ, 4), np.uint8)
def paint(region, mat_tiles, key, w, h):
    x0, y0, x1, y1 = region
    if x1 <= x0 or y1 <= y0: return
    hh = int(hashlib.md5(key.encode()).hexdigest(), 16)
    ti = mat_tiles[hh % len(mat_tiles)]
    rw, rh = x1 - x0, y1 - y0
    sw, sh = min(T, rw), min(T, rh)
    ox = (hh >> 8) % (T - sw + 1); oy = (hh >> 16) % (T - sh + 1)
    for yy in range(rh):
        for xx in range(rw):
            sx, sy = ox + (xx % sw), oy + (yy % sh)
            atlas[y0 + yy, x0 + xx] = tile_rgb[ti][sy, sx]
            emis[y0 + yy, x0 + xx] = tile_em[ti][sy, sx]

def group_pivot(g): return g.get("origin", [0, 0, 0])
def f6(v): return round(float(v), 4)

out_cubes = {}
for i, (e, path) in enumerate(cubes):
    dx, dy, dz = dims(e); u, v = pos[i]
    m = material(e["name"])
    for fname, (rx0, ry0, rw, rh) in {
        "down": (dz, 0, dx, dz), "up": (dz + dx, 0, dx, dz), "west": (0, dz, dz, dy),
        "north": (dz, dz, dx, dy), "east": (dz + dx, dz, dz, dy), "south": (2 * dz + dx, dz, dx, dy)}.items():
        x0 = u + int(math.floor(rx0)); y0 = v + int(math.floor(ry0))
        x1 = u + int(math.ceil(rx0 + rw)); y1 = v + int(math.ceil(ry0 + rh))
        mm = "crust" if (m == "lava" and rw * rh > 60) else m
        paint((x0, y0, x1, y1), tiles[mm], e["uuid"] + fname, rw, rh)

def build_group(g, parent_origin, top):
    o = group_pivot(g)
    gx, gy, gz = o
    px, py, pz = parent_origin
    node = {"name": BONES[g["name"]], "offset": [f6(gx - px), f6(py - gy), f6(gz - pz)], "cubes": [], "children": []}
    for c in g["children"]:
        if isinstance(c, str):
            e = els[c]; idx = next(k for k, (ee, _) in enumerate(cubes) if ee["uuid"] == c)
            ox, oy, oz = e.get("origin", [0, 0, 0]); fx, fy, fz = e["from"]; tx, ty, tz = e["to"]
            rx, ry, rz = e.get("rotation", [0, 0, 0])
            node["cubes"].append({
                "uv": list(pos[idx]),
                "pivot": [f6(ox - gx), f6(gy - oy), f6(oz - gz)],
                "rot": [f6(math.radians(-rx)), f6(math.radians(ry)), f6(math.radians(-rz))],
                "box": [f6(fx - ox), f6(oy - ty), f6(fz - oz), f6(tx - fx), f6(ty - fy), f6(tz - fz)]})
        else:
            node["children"].append(build_group(c, o, False))
    return node

tree = build_group(d["outliner"][0], [0, 0, 0], True)
tree["offset"] = [0, 24, 0]
model = {"texture_width": SZ, "texture_height": SZ, "root": tree}
mdir = os.path.join(ROOT, "src/main/resources/assets/moreminecrafts/models/entity")
tdir = os.path.join(ROOT, "src/main/resources/assets/moreminecrafts/textures/entity/basalt_colossus")
os.makedirs(mdir, exist_ok=True); os.makedirs(tdir, exist_ok=True)
json.dump(model, open(os.path.join(mdir, "basalt_colossus.json"), "w"), separators=(",", ":"))
Image.fromarray(atlas, "RGB").save(os.path.join(tdir, "basalt_colossus.png"))
Image.fromarray(emis, "RGBA").save(os.path.join(tdir, "basalt_colossus_e.png"))
print("written")
