#!/usr/bin/env python3
"""Convert a Blockbench .bbmodel (per-face UV) into the box-UV entity JSON + textures used by BbEntityModel.

Usage: python3 convert_bbmodel.py <repo root> <mob id>

Vanilla ModelPart only supports box UV, so every cube gets its own box-UV rectangle and each face's texels are
copied from the source texture (resampled to the scaled face size). Geometry is multiplied by `scale` and the
runtime mesh is scaled back by 1/scale, which keeps the source texture density.
Coordinates follow the Blockbench entity export: model x = -x, model y = 24 - y, rotations (-rx, -ry, rz).
Output: models/entity/<id>.json, textures/entity/<id>/<id>.png and <id>_e.png (emissive layer).
"""
import base64, io, json, math, os, sys
import numpy as np
from PIL import Image

ROOT, MOB = sys.argv[1], sys.argv[2]
HERE = os.path.dirname(os.path.abspath(__file__))
src_path = os.path.join(HERE, MOB, MOB + ".bbmodel")
d = json.load(open(src_path))
els = {e["uuid"]: e for e in d["elements"]}
res_w, res_h = d["resolution"]["width"], d["resolution"]["height"]
tex = d["textures"][0]
src = np.array(Image.open(io.BytesIO(base64.b64decode(tex["source"].split(",", 1)[1]))).convert("RGBA"))
sx_scale, sy_scale = src.shape[1] / res_w, src.shape[0] / res_h

def dims(e): return [e["to"][i] - e["from"][i] for i in range(3)]
def center(e): return [(e["from"][i] + e["to"][i]) / 2 for i in range(3)]

# ------------------------------------------------------------------ per-mob bone layout
bones = {}      # name -> {"pivot": [x,y,z], "parent": name|None}
assign = {}     # element uuid -> bone name
emissive = set()
bright_emissive = set()   # only the bright texels of these cubes go to the emissive layer
CFG = {}

def crab():
    names = {"root": "root", "Shell Body": "body", "Shell Lid · Rear Hinge": "lid", "Left Claw": "claw_left",
             "Right Claw": "claw_right", "Left Eye": "eye_left", "Right Eye": "eye_right",
             "Front Left Leg": "leg_front_left", "Front Right Leg": "leg_front_right",
             "Rear Left Leg": "leg_rear_left", "Rear Right Leg": "leg_rear_right"}
    def walk(g, parent, top):
        b = names[g["name"]]
        bones[b] = {"pivot": g.get("origin", [0, 0, 0]), "parent": parent}
        for c in g["children"]:
            if isinstance(c, str):
                if top: continue          # root-level cubes are the seabed diorama (pedestal, pebbles, seaweed): dropped
                assign[c] = b
            else:
                walk(c, b, False)
    walk(d["outliner"][0], None, True)
    for u in assign:
        if els[u].get("light_emission"): emissive.add(u)
    CFG.update(scale=2.0)

