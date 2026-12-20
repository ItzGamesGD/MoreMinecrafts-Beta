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
| U1 | 큰 배낭 | 큰 배낭 제작 | E6 | 1,100 | xpq.cft.backpack_large (ID 통합) |
| U2 | 셜커 상자 | 셜커 상자 제작 | E6 | 600 | 신규 |
| V1 | 첫 활공 | 겉날개로 500블록 활공 | E7 | 800 | K57 카운터 축소 |
| V2 | 로켓 비행 | 폭죽 로켓으로 겉날개 가속 비행 | V1 | 600 | 신규 |
| Y1 | 연구 10 | 서로 다른 연구 노드 10개 보유 | E4 | 950 | xpq.grw.research_10 |
| Y2 | 지식 35 | Knowledge 35개 해금 | E4 | 950 | xpq.grw.knowledge_35 |
| Y3 | 강화 +15 | 강화 +15 장비 보유 | E4 | 950 | xpq.eqp.enhance_15 (ID 통합) |
| Y4 | 첫 장신구 | 장신구 1개 장착 | E4 | 800 | xpq.eqp.accessory_first (ID 통합) |
| Y5 | 네더라이트 장비 | 네더라이트 검 또는 곡괭이 제작 | E4 | 950 | xpq.cft.netherite_tools와 관련(목표 차이는 구현 시 조정) |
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
| V6 | 파괴수 사냥 | 파괴수 3마리 처치 | V4 | 2,050 | xpq.cmb.ravagers_5 (섹션 E: 5→3 감소) |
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
| G1 | 강화 +20 | 강화 +20(최대) 장비 보유 | M4 | 2,050 | xpq.eqp.enhance_20 (ID 통합) |
| G2 | 연구 20 | 서로 다른 연구 노드 20개 보유 | M4 | 1,800 | xpq.grw.research_25 (ID 통합, 목표 20으로 조정) |
| G3 | 지식 50 | Knowledge 50개 해금 | M4 | 1,800 | xpq.grw.knowledge_50 (ID 통합) |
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
| C4 | 첫 코어 | 원소 코어 1종 첫 획득 (태풍의 눈·천둥의 심장·고대의 심장 중 하나) — 분기 | C3 | 1,700 | xpq.eqp.first_t2_core (ID 통합) |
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
| G2 | T3 연구 | T3 연구 1레벨 구매 | C4 | 1,500 | xpq.grw.first_t3 (ID 통합) |
| X | **첫 T2 무기 제작 (챕터 클리어 퀘스트)** | T2 무기 아무거나 1종 제작 (바람 활은 원소 코어가 필요 없어 확률 드롭 없이 가능) | C3 | **9,350** | xpq.eqp.first_t2_weapon (ID 통합) |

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
| G2 | T3 연구 다섯 | T3 연구 5레벨 구매 | P2 | 3,300 | xpq.grw.t3_5와 통합 검토(목표 차이 조정) |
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

## X. XP Quest redesign — old catalog reconciliation approved (2026-11-29)

**Authority:** owner approval ("전체 승인") on 2026-11-29 of the reconciliation of the 200-quest catalog with the seven chapter rosters (sections Q to W). Design-decision log only; no catalog, code, registration, test or live acceptance change.

### Approved decisions
- **V1.** Chapter 4's Ravager quest is **3 kills** (section E), not 5.
- **V2.** Quests that the rosters called "new" but that already exist in the catalog **reuse the old quest IDs** (listed as DUP below and noted in the chapter tables); where objectives or targets differ, the new roster's parameters win and the difference is settled at implementation (identifiers that contain a count need a migration review).
- **V3.** The 11 owner-approved replacement objectives (REP) take the chapter slots listed below.
- **V4.** The long lifetime counters (LIFE) are collected in a **chapter 6 "누적 기록" branch**, as ladders by category (for example ore 1,000 → 5,000 → 20,000); the first rung of each ladder hangs under chapter 6's Wither quest (P2). Counters accumulate from the start of play; claiming follows the ladder order.
- **V5 (agent default under "전체 승인").** The approved chapter budgets are **unchanged for the base rosters**; each added quest keeps its **provisional old XP** on top, so the total quest XP is about **414,000 raw XP** (base 307,800 including reserves, plus 106,500 for the added REP, PLC, LIFE and VER quests). Per-quest XP rebalancing is a final-audit item.
- **V6.** Quests marked FUTURE only because their feature was unbuilt when the catalog was written (auto farm, portable furnace, large backpack, mining drill, potion injector, gauntlet, mob capture, accessories) are re-classed as **NOW pending tests** (they still register only after their own automated test passes). Tactical ammunition (no code), the full seven-weapon T2 arsenal (two bosses unbuilt) and the two T3 Special quests stay FUTURE. Mob-capture quests also depend on the unresolved Knowledge K51 gate.
- **Deletions are final.** The 9 deleted quests need no replacement: the roster size is no longer fixed, which supersedes the "replace, do not delete" rule of section N.
- **Parent assignment.** Added branch quests attach to the core node named in "제안 위치"; the exact parent chain is completed during implementation preparation.
- **Not placed now:** the 5 final-audit (AUD) quests and the 14 fishing quests (section M review is on hold).

### Resulting roster size
Base rosters 171 quests, plus REP 11, PLC 47, LIFE 24 and VER 14 = **about 267 quests** (not counting 14 held fishing quests, 4 FUTURE and 5 audit quests). This is **above the working target of about 200 quests**; trimming is a final-audit item.

### Additions to the final-audit checklist
7. Roster size (about 267) versus the working target of about 200.
8. Rebalance per-quest XP for the added quests and confirm the total (about 414,000) against XP demand.
9. Complete parent assignment for every added branch quest.
10. Decide the 5 audit quests (long-range shots, mace smashes, block-placement counts) and resume the fishing review.

### Disposition of the 141 old quests not placed in sections Q to W

