# ST-05 natural generation — Stage 3 sampling plan (2026-11-30)

**Status: PLAN + UNVALIDATED TOOLING. Nothing here is evidence.** No sampling has been run. It does not approve, accept or declare any ST-05 stage done.

## What already exists (verified by reading the code at `checkpoint/grand-unified-20261123`)
- `worldgenprobe/stage0f/St05NaturalGeneration` is initialised from `MoreMinecrafts.java:34`. It scans a 5x5 universe per 256x256 ownership region, applies the approved spacing and ONE 75% roll per spacing survivor, persists per-region records under `<world>/data/moreminecrafts-st05/natural/r_<rx>_<rz>.txt`, then builds arenas through the journaled Stage 0-F path.
- Headless driving is possible: `-Dmm.st05.natural.focus="x,z;x,z"` acts as virtual players; `-Dmm.st05.natural=false` disables the driver (already used to keep it out of GameTest servers).
- The commit that added it (`1f5241be`) is marked "live validation pending". Only seed 7001 has screenshot evidence (`docs/st05/natural-gen-evidence`).

## What the handoff (`docs/design/ST05_WORLDGEN_STAGED_IMPLEMENTATION_HANDOFF_2026-10-30.md`, Stage 3) still asks for
Start with 30 seeds and extend when eligible-cavern counts are low. Log: denominator, fit-eligible caverns, roll wins, spacing conflicts, actual placements, all three variants (50/25/25), timing, memory, reload and restart consistency. One reproducible BLOCKER stops acceptance.

## Tooling added (unvalidated)
- `tools/st05-natural-sampling/run_sampling.sh <seed>...` runs the normal dedicated server per seed with virtual players on a GRID x GRID block of regions, waits for the records to settle, stops the server and copies the records.
- `tools/st05-natural-sampling/aggregate.py` counts decision statuses and reservations from the copied records.

## Known limits of this tooling
- Covers only the **reservation decisions** (chambers, statuses, reservations). It does not yet measure construction results, the three variants, timing, memory or restart consistency: those need the construction journal and server log, which the script only copies.
- `stop` is written to the server's stdin through a FIFO; whether Loom's `runServer` forwards stdin has not been checked.
- It could not be compiled or run in the authoring environment: Maven Central answered HTTP 429 for `commons-parent`/`guava-parent` POMs on two attempts, so even `compileJava` failed. First step on a machine or CI with working dependency access: run one seed with `GRID=1`.

## Open gates still not recorded as passed
A02 (deterministic cavern identity across restarts and chunk order) and A03 (plan before chunk writes, atomic failure behaviour) are listed OPEN in the handoff. Later code implements the pipeline, but no document found records the owner passing the gates. Ask the owner before presenting sampling as acceptance evidence.
