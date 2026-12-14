# ST-05 worldgen measurement decisions (2026-12-13)

**Status: DESIGN DECISION RECORD ONLY — WORLDGEN IMPLEMENTATION REMAINS ON HOLD (WG-Q45). Chosen placement rule: profile E with a 1,000-voxel water limit (decision 7).**

This document records owner decisions given in chat on 2026-12-09 to 2026-12-13 about how the ST-05 arena may be placed in
natural caves, together with the measurements those decisions rest on. No separate owner-approval document exists; the
chat is the only source, and the wording below follows it. **Nothing here authorizes implementation, merge of any worldgen
code, or in-game structure placement.** WG-Q45 ("owner explicitly forbids starting implementation yet") is not lifted by
this record. Existing authority documents are not altered.

## 1. Owner decisions recorded

| # | Decision (owner wording → meaning) | Scope |
|---|---|---|
| 1 | "A안 승인" → keep the WG-Q09 qualification thresholds unchanged (width >= 32, height >= 18, path >= 64) and widen the **sampling region** instead of relaxing the rule. | Measurement setup |
| 2 | "D는 승인해도 될듯" → the candidate fit check may drop the "open air around the centre" requirement (>= 64 open voxels in a 9x9x8 box around the candidate centre). The arena may be embedded in rock (consistent with WG-Q02 and WG-Q03). Profile **D** in the probe. | **Candidate rule for owner review; design only** |
| 3 | "덮어서 허용" → water inside the arena footprint is covered by the arena blocks rather than rejecting the candidate. Refined by decision 6 (1,000-voxel limit). | Water **inside the footprint** only. Water outside the footprint that could flow into entrances is **not decided** (see section 4). |
| 4 | "확인" (on the exposure result) → outer-wall exposure to cave air of about 20 % on average (range 1 % to 49 %) is acknowledged as acceptable. | Measured sample only |
| 5 | "검토 승인" → review replacing the "whole cavern touches the observation frontier" block with a candidate-neighbourhood rule. | **Review/measurement only**, not a rule change |
| 6 | "권장안으로 해서 해줘" (2026-12-14), answering the proposal below → water inside the footprint is covered **up to 1,000 voxels (about 1.2 % of the 83,375-voxel footprint)**; a candidate with more water in its footprint is rejected. Measured effect on profile E: 34 placements (1.13 per world) instead of 38 (1.27). | Water inside the footprint only; the limit value is the assistant's recommendation accepted by the owner, not an owner-chosen number. |
| 7 | "E+물 1000칸 한도로 확정할게 그 빈도가 가장 좋아" (2026-12-14) → **profile E with the 1,000-voxel water limit is the chosen design rule for ST-05 placement**: Q09 thresholds unchanged (A); candidate fit without the open-air clearance requirement (D); a candidate is unresolved only when its own minimum-separation neighbourhood is not fully observed; water inside the footprint is covered up to 1,000 voxels. Owner reason: the resulting frequency (34 placements over 30 worlds, 1.13 per world, about one per 5,700 chunks) is the best of the measured options. | **Design rule only.** It does **not** lift WG-Q45, does not authorize implementation, and does not solve the stable chunk-local cavern identity (WG-Q11), so the measured frequency is an upper bound. |

Not decided and not implied: Q09 relaxation (profiles B and C were measured only; Q09 stays at the WG-Q09 values), the OBS_MARGIN
value, any change to the 32-block cave-connection cap, the 75 % roll, the eight-candidate cap, the >= 256 block minimum
separation, or the terrain-repair limits (WG-Q07, WG-Q29).

## 2. Measurements behind the decisions

All runs are GitHub Actions `st05-a02-a03-probe` runs on branch `claude/probe-budget-fix`; they are measurements, not
acceptance results. Seeds are 7001-7030 for the 30-seed rows. Region radius 2 means a 5x5 ownership-region sampling area.