| 코드 | 기존 ID | 티어 | XP | 목표 | 제안 위치 | 비고 |
|---|---|---|---:|---|---|---|
| AUD | bld.place_10000 | MID | 500 | 블록 10,000개 설치 | 최종 감사 | 블록 설치 수 재설계 미결(섹션 4장 초안 때 지적) |
| AUD | bld.place_200000 | ENDGAME | 3,150 | 블록 200,000개 설치 | 최종 감사 | 블록 설치 수 재설계 미결 |
| AUD | bld.place_50000 | LATE | 1,100 | 블록 50,000개 설치 | 최종 감사 | 블록 설치 수 재설계 미결 |
| AUD | cmb.long_shot_25 | MID_LATE | 850 | 30블록 이상 거리에서 활/석궁으로 적대 몹 25마리 처치 | 5장 또는 최종 감사 | 바닐라 겹침 우려(최종 감사 항목 4) |
| AUD | cmb.mace_smash_10 | MID_LATE | 750 | 철퇴 낙하 공격(smash)으로 적대 몹 10마리 처치 | 5장 또는 최종 감사 | 바닐라 겹침 우려 |
| DEL | boss.warden_3 | ENDGAME | 3,150 | 워든 3마리 처치 | - | 섹션 H 삭제 승인 |
| DEL | cmb.dagger_100 | MID | 500 | 단검으로 적대 몹 100마리 처치 | - | 섹션 D 삭제 승인 |
| DEL | cmb.greatsword_100 | MID | 500 | 대검으로 적대 몹 100마리 처치 | - | 섹션 D 삭제 승인 |
| DEL | cmb.mm_arms | EARLY | 250 | 단검과 대검으로 각각 적대 몹 1마리 처치 | - | 섹션 F 삭제 승인 |
| DEL | cmb.netherite_blades | LATE | 1,100 | 네더라이트 단검과 네더라이트 대검으로 각각 적대 몹 처치 | - | 섹션 F 삭제 승인 |
| DEL | cft.all_daggers | MID | 500 | 나무·돌·구리·철·금·다이아몬드·네더라이트 단검 7종 제작 | - | 섹션 N: 기존 목표 거부. 슬롯 유지 규칙은 로스터 고정 해제로 소멸 → 확인 필요 |
| DEL | cft.all_greatswords | LATE | 1,100 | 대검 7종 전부 제작 | - | 섹션 N: 위와 같음 |
| DEL | dim.shulker_boxes | LATE | 1,000 | 셜커 상자 서로 다른 색 4종 제작 | - | 섹션 G 삭제 승인(큰 배낭 제작이 3장에 별도 존재) |
| DEL | min.pickaxe_5000 | MID_LATE | 700 | 곡괭이 내구도 5,000 사용 | - | 섹션 I 삭제 승인 |
| DUP | cmb.elemental_skills | LATE | 1,250 | T2 액티브 스킬 5종 각각 적중 | 5장 T3(원소 스킬 10회) | 같은 목표. ID 통합 |
| DUP | cft.backpack_large | MID | 500 | 대형 배낭 획득 | 3장 U1 큰 배낭 | 같은 목표. ID 통합 |
| DUP | cft.mm_metallurgy | LATE | 1,350 | 티타늄 주괴·텅스텐 주괴·미스릴·에테리움·아다만티움 주괴 각 획득 | 5장 광물 분기(M1·M4 등) | 같은 목표 일부. ID 통합 검토 |
| DUP | cft.netherite_tools | LATE | 1,100 | 네더라이트 검·곡괭이·도끼·삽·괭이 모두 보유 | 3장 Y5 네더라이트 장비 | 같은 목표. ID 통합 |
| DUP | eqp.accessory_first | MID | 500 | 장신구 1개 장착 | 3장 Y4 첫 장신구 | 같은 목표. ID 통합 |
| DUP | eqp.enhance_15 | MID_LATE | 750 | 강화 +15 이상 장비 보유 | 3장 Y3 강화 +15 | 같은 목표. ID 통합 |
| DUP | eqp.enhance_20 | LATE | 1,250 | 강화 +20 장비 보유 | 4장 G1 강화 +20 | 같은 목표. ID 통합 |
| DUP | eqp.first_t2_core | LATE | 1,250 | T2 코어 아무거나 1종 획득 | 5장 C4 첫 코어 | 같은 목표. ID 통합 |
| DUP | eqp.first_t2_weapon | LATE | 1,350 | T2 무기 7종 중 1종 획득 | 5장 X 첫 T2 무기 | 같은 목표. ID 통합 |
| DUP | grw.first_t3 | LATE | 1,250 | T3 연구 1레벨 구매 | 5장 G2 T3 연구 | 같은 목표. ID 통합 |
| DUP | grw.knowledge_50 | LATE | 1,100 | Knowledge 50개 해금 | 4장 G3 지식 50 | 같은 목표. ID 통합 |
| DUP | grw.research_25 | LATE | 1,100 | 연구 노드 25개 보유 | 4장 G2 연구 20 | 목표 20 vs 25: 25로 통일 검토 |
| DUP | grw.t3_5 | ENDGAME | 3,150 | T3 연구 5개 보유 | 6장 G2 T3 연구 다섯 | 같은 목표. ID 통합 |
| FUT | cmb.tactical_ammo | MID | 500 | 특수 탄약으로 적대 몹 처치 | - | 전술 탄약 코드 없음: FUTURE 유지 |
| FUT | eqp.t2_arsenal | ENDGAME | 4,050 | T2 무기 7종 전부 획득 | - | 7종 중 불꽃검·물의 검은 보스 미구현 |
| FUT | eqp.t3_set | ENDGAME | 4,050 | LOCKED T3 Special 7종 중 5종 획득 | - | T3 설계 보류 |
| FUT | eqp.t3_special | LATE | 1,350 | LOCKED T3 Special 7종 중 1종 획득 | - | T3 설계 보류 |
| HOLD | fsh.catch_500 | LATE | 1,100 | 낚시 성공 500회 | 낚시 보류(섹션 M) | 낚시 탭 전체 검토 보류 |
| HOLD | fsh.emerald_500 | LATE | 1,100 | 어류 판매로 에메랄드 누적 500개 획득 | 낚시 보류(섹션 M) | 낚시 탭 전체 검토 보류 |
| HOLD | fsh.first_module | EARLY | 250 | 낚싯대에 Reel/Minnow/Crankbait 중 하나라도 II 단계 장착 | 낚시 보류(섹션 M) | 낚시 탭 전체 검토 보류 |
| HOLD | fsh.fish_trap | MID | 500 | 통발로 물고기 획득 | 낚시 보류(섹션 M) | 낚시 탭 전체 검토 보류 |
| HOLD | fsh.full_catalogue | LATE | 1,350 | 12종 전부 낚기 | 낚시 보류(섹션 M) | 낚시 탭 전체 검토 보류 |
| HOLD | fsh.giant_catch | LATE | 1,100 | 어종 최대 길이의 90% 이상인 물고기 낚기 | 낚시 보류(섹션 M) | 낚시 탭 전체 검토 보류 |
| HOLD | fsh.grade_five | MID_LATE | 750 | 등급 V 물고기 낚기 | 낚시 보류(섹션 M) | 낚시 탭 전체 검토 보류 |
| HOLD | fsh.grade_five_5 | ENDGAME | 3,150 | 서로 다른 5종에서 등급 V 낚기 | 낚시 보류(섹션 M) | 낚시 탭 전체 검토 보류 |
| HOLD | fsh.grade_four | MID | 500 | 등급 IV 이상 물고기 낚기 | 낚시 보류(섹션 M) | 낚시 탭 전체 검토 보류 |
| HOLD | fsh.multi_catch | MID | 450 | Multi Catch로 한 번의 챌린지에서 2마리 이상 획득 | 낚시 보류(섹션 M) | 낚시 탭 전체 검토 보류 |
| HOLD | fsh.ocean_trio | MID_LATE | 850 | 참다랑어·황새치·청새치 낚기 | 낚시 보류(섹션 M) | 낚시 탭 전체 검토 보류 |
| HOLD | fsh.sale_64 | MID | 500 | 물고기 누적 64마리 판매 | 낚시 보류(섹션 M) | 낚시 탭 전체 검토 보류 |
| HOLD | fsh.tier3_rig | MID | 500 | Reel III·Minnow III·Crankbait III 동시 장착 낚싯대 보유 | 낚시 보류(섹션 M) | 낚시 탭 전체 검토 보류 |
| HOLD | fsh.water_biomes_8 | MID | 500 | 서로 다른 수역 생물군계 8곳에서 낚기 성공 | 낚시 보류(섹션 M) | 낚시 탭 전체 검토 보류 |
| LIFE | alc.potions_250 | LATE | 1,100 | 물약 250개 양조 | 누적 기록 |  |
| LIFE | cmb.hostile_2000 | LATE | 1,100 | 적대 몹 2,000마리 처치 | 누적 기록 | 위와 같음 |
| LIFE | cmb.hostile_500 | MID | 500 | 적대 몹 500마리 처치 | 누적 기록 | 섹션 D: 100/500/2,000/5,000 사다리 유지 승인 |
| LIFE | cmb.hostile_5000 | ENDGAME | 1,900 | 적대 몹 5,000마리 처치 | 누적 기록 | 위와 같음 |
| LIFE | cft.anvil_50 | MID | 450 | 모루 수리 50회 | 누적 기록 | 레벨 제거 반영 필요(XP 환산) |
| LIFE | cft.mm_blocks | ENDGAME | 3,150 | MM 금속 블록 5종 각 1개 이상 제작 | 6장 누적 분기 |  |
| LIFE | cft.recipes_200 | MID_LATE | 750 | 서로 다른 레시피 ID 200종 제작(결과 수거 기준) | 누적 기록 |  |
| LIFE | cft.redstone_100 | MID | 450 | 레드스톤 부품 100개 설치 | 누적 기록 |  |
| LIFE | cft.smelt_1000 | MID | 500 | 화로/용광로/훈연기 산출물 1,000개 수거 | 누적 기록 |  |
| LIFE | eqp.accessory_all | ENDGAME | 3,750 | 장신구 12종 전부 획득 | 6장 누적 분기 | 12종 전부 |
| LIFE | eqp.enhance_20_armor | ENDGAME | 3,750 | 방어구 4부위 각 +20을 동시에 보유(착용 또는 인벤토리) | 6장 누적 분기 | 방어구 4부위 +20 |
| LIFE | frm.breed_200 | MID | 500 | 동물 200회 번식 | 누적 기록 | 1장 F3는 20회 축소판 |
| LIFE | frm.harvest_1000 | MID | 500 | 작물 1,000회 수확 | 누적 기록 |  |
| LIFE | frm.harvest_5000 | LATE | 1,100 | 작물 5,000회 수확 | 누적 기록 |  |
| LIFE | frm.trades_200 | LATE | 1,100 | 주민 거래 200회 | 누적 기록 | 섹션 L 유지 |
| LIFE | grw.discipline_complete | ENDGAME | 3,750 | 한 분야의 모든 연구를 최대 레벨 | 6장 누적 분기 |  |
| LIFE | grw.knowledge_complete | ENDGAME | 3,750 | 미해결(unresolved) 제외 Knowledge 전부 해금 | 6장 누적 분기 |  |
| LIFE | grw.research_50 | ENDGAME | 3,450 | 연구 노드 50개 보유 | 6장 누적 분기 |  |
| LIFE | grw.spent_50k | LATE | 1,250 | 보유 연구 가치 50,000 이상 | 6장 누적 분기 |  |
| LIFE | min.logs_1000 | MID | 500 | 자연 생성 원목 1,000개 채굴 | 누적 기록 | 섹션 I 유지 |
| LIFE | min.ore_1000 | MID | 500 | 자연 생성 광석 블록(플레이어 설치 광석 제외) 1,000개 채굴 | 누적 기록 | 섹션 I 유지 |
| LIFE | min.ore_20000 | ENDGAME | 3,150 | 자연 생성 광석 블록(플레이어 설치 광석 제외) 20,000개 채굴 | 누적 기록 | 섹션 I 유지 |
| LIFE | min.ore_5000 | LATE | 1,100 | 자연 생성 광석 블록(플레이어 설치 광석 제외) 5,000개 채굴 | 누적 기록 | 섹션 I 유지 |
| LIFE | min.stone_10000 | MID | 500 | 돌 계열 블록 10,000개 채굴 | 누적 기록 | 섹션 I 유지 |
| PLC | alc.enhanced_3 | MID_LATE | 750 | 물약 3종에 대해 강화(II)판과 연장판을 모두 양조 | 5장 양조 분기 | 2장 A5는 1쌍 축소판 |
| PLC | alc.injector | MID_LATE | 750 | 포션 주입기로 효과 적용 10회 | 5장 양조 분기 | 포션 주입기 구현됨. FUTURE 표기 낡음 |
| PLC | alc.shock_potion | MID | 500 | Shock 물약 양조 | 2장 양조 분기 |  |
| PLC | alc.splash_lingering | MID | 500 | 투척 물약 3종과 잔류 물약 3종 양조 | 5장 양조 분기 |  |
| PLC | alc.types_12 | MID | 500 | 서로 다른 물약 종류 12종 양조 | 5장 양조 분기 |  |
| PLC | bld.copper_ages | MID | 450 | 구리 블록 4단계 산화 상태(일반·풍화 시작·풍화·산화) 각각 설치 | 4장 건축 분기 |  |
| PLC | bld.storage_50 | MID | 400 | 상자·통·셜커 상자 합계 50개 설치 | 4장 건축 분기 |  |
| PLC | bld.variety_150 | LATE | 1,100 | 서로 다른 블록 150종 설치 | 4장 건축 분기 |  |
| PLC | cmb.brutes_3 | LATE | 1,000 | 피글린 야수 3마리 처치 | 2장 보루 분기(P2) |  |
| PLC | cmb.elemental_100 | LATE | 1,100 | T2 무기로 적대 몹 100마리 처치 | 5장 T2 성장 분기 | FUTURE 표기가 낡음: T2 무기 구현됨 |
| PLC | cmb.gauntlet_50 | MID_LATE | 750 | 건틀릿으로 적대 몹 50마리 처치 | 5장 T2 성장 분기 | 건틀릿 구현됨. FUTURE 표기 낡음 |
| PLC | cmb.guardians_30 | MID | 450 | 가디언 30마리 처치 | 6장 해저 분기(B2) |  |
| PLC | cmb.lesser_wither_10 | MID_LATE | 700 | lesser_wither_skeleton 10마리 처치 | 6장 위더 분기 |  |
| PLC | cmb.shield_500 | MID | 450 | 방패로 공격 500회 막기 | 4장 습격 분기 | 목표를 100회 방어로 축소(섹션 D 승인) |
| PLC | cmb.trident_50 | MID | 450 | 삼지창 투척으로 적대 몹 50마리 처치 | 6장 해저 분기 |  |
| PLC | cmb.vanilla_species_20 | MID | 500 | 서로 다른 바닐라 적대 몹 20종 처치 | 4장 몬스터 도감 분기 |  |
| PLC | cft.conduit | MID_LATE | 850 | 전달체 제작 후 활성화(프리즈머린 구조 완성) | 6장 해저 분기 |  |
| PLC | cft.parachute | MID | 400 | 낙하산 제작 | 3장 비행 분기 |  |
| PLC | cft.portable_furnace | MID | 500 | 휴대용 화로로 아이템 64개 제련 | 4장 성장 분기 | 휴대용 화로 구현됨. FUTURE 표기 낡음 |
| PLC | dim.blaze_rods_32 | MID | 400 | 블레이즈 막대 누적 32개 획득(최초 획득 시점 이후 증가분) | 2장 사냥 분기 | 2장 N3는 7개 축소판 |
| PLC | eqp.accessory_full | LATE | 1,250 | 장신구 슬롯 5개 모두 장착 | 5장 성장 분기 | FUTURE 표기가 낡음: 장신구 구현됨 |
| PLC | eqp.all_t2_cores | ENDGAME | 3,750 | T2 코어 5종 전부 획득 | 6장 누적 분기 | 불·바다 코어는 보스 미구현이라 일부 FUTURE |
| PLC | eqp.enhance_trio | MID_LATE | 850 | 무기·도구·방어구 각 +10 이상을 동시에 보유 | 4장 성장 분기 |  |
| PLC | eqp.t2_cores_3 | LATE | 1,250 | T2 코어 서로 다른 3종 획득 | 5장 코어 분기 |  |
| PLC | eqp.t2_plus20 | ENDGAME | 3,750 | T2 무기 +20 | 6장 성장 분기 | T2 무기 +20 |
| PLC | exp.archaeology_30 | MID | 500 | 고고학 솔질로 아이템 30개 획득 | 4장 탐험 분기 | 섹션 B 유지 |
| PLC | exp.biomes_25 | MID | 500 | 서로 다른 생물군계 25종 방문 | 4장 탐험 분기 | 섹션 B 유지 |
| PLC | exp.biomes_40 | LATE | 1,150 | 생물군계 40종 방문 | 6장 누적 분기 | 섹션 B 유지 |
| PLC | exp.grand_expedition | LATE | 1,450 | stronghold, ancient_city, monument, mansion, trial_chambers  | 6장 탐험 분기 | LATE 1,450 |
| PLC | exp.height_extremes | MID | 400 | Y≥300 지점과 Y≤-60 지점에 각각 서기(오버월드) | 2장 분기 | 섹션 B 유지 |
| PLC | exp.ocean_relics | MID | 500 | shipwreck(supply/map/treasure 중 1), underwater_ruin(1), buri | 4장 탐험 분기 | 섹션 B 유지 |
| PLC | exp.sherds_15 | LATE | 1,150 | 서로 다른 도자기 조각 15종 획득 | 4장 탐험 분기 | 섹션 B 유지 |
| PLC | frm.ancient_harvest | MID_LATE | 750 | 횃불꽃과 투구꽃(벌레잡이) 작물을 다 자란 상태로 수확 | 4장 농사 분기 |  |
| PLC | frm.auto_farm | MID | 500 | 자동 농장 설치·가동(산출 1회) | 4장 농사 분기 | 자동 농장 구현됨. FUTURE 표기 낡음 |
| PLC | frm.capture_10 | LATE | 1,100 | 서로 다른 몹 10종 포획 | 5장 성장 분기 | 위와 같음 |
| PLC | frm.first_capture | MID | 500 | 포획 도구로 몹 포획 | 4장 성장 분기 | 포획 구현됨. FUTURE 표기 낡음(K51 미해결 게이트 확인 필요) |
| PLC | frm.harvest_all_crops | EARLY | 250 | 다 자란 밀·당근·감자·비트·수박·호박·네더 사마귀·코코아·달콤한 열매 수확 | 4장 농사 분기 | 1장 F1은 4종 축소판 |
| PLC | frm.honey_32 | MID | 450 | 꿀병 32개 수집 | 4장 목축 분기 |  |
| PLC | frm.tame_5 | EARLY_MID | 350 | 늑대·고양이·앵무새·말·라마 5종 모두 길들이기(여우는 길들일 수 없어 제외) | 4장 목축 분기 | 1장 F4는 늑대·고양이 축소판 |
| PLC | grw.discipline_breadth | MID_LATE | 850 | 7개 분야 각각 루트 외 연구 1개 이상 보유 | 3장 성장 분기 |  |
| PLC | grw.spent_10k | MID_LATE | 750 | 보유 연구의 승인 원장 원시 XP 합계(보유 연구 가치) 10,000 이상 | 5장 성장 분기 | 연구 가치 합계 |
| PLC | min.adamantium_10 | LATE | 1,250 | 자연 생성 아다만티움 잔해 10개 채굴(설치 잔해 제외) | 5장 광물 분기 |  |
| PLC | min.adamantium_debris | MID_LATE | 750 | 아다만티움 잔해 획득 | 5장 광물 분기 |  |
| PLC | min.all_wood | MID_LATE | 750 | 원목/줄기 12종(참나무~창백한 참나무, 진홍·뒤틀린 줄기) 획득 | 2장 분기 | 네더 줄기 포함 |
| PLC | min.debris_16 | LATE | 1,100 | 자연 생성 고대 잔해 16개 채굴(설치 잔해 제외) | 2장 네더라이트 분기(P4 이후) |  |
| PLC | min.diamond_ore_64 | LATE | 1,100 | 자연 생성 다이아몬드 광석(일반+심층암) 64개 채굴(설치 광석 제외) | 2장 광물 분기 |  |
| PLC | min.drill_1000 | LATE | 1,100 | 채굴 드릴로 블록 1,000개 파괴 | 4장 성장 분기 | FUTURE 표기가 낡음: 채굴 드릴 구현됨 |
| REP | dim.nether_travel_50k | ENDGAME | 2,500 | 네더 차원에서 지급된 이동 통계(cm) 합계 50,000블록 | 6장 탐험 분기 | 네더의 비밀(섹션 G), ENDGAME 2,500 |
| REP | exp.elytra_25k | LATE | 1,100 | 겉날개 비행 25,000블록 | 5장 하늘 분기 | 하늘에서 본 세계 |
| REP | exp.explorer_maps | MID | 500 | 바다·삼림·시련 탐험 지도 3종 각각 인벤토리 획득 | 4장 지도꾼 분기(M3 이후) | 지도 제작자의 발자취, MID→LATE, 지도→방문 순서 |
| REP | exp.rare_biomes | MID | 600 | mushroom_fields, ice_spikes, eroded_badlands, bamboo_jungle, | 4장 탐험 분기 | 희귀 경관, MID→LATE, 5종 모두 |
| REP | exp.ride_10k | LATE | 1,000 | 말 이동 거리 10,000블록 | 4장 탐험 분기 | 육로의 개척자 |
| REP | exp.sail_20k | LATE | 1,150 | 보트 이동 거리 20,000블록 | 6장 해저 분기 | 일곱 바다의 탐험가(섹션 B) |
| REP | exp.travel_250k | ENDGAME | 3,150 | 모든 이동 통계(걷기·달리기·보트·말·겉날개·헤엄) 합계 250,000블록 | 6장 탐험 분기 | 세계의 끝을 향하여(ENDGAME) |
| REP | exp.walk_50k | LATE | 1,150 | 통계 WALK+SPRINT+CROUCH 합계 50,000블록 | 5장 분기 | 지하 세계의 비밀(딥 다크·고대 도시·폐광), 이전 6장 초안에서 빠짐 |
| REP | frm.mending_book | MID | 450 | 사서 주민 거래로 수선 마법부여 책 획득 | 2장 마법부여 분기 | Mending 경험 퀘스트(섹션 L) |
| REP | frm.till_1000 | MID | 400 | 경작지 1,000칸 만들기 | 4장 농사 분기 | 풍요로운 농장(800 수확, 섹션 K) |
| REP | min.amethyst_spyglass | MID | 400 | 자수정 조각 32개 획득 후 망원경 제작 | 1장 동굴 분기 | 자수정 탐사대(섹션 J) |
| VER | alc.shock_10 | MID_LATE | 700 | Shock 효과를 몹 10마리에게 부여 | 5장 양조 분기(VERIFY 유지) |  |
| VER | eqp.custom_enchant_5 | LATE | 1,100 | 서로 다른 MM 인챈트 5종 보유 이력 | 5장 성장 분기(VERIFY 유지) |  |
| VER | eqp.custom_enchant_all | ENDGAME | 3,150 | MM 인챈트 11종 전부 보유 이력 | 6장(VERIFY 유지) |  |
| VER | exp.biomes_all_overworld | ENDGAME | 3,150 | 고정 목록(26.3 바닐라 자연 생성 생물군계 — 오버월드·네더·엔드, the_void 제외) 전부 방문.  | 6장(VERIFY 유지) | 완전한 지도, 3차원 로스터 |
| VER | exp.parachute_landing | MID | 500 | 낙하산을 펼친 상태로 60블록 이상 낙하 후 피해 없이 착지 | 3장 비행 분기(VERIFY 유지) |  |
| VER | exp.sleeping_bag_biomes | MID | 500 | 탐험용 침낭으로 서로 다른 생물군계 5곳에서 수면(밤 넘김) | 4장 탐험 분기(VERIFY 유지) |  |
| VER | frm.soil_study_harvest | LATE | 1,100 | Soil Study 연구 효과가 적용된 수확 500회 | 4장 농사 분기(VERIFY 유지) |  |
| VER | frm.villager_discount_20 | MID_LATE | 750 | Villager Trading 연구 할인이 적용된 거래 20회 | 4장 거래 분기(VERIFY 유지) |  |
| VER | grw.climbing_100 | MID | 450 | Climbing 연구 효과로 벽 100블록 등반 | 4장 성장 분기(VERIFY 유지) |  |
| VER | grw.fall_roll_20 | MID_LATE | 700 | Fall Roll로 낙하 피해 경감 20회 | 4장 성장 분기(VERIFY 유지) |  |
| VER | grw.throwable_pickaxe | MID_LATE | 700 | Throwable Pickaxe로 원거리 블록 100개 파괴 | 4장 성장 분기(VERIFY 유지) |  |
| VER | grw.wall_jump_50 | MID_LATE | 700 | Wall Jump 50회 | 4장 성장 분기(VERIFY 유지) |  |
| VER | min.lumberjack_200 | MID_LATE | 750 | Lumberjack 인챈트로 추가 파괴된 원목 200개 | 4장 성장 분기(VERIFY 유지) | 섹션 J |
| VER | min.vein_500 | MID_LATE | 750 | Vein Mining 인챈트로 추가 파괴된 블록 500개 | 4장 성장 분기(VERIFY 유지) | 섹션 J |

