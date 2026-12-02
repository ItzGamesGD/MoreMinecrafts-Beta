# ST-05 A02 — owner decision on the identity basis (2026-12-02)

**Status: owner decision recorded from the chat (1 = approve, 2 = recommendation). Conditional A02 pass for the terrain basis; not a claim of production readiness.**

## 1. Decision (owner: approved)
The natural cavern identity is defined on the **terrain stage, before decoration** (chunk status up to CARVERS). Decoration (features: dripstone, ores, fluid features) is not part of the identity basis.

## 2. Evidence supporting the basis (probe, 2026-12-02)
Per-status window digests, forward versus reverse chunk order, window origin away from spawn (`mm.st05.ox/oz`), seeds 7001 and 7002:
- EMPTY, STRUCTURE_STARTS, STRUCTURE_REFERENCES, BIOMES, TERRAIN: identical digests in both orders, both seeds.
- FEATURES: first difference in both seeds (dripstone, pointed dripstone, ores, fluid features).
- Earlier end-of-generation measurement (before the status split) gave the same picture: the differences are dripstone-family blocks (about 84% of differing voxels) plus a residual of deepslate/air/tuff/water.

## 3. What this decision does not cover
- Shuffled and parallel chunk orders were not yet run per status; only forward and reverse. Required before the conditional pass becomes a pass.
- Only two seeds. Required: more seeds on the terrain basis.
- The planning code (`planMask` / cavern segmentation) must be checked to use the terrain stage and not the decorated world. Not yet verified.
- Multi-chunk atomicity and power-loss cases of A03 are unchanged by this decision.

## 4. Recommendation (owner: approved) — decoration order dependence as a separate task
- Not a blocker for the cavern identity, because identity uses the terrain basis.
- It remains a real property of the final world: decoration can differ with generation order. Recorded as an open item, with these checks to do later:
  1. Restart consistency of decoration (the earlier reload check matched forward for seed 7001; seed 7002 reload differed in the structure digest only).
  2. Whether the difference comes from vanilla decoration or from this build's mod code.
  3. Whether any gameplay rule reads decorated blocks (e.g. the Vault or chest placement); if so, that rule must be re-checked.

## 5. Next steps
1. Run shuffled and parallel orders per status on seeds 7001 and 7002; then more seeds on the terrain stage.
2. Verify that the production planner uses the terrain-stage basis.
3. Keep A02 reported as "conditional pass, terrain basis" until steps 1 and 2 are done.
