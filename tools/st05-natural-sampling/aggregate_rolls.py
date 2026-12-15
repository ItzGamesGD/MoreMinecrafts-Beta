#!/usr/bin/env python3
"""Reservations at other roll chances, from the DIAG lines of ST-05 natural sampling. Usage: aggregate_rolls.py <build/st05-natural-sampling> [target_reservations]
Each scan logs '[ST05-NATURAL] diag region=rx,rz universe=NxN groups=G never_chamber_groups=K rolls=[id:u:STATUS,...]' where u is the roll's uniform value.
A roll with chance p wins when u < p, and the final-terrain preflight is deterministic per candidate, so at any p not above the run's chance
the reservations are exactly the PLACEMENT_RESERVED entries with u < p. The last line per region wins (a retry rescans with a larger universe). Read-only."""
import pathlib, re, sys

LINE = re.compile(r"diag region=(-?\d+),(-?\d+) universe=(\d+)x\d+ groups=(\d+) never_chamber_groups=(\d+) rolls=\[(.*?)\]")


def main(root, target):
    root = pathlib.Path(root)
    rolls = []; seeds = regions = groups = never = 0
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
        for m in last.values():
            regions += 1; groups += int(m.group(4)); never += int(m.group(5))
            for e in filter(None, m.group(6).split(",")):
                _id, u, st = e.split(":")
                rolls.append((float(u), st))
    reserved = sorted(u for u, st in rolls if st == "PLACEMENT_RESERVED")
    print(f"seeds={seeds} regions_with_diag={regions} groups={groups} never_chamber_groups={never} ({100.0 * never / max(groups, 1):.1f}%)")
    print(f"candidates that reached the roll: {len(rolls)}  reserved at the run's chance: {len(reserved)}  preflight failures: {sum(1 for _, s in rolls if s == 'ROLL_WON_PREFLIGHT_FAILED')}")
    print("chance  reservations  per_seed")
    for p in (0.75, 0.70, 0.65, 0.60, 0.55, 0.50, 0.475, 0.45, 0.425, 0.40, 0.35, 0.30):
        n = sum(1 for u in reserved if u < p)
        print(f"{p:6.3f}  {n:12d}  {n / max(seeds, 1):8.3f}")
    if target and reserved:
        k = int(target)
        if k <= len(reserved):
            print(f"smallest chance giving >= {k} reservations: just above {reserved[k - 1]:.4f}")
        else:
            print(f"target {k} is above the {len(reserved)} reservations at the run's chance")


if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else "build/st05-natural-sampling", sys.argv[2] if len(sys.argv) > 2 else None)