## Y. XP Quest final-audit decisions — core paths, style direction, reward direction (2026-11-30)

**Authority:** owner approval on 2026-11-30 of items 1 and 2 of the final-audit report, the instruction to leave item 3 untouched, and a reward-direction change. Design-decision log only; no catalog, code, registration, test or live acceptance change. Where this section differs from the chapter tables in sections V and W it supersedes the named rows; quest IDs, trackers and tests are still decided at implementation.

### Approved
- **Chapter 5 core path (audit finding A1).** The first-weapon clear quest X must not rest on content outside the core path. The Wind Bow needs 2 Sky Feathers (sky island chests and vaults), 4 Breeze Rods (Trial Chambers) and 2 Etherium Ingots (one for the Gale Shard). The core path is therefore **C1 → C2 → C3 → S1 → S2 → S6 → K2 → X** (S6 is Sky Feather x2; K2 is the Breeze kills; the Gale Shard quest W5 stays a branch, and X's predecessor changes from C3 to K2). **Consequence:** S6 is still VERIFY (the sky tower vault route has a recorded loot defect), so chapter 5 is held back until that route works and S6 passes its own test, like other chapters that depend on unfinished content.
- **Chapter 6 core path (audit finding A2).** The 4-level Beacon (164 blocks, about 1,476 iron ingots) is a grind. P3 on the core path becomes a **level-1 Beacon** (9 blocks) and the level-4 Beacon moves to a **branch** with its own larger reward (amount open).
- **Quest style revision for chapters 3, 5 and 6.** Quest style must escalate with the chapter (section V). The revision is approved in direction; the audit's examples are the starting basis only and are **not** final objectives: chapter 3 (End City tower top, shulkers in one visit), chapter 5 (one Trial Chamber cleared without dying, three Breezes in one fight, the sky tower's top vault) and chapter 6 (a timed or no-death Wither branch, three Elder Guardians at once). Exact objectives and per-chapter XP rebalancing are proposed per chapter and approved before they are recorded. Because XP is no longer lost on death, "no death" conditions are meaningful.
- **Etherium ore distribution is not touched** (audit item 3). It stays as is; the Etherium quests are adjusted on the quest side only if the owner approves that later.
- **Reward direction (amends reward direction rules 1 and 3):** in the later chapters quest item rewards **do not include diamonds**, and are **mostly Enhancement Stones**. Which chapters count as "later" and the exact amounts are open; the audit's reward table is **not** approved as written.
- **Etherium as a reward is allowed, in very small amounts (owner decision, later 2026-11-30).** The owner kept it because both the ingot and the raw ore are expensive. This is a specific exception to reward direction rule 2; the exact quests and amounts are set with the reward table.
- **Item reward table (owner approved 2026-11-30 as provisional; amounts may change).** "Later chapters" for the no-diamond rule is taken as **chapter 4 onward** (agent assumption, accepted with the table). Amounts are per claim; strong clear rewards stay on the clear quests.