def wyrm():
    byname = {e["name"]: e for e in d["elements"]}
    def has(n): return n in byname
    rules = []
    def put(bone, *ns):
        for n in ns:
            if n in byname: assign[byname[n]["uuid"]] = bone
            else: print("WARN missing cube", n)
    both = lambda base: [base + "_right", base + "_left"]
    put("body", "hips", "chest", "belly", "spine_chest", "spine_back",
        *both("back_plate1"), *both("back_plate2"), *both("back_plate3"))
    put("neck1", "neck1", *both("neck_plate1"), "spine_neck1")
    put("neck2", "neck2", *both("neck_plate2"), "spine_neck2")
    put("neck3", "neck3", "spine_neck3")
    put("head", "head", "brow", "snout", "nose_ridge", "mouth_glow", *both("cheek_frill"), "horn_base_right",
        "horn_base_left", "horn_mid_right", "horn_mid_left", "horn_tip_right", "horn_tip_left", "crest_spike",
        "spine_head", *both("brow_ridge"), *both("nostril_bump"), *both("tooth_upper"), "head_spike2")
    put("jaw", "jaw", "fang_right", "fang_left", *both("tooth_side"), "chin_spike", *both("jaw_frill"))
    for s in ("right", "left"):
        put("wing_" + s, "wing_arm_" + s, "wing_membrane_" + s, "wing_finger1_" + s, "wing_finger2_" + s,
            "wing_claw_" + s, "wing_glow_" + s)
        put("fl_" + s, "fl_upper_" + s, "fl_lower_" + s, "fl_foot_" + s, "fl_claw_a_" + s, "fl_claw_b_" + s, "fl_claw_c_" + s)
        put("hl_" + s, "hl_thigh_" + s, "hl_shin_" + s, "hl_foot_" + s, "hl_claw_a_" + s, "hl_claw_b_" + s, "hl_claw_c_" + s)
    for i in range(1, 7): put("tail%d" % i, "tail%d" % i, "spine_tail%d" % i)
    put("tail7", "tail7_tip", "tail_spike_a", "tail_spike_b")
    for i in (1, 2, 3): put("tail%d" % i, *both("tail_plate%d" % i))
    put("tail4", *both("tail_plate4")); put("tail5", "tail_plate5"); put("tail6", "tail_plate6")
    put("tail2", *both("tail_glow_side2")); put("tail3", *both("tail_glow_side3"))
    for e in d["elements"]:
        if e["uuid"] not in assign: print("WARN unassigned -> body:", e["name"]); assign[e["uuid"]] = "body"
        if "glow" in e["name"]: emissive.add(e["uuid"])
    c = lambda n: byname[n]
    def pv(bone, parent, p): bones[bone] = {"pivot": list(p), "parent": parent}
    pv("root", None, [0, 0, 0])
    pv("body", "root", [0, 14, 7])
    n1, n2, n3, h, j = c("neck1"), c("neck2"), c("neck3"), c("head"), c("jaw")
    pv("neck1", "body", [0, n1["from"][1], center(n1)[2]])
    pv("neck2", "neck1", [0, n2["from"][1], center(n2)[2]])
    pv("neck3", "neck2", [0, n3["from"][1], center(n3)[2]])
    pv("head", "neck3", [0, h["from"][1], center(h)[2]])
    pv("jaw", "head", [0, center(j)[1], j["to"][2]])
    for s in ("right", "left"):
        a = c("wing_arm_" + s); cx = a["from"][0] if center(a)[0] > 0 else a["to"][0]
        pv("wing_" + s, "body", [cx, center(a)[1], center(a)[2]])
        for pre, top in (("fl", "fl_upper_"), ("hl", "hl_thigh_")):
            u = c(top + s); pv(pre + "_" + s, "body", [center(u)[0], u["to"][1], center(u)[2]])
    prev = "body"
    for i in range(1, 8):
        t = c("tail%d" % i if i < 7 else "tail7_tip")
        pv("tail%d" % i, prev, [0, center(t)[1], t["from"][2]]); prev = "tail%d" % i
    CFG.update(scale=2.0)

def executioner():
    byname = {e["name"]: e for e in d["elements"]}
    def put(bone, *ns):
        for n in ns:
            if n in byname: assign[byname[n]["uuid"]] = bone
            else: print("WARN missing cube", n)
    for s in ("right", "left"):
        put("arm_" + s, "pauldron_" + s, "pauldron_top_" + s, "pauldron_lip_" + s, "upper_arm_" + s)
        put("forearm_" + s, "bracer_" + s, "forearm_" + s, "hand_" + s)
        put("chain_" + s, "wrist_chain_" + s, "wrist_chain_loop_" + s, "chain_link_a_" + s, "chain_link_b_" + s,
            "chain_link_c_" + s, "wrist_chain_lower_" + s)
        put("leg_" + s, "leg_" + s, "knee_pad_" + s, "boot_" + s)
        put("head", "horn_base_" + s, "horn_mid_" + s, "horn_tip_" + s, "tusk_" + s, "helmet_side_" + s)
        put("body", "tatter_front_" + s, "tatter_side_" + s, "tatter_back_" + s)
    put("head", "head", "snout", "helmet_top", "helmet_ridge", "helmet_brow", "helmet_back")
    put("body", "skirt", "belt", "buckle", "torso", "chest_plate", "back_plate", "collar")
    put("cleaver", "cleaver_handle", "cleaver_guard", "cleaver_blade", "cleaver_edge", "cleaver_tip_notch")
    for e in d["elements"]:
        if e["uuid"] not in assign: print("WARN unassigned -> body:", e["name"]); assign[e["uuid"]] = "body"
        if any(k in e["name"] for k in ("cleaver_edge", "chain_link", "wrist_chain_lower", "wrist_chain_loop")):
            bright_emissive.add(e["uuid"])
    c = lambda n: byname[n]
    def pv(bone, parent, p): bones[bone] = {"pivot": list(p), "parent": parent}
    pv("root", None, [0, 0, 0]); pv("body", "root", [0, 14, 0]); pv("head", "body", [0, 26, 0])
    for s in ("right", "left"):
        ua, fa, lg = c("upper_arm_" + s), c("forearm_" + s), c("leg_" + s)
        cx = center(ua)[0]
        pv("arm_" + s, "body", [cx, ua["to"][1], 0])
        pv("forearm_" + s, "arm_" + s, [cx, ua["from"][1], 0])
        pv("chain_" + s, "forearm_" + s, [cx, fa["to"][1], 0])
        pv("leg_" + s, "root", [center(lg)[0], lg["to"][1], 0])
    h = c("cleaver_handle"); pv("cleaver", "forearm_right", h["origin"])
    CFG.update(scale=None)

