# ST-05 natural generation — Stage 3 sampling plan (2026-11-30)

**Status: PLAN + FIRST SAMPLING RUN (reservation decisions only). Not acceptance evidence.** It does not approve, accept or declare any ST-05 stage done. The A02/A03 owner gate is still unrecorded.

## What already exists (verified by reading the code at `checkpoint/grand-unified-20261123`)
- `worldgenprobe/stage0f/St05NaturalGeneration` is initialised from `MoreMinecrafts.java:34`. It scans a 5x5 universe per 256x256 ownership region, applies the approved spacing and ONE 75% roll per spacing survivor, persists per-region records under `<world>/data/moreminecrafts-st05/natural/r_<rx>_<rz>.txt`, then builds arenas through the journaled Stage 0-F path.
- Headless driving is possible: `-Dmm.st05.natural.focus="x,z;x,z"` acts as virtual players; `-Dmm.st05.natural=false` disables the driver (already used to keep it out of GameTest servers).
- The commit that added it (`1f5241be`) is marked "live validation pending". Only seed 7001 has screenshot evidence (`docs/st05/natural-gen-evidence`).

## What the handoff (`docs/design/ST05_WORLDGEN_STAGED_IMPLEMENTATION_HANDOFF_2026-10-30.md`, Stage 3) still asks for
Start with 30 seeds and extend when eligible-cavern counts are low. Log: denominator, fit-eligible caverns, roll wins, spacing conflicts, actual placements, all three variants (50/25/25), timing, memory, reload and restart consistency. One reproducible BLOCKER stops acceptance.

## Tooling added
- `tools/st05-natural-sampling/run_sampling.sh <seed>...` runs the normal dedicated server per seed with virtual players on a GRID x GRID block of regions, waits for the records to settle, stops the server and copies the records.
- `tools/st05-natural-sampling/aggregate.py` counts decision statuses and reservations from the copied records.

## Known limits of this tooling
- Covers only the **reservation decisions** (chambers, statuses, reservations). It does not yet measure construction results, the three variants, timing, memory or restart consistency: those need the construction journal and server log, which the script only copies.
- Loom's `runServer` does not forward stdin, so the runner stops the server with SIGTERM; the empty server must not pause (`pause-when-empty-seconds=-1`).

## Open gates still not recorded as passed
A02 (deterministic cavern identity across restarts and chunk order) and A03 (plan before chunk writes, atomic failure behaviour) are listed OPEN in the handoff. Later code implements the pipeline, but no document found records the owner passing the gates. Ask the owner before presenting sampling as acceptance evidence.

## First sampling run — 2026-11-30 (JDK 25, Minecraft 26.3, `GRID=3`, seeds 7001-7030)
Raw per-seed output lives in `build/st05-natural-sampling/` (git-ignored); only this summary is committed. Reproduce with `tools/st05-natural-sampling/run_sampling.sh 7001 ... 7030` then `aggregate.py`.

| Measure | Value |
|---|---|
| Seeds / region records | 30 / 750 (each region 256x256 blocks) |
| Chamber decisions (records) | 343 |
| NOT_QUALIFYING / REJECTED_STRUCTURE / BLOCKED_BY_UNRESOLVED | 254 / 49 / 33 |
| OUTSIDE_UNIVERSE / REJECTED_SPACING | 2 / 1 |
| Roll outcomes: PLACEMENT_RESERVED / ROLL_FAILED | 3 / 1 (4 rolls; 75% is the designed rate, but n=4 says nothing about it) |
| Seeds with a reservation | 7020, 7026, 7028 (one each) |
| Scan time per region scan (779 scans, incl. 29 retries) | mean 4.6 s, median 3.0 s, p95 10.8 s, max 35.3 s |
| Server errors/exceptions in logs | 0; no orphan server after the run |

Construction: only seed 7026 was built (`state_at_entry=RESERVED final_state=VERIFIED verify_failures=[] plan_mismatches=0`, 3.3 s). Seeds 7020 and 7028 reserved an arena but no construction line appears; the likely reason (not checked) is that the driver builds only when a virtual player is within 192 blocks and the sampling focus points were not that close.

