#!/usr/bin/env python3
"""Aggregates ST-05 A02/A03 isolated probe results across seeds and evaluates gates G1-G7."""

import json
import math
import pathlib
import sys

WILSON_Z_95 = 1.959963984540054


def wilson95(k: int, n: int) -> dict:
    if n <= 0:
        return {
            "k": k,
            "n": n,
            "point_estimate": None,
            "standard_error": None,
            "wilson_95_low": None,
            "wilson_95_high": None,
            "half_width": None,
        }
    p = k / n
    z2 = WILSON_Z_95 * WILSON_Z_95
    denom = 1.0 + z2 / n
    center = (p + z2 / (2.0 * n)) / denom
    radius = (WILSON_Z_95 * math.sqrt((p * (1.0 - p) + z2 / (4.0 * n)) / n)) / denom
    low = max(0.0, center - radius)
    high = min(1.0, center + radius)
    se = math.sqrt(p * (1.0 - p) / n)
    return {
        "k": k,
        "n": n,
        "point_estimate": round(p, 6),
        "standard_error": round(se, 6),
        "wilson_95_low": round(low, 6),
        "wilson_95_high": round(high, 6),
        "half_width": round((high - low) / 2.0, 6),
    }


def _mean(xs):
    return round(sum(xs) / len(xs), 3) if xs else None


def summarize_footprints(fps):
    """Measurement-only summary of arena footprint metrics for fit-passing candidates.

    `safe_footprint_*` = no fluid anywhere in the full 68x23 footprint (WG-Q44 blocker), Y range inside the observed
    window, and XZ reach inside the observed window. Straight-line gap is only a proxy for the WG-Q08 path cap.
    """
    def pick(rows):
        n = len(rows)
        fluid = [r for r in rows if r["fluid_voxels"] > 0]
        outside = [r for r in rows if not (r["y_inside_window"] and r["xz_inside_window_with_reach"])]
        safe = [r for r in rows if r["fluid_voxels"] == 0 and r["y_inside_window"] and r["xz_inside_window_with_reach"]]
        reach = [r for r in safe if r["cave_within_reach_32"]]
        solid_frac = [r["solid_voxels_replaced"] / r["footprint_voxels_in_window"] for r in safe if r["footprint_voxels_in_window"]]
        shell_frac = [r["shell_open_voxels"] / r["shell_voxels"] for r in safe if r["shell_voxels"]]
        return {
            "n": n,
            "with_fluid_in_full_footprint": len(fluid),
            "outside_observed_window": len(outside),
            "safe_footprint": len(safe),
            "safe_and_cave_within_32": len(reach),
            "mean_rock_replaced_fraction_of_footprint": _mean(solid_frac),
            "mean_outer_shell_open_fraction": _mean(shell_frac),
            "mean_other_cave_voxels_consumed": _mean([r["other_cave_voxels_consumed"] for r in safe]),
        }
    out = {"candidates": len(fps)}
    if fps:
        out["all_fit_passing"] = pick(fps)
        out["planned_placements"] = pick([r for r in fps if r["status"] == "PLANNED_PLACEMENT"])
    return out


