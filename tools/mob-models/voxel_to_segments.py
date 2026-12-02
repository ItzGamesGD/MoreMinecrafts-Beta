#!/usr/bin/env python3
"""Converts a monochrome Meshy/earto voxel .bbmodel (61k unit cubes, no bones) into a segmented entity model.

Usage: python3 voxel_to_segments.py <repo root> <mob id> [segments=6] [height_px=48]

Steps: voxelize at 1/32 unit, drop the base plate and the flat text plate by height, split the body into equal-volume
Y bands (one bone each, chained root -> seg1 -> ... -> seg6, head = top band), greedy-mesh each band into boxes at
1/2 unit, scale so the body is `height_px` tall, and paint a procedural scale texture with an emissive mouth ring.
Output uses the same JSON layout as BbEntityModel (scale 1, geometry already in pixels).
"""
import base64, io, json, math, os, sys
import numpy as np
from PIL import Image

ROOT, MOB = sys.argv[1], sys.argv[2]
NSEG = int(sys.argv[3]) if len(sys.argv) > 3 else 6
HPX = float(sys.argv[4]) if len(sys.argv) > 4 else 48.0
HERE = os.path.dirname(os.path.abspath(__file__))
d = json.load(open(os.path.join(HERE, MOB, MOB + ".bbmodel")))
U = 32  # voxel subdivisions per unit

# ---------------------------------------------------------------- voxelize
mn = np.array([min(e["from"][i] for e in d["elements"]) for i in range(3)])
mx = np.array([max(e["to"][i] for e in d["elements"]) for i in range(3)])
dim = np.round((mx - mn) * U).astype(int)
g = np.zeros(dim, bool)
for e in d["elements"]:
    a = np.round((np.array(e["from"]) - mn) * U).astype(int)
    b = np.round((np.array(e["to"]) - mn) * U).astype(int)
    b = np.maximum(b, a + 1)
    g[a[0]:b[0], a[1]:b[1], a[2]:b[2]] = True

# ---------------------------------------------------------------- crop base plate and the flat text plate
def y_units(i): return i / U + mn[1]
y_lo = int(round((2.0 - mn[1]) * U)); y_hi = int(round((13.7 - mn[1]) * U))
g = g[:, y_lo:y_hi, :]
ext = [np.where(g.any(axis=(1, 2)))[0], np.where(g.any(axis=(0, 2)))[0], np.where(g.any(axis=(0, 1)))[0]]
g = g[ext[0].min():ext[0].max() + 1, ext[1].min():ext[1].max() + 1, ext[2].min():ext[2].max() + 1]
ymin_u = (y_lo + ext[1].min()) / U + mn[1]
print("body voxels", int(g.sum()), "shape", g.shape, "body y from", round(ymin_u, 3))

# ---------------------------------------------------------------- equal-volume Y bands
yprof = g.sum(axis=(0, 2)).astype(float)
cum = np.cumsum(yprof) / yprof.sum()
cuts = [0] + [int(np.searchsorted(cum, k / NSEG)) for k in range(1, NSEG)] + [g.shape[1]]
bands = [(cuts[i], cuts[i + 1]) for i in range(NSEG)]

# ---------------------------------------------------------------- scale: body height -> HPX pixels
height_units = g.shape[1] / U
K = HPX / height_units   # px per unit
print("scale px/unit", round(K, 3), "height units", round(height_units, 3))

