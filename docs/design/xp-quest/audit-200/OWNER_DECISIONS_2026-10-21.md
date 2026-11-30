# XP Quest owner decisions — 2026-10-21 (content review checkpoint)

**Authority:** explicit owner decisions in the XP Quest 200-entry design review (2026-10-21). This is a **design-decision log**, not evidence that gameplay code, catalog JSON, localization, tests or live play were changed. Q1-C snapshot remains pinned to `17e980912d636b0572a3f25b24995ffde31c754c`. Do not retroactively treat the catalog A proposals as owner approvals.

**Scope:** modify content in the future implementation branch after full 200-quest design review; preserve all 200 quest slots where possible. All raw-XP rewards are **provisional, unchanged** pending a separate cross-quest economy pass. All status/registration and test gates remain as currently implemented unless explicitly stated otherwise. Do not merge any PR or mark Ready based on this document.

## A. Combat ecology — 3 reviewed quests

- `xpq.cmb.cave_dwellers` (MID, 500 XP): target remains six distinct kills, one of each: `cave_zombie`, `cave_skeleton`, `cave_creeper`, `small_spider`, `cave_bat`, **`cave_bug`**. Replace the non-cave `swamp_spider`. These are the six cave-spawn roster variants. Preserve reliable server-side kill attribution; live verification still required.
- `xpq.cmb.bestiary_25` (LATE, 1,350 XP): keep 25 **distinct** MoreMinecrafts monster types killed; a long-running collection objective. Verify that 25 eligible types naturally spawn and their kills actually count. `cave_bat` is AMBIENT, so do not silently assume it is part of a monster-only count.
- `xpq.cmb.habitats_5` (LATE, 1,100 XP): **actual habitat exploration plus combat**, not simply checking which mob species was killed anywhere. Five progress groups, each requires a kill **in the designated biome**: (1) desert/desert spider or sand slime; (2) swamp or mangrove swamp/swamp zombie, swamp spider or mud slime; (3) snowy habitat/frozen zombie or ice spider; (4) fungal habitat **restricted to mushroom fields or lush caves**/fungal zombie (a fungal zombie killed in a swamp does not count); (5) forest habitat/wild slime (a wild slime killed in a swamp does not count). Confirm precise valid biome tags/IDs at implementation and test every negative case. Each completed group can be credited once. Current `stat_killed_groups_each` tracker is insufficient without kill-position biome evidence and likely needs a new evidence path. No retroactive credit from species-only kill statistics.

All three are reviewed content candidates for NOW/registered, but **design approval does not equal technical/live acceptance**; reconcile stale ecology documentation with current JSON after implementation review.

## B. Exploration — 24 existing quest slots reviewed

### Replace all six distance-count quests with actual exploration objectives

Keep existing IDs only as stable migration keys if safe; player-facing names/objectives become:

| Current ID | New Korean title | Tier | Provisional XP | Required objective |
|---|---|---|---:|---|
| `xpq.exp.walk_10k` | 지하 탐험가 | EARLY | 250 | Enter both a naturally generated lush cave and dripstone cave underground. |
| `xpq.exp.walk_50k` | 지하 세계의 비밀 | LATE | 1,150 | Enter Deep Dark biome, Ancient City interior and naturally generated Mineshaft interior. |
| `xpq.exp.sail_20k` | 일곱 바다의 탐험가 | LATE | 1,150 | Visit a warm-ocean coral reef and a frozen-ocean iceberg area; explore a deep-ocean underwater site and underwater ruins. Exact feature predicates still require implementation specification. |
| `xpq.exp.ride_10k` | 육로의 개척자 | LATE | 1,000 | While riding a land mount (e.g. horse/camel), enter desert, badlands, savanna and snowy biome groups. |
| `xpq.exp.elytra_25k` | 하늘에서 본 세계 | LATE | 1,100 | While actually gliding with elytra above mountain peaks, jungle, cherry grove and badlands, satisfy each region's height/flight predicate. Freeze safe height thresholds at implementation. |
| `xpq.exp.travel_250k` | 세계의 끝을 향하여 | ENDGAME | 3,150 | Enter the interiors of Ancient City, Woodland Mansion, Nether Fortress, Bastion Remnant and End City. |

Distance alone must never complete these objectives. Confirm natural-world predicates and any vanilla ID/structure validity. New trackers, server-side observations and negative tests are necessary. Existing distance stats must not be imported as evidence for the replacement objectives. Review overlap with `structures_15`, `grand_expedition` and other exploration goals; **overlap is allowed**, but objectives should remain distinct.

### Structure entry — approved attribution and overlap

- `xpq.exp.villages_5`: player-facing title **다섯 문화의 마을**, with a separate required visit to each of five **village types**: plains, desert, savanna, snowy, taiga; not five arbitrary village instances. Existing tier MID, 550 XP provisional.
- `xpq.exp.structures_15`, `xpq.exp.grand_expedition`, `xpq.exp.villages_5`: credit **actual entry inside generated structure pieces**, not proximity. Old Knowledge proximity observations cannot be retroactively interpreted as entry and must not award progress. Correct the stale catalog A `R` claim and player copy, without rewriting old save evidence.
- **Shared progress:** one valid structure entry may advance multiple quests in parallel; players must not re-enter the same place solely because a different quest tracks it. Each quest grants its reward only upon its own completion. Valid forward-time structure-entry records can be shared across quest evaluations.

### Biome milestones — approved

- `xpq.exp.biomes_25` (MID 500 XP) and `xpq.exp.biomes_40` (LATE 1,150 XP): retain unique biome discovery milestones and share observed biome evidence.
- `xpq.exp.rare_biomes`: player-facing name **희귀 경관**; **all five** of `mushroom_fields`, `ice_spikes`, `eroded_badlands`, `bamboo_jungle`, `cherry_grove` required; change tier **MID -> LATE**. 600 XP provisional. Concurrent milestone progress allowed.
- `xpq.exp.biomes_all_overworld`: player-facing name **완전한 지도**; complete the frozen, versioned roster of **all naturally generated survival-accessible biomes across Overworld, Nether and End**, excluding `the_void` and non-survival biomes. Show denominator, discovered count and missing list. Trustworthy persisted Knowledge visit evidence may count retroactively (unlike structure proximity evidence). Keep **VERIFY/unregistered** until version-specific exact roster, evaluator and live availability are validated. Existing `overworld` identifier conflicts with three-dimension objective; audit references/migration before renaming stored ID.

### Other exploration content — disposition

- **Retain current objectives** (existing tiers/rewards provisional): `first_structure_loot`, `mineshaft_loot`, `dungeon_loot`, `temples`, `ocean_relics`, `height_extremes`, `archaeology_30`, `sherds_15`.
- `xpq.exp.sleeping_bag_biomes`, `xpq.exp.parachute_landing`: retain proposed objective but keep **VERIFY/unregistered** until feature/event detection and survival attainability are verified.
- `xpq.exp.explorer_maps`: rename **지도 제작자의 발자취**, promote **MID -> LATE**, keep original **500 XP provisional**. Collect each of three explorer maps (ocean, woodland, trial) and **enter the exact corresponding destination structure targeted by that map**, in order (map acquisition -> matching actual visit). A preexisting visit without obtaining the matching map cannot satisfy this map-specific quest. Record each map's actual target identity and server-side entry; don't grant completion simply for visiting any monument/mansion/trial chamber. Keep **NOW/unregistered**, as current tracker is pending and reliable evidence implementation/tests are required.

## C. Shared rules, rollout constraints, and remaining work

1. **Quest overlap is intentional:** the same credible discovery or structure-entry event can advance multiple quests; each quest tracks its distinct own completion and payout.
2. **No fake retroactivity:** old structure proximity and mere species kill stats cannot establish structure entry or biome-qualified kill. Previously persisted *credible* biome discovery can be credited where reliable and appropriate.
3. No XP economy retune yet: retain stated raw XP amounts temporarily, even after tier promotions and replaced objectives. The prior aggregate 200-row totals will be revisited as a separate explicit owner decision, not silently changed.
4. All 24 exploration slots have undergone **first-pass design review**, but detailed predicates, event availability, migrations, negative tests and live acceptance remain open; 200-entry review is not complete.
5. **Implementation is not authorized by this document alone.** No registered/status flips, runtime copy changes or catalog mutation happened in this PR. The Q1-C/catalog and separate code PR branches remain unchanged.
6. Next review queue: the remaining **combat tab** entries excluding the three ecology quests already decided; inspect high-count kill ladders, mob types and distinctive fights against real code and pacing.

## Source of truth distinction