### What this does and does not show
- Shows: the natural driver starts in a normal server, scans, persists records, builds one arena to VERIFIED, and shuts down cleanly across 30 worlds with no errors.
- Does not show: placement frequency (3 reservations in ~49 km2 of sampled area is too few to estimate), the 50/25/25 variant split (one built arena), restart/reload consistency, spacing behaviour (one REJECTED_SPACING), memory, or any live-client check.
- 33 BLOCKED_BY_UNRESOLVED decisions are scan-edge effects of the 5x5 universe; the driver retries those with a larger universe, so they are not final outcomes.
- A first interrupted batch (container restart) was resumed from seed 7013; seed 7013 was rerun from scratch.

## Parallel CI batch — seeds 7031-7060 (run 46380467325, 2026-11-30)
- Workflow `.github/workflows/st05-natural-sampling.yml`: one job per seed (max 10 in parallel), plus plan and aggregate jobs. Triggered by pushes to this branch (`tools/st05-natural-sampling/batch.env` or the workflow file).
- The first two attempts failed: the workflow was not on the default branch (manual dispatch 404), and the plan job did not check out the repository. Both fixed; the successful run is the reference.
- Wall time: 14 min for 30 seeds; per-seed job median 232 s (min 169, max 287).
- Results: 750 regions; 8 PLACEMENT_RESERVED, 3 ROLL_FAILED (11 rolls = 73%); BLOCKED_BY_UNRESOLVED 25; no job failures.
- Combined with the local run (7001-7030): 15 rolls, 11 reserved (73%). Still too few to claim the designed 75% rate.
- Artifacts total about 235 KB.

## Parallel CI batches A and B — seeds 7161-7460 (runs 46428467748 and 46428505987, 2026-11-30)
- `max-parallel` was raised to 256, so concurrency was limited only by the account: 20 sample jobs ran at the same time. A matrix is limited to 256 jobs per run, so 300 seeds were split into 150 + 150 and pushed as two runs.
- Wall time: 60 min for 300 seeds (13:27 -> 14:26 UTC). All 300 sample jobs succeeded.
- Batch A (7161-7310): 3,750 regions; 40 PLACEMENT_RESERVED, 15 ROLL_FAILED, 142 BLOCKED_BY_UNRESOLVED, 1 REJECTED_SPACING.
- Batch B (7311-7460): 3,750 regions; 34 PLACEMENT_RESERVED, 11 ROLL_FAILED, 1 ROLL_WON_PREFLIGHT_FAILED, 135 BLOCKED_BY_UNRESOLVED, 8 REJECTED_SPACING.
- These 300 seeds: 74 reserved / 26 roll failures = 74.0% of rolls; 0.99% of regions reserved.

### Cumulative, 460 seeds (7001-7460), 11,500 regions
- 101 PLACEMENT_RESERVED, 36 ROLL_FAILED, 1 ROLL_WON_PREFLIGHT_FAILED: 73.7% of rolls reserved (102 of 138 rolls won, 73.9%), against the designed 75%.
- Reserved regions: 0.88% (101 / 11,500). The 95% relative precision of that rate is about +-20% (Poisson, 101 events).
- ROLL_WON_PREFLIGHT_FAILED: one roll was won and the post-roll final-terrain preflight failed. By the approved rules the roll is not repeated; recorded as a single observed case, not a trend.
- Still not measured: construction results across seeds (only one arena was built, in the local run), the 50/25/25 variant split, restart/reload consistency, memory, live-client behaviour. A02/A03 owner gates remain unrecorded.