| 챕터 | 퀘스트 | 아이템 보상 |
|---|---|---|
| 1 | C4 첫 용광로 | 석탄 16 |
| 1 | C7 심층암 광맥 | 레드스톤 16, 청금석 16 |
| 1 | G4 강화 +5 | 강화석 8 |
| 1 | C8 (클리어) | 다이아 3, 청금석 32, 강화석 8 |
| 2 | G10 마법부여대 | 청금석 32 |
| 2 | G9 강화 +10 | 강화석 12 |
| 2 | N7 (클리어) | 다이아 5, 청금석 32, 강화석 16 |
| 3 | V2 로켓 비행 | 불꽃놀이 로켓 16 |
| 3 | Y3 강화 +15 | 강화석 16 |
| 3 | E7 (클리어) | 다이아 5, 청금석 32 |
| 4 | G1 강화 +20 | 강화석 16 |
| 4 | X (클리어) | 청금석 48, 강화석 24 |
| 5 | T1 T2 강화 +5 | 강화석 8 |
| 5 | X (클리어) | 강화석 16, 이더리움 1 |
| 6 | P3 4단계 신호기 (분기) | 강화석 16 |
| 6 | G1 T2 강화 +15 | 강화석 16 |
| 6 | X (클리어) | 강화석 24, 이더리움 1 |
| 7 | X (클리어) | 강화석 16, 이더리움 1 |

Totals: Enhancement Stone about 196, Lapis about 190, Etherium 3, Diamonds 13 (chapters 1 to 3 only). Quests not listed have no item reward yet. Implementation note: item rewards need an inventory-full rule and rollback in the claim transaction, to be decided at implementation.

### Still open
- Final item reward values are expected to be revisited (see the provisional reward table above).
- Final-audit checklist items 3 (chapter 7 withheld XP), 4 (vanilla overlap) and 6 (tracker work list); fishing review hold; the 5 AUD quests; per-quest XP rebalancing for the full roster.

## Z. XP Quest chapter 5 style revision approved (2026-11-30)

**Authority:** owner approval ("승인") on 2026-11-30 of the chapter 5 style revision proposed in the final audit (section Y). Design-decision log only; no catalog, code, registration, test or live acceptance change. This section supersedes the objectives and XP of the named rows of the chapter 5 table in section V; every other row, the core path of section Y, the clear reward (9,350) and the FUTURE reserve (10,000) are unchanged. The published pool stays **42,850** raw XP.

| ID | 목표 변경 | XP (이전 → 이후) |
|---|---|---:|
| C1 이더리움 광석 | 변경 없음 | 1,300 → 800 |
| C2 이더리움 파편 | 변경 없음 | 1,100 → 600 |
| K2 브리즈 | 10마리 처치 → **60초 안에 브리즈 3마리 처치** | 1,100 → 1,700 |
| S3 천공 신전 | 변경 없음 | 1,300 → 1,000 |
| S4 공중 시련탑 | 변경 없음 | 1,300 → 1,000 |
| S5 하늘의 금고 | 금고 1곳 개방 → **하늘 탑 정상 금고 개방** | 1,500 → 2,000 |
| K1 시련의 방 | 일반 금고 5개 → **시련의 방 한 곳을 사망 없이 완주** | 1,300 → 2,300 |
| K3 불길한 금고 | 5개 → **서로 다른 3개 개방** | 1,750 → 2,000 |
| A1 고대 도시 | 상자 3곳 → **워든을 깨우지 않고 상자 3곳 전리품** | 1,500 → 2,100 |
| A2 무덤 수호자 | 변경 없음 | 1,750 → 2,400 |
| T3 원소 스킬 | 스킬 10회 사용 → **스킬로 적 30마리 처치** | 1,300 → 1,600 |
| M1 / M2 / M3 / M4 | 변경 없음 | 1,100 / 1,100 / 1,300 / 1,300 → 800 / 900 / 1,100 / 1,100 |
| W5, T4 | 변경 없음 | 1,500, 1,300 → 1,100, 1,100 |
| W1 / W2 / W3 / W4 | 변경 없음 | 1,500 → 1,300 |

Unchanged: C3 1,750; S1 1,100; S2 1,300; S6 1,500; S7 1,300; C4 1,700; T1 1,300; T2 1,300; G1 1,300; G2 1,500. The core path (C1 → C2 → C3 → S1 → S2 → S6 → K2 → X) totals 8,750 raw XP before the clear reward.

**Implementation notes (not decisions).** New trackers: kills inside a 60-second window, death-free Trial Chamber completion, sky tower summit detection, Warden-not-awakened in the Ancient City (fall back to "zero shrieker activations" if detection is unreliable), and kills made with the T2 active skill. A1's stealth objective may count against final-audit checklist item 4 (overlap with vanilla gameplay).

## Z2. XP Quest chapter 3 style revision approved (2026-11-30)

**Authority:** owner approval ("좋아 승인") on 2026-11-30 of the chapter 3 style revision proposed in the final audit (section Y). Design-decision log only; no catalog, code, registration, test or live acceptance change. This section supersedes the objectives and XP of the named rows of the chapter 3 table in section R; every other row, the core path (E1 → E2 → E3 → E4 → E5 → E6 → E7), the clear reward (5,450) and the FUTURE reserve (12,000) are unchanged. The published pool stays **18,750** raw XP.

| ID | 목표 변경 | XP (이전 → 이후) |
|---|---|---:|
| E2 코러스 과일 | 변경 없음 | 600 → 500 |
| E4 엔드 시티 | 첫 진입 → **엔드 시티 탑 꼭대기까지 도달** | 950 → 1,400 |
| E5 엔드 보물 | 변경 없음 | 950 → 800 |
| E6 셜커 껍데기 | 변경 없음 | 950 → 1,100 |
| R1 드래곤 알 | 변경 없음 | 950 → 600 |
| R2 엔드 크리스탈 | 변경 없음 | 600 → 500 |
| T1 세 도시 | 변경 없음 | 950 → 1,300 |
| T2 셜커 사냥 | 5마리 처치 → **한 번의 도시 방문에서 셜커 5마리 처치** | 800 → 1,200 |
| T3 엔드 함선 | 변경 없음 | 800 → 1,100 |
| U1 큰 배낭 | 변경 없음 | 1,100 → 900 |
| U2 셜커 상자 | 변경 없음 | 600 → 500 |
| Y1 / Y2 / Y5 | 변경 없음 | 950 → 800 |
| Y4 / Y6 | 변경 없음 | 800 → 700 |

Unchanged: E1 800; E3 800; T4 1,100; V1 800; V2 600; Y3 950.

**Implementation notes (not decisions).** New trackers: End City tower-top detection (height or region) and per-visit Shulker kill counting; the boundary of a "visit" (continuous stay inside the End City structure area) is defined at implementation. The clear quest E7 still needs an End Ship (audit item A4: tooltip guidance, unchanged).

## Z3. XP Quest chapter 6 style revision approved (2026-11-30)

**Authority:** owner approval ("이렇게 승인할게") on 2026-11-30 of the chapter 6 style revision from the final audit, including the owner-prompted fixes to P2b and B1. Design-decision log only; no catalog, code, registration, test or live acceptance change. This section supersedes the objectives and XP of the named rows of the chapter 6 table in section W and the Beacon wording of section Y; every other row, the core path (P1 → P2 → P3 → P4 → X), the clear reward (7,800) and the section X "누적 기록" branch are unchanged. The published pool stays **44,050** raw XP.

### Owner principle
**Exploits and strategies are not restricted.** Difficulty concerns about the vanilla bosses are handled only by tuning the **reward**, not by adding conditions that police clever or exploit strategies (for example trapping the Wither on bedrock). This answers final-audit checklist item 2 for chapter 6.

| ID | 목표 | 선행 | XP (이전 → 이후) |
|---|---|---|---:|
| P1 위더의 재료 | 변경 없음 | - | 2,000 → 1,500 |
| P2 위더 처치 | 변경 없음 | P1 | 3,950 |
| **P2b 위더 도전 (신규 분기)** | **엔드 밖(오버월드·네더)에서** 위더를 사망 없이 5분 안에 처치 | P2 | 2,000 |
| P3 신호기 | **1단계 신호기 활성화** (섹션 Y) | P2 | 3,950 → 1,500 |
| **P3b 신호기 4단계 (신규 분기)** | 4단계 신호기 활성화. 아이템 보상: 강화석 16 | P3 | 3,500 |
| P4 불길한 습격 | 변경 없음 | P3 | 5,900 → 5,200 |
| B1 쌍둥이 보스 | **재소환한 엔더 드래곤과 위더를 같은 차원에 동시에 존재시킨 상태에서 둘 다 처치** (공략 허용) | P2 | 2,650 → 3,200 |
| B2 해저 신전 | 변경 없음 | P2 | 3,950 → 3,500 |
| B3 엘더 가디언 | **해저 신전 공략을 입장 후 10분 안에 완료** | B2 | 1,950 → 2,500 |
| B4 신전 정복자 | 변경 없음 | B2 | 5,900 → 4,900 |
| B5 습격 연승 | 변경 없음 | P4 | 5,250 → 4,750 |
| B6 수호자의 잠 | 변경 없음 | P2 | 1,950 |
| G1 T2 강화 +15 | 변경 없음 | P2 | 3,300 → 2,800 |
| G2 T3 연구 5 | 변경 없음 | P2 | 3,300 → 2,800 |
| X 재소환된 엔더 드래곤 처치 (클리어) | 변경 없음 | P4 | 7,800 |

**Why B1 changed.** The dragon is already killed by chapter 2's clear quest, so the old "kill the Dragon and the Wither" objective became free once P2 was claimed; it now requires the rematch Dragon. The XP order is deliberate: the twin-boss quest (3,200) pays more than the single-boss timed challenge (2,000).

**Implementation notes (not decisions).** New trackers: Wither kill without a death and elapsed time, Wither kill dimension, Beacon level, simultaneous presence of both bosses in one dimension, and time from Ocean Monument entry to Elder Guardian clearance. The 5-minute and 10-minute values are provisional and may be tuned in live validation. The "outside the End" condition on P2b was part of the approved proposal; if the owner's principle above is meant to remove it as well, it can be dropped without changing the XP.

## Z4. XP Quest final audit — vanilla overlap and the five AUD quests (2026-11-30)

**Authority:** owner approval ("승인") on 2026-11-30 of both proposals from the vanilla-overlap check (final-audit checklist item 4, and the AUD part of item 10). Design-decision log only; no catalog, code, registration, test or live acceptance change.