This file records **owner-approved design intent from conversation**, not an implementation claim. The existing `quest_inventory.csv` retains pinned Q1-C data for audit reproducibility; do **not** rewrite its snapshot rows to show future approved designs as though they were implemented.


## D. Combat follow-up — weapon quest removals and block target (2026-10-21)

Owner explicitly **rejects and orders removal** of the two repetitive, weapon-specific 100-kill quest slots:
- `xpq.cmb.dagger_100` / 그림자 칼날 — **DELETE** (not defer).
- `xpq.cmb.greatsword_100` / 거인의 일격 — **DELETE** (not defer).

Rationale: Dagger/greatsword progression roles and distinctive gameplay are not approved; forcing 100 kills with inventory-registered weapons is not meaningful content. Do not replace these entries with invented content merely to preserve the 200-entry count. Before implementation, reconcile roster cardinality and the approved XP ledger via an explicit decision; do not silently redistribute the 1,000 XP combined awards. `xpq.cmb.mm_arms` (one kill with each weapon) is a separate quest and **has not been explicitly removed** in this decision; flag it for later re-review.

Also confirmed by owner: `xpq.cmb.shield_500` / 철벽 goal **500 -> 100 successful shield blocks**, pending implementation and reward review. Ordinary hostile-kill ladder 100/500/2,000/5,000 remains approved as-is, including farmable cumulative progression. This is documentation-only owner intent, not a catalog edit or a registered-quest migration.

## E. Targeted combat — owner approval (2026-10-21)

- `xpq.cmb.ravagers_5` / 파괴수 사냥: **reduce required ravager kills from 5 to 3**; retain LATE and provisional 1,000 raw XP pending economy review. Identifier contains old count, so review compatibility and migrations before renaming.
- **Keep existing proposed objectives**: `xpq.cmb.bandits_20` (all three bandit variants represented, 20 total), `xpq.cmb.breeze_10`, `xpq.cmb.guardians_30`, `xpq.cmb.lesser_wither_10`, `xpq.cmb.brutes_3`, `xpq.cmb.wither_skulls_3`, and `xpq.cmb.raids_3`.
- These are content approvals only; missing trackers and live acceptance remain outstanding. No code, runtime catalog, status/registration, or XP ledger change was made in this documentation branch.


## F. Combat closure — additional weapon-specific removals (2026-10-21)

Owner explicitly approved **DELETE, not defer**, for:
- `xpq.cmb.mm_arms` / 새로운 무기 — dagger and greatsword, one kill each.
- `xpq.cmb.netherite_blades` / 네더라이트 칼날 — netherite dagger and netherite greatsword, one kill each.

Combined with earlier owner-approved deletions of `xpq.cmb.dagger_100` and `xpq.cmb.greatsword_100`, the design-review removal set is exactly **four quest IDs**. Preserve this exact list; do not remove other weapon quests by inference. No automatic replacement or redistribution of the deleted quests' 2,350 provisional raw XP is authorized. Review 200-entry roster count and aggregate XP budget explicitly during implementation planning. Existing production/catalog data and quest save migrations remain unchanged until separately implemented.

First-pass remaining combat decisions: keep the MoreMinecrafts 5/10/25-type bestiary milestones, vanilla 20-species milestone, trident kills, long-range shots, mace smashes; future elemental weapon, elemental skill, gauntlet and tactical ammo quests remain FUTURE pending their feature design. Any unresolved tracker/live acceptance is still a gate. Combat content first-pass review complete; XP economy remains separately deferred.

## G. Dimension-tab first-pass owner decisions (2026-10-21)

The owner approved the following **content decisions**, not production edits:

- **DELETE** `xpq.dim.shulker_boxes` (four differently dyed shulker boxes); do not transfer it to crafting or invent a replacement merely to maintain roster count. Provisional deleted award: 1,000 raw XP.
- **REPLACE** `xpq.dim.nether_travel_50k` (Nether 50,000-block travel) with player-facing **네더의 비밀**, an actual Nether exploration objective: visit soul sand valley, basalt deltas, crimson forest, warped forest, **and discover a naturally generated Nether fossil**. Keep ENDGAME and provisional 2,500 raw XP for now. Travel distance itself no longer contributes. Implementation must specify dependable server-side biome visits and fossil detection, define the exact natural-world discovery predicate (not merely proximity or arbitrary placed bone blocks), negative tests, and safe save migration before changing the existing ID. Do not retroactively award the new objective from existing travel distance.
- **KEEP** the other eight existing dimension-tab quests/objectives: `xpq.dim.fortress_loot`, `xpq.dim.blaze_rods_32`, `xpq.dim.trial_vaults_5`, `xpq.dim.ancient_city_loot`, `xpq.dim.bastion_all`, `xpq.dim.ominous_vaults_5`, `xpq.dim.end_cities_3`, `xpq.dim.end_city_loot_10`. Existing tier and raw XP values remain provisional.
- New total owner-approved deletions so far: four combat IDs (`dagger_100`, `greatsword_100`, `mm_arms`, `netherite_blades`) plus one dimension ID (`shulker_boxes`) = **five deleted slots** (3,350 provisional raw XP); no automatic replacement or reallocation approved. The replacement for `nether_travel_50k` retains its slot.
- All implementation, registration/activation, testing and economy reconciliation await separate execution approval. The pinned 200-row CSV remains a faithful pre-change inventory.

Next design review: boss tab.

## H. Boss-tab owner decisions (2026-10-21)

- **DELETE** `xpq.boss.warden_3` (three Warden kills), not merely defer: repeated Warden farming is misaligned with its intended avoidance-focused encounter. Do not substitute an invented quest simply to preserve the previous catalog count. The single-Warden quest is retained.
- **KEEP** all other eight boss quest concepts and their current targets: `xpq.boss.elder_guardian`, `xpq.boss.monument_clear`, `xpq.boss.warden`, `xpq.boss.wither`, `xpq.boss.twin_bosses`, `xpq.boss.dragon_rematch`, `xpq.boss.omen_raid`, `xpq.boss.monuments_3`.
- The two monument-clear quests must credit **verified meaningful combat participants**, not players merely present in the monument; preserve distinct genuine monument identities for the 3-clear objective. Both monument quests stay `VERIFY`/unregistered until their natural-world and multiplayer attribution acceptance is completed.
- Preserve all other boss target/tier/reward decisions as provisional. No runtime catalog, code, registration, migration, or balance changes are made by this documentation-only update.
- **Current owner-approved deletions: six IDs**: combat four (`xpq.cmb.dagger_100`, `xpq.cmb.greatsword_100`, `xpq.cmb.mm_arms`, `xpq.cmb.netherite_blades`), dimension one (`xpq.dim.shulker_boxes`), boss one (`xpq.boss.warden_3`). The deleted entries had 6,500 raw XP combined in the pinned pre-change catalog, but no reward reallocation is authorized. Overall catalog reconciliation is deferred.
- Boss-tab first-pass content review complete. Next: mining tab.

## I. Mining tab — first owner decision (2026-10-21)

- **DELETE** `xpq.min.pickaxe_5000` / 곡괭이 내구도 5,000 사용, not defer or retarget. This is arbitrary tool-wear repetition without sufficiently distinct mining gameplay. Do not auto-replace to preserve 200 quests.
- **KEEP** the current naturally generated ore count ladder `xpq.min.ore_1000`, `xpq.min.ore_5000`, `xpq.min.ore_20000`; the broad stone-block count `xpq.min.stone_10000`; and naturally generated log count `xpq.min.logs_1000`. Existing targets and tiers stay unchanged; XP rewards provisional pending economy pass.
- All five retained quests must keep their stated counting semantics, particularly player-placed-vs-natural provenance for ore/log counters where the catalog already distinguishes it. Preserve progression sharing when the same eligible mined block contributes to multiple threshold quests.
- **Approved deletion count is now seven**: four combat, one dimension, one boss and one mining (`xpq.min.pickaxe_5000`). Deleted-slot XP for the mining quest was 700 provisional raw XP; total provisional XP for seven deleted entries is 7,200. The aggregate XP ledger and save migration remain separate implementation decisions.
- Remaining mining discovery, ore-type, collection and enchantment quests have not been owner-reviewed yet. This is a design document edit only; no production catalog, code, tests, or runtime status changed.

## J. Mining tab — remainder first-pass approval (2026-10-21)