## Construction results recovered from existing artifacts (partial, 2026-11-30)
The scan phase of every seed already builds an arena when a virtual player stands within 192 blocks of a reservation, so the uploaded `st05.log` files hold construction outcomes. 316 of about 430 artifacts could be downloaded; the rest failed with `HTTP 503: Egress is over the account limit` (GitHub artifact download bandwidth). The figures below are therefore a partial sample (seeds 7031-7460 subset), not the full batches.
- Reservations in the sample: 80. Variants computed from the ids (`ArenaDesign.variantOf`, cross-checked against the Java code on five ids): INTACT 36 (45%), RUINED_PARTIAL_DOME 21 (26%), RUINED_NATURAL_CEILING 23 (29%), against the designed 50/25/25.
- Constructions logged: 40 (the other reservations were outside the 192-block trigger). Final states: VERIFIED 34 (85%), QUARANTINED 4 (10%), CONSTRUCTION_FAILED 2 (5%). Plan mismatches 0. Construction time: median 3.6 s, max 14.4 s.
- QUARANTINED reasons (all from `Verify`): `CORRIDOR_CLEARANCE_OR_FLOOR_BAD` (x4 to x14 per arena, 4 arenas), plus `ROUTE_NOT_WALKABLE_WITHIN_CAP` and `ARENA_TO_CAVE_NOT_CONNECTED` in two of them. Two arenas ended CONSTRUCTION_FAILED with no verify output (seeds not yet traced).
- Reading: the failures are the fail-closed behaviour the approved rules ask for (corridor clearance and a traversable path of at most 32 blocks), not crashes. But about 15% of reserved arenas do not end up built, which lowers the effective placement frequency below the reservation rate, and the cause (terrain, corridor routing or verification strictness) is not diagnosed. This needs the implementer or owner; it is an observation, not a verdict on acceptance.
- The restart check (phase C) was only run for one seed locally (seed 7026): no construction after restart, region and construction hashes unchanged.

## Tooling changes (BUILD=1)
- `run_sampling.sh` with `BUILD=1` adds a phase B (restart with virtual players at the reservations that were not built in phase A) and phase C (restart again; the arena state must not change). It also records the server's peak memory and each phase's duration. `aggregate_build.py` summarises construction, restart, variants, memory and time; the CI aggregate job prints it.
- Download the single `st05-sampling-aggregate` artifact instead of hundreds of per-seed artifacts: per-seed downloads hit the egress limit above.

## CI batch with construction and restart phases (BUILD=1) — seeds 7461-7660 (run 46473072614, 2026-11-30)
- 200 sample jobs, all succeeded; wall time 45 min at the account's 20-job concurrency. 5,000 regions, 50 reservations (1.0%), 14 ROLL_FAILED (78% of 64 rolls).
- Cumulative rolls (seeds 7001-7660): 151 reserved, 50 failed, 1 won-but-preflight-failed: 75.1% of 201 rolls (designed 75%). Reserved regions: 151 / 16,500 = 0.92%, 95% precision about +-16%.
- All 50 reservations were built (23 during the scan phase, 27 in phase B). VERIFIED 42 (84%), QUARANTINED 6 (12%), CONSTRUCTION_FAILED 2 (4%); plan mismatches 0; construction time median 4.6 s, max 17.0 s. Together with the earlier partial sample (34/4/2 of 40) the share of reserved arenas that end up verified is about 84% (76 of 90). The failures are not diagnosed (see the section above).
- Variants of the 50 reservations: INTACT 54%, RUINED_PARTIAL_DOME 16%, RUINED_NATURAL_CEILING 30%. Pooled with the earlier 80 reservations (130): 48% / 22% / 29% against the designed 50/25/25 (chi-square 1.4, 2 degrees of freedom, no evidence of a deviation).
- Server memory (peak resident set): scan phase median 3.0 GB, max 4.5 GB; phase B median 2.7 GB, max 3.7 GB (26 measured). Phase B median 46 s, phase C fixed 90 s.
- Restart check, as first implemented (45 seeds with a reservation): 0 constructions after restart in 45/45 and an unchanged construction directory hash in 45/45. The hash of the whole `regions/` directory differed in 23 of 45. In the two seeds examined (7476, 7477) the restarted server had scanned additional regions near its virtual players (`regions_loaded` 25 -> 28), no errors in the logs. That explains the hash difference there; it is not shown for the other 21.
- The check was then changed to report `existing_records_changed`, `reservations_lost_after_restart` and `reservations_added_after_restart` separately. Local re-test, seed 7026: 0 / 0 / 0, no new records, construction hash equal. It has not been rerun in CI, so the 23 differing seeds are still not individually explained.

## Why about 15% of reserved arenas are not built — local diagnosis (2026-12-01)
Six failing arenas (seeds 7031, 7373, 7166, 7252, 7266, 7407) were reproduced locally; every one failed identically again, so the outcome is deterministic per seed. A temporary diagnostic print (commit `7ce88ecd`, reverted afterwards) listed the blocks involved for four of them.