### Approved
- **Ranged and mace AUD quests become T2-weapon branch quests**, because the old objectives overlap with vanilla advancements (long-range kills, mace smashes) and add little:
  - `xpq.cmb.long_shot_25` → "Kill 25 hostile mobs from 30+ blocks away with the **Wind Bow**" as a branch of chapter 5's Wind Bow quest (W1). XP stays 850.
  - `xpq.cmb.mace_smash_10` → "Kill 10 hostile mobs with **Earth Mace** smash attacks" as a branch of chapter 5's Earth Mace quest (W3). XP stays 750.
- **The three bulk block-placement AUD quests are deleted:** `xpq.bld.place_10000` (500 XP), `xpq.bld.place_50000` (1,100 XP) and `xpq.bld.place_200000` (3,150 XP). Chapter 1's B1 (1,000 blocks) and B2 (50 block types) remain. The AUD quests were never part of the planned total (section X, "not placed now"), so deleting them leaves the roughly 414,000 total unchanged, and the two conversions add 1,600 XP to it. Like other deletions, no replacement is owed (section X).
- **Check result, no change:** the opening chapters 1–2 overlap vanilla progress by design; late quests that mirror vanilla advancements (Hero of the Village, first raid win, Wither kill, level-1 Beacon) stay as they are, and the Warden-avoidance quest (chapter 5, A1) stays because it has no vanilla counterpart.

### Effect on the checklist
Item 4 (vanilla overlap) and the AUD part of item 10 are settled. Still open: item 3 (chapter 7 withheld XP), item 6 (tracker work list), item 7–9 (roster size, XP rebalancing for the added quests, parent assignment of added branch quests), and the fishing review.

**Implementation notes (not decisions).** The two converted quests need weapon-specific kill trackers (distance-qualified Wind Bow kills, Earth Mace smash kills); neither exists yet.

## Z5. XP Quest final audit — roster size and XP supply (2026-11-30)

**Authority:** owner decisions on 2026-11-30 for final-audit checklist items 7 and 8. Design-decision log only; no catalog, code, registration, test or live acceptance change.

### Approved
- **Roster size: about 267 quests is kept** (base 171, REP 11, PLC 47, LIFE 24, VER 14, plus the two T2-weapon AUD conversions of section Z4; held fishing and FUTURE quests are not counted). The roster is implemented and registered chapter by chapter; VERIFY quests stay unregistered until validated.
- **Added-quest XP is not reduced.** The proposal to halve the XP of the added quests was **rejected**: the added quests keep their provisional old XP (section X, V5), so total quest XP stays at about **414,000 raw XP** (about 416,000 with the two converted AUD quests).
- **Direction: the surplus is handled by adding XP sinks, not by cutting quest XP.** The owner will revise the design toward more XP sinks; which sinks and their costs are **not decided here** and remain future design work.

### Effect on the checklist
Items 7 and 8 are settled. Item 9 (parent assignment of the added branch quests) is still open and is the next design step; items 3 (chapter 7 withheld XP, unchanged: section W stands), 6 (tracker list) and the fishing review also remain open.

## Z6. XP Quest final audit — parent assignment of the added quests (2026-11-30)

**Authority:** owner approval ("승인") on 2026-11-30 of the parent table for the added quests (96 quests plus the two AUD conversions), settling final-audit checklist item 9. Design-decision log only; no catalog, code, registration, test or live acceptance change. The chapter each quest sits in is unchanged (section X); this section fixes only which quest must be **claimed** first. "N장 ID" is a quest of that chapter's table. A parent may sit in an earlier chapter; the child is claimable once the parent is claimed and its own chapter is unlocked. How a child under a parent in another chapter is displayed is decided at implementation.

### PLC — alchemy, building, combat, equipment, exploration, farming, growth, mining
| Quest | Parent |
|---|---|
| alc.shock_potion, alc.types_12 | 2장 A3 |
| alc.splash_lingering | 2장 A4 |
| alc.enhanced_3 | 2장 A5 |
| alc.injector | 2장 A6 |
| bld.storage_50, bld.copper_ages | 1장 B1, 1장 B2 |
| bld.variety_150 | 1장 B2 |
| cmb.brutes_3 | 2장 P2 |
| cmb.shield_500 | 4장 V4 |
| cmb.vanilla_species_20 | 4장 C2 |
| cmb.gauntlet_50 | 5장 T1 |
| cmb.elemental_100 | 5장 T3 |
| cmb.lesser_wither_10 | 6장 P1 |
| cmb.guardians_30, cmb.trident_50, cft.conduit | 6장 B2 |
| cft.parachute | 3장 V1 |
| cft.portable_furnace | 1장 C4 |
| dim.blaze_rods_32 | 2장 N3 |
| eqp.enhance_trio | 2장 G9 |
| eqp.accessory_full | 4장 G4 |
| eqp.t2_cores_3 | 5장 C4 |
| eqp.all_t2_cores | eqp.t2_cores_3 |
| eqp.t2_plus20 | 6장 G1 |
| exp.archaeology_30, exp.sherds_15 | 4장 P2 |
| exp.biomes_25 | 4장 V1 |
| exp.biomes_40 | exp.biomes_25 |
| exp.grand_expedition, exp.ocean_relics | 4장 W3 |
| exp.height_extremes | 2장 E1 |
| frm.harvest_all_crops, frm.auto_farm | 1장 F1 |
| frm.ancient_harvest | frm.harvest_all_crops |
| frm.honey_32 | 1장 F3 |
| frm.tame_5 | 1장 F4 |
| frm.first_capture | 4장 C2 |
| frm.capture_10 | frm.first_capture |
| grw.discipline_breadth | 3장 Y1 |
| grw.spent_10k | 5장 G1 |
| min.all_wood | 1장 C1 |
| min.diamond_ore_64 | 1장 C8 |
| min.drill_1000 | 1장 E5 |
| min.debris_16 | 2장 P4 |
| min.adamantium_debris | 5장 M4 |
| min.adamantium_10 | min.adamantium_debris |

### REP — replacement objectives
| Quest | Parent |
|---|---|
| min.amethyst_spyglass | 1장 E1 |
| frm.till_1000 | 1장 F1 |
| frm.mending_book | 2장 V1 |
| dim.nether_travel_50k | 2장 N1 |
| exp.explorer_maps | 4장 M3 |
| exp.ride_10k | 4장 V1 |
| exp.rare_biomes | exp.biomes_25 |
| exp.walk_50k | 5장 A1 |
| exp.travel_250k | exp.walk_50k |
| exp.elytra_25k | 3장 V1 |
| exp.sail_20k | 6장 B2 |

### VER — validation pending (stay unregistered until validated)
| Quest | Parent |
|---|---|
| eqp.custom_enchant_5 | 1장 G5 |
| eqp.custom_enchant_all | eqp.custom_enchant_5 |
| min.lumberjack_200, min.vein_500 | 1장 G5 |
| grw.climbing_100, grw.fall_roll_20, grw.throwable_pickaxe, grw.wall_jump_50, frm.soil_study_harvest | 1장 G3 |
| exp.sleeping_bag_biomes | 1장 X1 |
| frm.villager_discount_20 | 2장 V1 |
| alc.shock_10 | alc.shock_potion |
| exp.parachute_landing | cft.parachute |
| exp.biomes_all_overworld | exp.biomes_40 |

### LIFE — chapter 6 "누적 기록" (six ladders; each first rung hangs under 6장 P2, section X V4)
- **채굴:** min.logs_1000 → min.stone_10000 → min.ore_1000 → min.ore_5000 → min.ore_20000
- **전투:** cmb.hostile_500 → cmb.hostile_2000 → cmb.hostile_5000
- **농사·목축·거래:** frm.harvest_1000 → frm.harvest_5000 → frm.breed_200 → frm.trades_200
- **제작·양조:** cft.redstone_100 → cft.anvil_50 → cft.smelt_1000 → alc.potions_250 → cft.recipes_200
- **성장:** grw.research_50 → grw.spent_50k → grw.knowledge_complete → grw.discipline_complete
- **장비:** cft.mm_blocks → eqp.accessory_all → eqp.enhance_20_armor

### AUD conversions (section Z4)
`cmb.long_shot_25` → 5장 W1; `cmb.mace_smash_10` → 5장 W3.

**Notes.** No dependency cycle exists: parents are either earlier ladder rungs or quests of equal or earlier stage. `frm.first_capture` and `frm.capture_10` stay unregistered until the Knowledge K51 gate is resolved.

## Z7. XP Quest final audit — fishing tab placement (2026-11-30)

**Authority:** owner approval ("승인") of the fishing-tab placement proposal, which resumes the review put on hold in section M. Design-decision log only; no catalog, code, registration, test or live acceptance change.

### Approved
- **Placement.** The 14 held fishing quests are placed as branches off the chapter 1 fishing quests (S1 첫 낚시, S2 민물 도감, S3 첫 판매). Quest XP stays at the original catalog values (section Z5: added-quest XP is not reduced), so the planned total grows by 12,600 raw XP to about **428,600**.

| 장 | 퀘스트 (XP) | 부모 |
|---|---|---|
| 2장 | fsh.first_module (250) | 1장 S1 |
| 2장 | fsh.grade_four (500) | fsh.first_module |
| 2장 | fsh.sale_64 (500) | 1장 S3 |
| 4장 | fsh.water_biomes_8 (500) | 1장 S2 |
| 4장 | fsh.tier3_rig (500) | fsh.first_module |
| 4장 | fsh.multi_catch (450) | fsh.first_module |
| 4장 | fsh.fish_trap (500) | 1장 S1 |
| 5장 | fsh.grade_five (750) | fsh.grade_four |
| 5장 | fsh.ocean_trio (850) | fsh.water_biomes_8 |
| 5장 | fsh.giant_catch (1,100) | fsh.grade_five |
| 6장 누적 기록 (seventh ladder; first rung under 6장 P2) | fsh.catch_500 (1,100) → fsh.emerald_500 (1,100) → fsh.full_catalogue (1,350) → fsh.grade_five_5 (3,150) | previous rung |

- **`xpq.fsh.ocean_trio` wording fix.** The objective names the catchable species: **yellowfin tuna (황다랑어), swordfish and blue marlin**. The earlier "참다랑어" text did not match the species roster or the catalog tracker.
- **`xpq.fsh.fish_trap` is re-classed from FUTURE to NOW pending tests**, because the Fish Trap block and its loot table exist (the same rule as section X, V6). It still registers only after its own automated test passes.

### Still held (section M prerequisites stand)
All 14 fishing quests stay **unregistered** (VERIFY) until the review prerequisites of section M are met: minigame flow validated in gameplay, fishing UI crash repaired and regression-tested, modules, grades, species and rewards verified against the actual mechanics, and server-authoritative tracking with live acceptance. Specific target values wait for: the fish-sale emerald conversion (`emerald_500`), the final species roster (`full_catalogue`, currently 12), and the per-species length distributions (`giant_catch`).

### Effect on the checklist
The fishing review is resumed and the fishing quests are placed. The quest-roster items of the final audit are settled; the only item left is whether to record the implementation-prep tracker list in the repository.

## Z8. XP Quest implementation-preparation list (2026-12-01)