- **REPLACE** `xpq.min.amethyst_spyglass` / 자수정 관측 with player-facing **자수정 탐사대** (MID; provisional 400 raw XP). The approved replacement objective is to **discover three distinct naturally generated amethyst geodes and personally mine amethyst shards inside each**. Do not require crafting a spyglass or merely collecting 32 shards. Implementation must confirm genuine naturally generated geode identity/location, distinguish three actual geodes (not three positions in one geode), and attribute the direct harvest to the player; include negative tests for placed blocks, reentry, and artificially assembled geodes. The old quest ID is a migration key only until safe compatibility review. No prior spyglass/crafting or item-acquisition counter may retroactively satisfy this new exploration objective.
- **KEEP** the following existing mining objectives, targets, tiers, and provisional XP: `xpq.min.first_custom_ore`, `xpq.min.custom_ore_survey`, `xpq.min.deepslate_custom`, `xpq.min.obsidian_64`, `xpq.min.diamond_ore_64`, `xpq.min.debris_16`, `xpq.min.adamantium_debris`, `xpq.min.adamantium_10`, `xpq.min.all_wood`.
- **KEEP VERIFY/unregistered** for `xpq.min.vein_500` and `xpq.min.lumberjack_200` until enchantment behavior/event evidence and survival testing are sufficient. **KEEP FUTURE/unregistered** for `xpq.min.drill_1000` until drill functionality is implemented and reviewed. Adamantium progression/spawn scarcity must be validated separately before changing its targets or declaring natural survival acceptance.
- Together with section I, mining-tab first-pass content review is complete. This update documents design intent only, with no runtime catalog/registration, game code, XP economy or test change. Next tab: farming.

## K. Farming-tab first decision — meaningful 800-harvest replacement (2026-10-21)

The owner explicitly approved replacing the repetitive `xpq.frm.till_1000` / till 1,000 farmland blocks with **풍요로운 농장**, a **real crop-harvest activity** at approximately **800 harvests' worth of effort**, retaining the original **MID tier and 400 raw XP**. This is a **replacement of the existing quest slot**, not an additional 200th+ quest and not a simple count-only duplicate of `xpq.frm.harvest_1000`.

**Proposed concrete acceptance breakdown for implementation/detail review:** personally harvest 800 eligible **mature, farm-grown crop blocks in aggregate**, covering at least **six crop groups** (wheat, carrots, potatoes, beetroot, melon, pumpkin), with independent per-crop minimums provisionally set to wheat 200, carrots 150, potatoes 150, beetroot 100, melon 100, pumpkin 100 (total 800). These *individual crop quotas are assistant elaboration, not yet separately approved by the owner*; owner-approved binding constraints are crop harvesting instead of tilling, equivalent 800-level effort, and original 400 XP reward. If individual quotas are accepted later, require all six quotas, not 800 harvests of one crop. Ensure counts reflect actual successfully matured crop harvesting, not farmland conversion, planting, immature breakage, artificial repeated placement or duplicated drop counts. Validate melon/pumpkin farming behavior and legitimate automation attribution before implementation.

Retain `xpq.frm.harvest_1000` as a separate generic lifetime crop-harvest milestone; credible eligible harvest events may progress both quests concurrently. Existing till counters cannot retroactively complete the replacement. Catalog/runtime registration remains unchanged in this documentation-only PR, and safe ID/save migration plus positive/negative GameTests and live survival acceptance remain required.

## L. Farming, husbandry and trading owner decisions (2026-10-21)

- `xpq.frm.tame_5` (wolf, cat, parrot, horse and llama, **all five distinct tame types**) — **PROMOTE EARLY_MID -> MID_LATE**. Keep original 5-species objective and provisional 350 raw XP until separate global XP pass. Registration and gameplay changes are not authorized by this design-document update.
- `xpq.frm.mending_book` (formerly librarian-traded Mending book) — **REPLACE with an actual Mending experience quest**, not acquisition of a book nor a required librarian transaction. The owner asked that **moving it from farming to the equipment tab be evaluated**, but has not yet approved a destination tab. Proposed verification-ready mechanic for later approval: while the player has a genuinely XP-Mending-enchanted, previously damaged piece of equipment equipped or in an eligible slot, gain an XP orb and verify that the item's durability actually increases from the Mending effect. A mere Mending book/item acquisition, enchantment application alone, or gaining XP without repair does not qualify. Exact eligible gear/slot, attribution, trigger count and cross-tab routing must be finalized before implementation. Keep existing MID/450 XP provisionally, NOW/unregistered and pending tracker until approved.
- **KEEP** existing breeding `xpq.frm.breed_200`, villager trade quests `xpq.frm.master_trade`, `xpq.frm.professions_10`, `xpq.frm.trades_200`, and piglin barter `xpq.frm.barter_200` with current objectives, tiers and provisional raw XP. No new obligations or reward edits.
- Other previously reviewed crop/mining decisions remain unchanged. This entry documents owner-approved intent, not a runtime implementation or live validation. Continue remaining farming-tab review and then advance to the next tab.

## M. Fishing tab — entire design review ON HOLD (2026-10-21)

**Explicit owner decision: DEFER REVIEW of all 16 fishing-tab quest entries as a group.** Rationale: the MoreMinecrafts fishing minigame's currently awkward/incorrectly partitioned gameplay flow, previous fishing UI crashes and other unresolved fishing-system defects make individual quest goals, tiers, events and rewards premature to approve. The owner did **not** approve the assistant's proposed Reel/Minnow/Crankbait III equipment-use objective; that proposal remains unapproved.

- No fishing quest was approved, deleted, redesigned, promoted, downgraded or reward-adjusted by this decision. Preserve the 16 original catalog entries as a **frozen pre-review snapshot** and retain their respective existing NOW/VERIFY/FUTURE and registered flags without claiming they are technically ready or live accepted. The prior three registered fishing quests are not validation of minigame/UI readiness.
- Block meaningful fishing quest content review until: (1) minigame flow/feel is redesigned or validated in actual gameplay, (2) fishing UI crash and critical interactions are repaired and regression-tested, (3) fishing modules, grades, species, catch events and rewards are verified against actual mechanics, and (4) server-authoritative tracking and live acceptance are possible. These are review prerequisites, not an authorization to change production code in this docs PR.
- Next XP Quest tab to review: crafting. Do not silently skip/reclassify fishing quests as owner-approved, and do not change the pinned 200-entry inventory or its ledger.

## N. Owner correction: preservation of 200 slots through replacement (2026-10-21)

**This section supersedes all earlier references in this document to permanently deleting seven XP Quest rows without replacement.** The owner identified that deleting quests invalidates the expected 200-entry structure and agreed XP economy. **New binding policy: redesign/replace problematic objectives in their existing quest slots; preserve the intended 200-entry roster and per-slot provisional XP and tier unless a separately approved adjustment is recorded.** The seven previously approved "DELETE" decisions are now **REMOVE OLD OBJECTIVE; REPLACEMENT REQUIRED**, not permission to shrink the catalog:

1. `xpq.cmb.dagger_100` (MID 500 XP)
2. `xpq.cmb.greatsword_100` (MID 500 XP)
3. `xpq.cmb.mm_arms` (EARLY 250 XP)
4. `xpq.cmb.netherite_blades` (LATE 1,100 XP)
5. `xpq.dim.shulker_boxes` (LATE 1,000 XP)
6. `xpq.boss.warden_3` (ENDGAME 3,150 XP)
7. `xpq.min.pickaxe_5000` (MID_LATE 700 XP)

**Crafting tab: replace, do not delete**, `xpq.cft.all_daggers` (MID 500 XP) and `xpq.cft.all_greatswords` (LATE 1,100 XP). The old forced crafting-all-dagger/greatsword-tier goals are rejected, but their two quest slots and provisional 1,600 raw XP should be retained. Exact replacement goals across all nine slots require follow-up design and owner approval. Do not substitute arbitrary busywork, silently invent finalized objectives, or claim the original 200-entry implementation is changed. The old pinned total remains **209,100 raw XP** as the provisional budget target, not as proof that gameplay pacing is correct; an economy pass is still planned.

### Equipment readiness: large backpack and portable furnace

Owner requests **implementation preparation** for `xpq.cft.backpack_large` and `xpq.cft.portable_furnace`, not immediate automatic activation or unreviewed recipe commitments. Their Q1-C catalog status remains FUTURE/unregistered pending craftability, event hooks and live tests.