| Outcome | Cause seen | Evidence |
|---|---|---|
| CONSTRUCTION_FAILED_NO_FIT (seeds 7031, 7373) | All 8 vertical candidates reject the site with `PROTECTED_BLOCK_IN_BODY`. In seed 7031 the arena body (radius 34) contains a spawner and chest (at 385,-18,434 and 386,-18,435, probably a natural dungeon) and sculk catalysts and sensors (deep dark, y -42..-44). Block entities and unbreakable blocks are classified PROTECTED and never removed. | `St05Stage0FLive.classify`, `ConstructionPlanner.evaluate`, DIAG output for 7031. The seed 7373 cause was not printed (same reason code). |
| QUARANTINED, only `CORRIDOR_CLEARANCE_OR_FLOOR_BAD` (7266 x4, 7407 x8) | The five-wide corridor strip has floor cells that are AIR instead of ROCK (no ceiling or clearance problems). The first bad cell lies 38-44 blocks from the centre, i.e. just outside the arena body (body radius 34 + repair 4), in the sloped part of the route. The route itself passed the walkability check. | DIAG `{floor:AIR=4}` and `{floor:AIR=8}`; route listings in the construction meta of 7266. |
| QUARANTINED with a broken route (7166 x11, 7252 x14) | Same air floor cells, but also `ROUTE_NOT_WALKABLE_WITHIN_CAP dist=-1` and `ARENA_TO_CAVE_NOT_CONNECTED`: the walk along the corridor is really interrupted. | Verify output; DIAG for 7166 `{floor:AIR=11}`. |
- The seven `vault(be)` blocks reported as protected inside the radius in 7266, 7407 and 7166 are the arena's own vaults (snapshot taken after construction); not a cause.

### What this suggests (not proven)
1. The reservation step excludes structure pieces (`STRUCTURE_STARTS` boxes) but not dungeons or sculk patches, which are features rather than structures. A reservation can therefore be won on a site that the later planner must reject. The rules forbid rerolling, so that arena is lost (about 4%, 4 of 90).
2. The floor check in `Verify` demands solid rock under all five lateral cells of every corridor cell. The approved rule asks for 5x5 clearance and a traversable path. Two of the four quarantines are only side floor cells over natural voids, with a walkable centre line, so the check may be stricter than the approved rule; the other two are real gaps. Whether to relax, to fill the floor in the builder, or to keep the check is an owner or implementer decision; nothing was changed.
3. Not examined: why the builder leaves those cells as AIR (the strip width tapers with the route index through `Corridors.widthAt`), and the breakdown of the other six quarantines of the 200-seed batch (only the aggregate was downloaded).

## Correction and fix: corridors that overlap themselves (2026-12-01)
**Correction of the section above.** Points 2 and 3 there (floor cells over natural voids, a verification stricter than the approved rule) were wrong. Replaying the saved route lists of the four quarantined arenas shows the missing floor cells are exactly the cells a later corridor cell deletes: later cells carve their air box in the `CARVE` phase, which wins over the `SOLID` floor written for earlier cells. The replay reproduces the measured counts for all four arenas: 7266 -> 4 cells (cell 9), 7407 -> 8 (cells 3, 4), 7166 -> 11 (cells 12-14), 7252 -> 14 (cells 11-13). In 7266 the route goes west on z=191, then turns twice and comes back east on z=192 two levels lower, so the air box of the lower lane contains the floor tiles of the upper lane. Filling those tiles is impossible because they are also the lower lane's headroom (the 5x5 clearance would be lost). The existing corner rule only keeps the neighbouring cells level; it does not stop a U-turn.