# ---------------------------------------------------------------- greedy mesh per band at 1/2 unit (16 voxels)
R = 16  # voxels per mesh cell
def coarse(v):
    X, Y, Z = v.shape
    X2, Y2, Z2 = X // R * R, Y // R * R, Z // R * R
    return v[:X2, :Y2, :Z2].reshape(X2 // R, R, Y2 // R, R, Z2 // R, R).any(axis=(1, 3, 5))

def mesh(occ):
    """Greedy boxes over a boolean grid (cells). Returns list of (x0,x1,y0,y1,z0,z1) half-open cell ranges."""
    occ = occ.copy(); out = []
    X, Y, Z = occ.shape
    for y in range(Y):
        for x in range(X):
            for z in range(Z):
                if not occ[x, y, z]: continue
                z1 = z
                while z1 + 1 < Z and occ[x, y, z1 + 1]: z1 += 1
                x1 = x
                while x1 + 1 < X and occ[x1 + 1, y, z:z1 + 1].all(): x1 += 1
                occ[x:x1 + 1, y, z:z1 + 1] = False
                out.append([x, x1 + 1, y, y + 1, z, z1 + 1])
    # merge identical footprints stacked in Y
    merged = []; open_ = {}
    for x0, x1, y0, y1, z0, z1 in sorted(out, key=lambda b: (b[2], b[0], b[4])):
        key = (x0, x1, z0, z1)
        if key in open_ and open_[key][3] == y0:
            open_[key][3] = y1
        else:
            if key in open_: merged.append(open_[key])
            open_[key] = [x0, x1, y0, y1, z0, z1]
    merged += list(open_.values())
    return [(b[0], b[1], b[2], b[3], b[4], b[5]) for b in merged]

# ---------------------------------------------------------------- bones and cubes
bones = []   # {name, parent, pivot (px, model coords), cubes: [...]}
def model_xyz(x, y, z):
    """voxel-grid unit coords (relative to the cropped body) -> Blockbench-like model px (x mirrored like the other converters, y up)."""
    return -x * K, -y * K, z * K   # Minecraft model space: y points down, root sits at y = 24

cxu = g.shape[0] / (2.0 * U); czu = g.shape[2] / (2.0 * U)   # body centre in units (x, z)
prev = "root"
bones.append({"name": "root", "parent": None, "pivot": (0.0, 0.0, 0.0), "cubes": []})
spine_top = 0.0
for i, (y0, y1) in enumerate(bands):
    name = f"seg{i + 1}"
    sub = g[:, y0:y1, :]
    # pivot: bottom centre of this band
    px, py, pz = model_xyz(0.0, y0 / U, 0.0)   # pivot on the body axis, at the band bottom
    bone = {"name": name, "parent": prev, "pivot": (px, py, pz), "cubes": []}
    cells = coarse(np.pad(sub, ((0, (-sub.shape[0]) % R), (0, (-sub.shape[1]) % R), (0, (-sub.shape[2]) % R))))
    for (x0, x1, yy0, yy1, z0, z1) in mesh(cells):
        # cell -> voxel units -> model px
        ax, ay, az = x0 * R / U - cxu, (y0 + yy0 * R) / U, z0 * R / U - czu
        bx, by, bz = x1 * R / U - cxu, (y0 + yy1 * R) / U, z1 * R / U - czu
        x_lo, x_hi = sorted([-ax * K, -bx * K])
        y_lo_px, y_hi_px = sorted([-ay * K, -by * K])
        z_lo, z_hi = az * K, bz * K
        bone["cubes"].append((x_lo, x_hi, y_lo_px, y_hi_px, z_lo, z_hi))
    bones.append(bone)
    prev = name
    spine_top = max(spine_top, y1)
print("boxes", sum(len(b["cubes"]) for b in bones), "bands", bands)

# ---------------------------------------------------------------- box-UV allocation (size per box in px)
def uv_size(c):
    x0, x1, y0, y1, z0, z1 = c
    dx, dy, dz = x1 - x0, y1 - y0, z1 - z0
    return int(math.ceil(2 * (dz + dx))) + 2, int(math.ceil(dz + dy)) + 2
allc = [(bi, ci) for bi, b in enumerate(bones) for ci in range(len(b["cubes"]))]
for SZ in (256, 512, 1024, 2048):
    pos = {}; x = y = rowh = 0; ok = True
    for bi, ci in sorted(allc, key=lambda k: -uv_size(bones[k[0]]["cubes"][k[1]])[1]):
        w, h = uv_size(bones[bi]["cubes"][ci])
        if x + w > SZ: x = 0; y += rowh; rowh = 0
        if y + h > SZ: ok = False; break
        pos[(bi, ci)] = (x, y); x += w; rowh = max(rowh, h)
    if ok: break
assert ok
print("atlas", SZ)

# ---------------------------------------------------------------- procedural texture (scales + emissive mouth)
rng = np.random.default_rng(11)
atlas = np.zeros((SZ, SZ, 4), np.uint8)
emis = np.zeros((SZ, SZ, 4), np.uint8)
DARK = np.array([22, 52, 50]); MID = np.array([52, 112, 102]); LIGHT = np.array([120, 170, 150]); OLIVE = np.array([84, 92, 52])
def tile(bi, ci):
    w, h = uv_size(bones[bi]["cubes"][ci])
    yy, xx = np.mgrid[0:h, 0:w]
    scale = ((xx // 3 + yy // 3 + (xx // 3) % 2) % 2)
    noise = rng.random((h, w))
    base = np.where(scale[..., None] == 0, MID, DARK).astype(float)
    base = base * (0.85 + 0.3 * noise)[..., None]
    lum = base.mean(axis=2, keepdims=True)
    base = np.where(rng.random((h, w, 1)) < 0.03, OLIVE, base) if rng.random() < 0.5 else base
    return np.clip(base, 0, 255).astype(np.uint8)
for bi, b in enumerate(bones[1:], start=1):
    for ci in range(len(b["cubes"])):
        x0, y0 = pos[(bi, ci)]
        t = tile(bi, ci)
        h, w = t.shape[:2]
        atlas[y0:y0 + h, x0:x0 + w, :3] = t
        atlas[y0:y0 + h, x0:x0 + w, 3] = 255
# emissive: the mouth ring = cubes of the head band at the front (smallest z) edge
head = bones[NSEG]
zs = [c[4] for c in head["cubes"]] or [0]
front = min(zs) if zs else 0
for ci, c in enumerate(head["cubes"]):
    if c[4] <= front + 4.0 and c[2] > (max(cc[2] for cc in head["cubes"]) * 0.45):
        x0, y0 = pos[(NSEG, ci)]
        w, h = uv_size(c)
        emis[y0:y0 + h, x0:x0 + w] = [255, 200, 90, 255]

# ---------------------------------------------------------------- JSON tree (BbEntityModel layout, scale 1)
def node(bi):
    b = bones[bi]
    P = bones[[k for k, o in enumerate(bones) if o["name"] == b["parent"]][0]]["pivot"] if b["parent"] else (0, 0, 0)
    G = b["pivot"]
    n = {"name": b["name"], "offset": [round(G[0] - P[0], 4), round(G[1] - P[1], 4), round(G[2] - P[2], 4)],
         "cubes": [], "children": []}
    for ci, (x_lo, x_hi, y_lo_px, y_hi_px, z_lo, z_hi) in enumerate(b["cubes"]):
        # cube box relative to its own pivot (bone pivot) in model px
        n["cubes"].append({"uv": list(pos[(bi, ci)]), "pivot": [0.0, 0.0, 0.0], "rot": [0.0, 0.0, 0.0],
                           "box": [round(x_lo - G[0], 4), round(y_lo_px - G[1], 4), round(z_lo - G[2], 4),
                                   round(x_hi - x_lo, 4), round(y_hi_px - y_lo_px, 4), round(z_hi - z_lo, 4)]})
    n["children"] = [node(k) for k, o in enumerate(bones) if o["parent"] == b["name"]]
    return n
root_idx = 0
tree = node(root_idx)
tree["offset"] = [0.0, round(24.0 + 0.0, 4), 0.0]
model = {"texture_width": SZ, "texture_height": SZ, "scale": 1.0, "root": tree}
mdir = os.path.join(ROOT, "src/main/resources/assets/moreminecrafts/models/entity")
tdir = os.path.join(ROOT, "src/main/resources/assets/moreminecrafts/textures/entity", MOB)
os.makedirs(mdir, exist_ok=True); os.makedirs(tdir, exist_ok=True)
json.dump(model, open(os.path.join(mdir, MOB + ".json"), "w"), separators=(",", ":"))
Image.fromarray(atlas, "RGBA").save(os.path.join(tdir, MOB + ".png"))
Image.fromarray(emis, "RGBA").save(os.path.join(tdir, MOB + "_e.png"))
print("written", MOB, "bones", len(bones) - 1)