**Status:** work list compiled at the owner's request ("다음 작업 승인") from sections Q to Z7. It records **no new design decision** and does not authorise implementation: implementation, catalog changes and registration need a separate approval, and each quest still registers only after its own automated test passes. This closes final-audit checklist item 6.

### 1. New trackers (about 36 kinds; structure entry is one parameterised tracker)
| Area | Trackers |
|---|---|
| Chapters 1–2 | smelted-output collection, iron-or-better armor worn, blaze rod gain, Eye of Ender crafting, dimension entry, Ender Dragon kill (rematch included), first Book Option application |
| Shared | structure entry (stronghold, End City, End Ship, Pyramid, Pillager Headquarters, Woodland Mansion, floating ruins, sky temple, sky tower, Colosseum, ...) |
| Chapter 3 | End Gateway pass, successful chorus-fruit teleport, End City tower-top reach, Shulker kills per visit, Elytra glide distance and firework boost |
| Chapter 4 | villager level, map acquisition, bounty contract accept and complete, Hero of the Village, raid wins (Bad Omen included), qualified kills inside a structure |
| Chapter 5 | Etherium chain (ore, shard, ingot), sky island region, vault opening by type, elemental core acquisition, T2 weapon craft, enhance and enchant-tree nodes, 60-second kill window, death-free Trial Chamber completion, sky tower summit, Warden not awakened, kills with the T2 active skill, Wind Bow kills at 30+ blocks, Earth Mace smash kills |
| Chapter 6 | Wither kill (deaths, elapsed time, dimension), Beacon level, simultaneous presence of both bosses in one dimension, Ocean Monument clearance and time from entry |
| Chapter 7 | all ST-05 trackers (entry, rounds, central vault, no downed player, 30-minute limit, solo, three attempts, round-7 boss) |
| Fishing | grade IV and V catches, grade V on five species, length at 90% of the species maximum, Multi Catch, Reel/Minnow/Crankbait tier checks, fish trap output (existing: catch counter, fish sold counter, species-caught set) |

### 2. Quests that reuse an existing Knowledge counter (count-style tracker needed)
K1 ore types, K45 Endermen, K57 gliding, K60 structures, K61 villager trades, K64 and K65 potions. A counter stops at its largest target, so a reusing objective needs a matching "count" tracker.

### 3. Items to verify before the dependent quests register
- **S6 Sky Feather route (blocks chapter 5, and therefore chapters 6 and 7 through the unlock chain).** The audit file `IMPLEMENTATION_GAPS.md` records Sky Tower vaults giving no Sky Feather or Gale Shard, but the code now has a vault reward mixin and a rooftop vault; whether feathers actually drop is **not verified** (the sandbox could not run the Gradle tests, so `SkyTowerVaultRewardsTest` and the Sky Islands GameTests are NOT RUN, and no in-game check was possible). Run both and confirm in game; update the audit file when settled.
- Earth Mace needs a vanilla Heavy Core (believed to be a rare ominous-vault reward).
- Which cartographer level sells the Woodland Explorer Map (affects 4장 M2).
- Whether `xpq.cmb.bandits_20` counts only Pillager Headquarters mobs.
- Ocean Monument clear (B2) and three monuments (B4) are VERIFY.
- Warden-not-awakened detection (fall back to "zero shrieker activations").
- Knowledge K51 gate for the two capture quests.
- Chapter 7 is entirely VERIFY (ST-05 worldgen, map route, live validation).
- Provisional timers: Wither 5 minutes, Monument 10 minutes, Colosseum 30 minutes.
- Fishing: all review prerequisites of section M, plus the emerald conversion, the final species roster and the length distributions.

### 4. System work that belongs to the same redesign
- Ordered claiming (a quest is claimable only after its predecessors are claimed) and chapter unlocking by the designated clear quest.
- Item rewards inside the claim transaction (inventory-full rule and rollback), using the provisional reward table of section Y.
- Persistent raw-XP balance with no death loss; every former level cost converted at 10 raw XP per level; anvil rename 10; Equipment Maintenance floor 10; Book Option reset 1,000; XP shown as raw XP.
- Catalog rebuild for the roster (about 267 quests plus the fishing placement), reuse of old IDs (DUP) with target differences settled per quest, migration review for identifiers that contain a count (no player migration, section X).
- More XP sinks (owner direction of section Z5; sinks not yet designed).

### 5. Suggested order and tests
Implement and register chapter by chapter (1–2, 3, 4, 5, 6, 7); chapters 5 to 7 wait for the section 3 verification items. Every quest needs its own automated test before registration.

## Z9. XP Quest chapter 3 tracker semantics approved (2026-12-02)

**Authority:** owner approval ("1번 네 제안으로 승인") of two tracker decisions raised while preparing chapter 3. Design-decision log only; no catalog, code, registration or test change is made by this entry.