def groups_rig():
    """Bedrock-style file with a real bone hierarchy: top-level 'groups' (name/origin) + nested outliner."""
    g = {x["uuid"]: x for x in d["groups"]}
    def walk(n, parent):
        gi = g[n["uuid"]]
        bones[gi["name"]] = {"pivot": gi["origin"], "parent": parent}
        for c in n["children"]:
            if isinstance(c, str): assign[c] = gi["name"]
            else: walk(c, gi["name"])
    walk(d["outliner"][0], None)
    for u in assign:
        if any(k in els[u]["name"] for k in ("glow", "gem")): emissive.add(u)
    CFG.update(scale=None)

{"abyssal_crab_juggernaut": crab, "magma_wyrm_guard": wyrm, "crimson_pyre_executioner": executioner, "abyssal_trident_guard": groups_rig}[MOB]()
used = [u for u in assign]
cubes = [els[u] for u in used]
ground = min(e["from"][1] for e in cubes)

def density():
    import statistics
    r = []
    for e in cubes:
        if any(e.get("rotation", [0, 0, 0])): continue
        dx, dy, dz = dims(e)
        for fn, (w, h) in {"north": (dx, dy), "east": (dz, dy), "up": (dx, dz)}.items():
            f = e["faces"].get(fn)
            if f and f.get("uv") and w > 1 and h > 1:
                u1, v1, u2, v2 = f["uv"]; r += [abs(u2 - u1) / w, abs(v2 - v1) / h]
    return statistics.median(r) if r else 1.0

def alloc(S):
    def pw(e):
        dx, dy, dz = [abs(v) * S for v in dims(e)]
        return int(math.ceil(2 * (dz + dx))) + 2, int(math.ceil(dz + dy)) + 2
    order = sorted(range(len(cubes)), key=lambda i: -pw(cubes[i])[1])
    for SZ in (128, 256, 512, 1024, 2048):
        pos = {}; x = y = rowh = 0; ok = True
        for i in order:
            w, h = pw(cubes[i])
            if w > SZ: ok = False; break
            if x + w > SZ: x = 0; y += rowh; rowh = 0
            if y + h > SZ: ok = False; break
            pos[i] = (x, y); x += w; rowh = max(rowh, h)
        if ok: return SZ, pos
    return None

S = CFG["scale"]
if S is None:
    dens = round(density() * 2) / 2
    for cand in (dens, 3.0, 2.0, 1.5, 1.0):
        if cand > dens: continue
        if alloc(cand): S = cand; break
    print("auto scale: density", dens, "->", S)
SZ, pos = alloc(S)
print("cubes kept", len(cubes), "of", len(els), "ground y", ground, "scale", S, "atlas", SZ)
atlas = np.zeros((SZ, SZ, 4), np.uint8); emis = np.zeros((SZ, SZ, 4), np.uint8)

