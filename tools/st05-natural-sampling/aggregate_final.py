#!/usr/bin/env python3
"""Final placement rate of ST-05 natural generation after the BLOCKED_BY_UNRESOLVED retries.
Usage: aggregate_final.py <build/st05-natural-sampling>

Reads the persisted region records (header 'universe=NxN [retry=done]', DEC '<id> <STATUS> <reason>', RES lines) and metrics.txt per seed.
Reports: decisions per status, reservations per region, what is left BLOCKED and why (reason, final universe, retry finished or not),
the central GRID x GRID regions (under the virtual players) against the outer ring, and the phase A metrics (timeouts, retries).
Read-only; prints to stdout."""
import collections, pathlib, re, sys

UNI = re.compile(r" universe=(\d+)x\d+")


def main(root):
    root = pathlib.Path(root)
    status = collections.Counter(); status_c = collections.Counter(); status_o = collections.Counter()
    blocked_reason = collections.Counter(); blocked_state = collections.Counter(); uni = collections.Counter()
    regions = regions_c = res = res_c = 0; seeds = 0; per_seed = []
    timed_out = retries = 0; no_metrics = 0
    for sd in sorted(p for p in root.iterdir() if p.is_dir() and (p / "records").is_dir()):
        seeds += 1; s_res = 0; s_blocked = 0
        for f in sorted((sd / "records").glob("r_*.txt")):
            m = re.match(r"r_(-?\d+)_(-?\d+)\.txt", f.name)
            if not m:
                continue
            rx, rz = int(m.group(1)), int(m.group(2))
            central = -1 <= rx <= 1 and -1 <= rz <= 1
            lines = f.read_text(encoding="utf-8").splitlines()
            if not lines or not lines[-1].startswith("END "):
                status["_UNPARSED_RECORD"] += 1
                continue
            regions += 1; regions_c += central
            um = UNI.search(lines[0]); u = int(um.group(1)) if um else 0
            done = " retry=done" in lines[0]
            uni[f"{u}x{u}{' retry=done' if done else ''}"] += 1
            for l in lines:
                if l.startswith("DEC "):
                    t = l.split(" ")
                    st = t[2] if len(t) > 2 else "UNKNOWN"
                    status[st] += 1
                    (status_c if central else status_o)[st] += 1
                    if st == "BLOCKED_BY_UNRESOLVED":
                        s_blocked += 1
                        blocked_reason[t[3] if len(t) > 3 else "-"] += 1
                        if done:
                            blocked_state["final: retry stopped (same chambers blocked in a larger universe)"] += 1
                        elif u >= 11:
                            blocked_state["final: largest universe 11x11 reached"] += 1
                        else:
                            blocked_state[f"NOT final: universe {u}x{u}, retry not finished"] += 1
                elif l.startswith("RES "):
                    res += 1; res_c += central; s_res += 1
        mt = sd / "metrics.txt"
        if mt.exists():
            txt = mt.read_text(encoding="utf-8")
            timed_out += txt.count("timed_out=true")
            for v in re.findall(r"retries=(\d+)", txt):
                retries += int(v)
        else:
            no_metrics += 1
        per_seed.append((sd.name, s_res, s_blocked))

    def rate(n, d):
        return f"{n}/{d} = {100.0 * n / d:.2f}%" if d else f"{n}/0"

    print(f"seeds={seeds} regions={regions} (central {regions_c}, outer {regions - regions_c})")
    print("decisions:", dict(status.most_common()))
    print("  central :", dict(status_c.most_common()))
    print("  outer   :", dict(status_o.most_common()))
    print("reserved regions (all):    ", rate(res, regions), f"-> about one per {16 * 16 * regions / res:,.0f} chunks" if res else "")
    print("reserved regions (central):", rate(res_c, regions_c), f"-> about one per {16 * 16 * regions_c / res_c:,.0f} chunks" if res_c else "")
    print("reservations per seed (all regions): %.3f" % (res / seeds if seeds else 0))
    rolls = status["PLACEMENT_RESERVED"] + status["ROLL_FAILED"] + status["ROLL_WON_PREFLIGHT_FAILED"]
    print("rolls:", rolls, "reserved share of rolls:", rate(status["PLACEMENT_RESERVED"], rolls))
    q = sum(status[k] for k in ("REJECTED_STRUCTURE", "REJECTED_SPACING", "REJECTED_FOOTPRINT", "BLOCKED_BY_UNRESOLVED")) + rolls
    print("qualifying decisions:", q, "| structure rejections:", rate(status["REJECTED_STRUCTURE"], q), "| still blocked:", rate(status["BLOCKED_BY_UNRESOLVED"], q))
    print("record universes:", dict(sorted(uni.items())))
    print("blocked by reason:", dict(blocked_reason.most_common()))
    print("blocked by state:", dict(blocked_state.most_common()))
    print(f"phase A timeouts={timed_out} retry scans={retries} seeds_without_metrics={no_metrics}")
    print("per seed (seed reserved blocked):", " ".join(f"{a}:{b}:{c}" for a, b, c in per_seed))


if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else "build/st05-natural-sampling")