- **Achievement-recording, not inventory scanning.** Y3 강화 +15, Y4 첫 장신구 and E7 엘리트라 are completed by recording the **first achievement event** (the result is reached once; completion is never revoked). The owner's stated principle is that quests care about the outcome, so no "still holding" check is required. Scanning inventory each refresh is not the reason; the outcome model is.
- **E7 엘리트라 detection.** E7 is completed when the player first obtains an Elytra **inside the End Ship region** (the same region trackers as chapter 3 T3 and the 4장 structure-entry tracker). Obtaining it elsewhere does not count. The region check is shared with the End Ship entry tracker.
- **E3 코러스 순간이동 (2026-12-02 owner approval).** Approved implementing `xpq.dim.chorus_teleports_3` via a mixin on `TeleportRandomlyConsumeEffect.apply(Level, ItemStack, LivingEntity)` that increments counter `chorus_teleports` only when `apply` returns `true` for a `ServerPlayer`.
- **U1 큰 배낭 and backpack recipes (2026-12-02 owner approval).** Approved implementing the three owner-approved shaped backpack recipes from sections O and P (`small_backpack`, `backpack`, `large_backpack`) together with `xpq.cft.backpack_large` tracking `moreminecrafts:large_backpack` via `stat_crafted_distinct`.
- **Y6 인챈트 다섯 counting rule (2026-12-02 owner approval).** `xpq.grw.tree_nodes_5` counts the **cumulative number of successful enchantment skill-tree purchases** (`T1Operations.purchase` returning `true`, counter `enchant_tree_purchases`), rather than distinct enchantment IDs or single-item totals.
- 2026-12-02 전체 승인으로 E3·U1·Y6 구현을 승인.
- **2026-12-02 remaining Chapter 3 decisions approved by owner:**
  - **E4 (`xpq.exp.end_city_tower_top`):** Entry into the End City structure itself (`set.end_city_starts`, target 1, matching section R's "엔드 시티 첫 진입") rather than a tower-top piece check.
  - **T2 (`xpq.cmb.shulkers_visit_5`):** Shulkers killed inside an `end_city` structure or within a 2-chunk (32-block) radius during one visit (`end_city_visit_shulkers`); leaving that End City's 2-chunk zone, switching cities, changing dimensions, or dying resets the visit counter.
  - **T3 (`xpq.dim.enter_end_ship`) & E7 (`xpq.eqp.elytra`):** T3 records standing inside a `minecraft:end_city/ship` piece (`set.substructures_entered` entry `minecraft:end_city/ship`); E7 records the first gain of `minecraft:elytra` while inside a `minecraft:end_city/ship` piece (`elytra_obtained_in_end_ship`).
  - **V2 (`xpq.exp.rocket_flight`):** Immediate 1-use completion when `FireworkRocketItem.use` consumes an action while `ServerPlayer.isFallFlying()` (`elytra_rocket_boosts`, target 1).
  - **Y3 (`xpq.eqp.enhance_15`) & Y4 (`xpq.eqp.accessory_first`):** Y3 records highest enhancement level reached on successful `EnhancementOperation.apply` (`highest_enhancement_level`, target 15); Y4 records first valid accessory equipped in `AccessoryEquipmentContainer.setItem` (`accessory_equipped`, target 1).
  - **Chapter 3 ADDED NOW (`xpq.cft.parachute`, `xpq.grw.discipline_breadth`):** Approved for automated testing and registration alongside the remaining Chapter 3 `NOW` quests; `xpq.exp.parachute_landing` remains `VERIFY` / unregistered.

**Still open:** Chapters 5–7 implementation; `xpq.exp.parachute_landing` remains `VERIFY`.

**Owner approval, 2026-12-03 (recorded from the owner's statement that the registrations were approved in the implementation session).** The chapter 3 quests registered in commit `8d1774b3` are approved as registered: E4 (`xpq.exp.end_city_tower_top`), T2 (`xpq.cmb.shulkers_visit_5`), T3 (`xpq.dim.enter_end_ship`), V2 (`xpq.exp.rocket_flight`), Y3 (`xpq.eqp.enhance_15`), Y4 (`xpq.eqp.accessory_first`), E7 (`xpq.eqp.elytra`), the parachute quest (`xpq.cft.parachute`) and the discipline-breadth quest (`xpq.grw.discipline_breadth`), together with E3, U1 and Y6 approved on 2026-12-02. The earlier "hold" for E4, T2, T3/E7, V2, Y3 and Y4 is superseded by this approval.

## Z10. XP Quest chapter 4 tracker semantics approved (2026-12-03)

**Authority:** owner decisions finalized on 2026-12-03 for Chapter 4 (Overworld grand structures). Design-decision log only; implementation and per-quest registration are gated on automated GameTests.

- **A (`M4` `xpq.exp.enter_grand_structure` & `W2` `xpq.exp.enter_mansion`):** All 5 grand structure types count (`moreminecrafts:st01_pyramid`, `moreminecrafts:st03_pillager_headquarters`, `minecraft:mansion`, `minecraft:monument`, `minecraft:trial_chambers`) using piece-level structure entry into `set.structure_types_entered`. `W2` filters on `minecraft:mansion`.
- **B (`P1` `xpq.exp.pyramid_chests_3`):** Tracked by opening ST-01 Royal Chests (`RoyalChestRuntime.tryOpen`), deduplicated per physical chest (`set.royal_chests_opened`, `instanceId:role`). Vanilla desert pyramid loot tables are not used.
- **C (`O1` `xpq.exp.outpost_loot`):** Tracks both vanilla `minecraft:chests/pillager_outpost` loot generation and opening containers inside generated ST-03 Pillager Headquarters (`moreminecrafts:st03_pillager_headquarters`, `St03LootManager`), recorded into `set.outpost_loot`.
- **D (`V2` `xpq.frm.professions_5` & `V3` `xpq.frm.master_trade`):** `V2` tracks distinct villager professions traded (`set.villager_professions_traded`, target 5). `V3` tracks trading with a level 5 (Master) villager (`master_villager_trades`, target 1).
- **E (`M5` `xpq.cmb.structure_guardians`):** Tracks killing 3 distinct hostile mob types (`MobCategory.MONSTER`) inside any of Decision A's 5 grand structures (`set.grand_structure_hostiles_killed`).
- **F (Chapter 4 clear `xpq.boss.grand_structure_conquest`, 9,350 XP):** Completed by opening an ST-01 Royal Chest **or** killing an Evoker inside `minecraft:mansion` (`grand_structure_conquest`). Stronghold commander chest condition remains disabled until the stronghold map path is implemented.
- **`M2` · `M3` · `W1`:** `M2` (`xpq.frm.cartographer_lv4`) tracks reaching/interacting/trading with a level 4+ Cartographer (`cartographer_max_level`, target 4). `M3` (`xpq.exp.explorer_map`) and `W1` (`xpq.exp.mansion_map`) record receiving an explorer map (`explorer_map_traded`) or woodland mansion map (`mansion_map_traded`) via villager trade (outcome-recorded, no "currently holding" check).
- **`B1` · `B2` (`xpq.cmb.bounty_first`, `xpq.cmb.bounty_3`):** Counts `ContractService.act` accept and complete transitions (`bounty_milestones`); rewards are excluded.
- **`V7` (`xpq.boss.hero_of_village`):** Tracks vanilla advancement `minecraft:adventure/hero_of_the_village` (`M1` `xpq.frm.first_trade` tracks `minecraft:adventure/trade`).
- **`G1` · `G2` · `G3` · `G4`:** `G1` (`xpq.eqp.enhance_20`) reuses `highest_enhancement_level` (target 20); `G2` (`xpq.grw.research_25`) keeps approved target 20 (`research_nodes`, ID mismatch noted without renaming); `G3` (`xpq.grw.knowledge_50`) corrects catalog target from `1` to `50` (`knowledge_count`); `G4` (`xpq.eqp.accessories_3`, catalog ID `xpq.eqp.accessories_3`) records peak simultaneously equipped accessories (`max_accessories_equipped`, target 3).

## Z10b. XP Quest chapter 4 implementation decisions (2026-12-03, from the implementation session)

**Authority:** owner answers on 2026-12-03 to the chapter 4 questions. Design-decision log only; no catalog, code, registration or test change is made by this entry.

- **A (M4 `xpq.exp.enter_grand_structure`):** every grand structure counts: ST-01 Colossal Pyramid, ST-03 Pillager Headquarters, the vanilla Woodland Mansion, Ocean Monument, and the copper-chest trial structure (read as Trial Chambers). Entry credit is the real generated structure, as in section T.
- **B (P1 `xpq.exp.pyramid_chests_3`):** recommended option (owner: "권장안"). Recorded as: royal-chest reward hook of ST-01 Colossal Pyramid. *Agent assumption: the recommendation was taken to mean the structure's own royal chest rather than the vanilla desert-temple table.*
- **C (O1 `xpq.exp.outpost_loot`):** same principle as B (owner: "마찬가지"): the ST-03 Pillager Headquarters chest counts, in addition to vanilla pillager-outpost loot.
- **D (V2 `xpq.frm.professions_5`, V3 `xpq.frm.master_trade`):** recommended option (owner: "권장안"). V2 counts distinct villager professions traded with; V3 counts a trade with a level-5 (Master) villager. *Agent assumption, same as B.*
- **E (M5 `xpq.cmb.structure_guardians`):** decided by the agent under owner delegation ("임의로"): the structures in A; any hostile mob type; three distinct mob types killed inside an entered structure.
- **F (clear `xpq.boss.grand_structure_conquest`):** decided by the agent under owner delegation ("임의로"): either opening a ST-01 royal chest, or killing an Evoker inside the Woodland Mansion. The Pillager Headquarters commander chest stays inactive until its map route is implemented.

**Corrections to the approved design (not new decisions):** the `xpq.grw.knowledge_50` target in the catalog is 1 and must become 50; the accessories quest ID is `xpq.eqp.accessories_3`.

**Confirmation (2026-12-03):** the owner confirmed option 1 for B, C and D, so the agent assumptions above are now owner decisions: B counts ST-01 royal-chest openings, C counts vanilla pillager-outpost chests plus ST-03 Pillager Headquarters chests, and D counts distinct villager professions traded with (V2) and a trade with a Master (level 5) villager (V3).

## Z11. XP Quest chapter 5 S6 (`xpq.dim.sky_feathers_2`) tracker & registration (2026-12-03)

**Authority:** owner decisions finalized on 2026-12-03 for Chapter 5 S6 (`xpq.dim.sky_feathers_2`).

- **Tracker:** `counter` with key `sky_feathers_from_vaults`, target `2`. Incremented in `SkyTowerVaultRewards.recordEjectedRewards` (invoked from `SkyTowerVaultRewardMixin`) only when a Sky Tower vault ejects `moreminecrafts:sky_feather`.
- **Registration:** `xpq.dim.sky_feathers_2` updated to `status: NOW`, `registered: true`, and added to `XpQuestCatalogDataTest.REDESIGN_GATED`, gated on `QuestChapterFiveS6GameTests` and remote GitHub Actions CI.

## Z12. Chapter 5 decisions (2026-12-04)

**Authority:** owner answers to the chapter 5 questions.

1. **K2 (`xpq.cmb.breeze_burst`) parent:** approved as the core path `S6 → K2 → X`. The parent is `xpq.dim.sky_feathers_2`.
2. **하늘섬 착지 (S1 `xpq.exp.sky_landing`):** the player is on the ground (fallen, not in the air) and a sky-island block lies within 2 chunks of the player.
3. **시련의 방 완주 (K1 `xpq.dim.trial_chamber_clear`):** "방 전체 클리어" — the whole trial chamber is cleared.
4. **워든 미소환 (A1 `xpq.dim.ancient_city_quiet`):** approved as written, with the fallback "비명 감지기 작동 0회" if detection is unreliable.
5. **C4 첫 코어 (`xpq.eqp.first_t2_core`):** not implemented yet, so this is skipped and recorded as the next task.

**Next task (recorded):** C4 first elemental core — define the three cores (태풍의 눈, 천둥의 심장, 고대의 심장) and their acquisition trackers, after the chapter 5 sky and trial work.

### Chapter 5 Batch 1 & 2 implementation and registration (2026-12-04)

- **Batch 1 (9 quests, `stat_crafted`, target 1, gated on `QuestChapterFiveBatch1GameTests`):** `xpq.cft.etherium_ingot` (`moreminecrafts:etherium_ingot`), `xpq.cft.titanium_ingot` (`moreminecrafts:titanium_ingot`), `xpq.cft.adamantium_ingot` (`moreminecrafts:adamantium_ingot`), `xpq.cft.gale_shard` (`moreminecrafts:gale_shard`), `xpq.cft.feather_charm` (`moreminecrafts:feather_charm`), `xpq.eqp.wind_bow` (`moreminecrafts:wind_archers_bow`), `xpq.eqp.wind_sword` (`moreminecrafts:wind_sword`), `xpq.eqp.earth_mace` (`moreminecrafts:earth_mace`), `xpq.eqp.lightning_sword` (`moreminecrafts:lightning_sword`).
- **Batch 2 (12 quests, gated on `QuestChapterFiveBatch2GameTests`):**
  - `C1` (`xpq.min.etherium_ore`): reuses `set.natural_ore_mined` (`distinct_groups`: `moreminecrafts:etherium_ore|moreminecrafts:deepslate_etherium_ore`).
  - `C2` (`xpq.cft.etherium_shard`): `stat_crafted` (`moreminecrafts:etherium_shard`, smelting/blasting output only).
  - `S1` (`xpq.exp.sky_landing`): `counter` `sky_island_landed` via `QuestSkyIslandTracker` (player grounded, not gliding, within 2 chunks / 32 blocks of a generated `sky_island_*` piece).
  - `S2` (`xpq.exp.floating_ruins`), `S3` (`xpq.exp.sky_temple`), `S4` (`xpq.exp.sky_tower_enter`): `counter` trackers (`sky_floating_ruins_entered`, `sky_temple_entered`, `sky_tower_entered`) matching Jigsaw template pieces inside `sky_island_*` structures (plus `SkyIslandRegion.inSkyTower` / registered `SkyTowerLayout.Site` for S4).
  - `S5` (`xpq.dim.sky_tower_summit_vault`): `counter` `sky_tower_summit_vaults_opened` via `SkyTowerVaultRewards.onVaultRewarded` when `isRooftopVault(level, pos)`.
  - `S7` (`xpq.cmb.sky_mobs_3`): `stat_killed_each` (target 3) over SKY-MOB Group C (`cloud_wraith`, `skyguard_archer`, `crystal_bug`, `cloud_slime`, `fallen_sentinel`).
  - `K1` (`xpq.dim.trial_chamber_clear`): `counter` `trial_chamber_cleared_no_death` via `QuestTrialChamberClear` (all loaded Trial Spawners in a `minecraft:trial_chambers` structure in `COOLDOWN`, player inside/near chamber without dying in that chamber).
  - `K2` (`xpq.cmb.breeze_burst`): `counter` `breeze_burst_60s` (target 3) via `QuestCombatKills` 60-second (1,200-tick) sliding window on credited `minecraft:breeze` kills.
  - `A1` (`xpq.dim.ancient_city_quiet`): `counter` `ancient_city_quiet_chests` (target 3) via `QuestAncientCityQuiet` + `QuestSculkShriekerMixin` (3 distinct `ancient_city` / `ancient_city_ice_box` chests; any Sculk Shrieker activation or nearby Warden spawn resets the active streak).
  - `A2` (`xpq.boss.tomb_guardian`): `stat_killed` (`moreminecrafts:tomb_guardian`, target 1).
- **Skipped per Z12:** `C4` (`xpq.eqp.first_t2_core`) remains unregistered and unimplemented.

## Z13. Chapter 5 X (`xpq.eqp.first_t2_weapon`) and G2 (`xpq.grw.first_t3`) implementation and registration (2026-12-04)

**Authority:** owner delegation on 2026-12-04 for Chapter 5 clear quest X and research quest G2.

- **X (`xpq.eqp.first_t2_weapon`, clear 9,350 XP):** `stat_crafted_distinct`, target `1`, entries `moreminecrafts:wind_archers_bow`, `moreminecrafts:wind_sword`, `moreminecrafts:earth_mace`, `moreminecrafts:lightning_sword` (excludes `flame_sword` and `flowing_water_sword` whose bosses are unbuilt). Parent remains `xpq.cmb.breeze_burst`.
- **G2 (`xpq.grw.first_t3`, 1,500 XP):** `research_tier`, key `T3` (verified against `ResearchDefinition.tier()` in `ResearchCatalog`), target `1`. Existing catalog parent unchanged.
- **Test gate & registration:** `QuestC3ThresholdGameTests.inject` extended with `research_tier` case; both quests gated on `QuestChapterFiveBatch3GameTests`, added to `XpQuestCatalogDataTest.REDESIGN_GATED`, and registered after CI GameTest pass.

## Z14. Chapter 5 T3 (`xpq.cmb.elemental_skills`) implementation and pending decisions for T1, T2, G1 (2026-12-04)

**Authority:** owner delegation on 2026-12-04 (T3 approved in section Z; T1, T2, and G1 held pending owner confirmation).

- **T3 (`xpq.cmb.elemental_skills`, 1,600 XP):** `counter` `elemental_skill_kills`, target `30`, parent `xpq.eqp.first_t2_weapon`. All T2 weapon right-click active skills (`WindBladeAbility`, `FlameCleaveAbility`, `WaterDiveRuntime`, `ElementalSwordItem.LightningSlash`, `EarthMaceItem.EarthShatter`) route damage through `ElementalCombat.hurtByActiveSkill`, which credits `XpQuestHooks.elementalSkillKill` only when a `MobCategory.MONSTER` target dies from that skill hit. Gated on `QuestChapterFiveT3GameTests`, added to `XpQuestCatalogDataTest.REDESIGN_GATED`, and registered after CI GameTest pass.
- **Held pending owner decisions (not implemented, unregistered):**
  - **T1 (`xpq.eqp.t2_plus5`):** requires confirmation of achievement-recording semantics (proposed: Z9 Y3-style peak enhancement level reached on a T2 weapon).
  - **T2 (`xpq.eqp.t2_enchant_nodes_3`):** requires confirmation of counting enchant skill-tree node purchases specifically targeting a T2 weapon (distinct from generic `enchant_tree_purchases`).
  - **G1 (`xpq.grw.t2_research_5`):** parent is currently `xpq.eqp.first_t2_core` (C4, skipped per Z12); requires owner decision on replacement parent.

## Z15. Chapter 5 T1 and T2 implementation & registration; G1/G2 held under C4 (2026-12-05)

**Authority:** owner decisions finalized on 2026-12-05 for Chapter 5 T1, T2, G1, and G2.

- **G1 (`xpq.grw.t2_research_5`) & G2 (`xpq.grw.first_t3`) held under C4:** Both keep their approved parent `xpq.eqp.first_t2_core` (C4). Remaining unclaimable until C4 is implemented is the approved design; neither parent nor registration state is changed (`G1` remains unregistered, `G2` remains registered).
- **T1 (`xpq.eqp.t2_plus5`, 1,300 XP):** Achievement-recording semantics (same pattern as Z9 Y3). `counter` `t2_enhance_reached_5`, target `1`, parent `xpq.eqp.first_t2_weapon`. `EnhancementOperation.apply` passes the enhanced equipment stack to `XpQuestHooks.enhancementApplied`, which seeds `t2_enhance_reached_5` to `1` once a T2 weapon reaches `+5` or higher (never revoked).
- **T2 (`xpq.eqp.t2_enchant_nodes_3`, 1,300 XP):** Cumulative across different T2 weapons. `counter` `t2_enchant_tree_purchases`, target `3`, parent `xpq.eqp.first_t2_weapon` (separate from Y6's `enchant_tree_purchases`). `T1Operations.purchase` increments `t2_enchant_tree_purchases` by `1` on each successful enchant skill-tree node purchase targeting a T2 weapon (`XpQuestHooks.isT2Weapon`).
- **Test gate & registration:** Both gated on `QuestChapterFiveT1T2GameTests`, added to `XpQuestCatalogDataTest.REDESIGN_GATED`, and registered after CI GameTest pass.





## Z16. Pending-tracker completion: owner delegation, VERIFY promotion and tracker definitions (2026-12-09 to 2026-12-13)

**Authority:** owner decisions in the quest-registration session (2026-12-09 to 2026-12-13). The owner put every pending-tracker quest in scope, delegated all tracker and technical choices to the agent ("기술적인 부분은 전부 네가 결정"), and answered the open questions on 2026-12-11. Implemented and registered in PRs #359, #361, #362, #363, #365, #366 and #368 (merged to `main` at `9de9efd1`). Live validation is pending for every quest below.

### Owner decisions

1. **VERIFY promotion (2026-12-11).** A VERIFY quest moves to NOW and registers once an automated test proves its mechanic. This supersedes, for the quests listed here, the earlier "stay VERIFY" pins, including section W's "Chapter 7 is entirely VERIFY until ST-05 is verified" and the monument pins on `xpq.boss.monument_clear` / `xpq.boss.monuments_3`. Live validation remains a separate, pending step.
2. **`xpq.eqp.accessory_all`: 12 distinct accessory types.** The quest completes after any 12 distinct accessory types have ever been held or equipped (19 accessory definitions exist; "all" is read as the original 12-type count, not every definition).
3. **`xpq.min.ore_types_5` and `xpq.eqp.first_book_option`: condition left to the agent.** Definitions are under "Tracker definitions" below.
4. **Scope:** registration is the goal; quests are result content and must not alter gameplay. Only a genuinely important design issue goes back to the owner.

### Tracker definitions chosen under the delegation

All evidence is per player, recorded once where noted, and never revoked. Rewards, layers, chapter budgets and the 288-quest ledger are unchanged.

| Quest | Evidence (tracker) | Notes |
|---|---|---|
| `xpq.min.all_wood` | `stat_mined_distinct`, 11 log/stem types | target 11 as catalogued (the draft text says 12) |
| `xpq.eqp.first_t2_core`, `xpq.eqp.t2_cores_3` | `set.t2_cores_obtained`: each T2 core first held in the direct inventory | completes Z12 "next task" (C4) |
| `xpq.eqp.t2_plus15`, `xpq.eqp.t2_plus20` | `t2_enhance_reached_15/20`: T2 weapon reaches the milestone | extends the Z15 T1 pattern |
| `xpq.eqp.accessory_full` | `max_accessories_equipped` at 5 | same evidence as accessories_3 |
| `xpq.eqp.accessory_all` | `set.accessories_obtained`, 12 distinct types held or equipped | owner decision 2 |
| `xpq.min.ore_types_5` | `knowledge_seen` `ore_types_mined` (K1), target 5 | reuses K1 as the draft (E5) states |
| `xpq.eqp.first_book_option` | `book_options_applied`: one successful Book Option apply | agent definition (owner decision 3) |
| `xpq.alc.potion_types_5`, `splash_potion`, `enhanced_pair` | `potion_types_brewed` (K), `splash_types_3`, `set.potion_enhanced_pairs` | existing brewing evidence |
| `xpq.frm.trades_30` | vanilla `traded_with_villager` statistic | |
| `xpq.exp.structures_5` | `set.structure_types_entered` | |
| `xpq.grw.first_tree_node` | `t2_enchant_tree_purchases` | |
| `xpq.frm.tame_two` | `set.tamed` wolf and cat | draft F4 |
| `xpq.exp.cave_biomes_2` | `cave_biomes_visited`: lush caves and dripstone caves | draft E1 |
| `xpq.frm.composite_foods`, `xpq.cft.sleeping_bag`, `xpq.cft.mm_blocks` | crafted-item statistics | released from the Q1B source block by a real result-slot craft test; mm_blocks counts the 4 existing MM metal blocks |
| `xpq.cmb.long_shot_25`, `xpq.cmb.mace_smash_10` | `kills_long_shot`, `kills_mace_smash` | existing combat evidence |
| `xpq.min.adamantium_debris` | `natural_mined.moreminecrafts:adamantium_debris` | verified-natural ore only |
| `xpq.frm.first_capture`, `xpq.frm.capture_10` | `set.mobs_captured`: distinct mob types captured with the capture tool | |
| `xpq.cmb.elemental_100` | `kills_t2_weapon`: hostile kills with a T2 weapon (arrows included) | |
| `xpq.cmb.gauntlet_50` | `kills_gauntlet`: hostile melee kills with a gauntlet or void rift gauntlet | |
| `xpq.grw.t2_research_5` | `research_tier` T2, target 5 | parent C4 is now registered (Z15 hold lifted) |
| `xpq.boss.omen_raids_3` | `omen_raid_wins`, target 3 | |
| `xpq.grw.wall_jump_50`, `fall_roll_20`, `climbing_100` | successful wall jumps; consumed fall rolls; climbing height in mm (divisor 1000) | VERIFY to NOW |
| `xpq.min.vein_500`, `xpq.min.lumberjack_200` | extra blocks broken by the Vein Mining / Lumberjack chain | VERIFY to NOW |
| `xpq.frm.villager_discount_20` | trades whose price the Villager Trading research discount lowered | VERIFY to NOW |
| `xpq.frm.soil_study_harvest` | mature crops harvested while holding Soil Study | VERIFY to NOW |
| `xpq.alc.shock_10` | distinct creatures that received Shock from the player or their projectile | VERIFY to NOW |
| `xpq.eqp.custom_enchant_5`, `custom_enchant_all` | distinct MoreMinecrafts enchantments ever held (gear or books), 11 in total | VERIFY to NOW |
| `xpq.min.drill_1000`, `xpq.alc.injector`, `xpq.cft.portable_furnace` | fuelled drill blocks; potions injected; items smelted in the portable furnace | |
| `xpq.frm.auto_farm`, `xpq.fsh.fish_trap` | harvests / catches credited to the player who placed the block (owner stored on the block entity) | |
| `xpq.bld.beacon_1`, `xpq.bld.beacon_4` | vanilla advancements `nether/create_beacon`, `nether/create_full_beacon` | draft P3 / P3b |
| `xpq.boss.wither_trial` | Wither killed within 5 minutes (6,000 ticks) of spawning | provisional timer of section W |
| `xpq.boss.twin_simultaneous` | each boss killed while the other lives in the same dimension; the pair within 10 minutes | draft B1 |
| `xpq.boss.monument_clear`, `monuments_3` | `set.monuments_cleared` | VERIFY to NOW |
| `xpq.boss.monument_10min` | clear within 10 minutes of the player's first fight inside that monument | draft B3; first-fight time is kept in memory |
| `xpq.exp.parachute_landing` | deploy in the air, land 60+ blocks lower with no damage | VERIFY to NOW |
| `xpq.fsh.giant_catch` | a fish at least 90% of its species' maximum length | VERIFY to NOW |
| `xpq.exp.sleeping_bag_biomes` | nights slept through in a sleeping bag, one per distinct biome | VERIFY to NOW |
| `xpq.exp.biomes_all_overworld` | `biomes_visited` over the 66-biome 26.3 roster (all vanilla biomes except `the_void`) | VERIFY to NOW; **target set to 66** so progress shows the denominator |
| `xpq.frm.harvest_1000`, `harvest_5000` | `crops_harvested` (mature crop breaks) | released from the Q1B source block by a real break test |
| `xpq.exp.sail_20k` | boat distance statistic | registered; the canary test now checks the quests that stay unregistered |
| Chapter 7 (all ten `xpq.boss.arena_*` and `xpq.boss.immortal_gladiator`) | arena attempt events: entry, wave clears 1/3/5, successful run (Immortal Gladiator, completed runs, deathless, within 30 minutes, solo) and an ominous vault opened inside an arena site | VERIFY to NOW (owner decision 1); 30 minutes is section W's provisional figure |

### Still unregistered (no achievable path)

- `xpq.grw.throwable_pickaxe`: the throwing pickaxe exists only as a research entry; no thrown-pickaxe gameplay is implemented.
- `xpq.eqp.all_t2_cores`: the Burning Heart and Heart of Currents have no acquisition source.

Each registers as soon as its feature or source exists. Result on `main`: **286 of 288 registered**.

> **Later state (2026-12-20):** both quests above were registered afterwards (all 288 registered on `main` @ `306d6ae8`). For `0.1.0-alpha.1` the owner withheld four quests whose utility items have no recipe (`xpq.cft.portable_furnace`, `xpq.fsh.fish_trap`, `xpq.frm.first_capture`, `xpq.frm.capture_10`), so **284 of 288** are registered. See [A_XP_QUEST_CATALOG.md](../A_XP_QUEST_CATALOG.md) and the 2026-12-20 note in `docs/CONTENT_AUTHORITY_INDEX.md`.