**Fix** (`Corridors.route`): a candidate cell is rejected when its cross-section conflicts with any earlier cell of the same path (`overlapsOwnRoute` / `crossSectionsConflict`: a shared column and one floor inside the other's air box). Geometry only; no gameplay parameter changed. Unit test `CorridorSelfOverlapTest` (5 cases).

**Verification (local, seeds with the same settings as the batches)**
- The four previously quarantined arenas (7266, 7407, 7166, 7252) are now VERIFIED with no verify failures; their routes changed (for example 7266 west route 17 -> 15 cells, 7252 north route 14 -> 15 cells).
- Two arenas that were already VERIFIED (7045, 7060): construction meta and plan file are byte-identical before and after, so routes that did not self-overlap are unchanged.
- Not yet checked: a larger batch in CI (the 200-seed batch had 6 quarantined, 2 NO_FIT; the expectation is that the quarantines disappear), and whether the work budget (`ROUTE_WORK`) is ever exhausted more often because of the extra rejections.

**Still open: CONSTRUCTION_FAILED_NO_FIT (about 4% of reserved arenas).** The reservation step excludes structure pieces but not natural dungeons or sculk patches; the planner then rejects the site because of protected blocks and the roll is not repeated. That needs an owner decision (exclude those sites before the roll, or accept the loss).

## Result of the corridor fix in CI — seeds 7461-7660 rerun (run 46569359539, 2026-12-01)
Same seeds and settings as run 46473072614, with the self-overlap fix (`78d25fa4`). 200 jobs succeeded; 45 min wall time.

| | before the fix | after the fix |
|---|---|---|
| arenas built | 50 | 50 (49 in the aggregate plus seed 7643, see below) |
| VERIFIED | 42 | 48 (47 in the aggregate plus 7643) |
| QUARANTINED | 6 | 0 |
| CONSTRUCTION_FAILED (protected blocks, NO_FIT) | 2 | 2 |
| verify failures | 6 arenas | 0 |

- Reservations and variants are unchanged (the fix is after the reservation step): 49 reservations in the aggregate, the same ones as before minus seed 7643.
- Share of built arenas that verify: 96% (48 of 50), against 84% before. The two CONSTRUCTION_FAILED arenas are the open protected-block case described above.
- Restart check (44 seeds with a reservation in the aggregate): 0 constructions after restart, construction state hash equal, 0 existing records changed, 0 reservations lost in 44/44. The restarted server added 56 records and 2 reservations in regions it had not scanned before, which is expected because it scans around its virtual players. This explains the earlier whole-directory hash differences.
- Server memory: scan phase median 3.0 GB, max 4.2 GB.
- Seed 7643: its CI job ended after 40 s with no records and still showed success (server start failure, cause not recorded because the log was not uploaded). Rerun locally it produced 25 records and one reservation, built and VERIFIED in phase B (restart check clean). The runner now retries once when no records are produced and fails the job otherwise (`99dc69f2`).

## Status after this work
- Done: reservation sampling over 860 seeds worth of regions in total (seeds 7001-7660 plus reruns), construction and restart measured in CI, corridor self-overlap fixed and verified.
- Open: CONSTRUCTION_FAILED_NO_FIT (about 4% of reserved arenas; dungeons and sculk are not excluded before the roll): owner decision. A02/A03 owner gates still unrecorded. No live-client check has been done.

## No-fit measurement (2026-12-01)
Seeds 7031 and 7373 (CONSTRUCTION_FAILED_NO_FIT) were re-run with a temporary diagnostic (commits d3503bd9 and a1cd8a7e, reverted). In both, the planner rejected all eight height candidates because of a few protected blocks at the edge of the arena body (7031: two chests and a spawner at 32-33 blocks from the centre; 7373: one `potent_sulfur` block-entity block at 33.97 blocks, y=-12). Re-planning with the centre shifted by 3-6 blocks passed in 10 of 24 positions (7031) and 14 of 24 (7373). Planner only, two seeds; details and limits in `ST05_NO_FIT_DECISION_BRIEF_2026-12-01.md`.

## Fallback placements applied (2026-12-02)
Owner interpretation 1 of the eight-candidate cap (see the decision brief, section 9). Validation run 46779137796 (seeds 7461-7660): 50 arenas, 49 VERIFIED, 1 CONSTRUCTION_FAILED, 0 quarantined (before the fallback: 42 VERIFIED, 6 quarantined, 2 failed). Restart check 45/45. The change is limited by construction to seeds whose eight normal placements all fail; seed 7045 (already verified) has a byte-identical plan. Per-arena plan hashes were not compared across the 200 seeds.