**Evidence checked** on pinned Q1-C `17e980912d636b0572a3f25b24995ffde31c754c`:
- `BackpackItem.java`, `BackpackStorage.java`, `PortableFurnaceItem.java`, `PortableFurnaceMenu.java` already exist; `large_backpack.json` and `portable_furnace.json` item-model assets exist.
- Recursive Git tree inspection of `src/main/resources/data/moreminecrafts/recipe/` found **no matching backpack/small_backpack/large_backpack/portable_furnace crafting recipe JSON** at the pinned Q1-C ref. This confirms missing recipe data in that snapshot, not absence of runtime classes or an exhaustive review of other branches.
- `docs/UTILITY_EQUIPMENT_FINALIZATION.md` authorizes player-bound backpack shared inventory tiers (9/27/54), stable storage/death retention, chest armor attachment and a recipe **progression direction**: Small Backpack needs a bundle plus leather/string-type materials; Backpack upgrades Small Backpack with an Ender Pearl and stronger metal structure; Large Backpack upgrades Backpack with a Shulker Shell and diamond-like structure. **Specific ingredient counts and arrangements are not yet approved.**
- Portable furnace is an item-operated UI machine (not a block), 3x normal smelting speed and 3x fuel consumption; 64-stack items are capped at 16 per slot; Stage 23-B approved persistence of contents, fuel and cooking progress across menu close/reopen, with no furnace research bonuses. **Exact recipe materials still undecided**. The older Stage 23-A furnace infrastructure document has outdated session-persistence statements superseded by Stage 23-B authority.

**Implementation-readiness checklist**, not completed work:
1. Audit `ModItems`, recipe unlock policies, component persistence and menu owner/source stack handling on the **actual current integration target**, since a pinned Q1-C branch may not include recent stacked PR changes.
2. Propose concrete balanced shaped/shapeless recipes for all three Backpack tiers and the Portable Furnace in a separate recipe decision; preserve the approved ingredient *roles*; do not treat the ingredient proposals as approved until owner accepts them.
3. After approval, add data recipes to `src/main/resources/data/moreminecrafts/recipe/`, ensure proper result IDs, valid Minecraft version codec, progression unlock/gating, and recipe-book behavior.
4. Validate fresh survival craftability, no unintended ingredient duplication, shared-storage persistence, higher-slot retention after downgrade, death/respawn, player binding, attached chestplate behavior, no nesting/duplication; verify portable furnace input/fuel/output persistence, recipe validity, 3x speed and fuel, 16-slot stack cap, menu close/drop, restart and multiplayer.
5. Then connect `xpq.cft.backpack_large` to **legitimate acquisition/crafting** of a Large Backpack and `xpq.cft.portable_furnace` to **64 actually processed outputs in that item** with server-authoritative attribution and no double-counting. Assess FUTURE -> NOW only after feature and quest evidence pass their respective gates.

Neither actual crafting recipes nor runtime quest tracking were created by this documentation update. PR #140 remains Draft.

## O. Owner-approved crafting recipe revision (2026-10-21)

**Owner recipe decisions (supersede the unapproved Ender Pearl direction for normal Backpack):**

1. **Backpack (27 slots)** upgrades the **Small Backpack (9 slots)** using a **vanilla Chest instead of an Ender Pearl**; retain the earlier structural metal component direction. Owner explicitly rejected Ender Pearl as thematically inappropriate. For a concrete shaped recipe proposal, use 1 Small Backpack, 1 Chest, and 4 Iron Ingots:

   ```text
   I C I
   . S .
   I . I
   ```
   `I` iron ingot; `C` chest; `S` small backpack; `.` empty. **The exact four-iron quantity and layout are assistant choices, not individually prescribed by owner**, though owner authorized recipe layout decisions. Do not treat this as approval of other two backpack recipes.

2. **Portable Furnace** recipe is **owner-locked** to exactly **1 vanilla Chest + 1 vanilla Furnace + 4 Iron Ingots**, no additional ingredients. Owner delegated pattern layout. Adopt this shaped 3×3 recipe:

   ```text
   I . I
   . F .
   I C I
   ```
   `I` iron ingot; `F` furnace; `C` chest; `.` empty.

The above layouts are actionable recipe intent but this remains a documentation-only design PR: **no JSON recipe files, registration/status activation, or tests were executed here**. At implementation, check shaped recipe JSON format for current Minecraft version, recipe unlock/gates, ingredient consumption, server-side outputs, single-container ownership/persistence and test fresh-world crafting. Preserve tiered Backpack shared player-bound storage and Portable Furnace previously approved 3× smelting/fuel + persistence behavior. Small and Large Backpack ingredient counts/layouts remain to be separately finalized; earlier role direction (Small: bundle/leather/string; Large: Backpack/Shulker Shell/diamond-like) remains intact.

## P. Owner approval: Small and Large Backpack shaped recipes (2026-10-21)

Owner approved both proposed 3×3 shaped recipes, completing the four utility-item recipe decisions from sections O and P.

**Small Backpack (9 shared player-bound slots):**
```text
L S L
L B L
L S L
```
`L` vanilla leather ×6; `S` vanilla string ×2; `B` vanilla bundle ×1. Output: one `moreminecrafts:small_backpack`. This is a genuine survival crafting recipe, not a knowledge-only grant.

**Large Backpack (54 shared player-bound slots):**
```text
D H D
D P D
D H D
```
`D` vanilla diamond ×6; `H` vanilla shulker shell ×2; `P` existing `moreminecrafts:backpack` ×1. Output: one `moreminecrafts:large_backpack`.

The intermediate **Backpack (27 slots)** remains as approved in section O (Small Backpack ×1, Chest ×1, Iron Ingot ×4); **Portable Furnace** remains Chest ×1, Furnace ×1, Iron Ingot ×4. All four recipe ingredient sets and layouts are now owner-approved. Implementation remains separate: validate registry IDs, data recipe codec and unlock conditions against the actual integration branch, craftability, equipment/shared-storage and furnace persistence tests, and quest attribution. Do not claim recipe JSON was added, PR merged or FUTURE quest flags activated by this documentation change.

Resume crafting XP Quest review after recipe implementation preparation; replace old dagger/greatsword crafting quests rather than delete slots, per section N.


## Q. XP Quest redesign — chapter 1 and chapter 2 drafts approved (2026-11-29)