def main() -> int:
    results_root = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else pathlib.Path("build/st05-a02-a03-probe/results")
    mode_files = ("a02-order.json", "a03-prepare.json", "a03-restart.json", "a03-reload.json")
    all_dirs = sorted([p for p in results_root.iterdir() if p.is_dir()], key=lambda p: p.name)
    # A seed whose job failed part-way must not crash the whole aggregate: report it and aggregate the rest.
    incomplete_seeds = [p.name for p in all_dirs if not all((p / f).is_file() for f in mode_files)]
    seed_dirs = [p for p in all_dirs if all((p / f).is_file() for f in mode_files)]
    if not seed_dirs:
        print(f"ERROR: No per-seed probe results found under {results_root}", file=sys.stderr)
        return 1

    totals = {
        "seeds": len(seed_dirs),
        "eligible_caverns": 0,
        "fit_eligible_caverns": 0,
        "fit_failed_caverns": 0,
        "candidates_evaluated": 0,
        "spacing_conflict_pairs": 0,
        "spacing_excluded": 0,
        "blocked_by_unresolved": 0,
        "budget_exhausted": 0,
        "rolls_drawn": 0,
        "winning_rolls": 0,
        "final_planned_placements": 0,
        "duplicate_ids": 0,
        "elapsed_time_aborts": 0,
    }
    gates = {
        "G1_formal_30_seed_sample": len(seed_dirs) >= 30,
        "G2_order_independence": True,
        "G3_restart_consistency": True,
        "G4_reload_consistency": True,
        "G5_deduplication_and_min_spacing": True,
        "G6_zero_elapsed_time_aborts": True,
        "G7_accounting_invariants": True,
    }
    failures = [f"seed={name}: incomplete evidence (missing one of {', '.join(mode_files)})" for name in incomplete_seeds]
    telemetry = {"seeds_with_telemetry": 0, "component_size_histogram": {}, "decision_reason_counts": {}}
    footprints = []
    telemetry_sums = ("owned_components", "frontier_touching_components", "large_frontier_components_ge_250k",
                      "y_window_clipped_components", "component_budget_exhausted")
    max_component_voxels = 0
    per_seed = []
    min_observed_sep = None

    for sdir in seed_dirs:
        seed_name = sdir.name
        a02_doc = json.loads((sdir / "a02-order.json").read_text(encoding="utf-8"))
        prep_doc = json.loads((sdir / "a03-prepare.json").read_text(encoding="utf-8"))
        rest_doc = json.loads((sdir / "a03-restart.json").read_text(encoding="utf-8"))
        reld_doc = json.loads((sdir / "a03-reload.json").read_text(encoding="utf-8"))

        a02 = a02_doc["a02"]
        for key in (
            "eligible_caverns",
            "fit_eligible_caverns",
            "fit_failed_caverns",
            "candidates_evaluated",
            "spacing_conflict_pairs",
            "spacing_excluded",
            "blocked_by_unresolved",
            "budget_exhausted",
            "rolls_drawn",
            "winning_rolls",
            "final_planned_placements",
            "duplicate_ids",
        ):
            totals[key] += int(a02[key])

        for mode_name, doc in (("a02-order", a02_doc), ("a03-prepare", prep_doc), ("a03-restart", rest_doc), ("a03-reload", reld_doc)):
            aborts = int(doc.get("elapsed_time_aborts", 1))
            totals["elapsed_time_aborts"] += aborts
            if aborts != 0:
                gates["G6_zero_elapsed_time_aborts"] = False
                failures.append(f"seed={seed_name} mode={mode_name}: elapsed_time_aborts={aborts}")

        tel = a02.get("telemetry")
        if isinstance(tel, dict):
            telemetry["seeds_with_telemetry"] += 1
            for k in telemetry_sums:
                telemetry[k] = telemetry.get(k, 0) + int(tel.get(k, 0))
            max_component_voxels = max(max_component_voxels, int(tel.get("max_component_voxels", 0)))
            for bucket, n in (tel.get("component_size_histogram") or {}).items():
                telemetry["component_size_histogram"][bucket] = telemetry["component_size_histogram"].get(bucket, 0) + int(n)
            for reason, n in (tel.get("decision_reason_counts") or {}).items():
                telemetry["decision_reason_counts"][reason] = telemetry["decision_reason_counts"].get(reason, 0) + int(n)
            for fp in (tel.get("footprints") or []):
                if isinstance(fp, dict):
                    footprints.append(dict(fp, seed=seed_name))

        if not a02_doc.get("order_independence_pass", False):
            gates["G2_order_independence"] = False
            failures.append(f"seed={seed_name}: order_independence_pass is false")

        if (
            rest_doc.get("a02_restart_mask_sha256") != a02["mask_sha256"]
            or rest_doc.get("a02_restart_decision_sha256") != a02["decision_sha256"]
            or not rest_doc.get("conflict_external_edit_preserved", False)
            or not prep_doc.get("unmaterializable_rejected_before_write", False)
            or prep_doc.get("unmaterializable_writes", 1) != 0
        ):
            gates["G3_restart_consistency"] = False
            failures.append(f"seed={seed_name}: restart consistency check failed")

        if (
            reld_doc.get("a02_reload_mask_sha256") != a02["mask_sha256"]
            or reld_doc.get("a02_reload_decision_sha256") != a02["decision_sha256"]
            or reld_doc.get("total_reload_writes", 1) != 0
            or not reld_doc.get("lava_observable", False)
            or not reld_doc.get("water_observable", False)
        ):
            gates["G4_reload_consistency"] = False
            failures.append(f"seed={seed_name}: reload consistency check failed")

        sep = a02.get("min_observed_separation_xz")
        if sep is not None:
            min_observed_sep = sep if min_observed_sep is None else min(min_observed_sep, sep)
            if sep < 256.0:
                gates["G5_deduplication_and_min_spacing"] = False
                failures.append(f"seed={seed_name}: min_observed_separation_xz={sep} < 256")
        if int(a02["duplicate_ids"]) != 0 or int(a02["min_separation_blocks"]) < 256:
            gates["G5_deduplication_and_min_spacing"] = False
            failures.append(f"seed={seed_name}: duplicate_ids={a02['duplicate_ids']} min_sep={a02['min_separation_blocks']}")

        # Check G7 accounting conservation
        if a02["winning_rolls"] > a02["rolls_drawn"] or a02["final_planned_placements"] > a02["winning_rolls"]:
            gates["G7_accounting_invariants"] = False
            failures.append(f"seed={seed_name}: roll/placement count invariant violated")

        per_seed.append(
            {
                "seed": seed_name,
                "eligible_caverns": a02["eligible_caverns"],
                "fit_eligible_caverns": a02["fit_eligible_caverns"],
                "spacing_excluded": a02["spacing_excluded"],
                "blocked_by_unresolved": a02["blocked_by_unresolved"],
                "budget_exhausted": a02["budget_exhausted"],
                "rolls_drawn": a02["rolls_drawn"],
                "winning_rolls": a02["winning_rolls"],
                "final_planned_placements": a02["final_planned_placements"],
                "duplicate_ids": a02["duplicate_ids"],
                "mask_sha256": a02["mask_sha256"],
                "decision_sha256": a02["decision_sha256"],
            }
        )

    uncertainty = {
        "realized_roll_rate": wilson95(totals["winning_rolls"], totals["rolls_drawn"]),
        "final_placement_rate_per_eligible": wilson95(totals["final_planned_placements"], totals["eligible_caverns"]),
        "fit_rate": wilson95(totals["fit_eligible_caverns"], totals["eligible_caverns"]),
    }

    technical_gates_pass = all(
        gates[k]
        for k in (
            "G2_order_independence",
            "G3_restart_consistency",
            "G4_reload_consistency",
            "G5_deduplication_and_min_spacing",
            "G6_zero_elapsed_time_aborts",
            "G7_accounting_invariants",
        )
    )
    telemetry["max_component_voxels"] = max_component_voxels
    telemetry["footprint_summary"] = summarize_footprints(footprints)
    telemetry["footprints"] = footprints
    # G2-G5 pass vacuously when nothing reaches a roll: never report that as PASS.
    exercised = totals["rolls_drawn"] > 0
    if not technical_gates_pass:
        verdict = "FAIL"
    elif not exercised:
        verdict = "INCONCLUSIVE_NO_PLACEMENT_EXERCISED"
    elif not gates["G1_formal_30_seed_sample"]:
        verdict = "SMOKE_PASS_INSUFFICIENT_SEEDS_FOR_FORMAL_APPROVAL"
    else:
        verdict = "PASS_PENDING_OWNER_REVIEW_WITH_A04_A08"

    summary = {
        "overall_verdict": verdict,
        "totals": totals,
        "min_observed_separation_xz": min_observed_sep,
        "sample_uncertainty": uncertainty,
        "gates": gates,
        "failures": failures,
        "per_seed": per_seed,
        "incomplete_seeds": incomplete_seeds,
        "placement_pipeline_exercised": exercised,
        "telemetry": telemetry,
        "pending_owner_bundle": ["A04", "A05", "A06", "A07", "A08"],
    }

    (results_root / "summary.json").write_text(json.dumps(summary, indent=2) + "\n", encoding="utf-8")

    md = [
        "# ST-05 A02/A03 Isolated Feasibility Probe Report",
        "",
        f"- **Overall verdict:** `{verdict}`",
        f"- **Seeds evaluated:** `{totals['seeds']}` (WG-Q40 formal minimum: 30)",
        f"- **Minimum observed XZ separation:** `{min_observed_sep}` (locked floor: `>= 256`)",
        f"- **Elapsed-time aborts:** `{totals['elapsed_time_aborts']}` (must be `0`)",
        f"- **Pending owner approval bundle:** `A04, A05, A06, A07, A08`",
        "",
        "## Gate Verdicts",
        "",
        "| Gate | Result |",
        "|---|---|",
    ]
    for k, v in gates.items():
        md.append(f"| `{k}` | `{'PASS' if v else 'FAIL'}` |")

    md.extend(
        [
            "",
            "## Aggregate Counts & Sample Uncertainty (Wilson 95% CI)",
            "",
            "| Metric | Value |",
            "|---|---:|",
            f"| Eligible caverns | {totals['eligible_caverns']} |",
            f"| Fit-eligible caverns | {totals['fit_eligible_caverns']} |",
            f"| Fit-failed caverns | {totals['fit_failed_caverns']} |",
            f"| Candidates evaluated (<=8/cavern) | {totals['candidates_evaluated']} |",
            f"| Spacing conflict pairs | {totals['spacing_conflict_pairs']} |",
            f"| Spacing exclusions | {totals['spacing_excluded']} |",
            f"| Blocked by unresolved | {totals['blocked_by_unresolved']} |",
            f"| Budget exhausted (deterministic op cap) | {totals['budget_exhausted']} |",
            f"| Rolls drawn (denominator) | {totals['rolls_drawn']} |",
            f"| Winning rolls | {totals['winning_rolls']} |",
            f"| Final planned placements | {totals['final_planned_placements']} |",
            f"| Duplicate IDs | {totals['duplicate_ids']} |",
            f"| Realized roll rate (95% Wilson CI) | `{uncertainty['realized_roll_rate']}` |",
            f"| Final placement / eligible (95% Wilson CI) | `{uncertainty['final_placement_rate_per_eligible']}` |",
            f"| Fit rate (95% Wilson CI) | `{uncertainty['fit_rate']}` |",
        ]
    )
    md.extend(["", "## Measurement telemetry (not a gate)", "",
               f"- Placement pipeline exercised (rolls drawn > 0): `{exercised}`"
               + ("" if exercised else " — G2-G5 above are vacuous for placement"),
               f"- Incomplete seeds: `{incomplete_seeds}`",
               f"- Seeds with telemetry: `{telemetry['seeds_with_telemetry']}`",
               f"- Max component voxels: `{max_component_voxels}`"])
    for k in telemetry_sums:
        md.append(f"- {k}: `{telemetry.get(k, 0)}`")
    md.extend(["", "| Component size bucket | Count |", "|---|---:|"])
    for bucket, n in telemetry["component_size_histogram"].items():
        md.append(f"| {bucket} | {n} |")
    fs = telemetry["footprint_summary"]
    md.extend(["", "### Arena footprint measurement (measurement only; no design rule applied)", ""])
    if not fs["candidates"]:
        md.append("- No footprint data (no candidate passed the fit check).")
    else:
        for k, v in fs.items():
            md.append(f"- {k}: `{v}`")
    md.extend(["", "| Decision status/reason | Count |", "|---|---:|"])
    for reason, n in sorted(telemetry["decision_reason_counts"].items()):
        md.append(f"| {reason} | {n} |")
    if failures:
        md.extend(["", "## Failures", ""])
        for f in failures:
            md.append(f"- {f}")

    (results_root / "report.md").write_text("\n".join(md) + "\n", encoding="utf-8")
    print(f"Wrote {results_root / 'summary.json'} and {results_root / 'report.md'} (verdict={verdict})")
    return 0 if technical_gates_pass else 1


if __name__ == "__main__":
    raise SystemExit(main())