def sample(face, tw, th):
    if not face or face.get("uv") is None or face.get("texture") is None: return None
    u1, v1, u2, v2 = face["uv"]
    fx, fy = u1 > u2, v1 > v2
    u1, u2 = sorted((u1, u2)); v1, v2 = sorted((v1, v2))
    x0, x1 = int(math.floor(u1 * sx_scale)), int(math.ceil(u2 * sx_scale))
    y0, y1 = int(math.floor(v1 * sy_scale)), int(math.ceil(v2 * sy_scale))
    x1 = max(x1, x0 + 1); y1 = max(y1, y0 + 1)
    crop = src[y0:y1, x0:x1]
    if crop.size == 0: return None
    ys = np.minimum(((np.arange(th) + 0.5) * crop.shape[0] / th).astype(int), crop.shape[0] - 1)
    xs = np.minimum(((np.arange(tw) + 0.5) * crop.shape[1] / tw).astype(int), crop.shape[1] - 1)
    out = crop[ys][:, xs]
    if fx: out = out[:, ::-1]
    if fy: out = out[::-1]
    return out

for i, e in enumerate(cubes):
    dx, dy, dz = [abs(v) * S for v in dims(e)]
    u, v = pos[i]
    panels = {"east": (0, dz, dz, dy), "north": (dz, dz, dx, dy), "west": (dz + dx, dz, dz, dy),
              "south": (2 * dz + dx, dz, dx, dy), "up": (dz, 0, dx, dz), "down": (dz + dx, 0, dx, dz)}
    for fname, (px, py, pw_, ph) in panels.items():
        x0, y0 = u + int(round(px)), v + int(round(py))
        tw, th = max(1, int(round(pw_))), max(1, int(round(ph)))
        img = sample(e["faces"].get(fname), tw, th)
        if img is None: continue
        if fname == "down": img = img[::-1, ::-1]
        atlas[y0:y0 + th, x0:x0 + tw] = img
        if e["uuid"] in emissive: emis[y0:y0 + th, x0:x0 + tw] = img
        elif e["uuid"] in bright_emissive:
            lum = img[..., :3].astype(int).max(axis=2)
            m = (lum > 170) & (img[..., 0] > 150)
            region = emis[y0:y0 + th, x0:x0 + tw]; region[m] = img[m]

# ------------------------------------------------------------------ tree
f6 = lambda v: round(float(v), 4)
cube_pos = {e["uuid"]: pos[i] for i, e in enumerate(cubes)}
def node(b):
    G = bones[b]["pivot"]; P = bones[bones[b]["parent"]]["pivot"] if bones[b]["parent"] else [0, 0, 0]
    n = {"name": b, "offset": [f6((P[0] - G[0]) * S), f6((P[1] - G[1]) * S), f6((G[2] - P[2]) * S)], "cubes": [], "children": []}
    for u, bone in assign.items():
        if bone != b: continue
        e = els[u]; O = e.get("origin", [0, 0, 0]); fr, to = e["from"], e["to"]
        rx, ry, rz = e.get("rotation", [0, 0, 0])
        n["cubes"].append({
            "uv": list(cube_pos[u]),
            "pivot": [f6((G[0] - O[0]) * S), f6((G[1] - O[1]) * S), f6((O[2] - G[2]) * S)],
            "rot": [f6(math.radians(-rx)), f6(math.radians(-ry)), f6(math.radians(rz))],
            "box": [f6((O[0] - to[0]) * S), f6((O[1] - to[1]) * S), f6((fr[2] - O[2]) * S),
                    f6((to[0] - fr[0]) * S), f6((to[1] - fr[1]) * S), f6((to[2] - fr[2]) * S)]})
    n["children"] = [node(c) for c, v in bones.items() if v["parent"] == b]
    return n
tree = node("root")
tree["offset"] = [0, f6(24 + ground * S), 0]
bb = lambda i: [min(e["from"][i] for e in cubes), max(e["to"][i] for e in cubes)]
print("bbox x", bb(0), "y", bb(1), "z", bb(2))
model = {"texture_width": SZ, "texture_height": SZ, "scale": S, "root": tree}
mdir = os.path.join(ROOT, "src/main/resources/assets/moreminecrafts/models/entity")
tdir = os.path.join(ROOT, "src/main/resources/assets/moreminecrafts/textures/entity", MOB)
os.makedirs(mdir, exist_ok=True); os.makedirs(tdir, exist_ok=True)
json.dump(model, open(os.path.join(mdir, MOB + ".json"), "w"), separators=(",", ":"))
Image.fromarray(atlas, "RGBA").save(os.path.join(tdir, MOB + ".png"))
Image.fromarray(emis, "RGBA").save(os.path.join(tdir, MOB + "_e.png"))
print("written", MOB)
