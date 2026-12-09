#!/usr/bin/env python3
"""Rigs the three Phase 3/4 boss models (owner-supplied, flat single-group .bbmodel files) for runtime animation.

The originals in inputs/elite-models-20261207/ stay untouched. This script only regroups their cubes (no cube is moved,
resized or re-textured) and writes the rigged copies to tools/bbmodel/source/, then converts them with
convert_bbmodel.py into entity_models/<id>.json and textures/entity/<id>.png.

* crying_obsidian_rift_weaver: the floating arm's two pieces become their own bones ("arm_gauntlet", "arm_upper") so
  they can be rendered by separate arm-piece entities; everything else, including the slender arm, stays on "root".
* soul_lantern_ferryman: unchanged hierarchy (one "root" bone).
* hydrothermal_prismarine_sea_dragon: a 44-link nested chain "seg_0" (head) .. "seg_43" (tail). Each link's pivot is the
  centre of one "Connected central hide" spine cube, ordered head to tail by nearest neighbour; head cubes go to seg_0,
  every other cube to the nearest spine pivot. The renderer bends the chain procedurally.

Usage: python3 tools/bbmodel/rig_phase34_bosses.py [--check]
"""
import copy
import json
import math
import subprocess
import sys
import uuid
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
INPUTS = ROOT / "inputs" / "elite-models-20261207"
SOURCE = Path(__file__).resolve().parent / "source"
ASSETS = ROOT / "src" / "main" / "resources" / "assets" / "moreminecrafts"
NS = uuid.UUID("2f6a4a8e-5d0b-4c3e-9a51-34a3b1c0d209")

HEAD_CUBES = {
    "Prismarine cranial vault", "Crowned upper skull", "Tapered root of skull", "Sculpted dragonfish snout",
    "Squared mineral nose", "Recessed upper mouth", "Dark throat at the jaw hinge", "Open tapered lower mandible",
    "Lower jaw mineral lip", "Dark interior of lower jaw", "Angled armoured cheek", "Deep setting around the eye",
    "Electric cyan side eye", "Overhanging obsidian brow", "Deep tidal nostril", "Mineral mandibular rim",
    "Visible front mineral tooth", "Upper mineral tooth", "Lower mineral tooth",
}


def group(name, origin, children):
    return {"name": name, "origin": [round(c, 4) for c in origin], "rotation": [0, 0, 0], "color": 0,
            "uuid": str(uuid.uuid5(NS, name)), "export": True, "isOpen": False, "locked": False,
            "visibility": True, "autouv": 0, "children": children}


def centre(el):
    return [(a + b) / 2 for a, b in zip(el["from"], el["to"])]


def all_cube_uuids(node):
    out = []
    for c in node.get("children", []):
        out += [c] if isinstance(c, str) else all_cube_uuids(c)
    return out


UPPER_ARM = {"Floating runic upper-arm monolith", "Glowing upper split surface", "Thin upper split shard"}


def rig_rift_weaver(bb):
    """The floating arm (Blockbench +x) splits into two detachable pieces: the upper-arm monolith and the gauntlet.
    The slender arm on the other side stays on the body (owner correction 2026-12-09)."""
    els = {e["uuid"]: e for e in bb["elements"]}
    body, upper, gauntlet = [], [], []
    for u in all_cube_uuids({"children": bb["outliner"]}):
        e = els[u]
        if centre(e)[0] < 10:
            body.append(u)
        elif e["name"] in UPPER_ARM:
            upper.append(u)
        else:
            gauntlet.append(u)
    assert len(upper) == 3 and len(gauntlet) == 12, (len(upper), len(gauntlet))
    bb["outliner"] = [group("root", [0, 0, 0], body + [
        group("arm_gauntlet", [19.2, 36.7, -5.6], gauntlet),
        group("arm_upper", [15.0, 49.2, -3.5], upper),
    ])]
    return bb


def rig_sea_dragon(bb):
    els = bb["elements"]
    spine_els = [e for e in els if e["name"] == "Connected central hide"]
    skull = centre(next(e for e in els if e["name"] == "Prismarine cranial vault"))
    rest, order, cur = [centre(e) for e in spine_els], [], skull
    while rest:
        n = min(rest, key=lambda p: math.dist(p, cur))
        order.append(n)
        rest.remove(n)
        cur = n
    assert len(order) == 44
    members = [[] for _ in order]
    for e in els:
        if e["name"] in HEAD_CUBES:
            members[0].append(e["uuid"])
            continue
        c = centre(e)
        members[min(range(len(order)), key=lambda i: math.dist(order[i], c))].append(e["uuid"])
    node = None
    for i in range(len(order) - 1, -1, -1):
        node = group(f"seg_{i}", order[i], members[i] + ([node] if node else []))
    bb["outliner"] = [node]
    return bb


RIGS = {
    "crying_obsidian_rift_weaver": rig_rift_weaver,
    "soul_lantern_ferryman": lambda bb: bb,
    "hydrothermal_prismarine_sea_dragon": rig_sea_dragon,
}


def main():
    check = "--check" in sys.argv
    for key, rig in RIGS.items():
        bb = json.loads((INPUTS / f"{key}.bbmodel").read_text(encoding="utf-8"))
        n = len(bb["elements"])
        rigged = rig(copy.deepcopy(bb))
        assert sorted(all_cube_uuids({"children": rigged["outliner"]})) == sorted(e["uuid"] for e in bb["elements"])
        src = SOURCE / f"{key}.bbmodel"
        text = json.dumps(rigged, ensure_ascii=False, indent=1) + "\n"
        if check:
            if src.read_text(encoding="utf-8") != text:
                raise SystemExit(f"{src} is stale; re-run without --check")
        else:
            src.write_text(text, encoding="utf-8")
        cmd = [sys.executable, str(Path(__file__).resolve().parent / "convert_bbmodel.py"), str(src),
               "--model-out", str(ASSETS / "entity_models" / f"{key}.json"),
               "--texture-out", str(ASSETS / "textures" / "entity" / f"{key}.png")]
        if check:
            cmd.append("--check")
        subprocess.run(cmd, check=True)
        print(f"{key}: {n} cubes rigged")


if __name__ == "__main__":
    main()
