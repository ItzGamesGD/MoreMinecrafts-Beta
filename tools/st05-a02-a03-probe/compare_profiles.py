#!/usr/bin/env python3
"""Side-by-side comparison of the Q09 measurement profiles (A/B/C). Measurement only; never a gate."""

import json
import pathlib
import sys


def main() -> int:
    root = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else pathlib.Path("build/st05-a02-a03-probe/results")
    rows = []
    for pdir in sorted(p for p in root.iterdir() if p.is_dir()):
        summary = pdir / "summary.json"
        if not summary.is_file():
            continue
        s = json.loads(summary.read_text(encoding="utf-8"))
        t = s["totals"]
        tel = s.get("telemetry", {})
        seeds = max(int(t["seeds"]), 1)
        rows.append((pdir.name, s["overall_verdict"], t, tel, seeds, s.get("incomplete_seeds", [])))
    if not rows:
        print("ERROR: no profile summaries found", file=sys.stderr)
        return 1
    header = ["profile", "verdict", "seeds", "owned comps", "eligible (Q09)", "eligible/seed", "fit-eligible",
              "blocked", "rolls", "wins", "placements", "frontier-touching", "y-clipped", "incomplete"]
    out = ["# Q09 profile comparison (measurement only)", "",
           "| " + " | ".join(header) + " |", "|" + "---|" * len(header)]
    for name, verdict, t, tel, seeds, inc in rows:
        out.append("| " + " | ".join(str(x) for x in [
            name, verdict, t["seeds"], tel.get("owned_components", 0), t["eligible_caverns"],
            f"{t['eligible_caverns'] / seeds:.2f}", t["fit_eligible_caverns"], t["blocked_by_unresolved"],
            t["rolls_drawn"], t["winning_rolls"], t["final_planned_placements"],
            tel.get("frontier_touching_components", 0), tel.get("y_window_clipped_components", 0), len(inc)]) + " |")
    out += ["", "Profiles: A = current design values (32x32 floor, height >= 18, span >= 64, Y -48..0); "
            "B = 24x24, height >= 14, span >= 48; C = B with Y window -56..16.",
            "Choosing any profile as a rule is an owner decision."]
    text = "\n".join(out) + "\n"
    (root / "profile_comparison.md").write_text(text, encoding="utf-8")
    print(text)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
