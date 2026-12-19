# Structure authority index (2026-10-26)

Status: **ROUTING INDEX ONLY.** This file approves no structure, dimension, mob, loot or generation setting. It points to where each structure decision is recorded and states that record's status. Statuses are copied from the source records. A route to a candidate or deferred record does not promote it.

Several structure records currently live only on the Wave 9 release branch (Draft PR #181) or on active design branches. Those records are pinned below to an exact commit and blob instead of being copied into this branch, so that no competing, older copy is created. The latest pyramid document in particular must be taken from PR #181, never from PR #147's older copy (blob `b9cd5b9d…`, 26 lines).

Pinned release-branch commit: `268ec65bb8827c3f627d076188c7924225b8afa0` (`release/wave9-rc-20261025`, PR #181 HEAD at 2026-10-26).

On the Wave 10 integration branch (PR #182) the three pinned records are also present as byte-identical copies of those blobs: [PYRAMID_DESIGN_PREP_2026-10-25.md](PYRAMID_DESIGN_PREP_2026-10-25.md) (`52cc8157`), [PILLAGER_HEADQUARTERS_DESIGN_2026-10-22.md](PILLAGER_HEADQUARTERS_DESIGN_2026-10-22.md) (`904d16c4`) and [STRUCTURE_CANDIDATE_AUTHORITY_2026-10-25.md](STRUCTURE_CANDIDATE_AUTHORITY_2026-10-25.md) (`dafe1d5d`). A later edit on either branch makes the blobs differ; the newest owner-approved version then wins, and the pins above stay as provenance.

## Structure portfolio and cross-cutting rules

| Record | Location | Blob | Status |
|---|---|---|---|
| Structure candidate register (ST-01…ST-10) | [`docs/STRUCTURE_CANDIDATE_AUTHORITY_2026-10-25.md` @ 268ec65](https://github.com/ItzGamesGD/MoreMinecrafts-Beta/blob/268ec65bb8827c3f627d076188c7924225b8afa0/docs/STRUCTURE_CANDIDATE_AUTHORITY_2026-10-25.md) (identical on PR #147 `55df673a`) | `dafe1d5dd31926779bb554ca9bfdc550eeec43b5` | Design inventory; not an implementation authorization. Most entries are concept only. |
| Phase 2 owner decisions for structures (F-2, F-6) | [PHASE2_AUTHORITY_RECONCILIATION_2026-10-26.md](preservation/PHASE2_AUTHORITY_RECONCILIATION_2026-10-26.md) | this branch | Current overlay. |
| Territory shelving | [TERRITORY_SHELVED_INDEPENDENT_CONTENT_2026-10-21.md](preservation/recovered/territory-chain/TERRITORY_SHELVED_INDEPENDENT_CONTENT_2026-10-21.md) | `663c55ef…` | Territory buildings and facilities are SHELVED. Village and settlement ideas are CANDIDATE tracks only. |

## Individual structures

| ID / name | Authority route | Status |
|---|---|---|
| **ST-01 Colossal Pyramid** — design | [`docs/PYRAMID_DESIGN_PREP_2026-10-25.md` @ 268ec65](https://github.com/ItzGamesGD/MoreMinecrafts-Beta/blob/268ec65bb8827c3f627d076188c7924225b8afa0/docs/PYRAMID_DESIGN_PREP_2026-10-25.md), blob `52cc81573ee34a65b9201fd86125bd4c2a6a0772` (266 lines; latest version) | Mixed. The document separates its OWNER APPROVED items (Tomb Guardian boss identity, boss attacks, Earth Mace shaped recipe, kill-drop) from PROPOSAL and OPEN items. **F-2 overlay:** read every "Tomb Guardian Core" as **Ancient Heart**. Implementation is not authorized. |
| ST-01 Colossal Pyramid — mob roster | `docs/PYRAMID_MOB_ROSTER_DESIGN_2026-10-26.md` on branch `design/pyramid-mob-roster-20261026` @ `a86c6d5beb336eb14c0459200434b0f6304398c5` | The source states "OWNER-APPROVED DESIGN, implementation DEFERRED". This is an active design branch not yet reviewed into the pyramid authority; its per-room counts are OPEN. |
| ST-02 Sun Temple | candidate register; cancellation on branch `design/spider-colony-biome-20261026` @ `c129a5c9d8fd60d104f2ed969ae77af9b4ae5d41` | The register says concept only. The 2026-10-26 branch records an owner **cancellation** (ID retained). It is unmerged; treat ST-02 as not active. |
| **ST-03 Pillager Headquarters** | [`docs/PILLAGER_HEADQUARTERS_DESIGN_2026-10-22.md` @ 268ec65](https://github.com/ItzGamesGD/MoreMinecrafts-Beta/blob/268ec65bb8827c3f627d076188c7924225b8afa0/docs/PILLAGER_HEADQUARTERS_DESIGN_2026-10-22.md), blob `904d16c426e3cf3cd6e048c86130f51692987961` (identical on PR #147 `55df673a`) | Detailed source of truth. Its latest approved-decision index is at the top; item pools are deferred. **Implementation present on `main` (status note 2026-12-06):** 38 tracked files under `pillagerhq` packages (22 in `src/main`, 9 in `src/test`, 7 in `src/gametest`), plus 34 tracked `src/main/resources` paths matching colosseum/pillager/st03/st05 names (ST-03 and ST-05 combined count); includes worldgen (`worldgen/St03Worldgen`, `St03HeadquartersStructure`), garrison, loot and completion runtime, unit tests and GameTests, and workflows `st03-natural-v2.yml` / `st03-natural-v2-capture.yml`. This records file existence only; it is not owner acceptance or live-client validation, and does not change the design authority above. |
| ST-04 Spider Colony Cave | `docs/SPIDER_COLONY_CAVE_BIOME_DESIGN_2026-10-26.md` on branch `design/spider-colony-biome-20261026` @ `c129a5c9d8fd60d104f2ed969ae77af9b4ae5d41` | The source states "OWNER APPROVED concept, DESIGN ONLY". This is an active design branch; generation rules remain open. **REMOVED by owner (2026-11-30):** ST-04 and its implementation were removed; the design record is historical only. Do not reactivate without a new owner decision. |
| **ST-05 Ancient Colosseum** | [Current Q1–Q118 authority](ST05_ANCIENT_COLOSSEUM_CURRENT_AUTHORITY_2026-10-29.md); [original decision history](ST05_ANCIENT_COLOSSEUM_DECISION_HISTORY_2026-10-29.md); candidate register row ST-05 | **OWNER-APPROVED DESIGN ONLY.** [ST-05 WG-Q01–Q45 worldgen/architecture overlay](design/ST05_WORLDGEN_OWNER_DECISIONS_Q01_Q18_2026-10-30.md) supersedes conflicting *structure and worldgen* clauses in the older Q1–Q118 authority (including stands and the huge-cave requirement); it does **not** supersede combat, trial lifecycle, persistence or rewards. [Preimplementation audit](design/ST05_WORLDGEN_PREIMPLEMENTATION_AUDIT_2026-10-30.md) records unresolved 75% probability semantics, cavern identity and cross-chunk determinism gates; implementation remains on hold. Q1–Q118 current rules include the provisional Q109 15-member roster, eight inactive conditional candidates, Q110's 60-active-second blocked-spawn failure, the R3 role classification, Q111–Q115 persistence and reward-record rules, Q116's 65-minute trial time limit, Q117's boss vanishing on time-out, and Q118-A's never-overwrite rule for boss-destroyed spots. Neither implementation nor live balance/acceptance is approved. Separate from the Ancient City arena (F-6). |
| **ST-06 End City and Ship Remake** — Obsidian Sky Palace | [ST-06 owner decisions 2026-12-07](#st-06-obsidian-sky-palace-owner-decisions-2026-12-07) (below); input analysis [END_OBSIDIAN_SKY_PALACE_ANALYSIS_2026-12-07.md](design/END_OBSIDIAN_SKY_PALACE_ANALYSIS_2026-12-07.md) | OWNER-APPROVED DESIGN DECISIONS; loot/boss/spawner/mobs DEFERRED. Stage-1 implementation (empty build, method B) authorized 2026-12-07; see implementation note below. |
| ST-07 … ST-10 (End structures) | candidate register | Concept only. |
| **ST-11 Nether lava-sea structures** (eight final builds) | [ST-11 owner decisions 2026-12-19](#st-11-nether-lava-sea-structures-owner-decisions-2026-12-19) (below); worldgen plan [`ST11_WORLDGEN_PLAN_2026-12-18.md` @ 6f0479c1](https://github.com/ItzGamesGD/MoreMinecrafts-Beta/blob/6f0479c1cd131564d0bb9cb6d3b4fcdd65d6dc45/docs/design/st11-nether-lava/ST11_WORLDGEN_PLAN_2026-12-18.md); interiors and rewards [`ST11_FINAL_INTERIOR_2026-12-16.md` @ 2bc7e0f8](https://github.com/ItzGamesGD/MoreMinecrafts-Beta/blob/2bc7e0f8793274fbfa5b1bd94e0978295b612364/docs/design/st11-nether-lava/ST11_FINAL_INTERIOR_2026-12-16.md); adoption [`ST11_VARIANTS_2026-12-16.md` @ 2bc7e0f8](https://github.com/ItzGamesGD/MoreMinecrafts-Beta/blob/2bc7e0f8793274fbfa5b1bd94e0978295b612364/docs/design/st11-nether-lava/ST11_VARIANTS_2026-12-16.md) | OWNER-APPROVED DESIGN DECISIONS (worldgen, rewards, guards). Spawn overrides and boss links deliberately not added. Implementation note below; frequency numbers PROVISIONAL. |
| **Ancient City arena** (inside the Ancient City) | [ANCIENT_CITY_STRUCTURE_EXPANSION_2026-10-13.md](preservation/recovered/content-first-axis-review/ANCIENT_CITY_STRUCTURE_EXPANSION_2026-10-13.md) §2-A, §4 | User-approved design record. The first prototype is Draft PR #83 (`codex/ancient-city-arena-prototype-20261013`). **Not ST-05 (F-6).** |
| Ancient City whole-city variants (death/ruin, Nether-eroded, golden age) | same record, §2-B | Adopted concepts; details unconfirmed; excluded from the arena prototype. |
| Ancient City remodeling in `MoreMinecrafts-Structure-Generator` | candidate register, "Related but not counted" | Separate repository work. Do not infer that it implements the arena or ST-05. |
| Underground kingdom worldgen probe | Draft PR #117 (`experiment/underground-kingdom-worldgen-probe`) | Experiment evidence only. |

## ST-05 current lifecycle override (2026-11-02)

**CURRENT OVERRIDE:** [ST-05 Stage 1 lifecycle authority reconciliation](st05/ST05_STAGE1_LIFECYCLE_AUTHORITY_RECONCILIATION_2026-11-02.md) routes the later owner-approved 180-second grace, 65-minute wall-clock attempt cap, verified-outage exception, 78,000-tick online cooldown, and per-round admission. The older ST-05 row above is historical for conflicting clauses; its 'design only / implementation on hold' status is also superseded by the reported implementation on Draft PR #219 (live-client acceptance pending). **Status note 2026-12-06 (verified against `main` @ `1b4b7c0`):** PR #219 is Draft and *closed, not merged*; ST-05 code nevertheless exists on `main` via other changes: `src/main/.../colosseum/` 24 files (arena controller/attempt/recovery, round composer, roster, reward delivery, gladiator combat, 3 `Colosseum*Mixin` files), 1 client file (`GladiatorRenderer`), 9 unit-test files in `src/test/.../colosseum/`, 7 GameTest files in `src/gametest/.../colosseum/`, ST-05 worldgen probe/natural-generation code (10 `St05*` files under `src`), and workflows `st05-stage1b-restart.yml` / `st05-stage1c-restart.yml`. Earlier prototypes also remain under `inactive/`. File existence only: no owner acceptance, live-client validation or checkpoint approval is recorded here. This index update does not grant merge or checkpoint approval.

## Acquisition constraint carried by structure work

The Ancient City remains an **Ancient Heart** source, as recorded in [CONTENT_FINALIZATION_IMPLEMENTATION_2026-10-07.md](CONTENT_FINALIZATION_IMPLEMENTATION_2026-10-07.md). Neither the Ancient City expansion nor the pyramid may remove that route (F-2).

## ST-01 royal reward acquisition overlay — D13-03 (2026-11-06)

For **ST-01 Colossal Pyramid** royal reward acquisition, see [D13-03-Q25–Q41 and Q42–Q47](planning/D13_03_DECISIONS_Q01-Q47.md): exactly two designated royal reward chests, independent 20% accessory-pool rolls per chest, and staged preimplementation/integration verification. This supplements the previously OPEN chest count only; it does **not** replace the [pyramid design](PYRAMID_DESIGN_PREP_2026-10-25.md), the main royal chest's encounter/unlock gate, or existing loot/catalyst rules. The second chest's precise location, role and unlock conditions and the approved base royal loot table remain unconfirmed here. Design registration does not imply structure implementation, merge, or live validation.


## ST-01 royal chest I06 Q01–Q45 authority overlay (2026-11-07)

The current owner-approved two-royal-chest reward and access contract is [D13-03-I06 Royal Chest Reward Authority](planning/D13_03_I06_ROYAL_CHEST_REWARDS_AUTHORITY_2026-11-07.md). It resolves the earlier D13-03 Q25–Q47 row's unspecified royal base loot, two-chest access and inventory conditions **for I06 only**: two 54-slot chests, first direct player open after Tomb Guardian defeat, permanent no-insertion/no-automation/no-destruction, independent ordinary and accessory rewards, and one structure-wide catalyst assignment. Q45 originally specified titanium/tungsten ingots; the 2026-11-16 owner amendment removes the tungsten reward with no replacement. ST-01 P4 **B** is the selected design candidate; orientation and final in-world placement remain separate/unverified. The third secret treasury chest is excluded. This is **OWNER-APPROVED DESIGN ONLY** and does not claim implementation, merge, or live validation.

## ST-01 single primary royal chest override (2026-11-12)

**CURRENT OVERRIDE:** ST-01 Colossal Pyramid operates under a single `PRIMARY` royal reward chest system (a single double chest in the royal hall). The unplaced `SECONDARY` royal chest is discontinued. *Source: owner confirmation recorded in the 2026-12-04 session ("단일 상자"). No separate owner-approval document was found in the repository, so this line is the only written record of the decision. Supersedes the two-chest clauses of [D13-03-I06](planning/D13_03_I06_ROYAL_CHEST_REWARDS_AUTHORITY_2026-11-07.md).*
1. **Single Chest Architecture:** Only the `PRIMARY` double chest (54 slots) is placed and registered in ST-01. The unplaced `SECONDARY` chest is removed from runtime requirements and active reward distribution.
2. **5% Relic Catalyst Unification:** The 5% structure-level Relic Catalyst roll (`CATALYST_CHANCE = 0.05D`) is fully unified onto the single `PRIMARY` chest (100% of successful catalyst rolls are assigned to `PRIMARY`; the superseded 50:50 split with `SECONDARY` is eliminated, preventing unallocated/missing catalysts).
3. **20% T2 Accessory Unification:** The single `PRIMARY` chest conducts the 20% T2 accessory roll (Seed of Life / Ring of Time 50:50).
4. **Backward Compatibility:** Existing world saves (`SavedData`) retaining legacy `SECONDARY` positions or `catalyst: "SECONDARY"` entitlements continue to decode without migration errors; uncollected catalyst entitlements decode safely and are honored at the primary chest or preserved.


## ST-06 Obsidian Sky Palace owner decisions (2026-12-07)

**OWNER-APPROVED DESIGN DECISIONS (partial), design only.** Source: owner answers in the 2026-12-07 analysis session, recorded here verbatim where wording matters. Input build: `inputs/end_structure_obsidian_sky_palace/` ("흑요석 천궁 — 엔드 시티", 125x134x114). Analysis and draft converter: [END_OBSIDIAN_SKY_PALACE_ANALYSIS_2026-12-07.md](design/END_OBSIDIAN_SKY_PALACE_ANALYSIS_2026-12-07.md), `tools/end-sky-palace/sky_palace_tool.py`.

| # | Decision | Status |
|---|---|---|
| 1 | Belongs to **ST-06** (End City and Ship Remake). | APPROVED |
| 2 | **Coexists** with vanilla End Cities: vanilla End Cities, ships and their loot/elytra route are not replaced or suppressed. This extends ST-06 beyond the register's "remodel existing" wording to include this added End City-themed structure. | APPROVED |
| 3 | Placed **on outer End island terrain**. Owner fallback: "작업 범위가 커지면 공허로 축소" — if on-terrain placement makes the work too large, reduce to placing it in the void with its own island. Triggering the fallback is reported to the owner before it is applied. | APPROVED (with fallback) |
| 4 | Rarity: owner wording "엔드시티의 0.65배", clarified 2026-12-07 as **placement spacing x0.65** (denser than vanilla). Vanilla `end_cities` random_spread spacing 20 / separation 11 -> ST-06 **spacing 13 / separation 7** (separation scaled by the same factor and rounded down so it stays below spacing; agent derivation, owner may adjust), triangular spread. | APPROVED |
| 5 | **Random rotation** (four rotations). | APPROVED |
| 6 | **Original build kept as supplied**: no block edits (floating fragments, plain banners and all states unchanged). | APPROVED |
| 7 | Loot, bosses, spawners and mobs are **added later** (deferred, not designed). The structure is first integrated as an empty build. Any later boss/mob must not use multiplayer player-count bonus stats. | DEFERRED |
| 8 | Worldgen method **B**: Java structure + 16 tiled template pieces, terrain check, GameTests and a CI natural placement probe; the placement test also produces **rendered-client visual captures** (owner request 2026-12-07). | APPROVED |

Implementation note (2026-12-07): stage 1 (empty build) is authorized and implemented on branch `claude/end-sky-palace-analysis-*`: `endpalace/worldgen/St06*` (structure, tiled piece, layout), `worldgen/structure|structure_set/st06_obsidian_sky_palace.json`, templates `structure/st06/sky_palace/tile_00..15.nbt` (generated by `tools/end-sky-palace/sky_palace_tool.py install`, checked with `--check`), GameTests, natural placement probe and client capture (`.github/workflows/st06-sky-palace.yml`). Implementation details that are not owner decisions: biomes `#minecraft:has_structure/end_city` (same as vanilla End Cities); start terrain rule copied from vanilla End Cities (lowest of four corner samples of a 5x5 box at the chunk centre >= y 60); the authored island top under the keep (authored y 0) is placed on that surface. Merge, owner acceptance and live validation are not implied.

## ST-11 Nether lava-sea structures owner decisions (2026-12-19)

**OWNER-APPROVED DESIGN DECISIONS.** Source: the owner's worldgen implementation instruction of 2026-12-19 (decisions 5.1–5.8 below), the owner's 2026-12-17 keep decision for E's side doors, and the owner's adoption of the eight final builds recorded in [`ST11_VARIANTS_2026-12-16.md` @ 2bc7e0f8](https://github.com/ItzGamesGD/MoreMinecrafts-Beta/blob/2bc7e0f8793274fbfa5b1bd94e0978295b612364/docs/design/st11-nether-lava/ST11_VARIANTS_2026-12-16.md). Builds, interiors, loot values and guards are those of design-branch commit `2bc7e0f8793274fbfa5b1bd94e0978295b612364` ([`ST11_FINAL_INTERIOR_2026-12-16.md` @ 2bc7e0f8](https://github.com/ItzGamesGD/MoreMinecrafts-Beta/blob/2bc7e0f8793274fbfa5b1bd94e0978295b612364/docs/design/st11-nether-lava/ST11_FINAL_INTERIOR_2026-12-16.md)); the worldgen plan these decisions answer is [`ST11_WORLDGEN_PLAN_2026-12-18.md` @ 6f0479c1](https://github.com/ItzGamesGD/MoreMinecrafts-Beta/blob/6f0479c1cd131564d0bb9cb6d3b4fcdd65d6dc45/docs/design/st11-nether-lava/ST11_WORLDGEN_PLAN_2026-12-18.md).

Adopted builds (eight; each is placed whole, as authored):

| Letter | Structure id | Build |
|---|---|---|
| D | `st11_basalt_hamlet` | 현무암 기둥 군락 (basalt-pillar hamlet) |
| G | `st11_penal_galley` | 형벌 갤리선 (penal galley) |
| B | `st11_ossuary` | 거신의 유골 (colossus ossuary) |
| A | `st11_chainhold` | 사슬 현수 성채 (chain-suspended hold) |
| E | `st11_beacon_harbor` | 흑요석 등대 항구 (obsidian beacon harbor) |
| C | `st11_forgeworks` | 평지형 대장간 (flat forgeworks) |
| H | `st11_barter_exchange` | 붉은 벽돌 물물교환소 (red-brick barter exchange) |
| I | `st11_scriptorium_abbey` | 붉은 벽돌 필사 수도원 (red-brick scriptorium abbey) |

| # | Decision | Status |
|---|---|---|
| 5.1 | Biomes: **all five Nether biomes** (`#minecraft:is_nether`). | APPROVED |
| 5.2 | Site: **at least 70 %** of the build's footprint over open lava, and **at least 2 blocks** of clearance between the build's top and the cave ceiling everywhere over the footprint. | APPROVED |
| 5.3 | Height: the authored lava line is placed at the Nether lava sea, **y = 31 fixed**. Supports (the build's bottom layer extended down to the sea floor) on **six builds — D, A, E, C, H, I**; **not G and B** (they float / rest as authored). | APPROVED |
| 5.4 | Frequency plan **C** of the worldgen plan §5.4: random-spread grid (plan figures `20/8` or `32/12`) plus a Java `Structure` that searches its grid cell for a fitting site and picks a fitting build, with the large builds (A, D, E, C) weighted up **or** a small/large split into two structure sets. The concrete spacing, separation, weights and set split are measured and stay PROVISIONAL until the owner confirms them. | APPROVED (numbers PROVISIONAL) |
| 5.5 | **Four rotations.** | APPROVED |
| 5.6 | **No `spawn_overrides`** (the guards placed in the builds are the only added mobs). | APPROVED |
| 5.7 | Main-branch scope is the **minimal set**: worldgen, the eight builds as tiles, their loot tables and the tests and probes that check them; no design-branch candidates, captures or mock-ups. | APPROVED |
| 5.8 | **No link** to the Ferryman or Forgemaster bosses; `moreminecrafts:blazing_relic_core` stays a **25 %** roll in `chests/st11/main_common`. | APPROVED |
| 2026-12-17 | E (`st11_beacon_harbor`) **side doors kept** as authored. | APPROVED |
| rewards | Experience bottles: every mid chest **15 % for 4–8**; I (`st11_scriptorium_abbey`) main chest **100 % for 8–16**. Quantities PROVISIONAL. | APPROVED (quantities PROVISIONAL) |

Not decided here and not to be inferred: boss or quest links, spawn overrides, any change to blocks, interiors, loot values or guards of the eight builds.

Implementation notes (not owner decisions; values marked PROVISIONAL may change after measurement or owner review): see [`ST11_WORLDGEN_IMPL_2026-12-18.md`](design/st11-nether-lava/ST11_WORLDGEN_IMPL_2026-12-18.md). In short: structure type `moreminecrafts:st11_lava_structure` and piece `moreminecrafts:st11_lava_tile` (`st11/worldgen/St11*`); builds stored as 32 x 32 column tiles `structure/st11/<id>/tile_NN.nbt` generated by `tools/st11-nether-lava/st11_final.py install` and checked cell-for-cell against the 2bc7e0f8 originals; site rule evaluated on 8 x 8 cells of the rotated footprint, offsets in steps of 8 within 7 chunks of the start chunk; one structure set `st11_lava_sea` (random_spread, linear, spacing 25, separation 9, salt 110311, weights D 16 G 1 B 9 A 57 E 22 C 11 H 1 I 1 — all PROVISIONAL from the site probe) with step `top_layer_modification` (moved from `surface_structures` after the placement probe found Nether ores, vanilla and `moreminecrafts:ore_adamantium` in `underground_decoration`, replacing basalt in D), an `afterPlace` repair pass that restores build cells and support columns overwritten by features of neighbouring chunks, `terrain_adaptation: none` and an exclusion zone of 6 chunks around `minecraft:nether_complexes` (PROVISIONAL). Merge, owner acceptance and live validation (finding the builds on foot, felt frequency, combat difficulty, fire) are not implied.
