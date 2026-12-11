#!/usr/bin/env python3
"""Validation-only preview of owner-supplied elite/mob model candidates (no gameplay registration).

For every inputs/elite-models-*/*.bbmodel: convert with tools/bbmodel/convert_bbmodel.py, check the result with
tools/bbmodel/validate_converted_model.py, and write preview resources into the gametest source set
(assets/moreminecrafts/entity_models/sample_<key>.json, textures/entity/sample_<key>.png) plus sample_catalog.json
(key, hitbox-sized-to-model width/height, vertical offset). Nothing here touches src/main.
Usage: sample_model_prepare.py INPUT_DIR OUT_ASSETS_DIR
"""
import glob
import json
import os
import subprocess
import sys

inp, out = sys.argv[1:3]

# Owner-approved per-model touch-ups applied to a COPY before conversion (the inputs/ originals stay untouched).
# remove: cube names (only cubes whose top is <= remove_below_y px) to drop; ground_align: shift the rest down so ymin == 0.
TOUCH_UPS = {
    "basalt_colossus_v2": {
        "remove": ["석판 받침 하단", "통석 받침", "석판 줄눈 바닥", "윗면을 나눈 석판"],  # display pedestal slabs
        "remove_below_y": 2.3,
        "ground_align": True,
    },
}


def touch_up(bb, spec):
    names, limit = set(spec["remove"]), spec["remove_below_y"]
    dead = {e["uuid"] for e in bb["elements"] if e.get("type", "cube") == "cube" and e["name"] in names and e["to"][1] <= limit}
    bb["elements"] = [e for e in bb["elements"] if e["uuid"] not in dead]

    def prune(children):
        return [c if isinstance(c, str) is False else c for c in children if not (isinstance(c, str) and c in dead)]

    def walk(node):
        node["children"] = prune(node.get("children", []))
        for c in node["children"]:
            if not isinstance(c, str):
                walk(c)

    for top in bb["outliner"]:
        if isinstance(top, dict):
            walk(top)
    if spec.get("ground_align"):
        dy = min(e["from"][1] for e in bb["elements"] if e.get("type", "cube") == "cube")
        for e in bb["elements"]:
            e["from"][1] -= dy
            e["to"][1] -= dy
            if "origin" in e:
                e["origin"][1] -= dy
        for g in bb.get("groups", []):
            if isinstance(g, dict) and "origin" in g:
                g["origin"][1] -= dy

        def shift(node):
            if "origin" in node:
                node["origin"][1] -= dy
            for c in node.get("children", []):
                if not isinstance(c, str):
                    shift(c)

        for top in bb["outliner"]:
            if isinstance(top, dict):
                shift(top)
    return len(dead)
tools = os.path.join(os.path.dirname(__file__), "..", "..", "tools", "bbmodel")
os.makedirs(os.path.join(out, "entity_models"), exist_ok=True)
os.makedirs(os.path.join(out, "textures", "entity"), exist_ok=True)
catalog, failed = [], []
for src in sorted(glob.glob(os.path.join(inp, "*.bbmodel"))):
    key = "sample_" + os.path.basename(src)[:-len(".bbmodel")]
    bb = json.load(open(src, encoding="utf-8"))
    spec = TOUCH_UPS.get(key[len("sample_"):])
    if spec:
        removed = touch_up(bb, spec)
        os.makedirs(os.path.join(out, "_touched_up"), exist_ok=True)
        src = os.path.join(out, "_touched_up", os.path.basename(src))
        json.dump(bb, open(src, "w", encoding="utf-8"), ensure_ascii=False)
        print("%s: touch-up removed %d cubes" % (key, removed))
    model = os.path.join(out, "entity_models", key + ".json")
    tex = os.path.join(out, "textures", "entity", key + ".png")
    cmd = [sys.executable, os.path.join(tools, "convert_bbmodel.py"), src, "--model-out", model, "--texture-out", tex]
    if len(bb.get("textures", [])) > 1:
        cmd.append("--stack-textures")
    ok = subprocess.run(cmd).returncode == 0 and subprocess.run(
        [sys.executable, os.path.join(tools, "validate_converted_model.py"), src, model, tex]).returncode == 0
    els = [e for e in bb["elements"] if e.get("type", "cube") == "cube"]
    lo = [min(e["from"][i] for e in els) for i in range(3)]
    hi = [max(e["to"][i] for e in els) for i in range(3)]
    print("%s: convert+validate %s | cubes=%d extent(px) X=%.1f Y=%.1f Z=%.1f ymin=%.1f"
          % (key, "OK" if ok else "FAILED", len(els), hi[0] - lo[0], hi[1] - lo[1], hi[2] - lo[2], lo[1]))
    if not ok:
        failed.append(key)
        continue
    catalog.append({"key": key, "width": round(max(hi[0] - lo[0], hi[2] - lo[2]) / 16, 2),
                    "height": round(hi[1] / 16, 2), "ymin_px": lo[1], "cubes": len(els)})
json.dump(catalog, open(os.path.join(out, "sample_catalog.json"), "w"), indent=1)
if failed:
    sys.exit("conversion/validation failed: " + ", ".join(failed))