| Run | Profile | Seeds / radius | Result |
|---|---|---|---|
| `47943541429` | A, B, C | 3 / 1 | A: 2 eligible, 0 placements. B: 6 eligible, 1 placement. C: 4 eligible, 1 placement. Smoke only. |
| `48261378543` | A | 30 / 2 | 70 eligible, 35 fit, 12 placements (0.4 per seed), final placement rate 17 % of eligible (95 % interval about 10 % to 28 %). |
| `48478508723` | D | 30 / 2 | 70 eligible, 69 fit, 24 placements (0.8 per seed). Only 1 fit failure (fluid in the 9x9x8 box). |
| `48851006743` | D + full-footprint metrics | 30 / 2 | Of the 24 placements, **6 have water somewhere in the full 68-block x 23-block footprint** (87 to 4,609 voxels). Excluding them gives 18 placements (0.6 per seed). |
| `49124270640` | E | 30 / 2 | 70 eligible, 70 fit, 38 placements (1.27 per world), 11 roll losses, minimum observed separation 288.5 blocks (>= 256 holds), gates G1-G7 pass. 12 of the 38 have water in the footprint (87 to 8,224 voxels); 26 have none. Water-limit effect: <= 500 voxels 31 placements, <= 1,000 voxels 34 (**recommended limit**), <= 2,000 voxels 36. The four above 1,000 voxels hold 1,612 / 1,843 / 4,609 / 8,224 voxels (1.9 % to 9.9 % of the footprint). |

Footprint metrics (run `48851006743`, planned placements, n = 24; "safe" = no fluid in the whole footprint, n = 18):

- Rock replaced: mean 75 % of the footprint (range 16 % to 99 %).
- Other caves consumed: mean about 390 voxels.
- Outer shell (one block outside the wall) open to cave air: mean 20 % (range 1 % to 49 %).
- Straight-line gap to the same cave: 0 for 23 of 24 (the footprint overlaps the cave), so this metric does **not** validate the WG-Q08 traversable 32-block path cap.

Frontier analysis (decisions of run `48851006743`, profile D): 39 of 69 fit candidates were blocked as unresolved, 31 of them as
"cavern touches the observation frontier". Every one of those 31 candidate centres is at least 115 blocks inside the
observed window, so the arena footprint (radius 34) was fully observed; 20 of them are at least 256 blocks inside. The
current rule blocks by whole-cavern extent, which grows with cave size.

## 3. Profiles used (measurement only)

- **A**: current thresholds, open-air clearance >= 64 voxels, component-frontier blocks, any fluid in the 9x9x8 box fails.
- **B**: width 24, height 14, path 48. **C**: B with Y window -56 to 16 (outside the WG-Q03 centre range -40 to -10; not recommended).
- **D**: A without the open-air clearance requirement.
- **E**: D, plus (a) a candidate is unresolved only when its own minimum-separation neighbourhood is not fully observed,
  and (b) water in the 9x9x8 box does not fail the fit. Results are the run `49124270640` row in section 2. Remaining blocks (20) are sample-window edge effects (18 unobserved spacing neighbourhood, 2 propagated).

## 4. Open items and caveats

1. **Ownership denominator (checked, no defect found).** Radius 1 gave 2,358 owned components over **3** seeds (about 786 per seed);
   radius 2 gave 64,147 over 30 seeds (about 2,138 per seed). The ratio of about 2.7 matches the sampling-area ratio of about 2.8, so the
   earlier suspicion that ownership did not scale with the radius was a misreading of totals versus per-seed values.
2. **Arena centre Y.** The footprint metrics assume the candidate Y is the middle of the 23-block height. WG-Q03 says "center/reference Y"; the
   exact meaning must be confirmed.
3. **Water outside the footprint.** Covering water inside the footprint does not address water next to entrances flooding in. Not measured. The
   single 4,609-voxel case should be reviewed separately.
4. **Cave identity under a candidate-neighbourhood frontier rule.** The canonical cavern identity depends on the whole component (anchor of the first
   voxel in scan order). A rule based on the candidate neighbourhood measures the upside only; a stable, chunk-local identity is still required by WG-Q11 and is **not** solved here.
5. **WG-Q08 path cap and WG-Q37 terrain-modification score** are not validated by these measurements.
6. **Live validation.** No in-game placement, restart, or reload of a real arena has been run. The A03 consistency checks still use synthetic fixtures.

## 5. Next steps (all subject to owner approval)

1. Owner to decide whether WG-Q45 is lifted for a staged implementation of the chosen rule (decision 7).
2. Confirm the arena Y reference (WG-Q03 "center/reference Y").
3. Decide how a stable chunk-local cavern identity is defined (WG-Q11); the profile E number is an upper bound until then.
3. Decide whether to lift WG-Q45 for a staged implementation, starting with cavern identity and the placement-candidate pipeline.
