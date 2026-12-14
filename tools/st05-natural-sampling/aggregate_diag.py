#!/usr/bin/env python3
"""Sum the DIAG counterfactual lines of ST-05 natural sampling. Usage: aggregate_diag.py <build/st05-natural-sampling>
Each scan logs '[ST05-NATURAL] diag region=rx,rz ... cf base=W/B/S g512=... gall=... mine=... mine_g512=... nostruct=... struct_hits={...} struct_only={...}'
(W = won rolls, B = still blocked, S = rejected by a structure, for the region's own chambers). The last line per region wins (a retry rescans with a larger universe).
Counterfactuals count won rolls without the final-terrain preflight, so 'base' is compared with itself, not with the reservation count. Read-only."""
import collections, pathlib, re, sys

LINE = re.compile(r"diag region=(-?\d+),(-?\d+) universe=(\d+)x\d+ groups=(\d+) wide_groups=(\d+) cf (.*?) struct_hits=\{(.*?)\} struct_only=\{(.*?)\}")
KEYS = ["base", "g512", "gall", "mine", "mine_g512", "nostruct"]


def parse_map(t):
    out = {}
    for part in filter(None, (x.strip() for x in t.split(","))):
        k, _, v = part.rpartition("=")
        if k:
            out[k] = int(v)
    return out


def main(root):
    root = pathlib.Path(root)
    tot = {k: [0, 0, 0] for k in KEYS}
    hits = collections.Counter(); only = collections.Counter()
    seeds = regions = groups = wide = 0
    per_seed = {k: [] for k in KEYS}
    for sd in sorted(p for p in root.iterdir() if p.is_dir()):
        log = sd / "st05_A.log"
        if not log.exists():
            continue
        last = {}
        for l in log.read_text(encoding="utf-8", errors="replace").splitlines():
            m = LINE.search(l)
            if m:
                last[(m.group(1), m.group(2))] = m
        if not last:
            continue
        seeds += 1
        s_tot = {k: 0 for k in KEYS}
        for m in last.values():
            regions += 1; groups += int(m.group(4)); wide += int(m.group(5))
            cfs = dict(x.split("=") for x in m.group(6).split())
            for k in KEYS:
                w, b, s = (int(v) for v in cfs[k].split("/"))
                tot[k][0] += w; tot[k][1] += b; tot[k][2] += s; s_tot[k] += w
            hits.update(parse_map(m.group(7))); only.update(parse_map(m.group(8)))
        for k in KEYS:
            per_seed[k].append(s_tot[k])
    print(f"seeds={seeds} regions_with_diag={regions} unresolved_groups={groups} groups_wider_than_512={wide}")
    b = tot["base"][0] or 1
    names = {"base": "current rules", "g512": "groups >=512 wide do not block", "gall": "no group blocks",
             "mine": "mineshafts not excluded", "mine_g512": "mineshafts + groups >=512", "nostruct": "no structure excluded"}
    print("scenario                          won_rolls  x_base  per_seed  blocked  rejected_structure  seeds_with_>=1")
    for k in KEYS:
        w, bl, s = tot[k]
        hit = sum(1 for v in per_seed[k] if v > 0)
        print(f"{names[k]:<33} {w:>9}  {w / b:>6.2f}  {w / max(seeds, 1):>8.3f}  {bl:>7}  {s:>18}  {hit:>14}")
    print("structure types hitting a rejected candidate body:", dict(hits.most_common()))
    print("rejected candidates by the only structure type that hit them:", dict(only.most_common()))


if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else "build/st05-natural-sampling")