**Authority:** owner approval on 2026-11-29 of the chapter 1 and chapter 2 drafts produced during the XP Quest redesign (rules: [XP Quest progression redesign amendment](../../../UI_ADVANCEMENT_INTEGRATION_APPROVED_2026-10-10.md#xp-quest-progression-redesign--chapters-branches-and-ordered-claiming--2026-11-29-owner-decisions-design-only)). This is a **design-decision log, not an implementation order**: no catalog, code, registration, test or live acceptance change was made. Quest IDs, exact tracker semantics and per-quest automated tests are decided at implementation; the registration rule (each quest registers only after its own automated test passes) still applies.

**How to read the tables.** "선행" is the quest that must be **claimed** before this one can be claimed (progress accumulates regardless). Quests whose source names an existing `xpq.` ID reuse that quest's objective; "축소" means the same idea with a smaller target; "K# 카운터 재사용" means the objective follows that Knowledge counter's condition. XP values are provisional allocations of the chapter budget by effort weight, in 50-XP units (largest remainder).

### Chapter 1 — 개막: 지상과 동굴 (budget 26,550 raw XP; clear reward 4,000)

| ID | 이름 | 목표 | 선행 | XP | 출처 |
|---|---|---|---|---:|---|
| C1 | 첫 나무 | 원목 10개 채굴 | - | 400 | 신규 |
| C2 | 작업대와 곡괭이 | 작업대와 나무 곡괭이 제작 | C1 | 400 | 신규 |
| C3 | 돌의 시대 | 돌 곡괭이와 돌 검 제작 | C2 | 600 | 신규 |
| C4 | 첫 용광로 | 철 주괴 8개 제련해 수거 | C3 | 950 | 신규(트래커 필요) |
| C5 | 철 곡괭이 | 철 곡괭이 제작 | C4 | 950 | 신규 |
| C6 | 철 방어구 | 철 방어구 한 벌 착용 | C5 | 1,150 | 신규(철 이상 판정 필요) |
| C7 | 심층암 광맥 | 심층암 광석 1개 채굴 | C6 | 1,150 | 신규 |
| F1 | 첫 수확 | 밀·당근·감자·비트 4종 수확 | C3 | 800 | 신규 |
| F2 | 집밥 | 케이크·쿠키·빵 등 5종 제작 | C3 | 800 | xpq.frm.composite_foods |
| F3 | 목장 시작 | 동물 20회 번식 | C3 | 800 | 신규(breed_200 축소) |
| F4 | 첫 동료 | 늑대와 고양이 길들이기 | C3 | 600 | 신규(tame_5 축소) |
| S1 | 첫 낚시 | 물고기 5마리 낚기 | C2 | 400 | 신규 |
| S2 | 민물 도감 | 민물 어종 4종 낚기 | S1 | 800 | xpq.fsh.freshwater_4 |
| S3 | 첫 판매 | 어부에게 물고기 1마리 판매 | S1 | 400 | xpq.fsh.first_sale |
| E1 | 지하 탐험가 | 덩굴 동굴과 점적석 동굴 진입 | C4 | 950 | 교체 승인된 xpq.exp.walk_10k (섹션 B) |
| E2 | 폐광의 흔적 | 폐광 상자 전리품 1회 | C4 | 600 | xpq.exp.mineshaft_loot |
| E3 | 지하 감옥 | 던전 상자 전리품 1회 | C4 | 600 | xpq.exp.dungeon_loot |
| E4 | 첫 보물상자 | 구조물 전리품 상자 첫 개봉 | C4 | 400 | xpq.exp.first_structure_loot |
| E5 | 광석 5종 채굴 | 서로 다른 광석 5종 채굴 | C5 | 750 | K1 카운터 재사용 |
| M1 | 새로운 광석 | MoreMinecrafts 광석 1개 채굴 | C6 | 600 | xpq.min.first_custom_ore |
| G1 | 지식의 시작 | Knowledge 10개 해금 | C5 | 750 | xpq.grw.knowledge_10 |
| G2 | 첫 연구 루트 | 연구 분야 루트 1개 구매 | C5 | 600 | 신규 |
| G3 | 첫 연구 | 루트가 아닌 연구 1레벨 구매 | G2 | 750 | xpq.grw.first_research |
| G4 | 장비 강화 | 강화 +5 장비 보유 | C5 | 950 | xpq.eqp.enhance_5 |
| G5 | 나만의 인챈트 | MoreMinecrafts 인챈트 장비 보유 | G4 | 950 | xpq.eqp.custom_enchant |
| K1 | 사냥 입문 | 적대 몹 25마리 처치 | C6 | 600 | 신규(hostile_100 축소) |
| K2 | 새로운 이웃 | MoreMinecrafts 적대 몹 5종 처치 | K1 | 950 | xpq.cmb.bestiary_5 |
| K3 | 백 마리 사냥 | 적대 몹 100마리 처치 | K2 | 1,150 | xpq.cmb.hostile_100 |
| X1 | 야영 준비 | 탐험용 침낭 제작 | C5 | 400 | xpq.cft.sleeping_bag |
| B1 | 첫 건축 | 블록 1,000개 설치 | C3 | 600 | xpq.bld.place_1000 |
| B2 | 건축 도감 | 서로 다른 블록 50종 설치 | B1 | 750 | xpq.bld.variety_50 |
| C8 | **다이아몬드 획득 (챕터 클리어 퀘스트)** | 다이아몬드 광석 채굴 | C7 | **4,000** | 신규 |

### Chapter 2 — 개막: 네더와 엔드 (budget 39,850 raw XP; clear reward 5,950)

_Amended 2026-11-29: the Nether biome visit quest (P6) was removed by the owner because it duplicates the approved late quest 네더의 비밀 (section G); its XP is redistributed across the other chapter 2 quests, so the chapter budget is unchanged._

| ID | 이름 | 목표 | 선행 | XP | 출처 |
|---|---|---|---|---:|---|
| N1 | 네더로 | 네더 차원 첫 진입 | - | 950 | 신규 |
| N2 | 요새의 상자 | 네더 요새 상자 전리품 1회 | N1 | 1,150 | xpq.dim.fortress_loot |
| N3 | 블레이즈 막대 | 블레이즈 막대 7개 획득 | N2 | 1,150 | 신규(blaze_rods_32 축소) |
| N4 | 엔더의 눈 | 엔더의 눈 12개 제작 | N3 | 1,400 | 신규 |
| N5 | 엔드 요새 | 엔드 요새(구조물) 진입 | N4 | 1,400 | 신규 |
| N6 | 엔드로 | 엔드 차원 첫 진입 | N5 | 1,400 | 신규 |
| A1 | 첫 양조 | 물약 1개 양조 | N3 | 950 | 신규 |
| A2 | 재료 수집 | 양조 재료 5종 획득 | N3 | 950 | xpq.alc.ingredients_all 축소 |
| A3 | 물약 도감 | 서로 다른 물약 5종 양조 | A1 | 1,150 | K64 카운터 재사용 |
| A4 | 투척 물약 | 투척 물약 양조 | A1 | 900 | K65 카운터 재사용 |
| A5 | 물약 강화 | 강화(II)판과 연장판 1쌍 양조 | A3 | 1,150 | 신규(enhanced_3 축소) |
| A6 | 상태 효과 체험 | 상태 효과 8종 경험 | A3 | 1,150 | xpq.alc.effects_16 축소 |
| P1 | 피글린 거래 | 피글린 물물교환 20회 | N1 | 1,150 | xpq.frm.barter_200 축소 |
| P2 | 보루 약탈 | 보루 상자 1종 전리품 | N1 | 900 | xpq.dim.bastion_all 축소 |
| P3 | 흑요석 비축 | 흑요석 64개 채굴 | N1 | 900 | xpq.min.obsidian_64 |
| P4 | 고대 잔해 | 고대 잔해 1개 채굴 | N2 | 1,400 | 신규 |
| P5 | 네더라이트 | 네더라이트 주괴 제작 | P4 | 1,400 | 신규 |
| Q1 | 엔더맨 사냥 | 엔더맨 15마리 처치 | N4 | 1,150 | K45 카운터 재사용 |
| Q2 | 블레이즈 사냥 | 블레이즈 20마리 처치 | N3 | 900 | 신규 |
| Q3 | 가스트 사냥 | 가스트 처치 | N3 | 1,150 | 신규 |
| G6 | 지식 20 | Knowledge 20개 해금 | N2 | 1,150 | xpq.grw.knowledge_20 |
| G7 | 일곱 갈래 | 7개 분야 루트 연구 모두 구매 | N2 | 1,150 | xpq.grw.seven_roots |
| G8 | 첫 T2 연구 | T2 연구 1레벨 구매 | G7 | 1,400 | xpq.grw.first_t2 |
| G9 | 강화 +10 | 강화 +10 장비 보유 | N2 | 1,400 | xpq.eqp.enhance_10 |
| G10 | 마법부여대 | 책장 15개 이상의 마법부여대에서 마법부여 1회 | N2 | 900 | xpq.cft.enchanting_30 재작성(레벨 제거 반영) |
| G11 | 다이아 장비 | 다이아몬드 방어구 한 벌 착용 | N2 | 1,400 | 신규 |
| G12 | 책 옵션 | 책 옵션 첫 적용 | G9 | 1,150 | 신규 |
| G13 | 인챈트 트리 | 인챈트 스킬 트리 노드 1개 구매 | N2 | 900 | 신규 |
| V1 | 주민 거래 | 주민 거래 30회 | N2 | 900 | K61 카운터 재사용 |
| E1 | 구조물 탐방 | 서로 다른 구조물 5곳 방문 | N1 | 900 | K60 카운터 재사용 |
| N7 | **엔더 드래곤 처치 (챕터 클리어 퀘스트)** | 엔더 드래곤 처치 | N6 | **5,950** | 신규 |

### Implementation notes and open items

- **New trackers needed** (non-exhaustive): smelted-output collection, iron-or-better armor worn, blaze rod gain, Eye of Ender crafting, stronghold structure entry, dimension entry, Nether biome visits, Ender Dragon kill, first Book Option application.
- **Level rule.** `xpq.cft.enchanting_30` (30 levels) conflicts with the 2026-11-29 decision that levels are no longer a cost unit; chapter 2 restates it as one enchantment at an enchanting table with 15+ bookshelves.
- **Knowledge counters.** Counters stop at the largest target; objectives that reuse one need a matching "count"-style tracker.
- **Open: placement of vanilla End City exploration.** It belongs to neither chapter 1 nor chapter 2; its chapter is not decided here.


## R. XP Quest redesign — chapter 3 (End exploration) approved, chapter 7 added, budgets (2026-11-29)

**Authority:** owner approval on 2026-11-29. Design-decision log only; no catalog, code, registration, test or live acceptance change. Quest IDs, tracker semantics and per-quest tests are decided at implementation.

### Chapter list and budgets (provisional)

| 챕터 | 내용 | 예산 (raw XP) | 클리어 보상 (15%) |
|---|---|---:|---:|
| 1 | 개막: 지상과 동굴 | 26,550 | 4,000 |
| 2 | 개막: 네더와 엔드 | 39,850 | 5,950 |
| 3 | 엔드 탐험 | 36,200 | 5,450 |
| 4 | 지상 거대 구조물 | 62,250 | 9,350 |
| 5 | T2 획득 (하늘·시련·고대 도시) — renamed 2026-11-29, see section U | 62,200 | 9,350 |
| 6 | 보스 시련 (swapped 2026-11-29, section W) | 51,850 | 7,800 |
| 7 | 고대 투기장 (swapped 2026-11-29, section W) | 28,950 | 4,350 |

Chapters 1–2 are the vanilla opening (about 25% of current-systems demand); chapters 3–7 share the remainder plus T2 regrowth (241,450 in total). **Chapter 7 ("정점") is new** and collects the vanilla bosses other than the dragon (Wither, Warden, Elder Guardian, raids, twin bosses, Dragon rematch); its quest draft is not written yet. T3/T4 content has no budget (deferred). Chapter 3 includes a **12,000 reserve for the concept-only ST-06 to ST-10 End structures**, held back until they exist.

### Chapter 3 — 엔드 탐험 (budget 36,200: clear 5,450, FUTURE reserve 12,000, published pool 18,750)

| ID | 이름 | 목표 | 선행 | XP | 출처 |
|---|---|---|---|---:|---|
| E1 | 게이트웨이 | 엔드 게이트웨이를 통과해 외곽 엔드 섬 도착 | - | 800 | 신규(트래커 필요) |
| E2 | 코러스 과일 | 코러스 과일 4개 획득 | E1 | 600 | 신규 |
| E3 | 코러스 순간이동 | 코러스 과일을 먹고 순간이동 3회 성공 | E2 | 800 | 신규(섭취 트래커 필요; 성공한 순간이동만 인정) |
| E4 | 엔드 시티 입성 | 엔드 시티 첫 진입 | E3 | 950 | xpq.dim.end_cities_3 축소 |
| E5 | 엔드 보물 | 엔드 시티 상자 전리품 1회 | E4 | 950 | xpq.dim.end_city_loot_10 축소 |
| E6 | 셜커 껍데기 | 셜커 껍데기 2개 획득 | E5 | 950 | 신규 |
| R1 | 드래곤 알 | 드래곤 알 획득 | E1 | 950 | 신규 |
| R2 | 엔드 크리스탈 | 엔드 크리스탈 제작 | E1 | 600 | 신규 |
| T1 | 세 도시 | 서로 다른 엔드 도시 3곳 진입 | E4 | 950 | xpq.dim.end_cities_3 (승인된 원안) |
| T2 | 셜커 사냥 | 셜커 5마리 처치 | E4 | 800 | 신규 |
| T3 | 엔드 함선 | 엔드 함선 진입 | E4 | 800 | 신규(구조물 진입 트래커) |
| T4 | 도시 약탈 | 서로 다른 엔드 도시 상자 4개 전리품 | E4 | 1,100 | xpq.dim.end_city_loot_10 축소 |
| U1 | 큰 배낭 | 큰 배낭 제작 | E6 | 1,100 | 신규(제작 퀘스트) |
| U2 | 셜커 상자 | 셜커 상자 제작 | E6 | 600 | 신규 |
| V1 | 첫 활공 | 겉날개로 500블록 활공 | E7 | 800 | K57 카운터 축소 |
| V2 | 로켓 비행 | 폭죽 로켓으로 겉날개 가속 비행 | V1 | 600 | 신규 |
| Y1 | 연구 10 | 서로 다른 연구 노드 10개 보유 | E4 | 950 | xpq.grw.research_10 |
| Y2 | 지식 35 | Knowledge 35개 해금 | E4 | 950 | xpq.grw.knowledge_35 |
| Y3 | 강화 +15 | 강화 +15 장비 보유 | E4 | 950 | 신규 |
| Y4 | 첫 장신구 | 장신구 1개 장착 | E4 | 800 | 신규 |
| Y5 | 네더라이트 장비 | 네더라이트 검 또는 곡괭이 제작 | E4 | 950 | 신규 |
| Y6 | 인챈트 다섯 | 인챈트 스킬 트리 노드 5개 구매 | E4 | 800 | 신규 |
| E7 | **엘리트라 획득 (챕터 클리어 퀘스트)** | 엔드 함선에서 엘리트라 획득 | E6 | **5,450** | 신규 |

### Owner decisions recorded with chapter 3

- **E3 is chorus-fruit teleporting** (replacing a meaningless End-biome visit objective); only successful teleports count.
- **Large Backpack is an ordinary crafting quest.** The earlier idea of using it to fill the deleted `xpq.dim.shulker_boxes` slot is dropped: the roster size is no longer fixed, so no replacement is owed and that quest stays deleted (sections G and H).
- **The growth branch stays as drafted.** Concern that it refunds XP spent on growth is accepted for now and is a live-validation item.
- **Item rewards are deferred.** No quest in chapters 1–3 has an item reward yet; assignment is a later task under the approved reward direction.
- **Open:** the quest drafts for chapters 4–7.

## S. XP Quest chapter 4 — direction so far (2026-11-29, chapter draft not yet approved)

**Authority:** owner statements on 2026-11-29 while the chapter 4 (large overworld structures) draft was under review. Design-decision log only; the chapter 4 quest table was approved later the same day and is recorded in section T.

- **Entry scope.** The chapter's "enter a large structure" step covers **all large structures**, not the ST-01 Pyramid alone, so the core path never depends on one rare structure. The exact structure list and each structure's conquest condition are still open.
- **Finding the Pyramid: guide, do not retune.** The approved ST-01 cartographer map trade (level 4, 50% appearance, 16 emeralds + 1 compass) is **left unchanged**. Instead, the quest's own tooltip description tells the player that explorer maps can be obtained **from cartographers and from bounty contracts**. No probability change, no pity rule and no quest-reward map are adopted.
- **Tooltip content rule.** The text lists only the routes that exist at release, and notes that whether a given cartographer sells the map varies from villager to villager (the 50% roll is made once per villager), so the player knows to try another cartographer instead of assuming a fault.
- **Open:** the large-structure list and conquest conditions; the details of the bounty-contract map reward (approved only as a direction in the authority index); the rest of the chapter 4 draft.


## T. XP Quest redesign — chapter 4 (large overworld structures) approved (2026-11-29)

**Authority:** owner approval on 2026-11-29 of the chapter 4 draft (core path, branches and the reserve), with the revised structure scope of section S. Design-decision log only; no catalog, code, registration, test or live acceptance change. This section supersedes the "not yet approved" status of the chapter 4 table in section S.

**Budget:** 62,250 raw XP = clear reward 9,350 + published pool 52,900. *Amended 2026-11-29:* the 6,000 reserve for the ST-04 Spider Colony is **released** because the owner is deleting that structure; the pool grew from 46,900 to 52,900 and every published quest was re-allocated with the same effort weights (about +12.8%), so the chapter total is unchanged.

**Large-structure list:** ST-01 Colossal Pyramid, ST-03 Pillager Headquarters, Woodland Mansion. Entry credit follows the approved rule (actual entry inside the generated structure). The Pillager Headquarters options activate when a map route (cartographer trade or bounty contract) is implemented; until then the Pyramid and the Mansion satisfy the same quests.

| ID | 이름 | 목표 | 선행 | XP | 출처 |
|---|---|---|---|---:|---|
| M1 | 첫 거래 | 주민과 거래 1회 | - | 900 | 신규 |
| M2 | 지도꾼 육성 | 주민을 지도꾼으로 육성해 레벨 4 달성 | M1 | 1,800 | 신규(주민 레벨 트래커 필요) |
| M3 | 탐험가 지도 | 거대 구조물 지도 1장 획득 (피라미드·대저택·본거지 중 아무거나. 본거지 지도는 경로 구현 후 활성화) | M2 | 1,800 | 신규(지도 획득 트래커) |
| M4 | 거대 구조물 입성 | 거대 구조물 3종(피라미드·본거지·대저택) 중 1곳 진입 (본거지는 경로 구현 후 활성화) | M3 | 2,050 | 신규(구조물 진입 트래커) |
| M5 | 수호자들 | 입성한 구조물 안에서 몬스터 3종 처치 | M4 | 2,050 | 신규 |
| V1 | 다섯 문화의 마을 | 평원·사막·사바나·설원·타이가 마을 각각 방문 | M1 | 1,800 | xpq.exp.villages_5 (섹션 B 승인) |
| V2 | 직업 다섯 | 서로 다른 직업 주민 5종과 거래 | M1 | 1,500 | xpq.frm.professions_10 축소 |
| V3 | 달인과의 거래 | 숙련도 Master 주민과 거래 | V2 | 1,800 | xpq.frm.master_trade |
| V4 | 습격 첫 승리 | 습격 1회 승리 | M1 | 1,500 | 신규(raids_3 축소) |
| V5 | 습격 연전 | 습격 3회 승리 | V4 | 2,050 | xpq.cmb.raids_3 |
| V6 | 파괴수 사냥 | 파괴수 5마리 처치 | V4 | 2,050 | xpq.cmb.ravagers_5 |
| V7 | 마을의 영웅 | 마을의 영웅 효과 획득 | V4 | 1,800 | 신규 |
| B1 | 첫 현상금 | 현상금 계약 1건 수락 | M1 | 1,200 | 신규(현상금 시스템 연동) |
| B2 | 현상금 사냥꾼 | 현상금 계약 3건 완료 | B1 | 1,800 | 신규 |
| W1 | 대저택 지도 | 삼림 대저택 탐험가 지도 구입 | M3 | 1,800 | 신규 |
| W2 | 대저택 입성 | 삼림 대저택 진입 | W1 | 2,050 | 신규(구조물 진입) |
| W3 | 구조물 열다섯 | 서로 다른 구조물 15종 진입 | M4 | 2,350 | xpq.exp.structures_15 |
| P1 | 왕실 상자들 | 피라미드 상자 3개 전리품 | M4 | 1,800 | 신규 |
| P2 | 신전 약탈 | 사막 피라미드와 정글 신전 각각 전리품 | M4 | 1,500 | xpq.exp.temples |
| H1 | 산적 소탕 | 산적 계열 몹 20마리 처치 | M4 | 2,050 | xpq.cmb.bandits_20 (본거지 몹 여부 검증 필요) |
| C1 | 동굴 거주자 | 동굴 몹 6종 각각 처치 | M2 | 1,800 | xpq.cmb.cave_dwellers (섹션 A 승인) |
| C2 | 몬스터 도감 10 | MoreMinecrafts 몬스터 10종 처치 | M2 | 1,800 | xpq.cmb.bestiary_10 |
| C3 | 몬스터 도감 25 | 서로 다른 몬스터 25종 처치 | C2 | 2,350 | xpq.cmb.bestiary_25 |
| C4 | 서식지 탐방 | 다섯 서식지 그룹 각각 지정 바이옴에서 처치 | C2 | 2,350 | xpq.cmb.habitats_5 (섹션 A 승인) |
| O1 | 전초기지 약탈 | 약탈자 전초기지 상자 전리품 | M3 | 1,500 | 신규 |
| G1 | 강화 +20 | 강화 +20(최대) 장비 보유 | M4 | 2,050 | 신규 |
| G2 | 연구 20 | 서로 다른 연구 노드 20개 보유 | M4 | 1,800 | 신규 |
| G3 | 지식 50 | Knowledge 50개 해금 | M4 | 1,800 | 신규 |
| G4 | 장신구 셋 | 장신구 3개 동시 장착 | M4 | 1,800 | 신규 |
| X | **거대 구조물 정복 (챕터 클리어 퀘스트)** | 정복 조건 중 하나: 피라미드 왕실 상자 개봉 / 삼림 대저택 에보커 처치 / 약탈자 본거지 사령관 건물 상자 개봉(본거지는 경로 구현 후 활성화) | M5 | **9,350** | 신규 |

### Notes
- Quest IDs, trackers and per-quest tests are decided at implementation; the registration rule still applies.
- **New trackers needed** (non-exhaustive): villager level, map acquisition, structure entry (Pyramid, Headquarters, Mansion), bounty contract accept and complete, Hero of the Village, first raid win, structure-qualified monster kills.
- **To verify:** whether `xpq.cmb.bandits_20` counts only Headquarters mobs, and the cartographer level at which vanilla sells the Woodland Explorer Map.
- **Open:** details of the bounty-contract map reward and when to design them (approved only as a direction); item rewards; chapters 5 to 7 drafts.


## U. XP Quest chapter 5 is organized by goal — T2 acquisition (2026-11-29, owner decision)

**Authority:** owner decision on 2026-11-29 (option B). Design-decision log only; the chapter 5 quest table was approved later the same day and is recorded in section V.

- **Chapter 5 is the T2 acquisition chapter, organized by player goal rather than by region.** It gathers the places where T2 materials come from: the sky islands (Sky Feather, Gale Shard), the Trial Chambers (Breeze Rods; Eye of the Typhoon and Heart of Thunder from vaults), the Ancient City and the ST-01 Tomb Guardian (Ancient Heart), the Etherium chain (ore, shard, ingot), and the crafting of the T2 weapons. It replaces the earlier region-only "Sky and T2" chapter.
- **Budget unchanged:** 62,200 raw XP, clear reward 9,350 (the figures of section R).
- **Chapter 6** keeps the name "지하 시련" for now; its content (ST-05 Ancient Colosseum and deeper underground content) and its budget share are **open**, because the Trial Chambers and the Ancient City move to chapter 5.
- Quests for T2 weapons that depend on unbuilt content (Flame Sword and Flowing Water Sword need unbuilt bosses; Dark Energy Staff is deferred) stay FUTURE reserve.


## V. XP Quest redesign — chapter 5 (T2 acquisition) approved; pacing principle and deferred final audit (2026-11-29)

**Authority:** owner approval on 2026-11-29. Design-decision log only; no catalog, code, registration, test or live acceptance change.

### Chapter 5 — T2 획득 (budget 62,200 raw XP: clear 9,350, FUTURE reserve 10,000, published pool 42,850)

The first-core quest C4 is a **branch**, not part of the core path, so a chance-based drop (5% / 5% / 3%) never blocks the chapter; the core path ends C1 → C2 → C3 → clear.

| ID | 이름 | 목표 | 선행 | XP | 출처 |
|---|---|---|---|---:|---|
| C1 | 이더리움 광석 | 이더리움 광석 채굴 | - | 1,300 | 신규 |
| C2 | 이더리움 파편 | 이더리움 광석을 제련해 파편 획득 | C1 | 1,100 | 신규 |
| C3 | 이더리움 주괴 | 이더리움 주괴 제작 (파편·티타늄 주괴·미스릴·네더라이트 주괴·금·다이아) | C2 | 1,750 | 신규 |
| M1 | 티타늄 주괴 | 티타늄 주괴 제작 | C1 | 1,100 | 신규 |
| M2 | 광석 조사 | MoreMinecrafts 광석 4종 채굴 | C1 | 1,100 | xpq.min.custom_ore_survey |
| M3 | 심층의 광맥 | 네 MM 광석의 심층암 변종 4종 채굴 | M2 | 1,300 | xpq.min.deepslate_custom |
| M4 | 아다만티움 | 아다만티움 주괴 제작 | C1 | 1,300 | 신규 |
| S1 | 하늘로 | 하늘섬에 처음 착지 | C2 | 1,100 | 신규(하늘섬 영역 트래커) |
| S2 | 부유 유적 | 부유 유적 진입 | S1 | 1,300 | 신규(구조물 진입) |
| S3 | 천공 신전 | 천공 신전 진입 | S2 | 1,300 | 신규(구조물 진입) |
| S4 | 하늘 탑 입성 | 공중 시련탑 진입 | S3 | 1,300 | 신규(구조물 진입) |
| S5 | 하늘의 금고 | 하늘 탑 금고 1곳 개방 | S4 | 1,500 | 신규 |
| S6 | 천공의 깃털 | 천공의 깃털 2개 획득 | S2 | 1,500 | 신규(획득 경로 검증 후 공개: VERIFY) |
| S7 | 하늘 몬스터 | 하늘 몬스터 3종 처치 | S1 | 1,300 | 신규(SKY-MOB 그룹 C) |
| K1 | 시련의 방 | 일반 시련 금고 서로 다른 5개 개방 | C3 | 1,300 | xpq.dim.trial_vaults_5 |
| K2 | 브리즈 사냥 | 브리즈 10마리 처치 | C3 | 1,100 | xpq.cmb.breeze_10 |
| K3 | 불길한 금고 | 불길한 시련 금고 서로 다른 5개 개방 | K1 | 1,750 | xpq.dim.ominous_vaults_5 |
| A1 | 고대 도시 | 고대 도시 서로 다른 상자 3곳 전리품 | C3 | 1,500 | xpq.dim.ancient_city_loot |
| A2 | 무덤 수호자 | ST-01 무덤 수호자 처치 | C3 | 1,750 | 신규(ST-01 보스) |
| C4 | 첫 코어 | 원소 코어 1종 첫 획득 (태풍의 눈·천둥의 심장·고대의 심장 중 하나) — 분기 | C3 | 1,700 | 신규(코어 획득 트래커; 제작법 해금과 연동) |
| W5 | 돌풍 파편 | 돌풍 파편 제작 | C3 | 1,500 | 신규 |
| W1 | 바람 활 | 바람 활 제작 | X | 1,500 | 신규 |
| W2 | 바람을 가르는 검 | 바람을 가르는 검 제작 | X | 1,500 | 신규 |
| W3 | 대지의 철퇴 | 대지의 철퇴 제작 (헤비 코어 필요: 구현 단계 확인) | X | 1,500 | 신규 |
| W4 | 번개의 검 | 번개의 검 제작 | X | 1,500 | 신규 |
| T1 | T2 강화 | T2 무기 강화 +5 | X | 1,300 | 신규 |
| T2 | T2 인챈트 | T2 무기에 인챈트 스킬 트리 노드 3개 구매 | X | 1,300 | 신규 |
| T3 | 원소 스킬 | T2 무기 우클릭 액티브 스킬 10회 사용 | X | 1,300 | 신규 |
| T4 | 깃털 부적 | 깃털 부적 제작 | W5 | 1,300 | 신규 |
| G1 | T2 연구 다섯 | T2 연구 5개 보유 | C4 | 1,300 | 신규 |
| G2 | T3 연구 | T3 연구 1레벨 구매 | C4 | 1,500 | 신규 |
| X | **첫 T2 무기 제작 (챕터 클리어 퀘스트)** | T2 무기 아무거나 1종 제작 (바람 활은 원소 코어가 필요 없어 확률 드롭 없이 가능) | C3 | **9,350** | 신규 |

**FUTURE reserve (10,000):** Flame Sword and Flowing Water Sword (their bosses are unbuilt), the three flying mobs, the Floating Jellyfish, and the deferred Dark Energy Staff.

**Notes.** The Etherium Ingot recipe needs an Etherium Shard, Titanium Ingot, Mythril, Netherite Ingot, Gold Ingot and Diamond (not Adamantium, which is a Flame Sword ingredient). The Earth Mace needs a vanilla Heavy Core, which is believed to be a rare ominous-vault reward and must be verified at implementation. The Sky Tower vault loot audit records that tower vaults do not yet give Sky Feathers or Gale Shards; S6 stays VERIFY until the route works. New trackers include Etherium, sky island region, structure entry, vault opening, core acquisition and weapon crafting. **Open:** the content and budget share of chapter 6 and the matching adjustment of chapters 6 and 7.

### Pacing principle and deferred final audit (owner direction)

- **Intended pacing:** early quests clear fast; later quests take progressively more time and pay larger rewards.
- **Finding to act on:** even allowing that Etherium is hard to find, chapter 5 still reads like chapter 1 in style (mostly "obtain or craft X"). The owner flagged that this is **not specific to chapter 5** and applies to other chapters and quest items too.
- **Deferred:** at the **final audit**, the agent must remind the owner and ask for a **quest-direction revision** across all chapters and items, checking that quest style escalates with the chapter (longer, multi-step, skill- or challenge-based objectives rather than the same obtain/craft shape). No quest style change is made now.

## W. XP Quest redesign — chapters 6 and 7 approved, Spider Colony removed, final-audit checklist (2026-11-29)

**Authority:** owner approval on 2026-11-29. Design-decision log only; no catalog, code, registration, test or live acceptance change. Quest IDs, trackers and per-quest tests are decided at implementation.

### Owner decisions
- **Chapters 6 and 7 swap content.** Chapter 6 is now **"보스 시련"** (vanilla bosses with effort-based challenge) and chapter 7 is **"고대 투기장"** (the ST-05 ladder, the only boss designed for T2-level difficulty). The Warden is **not** a boss fight (it is easy to kill) and is only a small branch. The approved budgets are unchanged (chapter 6: 51,850; chapter 7: 28,950).
- **Chapter 7 is entirely VERIFY** until ST-05 generates in worldgen, has a map route and passes live validation; being last, it never blocks an earlier chapter.
- **ST-04 Spider Colony is removed from quest planning** (the owner is deleting it). Its 6,000 reserve in chapter 4 was released and re-allocated across chapter 4's published quests (see section T). The structure documents themselves are not changed by this log.
- **No extra challenge conditions are added to chapter 6 now.** The concerns below go to the final audit.

### Chapter 6 — 보스 시련 (budget 51,850: clear 7,800, published pool 44,050)

| ID | 이름 | 목표 | 선행 | XP | 출처 |
|---|---|---|---|---:|---|
| P1 | 위더의 재료 | 위더 스켈레톤 해골 3개 획득 | - | 2,000 | xpq.cmb.wither_skulls_3 |
| P2 | 위더 처치 | 위더 처치 | P1 | 3,950 | xpq.boss.wither |
| P3 | 신호기 | 4단계 신호기 피라미드를 세우고 신호기 활성화 | P2 | 3,950 | 신규(장기 건설 과제) |
| P4 | 불길한 습격 | 불길한 징조 III 이상 습격 승리 | P3 | 5,900 | xpq.boss.omen_raid |
| B1 | 쌍둥이 보스 | 엔더 드래곤과 위더 모두 처치 | P2 | 2,650 | xpq.boss.twin_bosses |
| B2 | 해저 신전 공략 | 해저 신전 1곳 공략(엘더 가디언 전멸) | P2 | 3,950 | xpq.boss.monument_clear [VERIFY] |
| B3 | 엘더 가디언 | 엘더 가디언 처치 | B2 | 1,950 | xpq.boss.elder_guardian |
| B4 | 신전 정복자 | 서로 다른 해저 신전 3곳 공략 | B2 | 5,900 | xpq.boss.monuments_3 [VERIFY, 시간 소모 큼] |
| B5 | 습격 연승 | 불길한 징조 습격 3회 승리 | P4 | 5,250 | 신규(챌린지) |
| B6 | 수호자의 잠 | 워든 처치 | P2 | 1,950 | xpq.boss.warden (쉬워서 분기로 강등) |
| G1 | T2 강화 +15 | T2 무기 강화 +15 | P2 | 3,300 | 신규 |
| G2 | T3 연구 다섯 | T3 연구 5레벨 구매 | P2 | 3,300 | 신규 |
| X | **재소환된 엔더 드래곤 처치 (챕터 클리어 퀘스트)** | 재소환된 엔더 드래곤 처치 | P4 | **7,800** | xpq.boss.dragon_rematch |

### Chapter 7 — 고대 투기장 (budget 28,950: clear 4,350, published pool 24,600; all VERIFY)

| ID | 이름 | 목표 | 선행 | XP | 출처 |
|---|---|---|---|---:|---|
| K1 | 투기장 입성 | 고대 투기장 진입 [VERIFY] | - | 1,500 | 신규(ST-05) |
| K2 | 첫 라운드 | 1라운드 클리어 | K1 | 1,500 | 신규 |
| K3 | 변칙의 라운드 | 3라운드(특수 혼합) 클리어 | K2 | 2,000 | 신규 |
| K4 | 정예의 시험 | 5라운드(정예) 클리어 | K3 | 2,500 | 신규 |
| K6 | 불길한 금고 | 투기장 중앙 불길한 금고 개방 | K2 | 2,000 | 신규 |
| K7 | 한 명도 쓰러지지 않고 | 탈락·사망 없이 7라운드 완주 | K4 | 3,500 | 신규(챌린지) |
| K8 | 시간과의 싸움 | 시작 후 30분 안에 7라운드 완주 | K4 | 3,500 | 신규(챌린지) |
| K9 | 홀로 | 혼자서 7라운드 완주 | K4 | 4,050 | 신규(챌린지) |
| K10 | 연승 | 서로 다른 시도 3회 완주(65분 대기) | K4 | 4,050 | 신규(챌린지, 시간 소모 큼) |
| X | **불멸의 검투사 처치 (챕터 클리어 퀘스트)** | 투기장 7라운드 보스(불멸의 검투사) 처치 | K4 | **4,350** | 신규(ST-05 R7) |

The 65-minute trial limit and 65-minute cooldown come from the ST-05 authority; the 30-minute target of K8 is a provisional figure.

### Final-audit checklist (deferred by the owner)
At the final audit the agent must raise each item with the owner:
1. **Quest style and pacing.** Do later chapters escalate in time, effort and challenge (section V)? Chapter 5 and others still read like chapter 1.
2. **Vanilla bosses may be easy at T2 gear.** Chapter 6 difficulty rests on construction and repeated effort (Beacon, three monuments, raid streaks); consider timed or conditional challenges.
3. **Chapter 7 XP is withheld until ST-05 is verified**, so total XP supply is lower until then.
4. **Overlap with vanilla gameplay** in quests such as stealth, bow or mace skill goals and generic growth quests.
5. **Item rewards** for chapters 1 to 7 are not assigned yet (deferred by the owner).
6. **Tracker work list** and the verification items recorded in each chapter's notes.
