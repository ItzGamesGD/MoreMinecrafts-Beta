# Play-loop audit — 2026-12-20

Base: `main` @ `306d6ae8`. Scope: every `moreminecrafts` item, boss, mob, structure, quest, research node, the T1→T2→T3
chain and the XP economy. This audit records facts and owner questions. It changes no gameplay and no authority.

- Per-item table (162 rows): [`PLAYLOOP_AUDIT_2026-12-20.tsv`](PLAYLOOP_AUDIT_2026-12-20.tsv). Columns: item, source, use, earliest survival stage, verdict, note or minimal fix, owner question.
- Generators:
  - `scripts/release-validation/playloop_scan.py` reads the JSON sources and uses (recipes, loot tables, trades, trial spawners, research costs, quest trackers, advancements, tags) and the Java references.
  - `scripts/release-validation/playloop_audit.py` adds the Java-only sources and the hand-checked verdicts.
- Creative tabs and commands never count as a source.
- Stage key (estimated from the source): S0 wood/stone, S1 iron/fishing, S2 diamond/deep ores, S3 Nether, S4 structures/bosses (T2), `-` = not reachable in survival.

## B4 — verdict counts (162 items)

| Verdict | Count | Items |
|---|---|---|
| OK | 117 | see TSV |
| NO_SOURCE | 9 | `miner_lantern`, `potion_injector`, `portable_furnace`, `mining_drill`, `fish_trap`, `mob_capture_tool`, `t1_double_jump`, `t1_sprint_acceleration`, `t1_sustained_recovery` |
| UNREACHABLE | 4 | `deep_sea_pearl`, `snow_charm`, `captured_mob_egg`, `skeleton_king_chain` |
| COMMAND_ONLY | 1 | `foundation_probe` (ability probe) |
| TEMP/DEFERRED | 15 | `abyssal_pearl_core`, `mermaid_scale`, `permafrost_crystal`, `void_star_shard`, `void_gravity_core`, `rift_core`, `void_rift_gauntlet`, `dark_energy_staff`, 7 T3 weapons |
| RETIRED | 16 | 10 retired fish, `reel_4/5`, `crankbait_4/5`, `minnow_4/5` (Stage 3 L14/L16) |
| NO_USE / DEAD_END_REWARD | 0 | — |

Items with a source but no JSON use are all end items (weapons, armour, accessories, rod modules, blocks).
The 6 `tomb_*` items are Tomb Guardian VFX display models, not player items.

**No gap was implemented.** None of the gaps has an authority that defines both its source and its use. Each one is an owner question below.

## B3 — prompt candidates checked

| Candidate in the prompt | Repo fact | Verdict |
|---|---|---|
| `abyssal_pearl_core` | No source. Index L26: the sea dragon drop list keeps it "pending owner decision". Its only use is the `deep_sea_pearl` recipe. | TEMP/DEFERRED; `deep_sea_pearl` UNREACHABLE (Q1) |
| `mermaid_scale` | No source, same row L26. Its only use is the `whisper_of_the_sea` recipe. | TEMP/DEFERRED. **`whisper_of_the_sea` is still obtainable** (shipwreck treasure 5%, `T2StructureChestAccessories`) (Q1) |
| `permafrost_crystal` → `snow_charm` | No source. Index L296: a snowy natural-spawn boss, identity deferred. | TEMP/DEFERRED; `snow_charm` UNREACHABLE (Q2) |
| `shimmering_soul_glass` → `phantom_mirror` | **Has a source**: ST-01 royal chest PRIMARY 50% ×1 (`RoyalChestRewardModel.SOUL_GLASS_CHANCE`; index L295). `phantom_mirror` also comes from ancient city 5% and St03. | OK (the prompt's candidate does not hold) |
| `void_gravity_core` → `heart_of_gravity` | The core has no source (index L296: End ST-07/ST-08). **`heart_of_gravity` is obtainable** from St03 premium loot. | Core TEMP/DEFERRED; accessory OK, recipe blocked (Q3) |
| `void_star_shard` (`star_covenant`, `deep_sea_pearl`, `whisper_of_the_sea`) | No source (index L21/L296). It is used only by the `star_covenant` recipe. `rift_eye` uses end rods until it has a source. `star_covenant` is obtainable from St03 and the Sky Tower rooftop vault. The `deep_sea_pearl` and `whisper_of_the_sea` recipes do not use it; their blockers are Q1. | TEMP/DEFERRED (Q3) |
| `rift_core`, `void_rift_gauntlet` | Index L19: temporary registration, no recipe, drop or use, placeholder textures. `void_rift_gauntlet` is only named in `QuestCombatKills`. | TEMP/DEFERRED (Q7) |
| 7 T1 accessories "St03PremiumLoot only" | **Only 4 of the 7 are in `St03PremiumLoot.COMBAT_ACCESSORIES`**: `t1_combo`, `t1_crisis_escape`, `t1_heavy_buffer`, `t1_status_resilience`. `t1_double_jump`, `t1_sprint_acceleration` and `t1_sustained_recovery` have no source. The backlog's A-01 ("no T1 acquisition path, /give") is older than the St03 pool. | 4 OK, 3 NO_SOURCE (Q4) |
| 7 T3 weapons with no recipe | Confirmed. Index L44 (T3 implementation status) says "no recipe, material or drop", and the signature material names and quantities are not decided. | TEMP/DEFERRED (Q6) |
| Sky wyvern and floating jellyfish are command-only | Confirmed: registered in `BoneMobs` ("None has a natural spawn yet"), spawned only by `/mmmob`. `sky_feather` is still obtainable from the sky island chests and vault. | COMMAND_ONLY mobs (Q10) |
| Lava forgemaster has no arena | The arena and encounter trigger are deferred (index L294). The boss is still reachable: `forgemaster_summon_ember` is crafted from Blazing Relic Core ×2 and summons it (`BossSummonItem`). | Boss reachable; arena TEMP |
| Boss quests (`boss` key) vs #396 boss kill XP | #396 (`15d1b1e`) is on `main`: boss kill XP 50/100/100/250/500, recorded in the index L29 elite row. **No quest in `xp_quest/catalog.json` uses the `boss` key**; only `EliteQuestKey.BOSS` exists. The index "Boss bestiary" row still says "Boss quests and XP rewards are not defined yet". | Boss quests undefined (Q11) |
| `reel/crankbait/minnow_4/5` | Stage 3 L16: retired ids, excluded from recipes, kept for old saves. | RETIRED (not broken) |
| ST-11 Nether structures | Only on Draft PR #394 (`claude/st11-worldgen-20261218`, open, not merged). On `main` the Nether has no ST-11 structure. | Out of scope for `main` |

## B2 — bosses, mobs, structures

**Bosses (10 in `NewMobEntities.BOSS_IDS` plus the Skeleton King):**

| Boss | Survival entry | Status |
|---|---|---|
| `tomb_guardian` | ST-01 pyramid encounter | OK |
| `immortal_gladiator` | ST-05 colosseum (natural generation on) | OK |
| `piglin_forgemaster` | `forgemaster_summon_ember` (recipe) | OK; arena deferred |
| `hydrothermal_prismarine_sea_dragon` | `poseidon_summon_conch` (recipe), ocean only | OK; drop list partially pending (Q1) |
| `crying_obsidian_rift_weaver` | `RiftWeaverRitual`: 4 × `rift_eye` on the End main island | OK (temporary `rift_eye` recipe) |
| `soul_lantern_ferryman` | **None**: no spawn, summon or structure. Index L25: "a new Nether structure", how the Ferryman fits is not decided. | UNREACHABLE (Q9); blocks the Thanatos Mace signature material |
| `deep_sea_poseidon` | Locked by the owner (index L27) | TEMP |
| Skeleton King (vanilla skeleton + mixin) | **Command only** (`SkeletonKingCommand`, `LiveTestCommand`). Roadmap L275: survival role UNKNOWN. | COMMAND_ONLY (Q8); its drop `skeleton_king_chain` is UNREACHABLE |

**Mobs (86 entity ids in `en_us.json`):**
- 40 spawn naturally (`CustomMobCatalog`).
- 11 elite and roster mobs spawn naturally (`EliteSpawns`). `basalt_rift_marauder` spawns through the `basalt_rift_arena` structure `spawn_overrides`.
- Structure or trial-spawner mobs:
  - ST-01 mummies/archers/servants;
  - ST-03 garrison;
  - sky-island variants;
  - Sky Tower trial spawners for the five SKY-MOB mobs;
  - `gold_guide_golem` (pyramid entrance).
- The zombie variants (bomb/leap/mining giant) roll on natural spawn (`ZombieMixin.finalizeSpawn`).
- Only `sky_wyvern` and `floating_jellyfish` are command-only (Q10).
- The rest are boss parts or displays: arms, skulls, orbs, segments, ritual displays, `tomb_vfx`.

**Structures:**
- All 12 JSON structures have a `structure_set`: basalt rift arena, 8 sky islands, ST-01, ST-03, ST-06.
- ST-05 and the Sky Tower are placed from Java.
- ST-07/ST-08 (End) and ST-11 (Nether) are not on `main`.

## B2 — quests (288), research (70), T1→T2→T3, XP

**Quests:**
- All 288 are `status: NOW` and `registered: true`. (On `main` at audit time. After the owner decision below, four are withheld: 284 of 288 registered.)
- Every counter key resolves to Java. Three are built at runtime: `arena_round_`, `natural_mined.` and `t2_enhance_reached_`.
- 18 quests also carry item rewards (vanilla items, `etherium`, and 196 `enhancement_stone` in total).

**Four quests can't be completed** (2,600 raw XP). They depend on NO_SOURCE utility items (Q5):

| Quest | Blocker |
|---|---|
| `xpq.cft.portable_furnace` | `portable_furnace` has no source |
| `xpq.fsh.fish_trap` | `fish_trap` has no source |
| `xpq.frm.first_capture` | `mob_capture_tool` has no source |
| `xpq.frm.capture_10` | `mob_capture_tool` has no source |

`xpq.eqp.accessory_all` (12 distinct accessories) is still reachable: 18 accessories have a source.

**Research:**
- 70 nodes, 130,360 raw XP in total.
- No mod item is a research material, so no research cost is blocked.
- The 7 `*_root` prerequisites are handled in Java (`KnowledgeRuntime`).

**Equipment chain:**
- T1: vanilla gear, the daggers and greatswords (recipes), 4 St03 T1 accessories and 3 elite-material T1 accessories.
- T2: all 6 weapons can be crafted (Etherium Ingot + core):

  | Weapon | Core | Core source |
  |---|---|---|
  | `flame_sword` | `burning_heart` | Forgemaster |
  | `flowing_water_sword` | `heart_of_currents` | sea dragon |
  | `wind_sword` | `eye_of_typhoon` | trial chamber 5% |
  | `lightning_sword` | `heart_of_thunder` | ominous trial 5% |
  | `earth_mace` | `ancient_heart` | Tomb Guardian, ancient city 3% |
  | `wind_archers_bow` | `gale_shard` | sky vault |

- `dark_energy_staff` is deferred (index L51).
- **The chain stops at T2**: no T3 weapon has a recipe (Q6).

**XP economy (facts, no judgement):**

| Flow | Raw XP |
|---|---|
| Quests (source) | 408,050 |
| Research (sink) | 130,360 |
| Enhancement to +20 (sink, per item) | 1,900 |
| Boss kills | 50 / 100 / 100 / 250 / 500 |
| High / mid elite kills | 30 / 15 |

## Owner questions

Each question gives 2–3 options. No option was chosen in this audit; the owner decisions of 2026-12-20 are recorded below the questions.

- **Q1** (`abyssal_pearl_core` and `mermaid_scale`, from the sea dragon drops): `deep_sea_pearl` can't be obtained.
  - A) add both to the sea dragon drop list (the owner sets rate and count);
  - B) keep pending and release with `deep_sea_pearl` unobtainable (`whisper_of_the_sea` stays reachable via shipwrecks);
  - C) give `deep_sea_pearl` a temporary chest source.
- **Q2** (`permafrost_crystal`): `snow_charm` can't be obtained.
  - A) implement the snowy natural-spawn boss before release;
  - B) give the crystal a temporary source;
  - C) release with `snow_charm` unobtainable.
- **Q3** (TEMP: `void_star_shard`, `void_gravity_core`) — 배포 전 결정 필요? The `star_covenant` and `heart_of_gravity` recipes are blocked, but both items drop from St03.
  - A) no, wait for ST-07/ST-08;
  - B) yes, give temporary sources.
- **Q4** (the 3 source-less T1 accessories: `t1_double_jump`, `t1_sprint_acceleration`, `t1_sustained_recovery`):
  - A) add them to `St03PremiumLoot.COMBAT_ACCESSORIES`;
  - B) give them recipes or another loot source;
  - C) keep `/give`-only and update A-01.
- **Q5** (Utility recipes for lantern, injector, portable furnace, drill and fish trap, and the mob capture tool): the Utility Finalization leaves their recipe and material cost "Not yet fixed", and four quests are blocked.
  - A) the owner fixes the materials and the recipes are added before release;
  - B) suspend the four quests until then;
  - C) release as is.
- **Q6** (TEMP: 7 T3 weapons) — 배포 전 결정 필요?
  - A) release with T3 unobtainable (status quo);
  - B) name the signature materials and recipes first.
- **Q7** (TEMP: `rift_core`, `void_rift_gauntlet`, `dark_energy_staff`) — 배포 전 결정 필요?
  - A) keep the temporary registrations;
  - B) decide their recipes and uses before release.
- **Q8** (Skeleton King): it spawns only by command, and `skeleton_king_chain` has no other source.
  - A) define a survival encounter or spawn;
  - B) give the chain another source;
  - C) keep command-only (`soul_chain` stays reachable via St03 and the nether bridge).
- **Q9** (TEMP: Ferryman) — 배포 전 결정 필요? It has no summon or structure on `main`, which blocks the Thanatos Mace material.
  - A) wait for the new Nether structure;
  - B) give it a temporary summon.
- **Q10** (`sky_wyvern`, `floating_jellyfish`):
  - A) add natural spawns (the owner sets biome and weight);
  - B) keep command-only.
- **Q11** (boss bestiary quests): no quest uses the `boss` key.
  - A) add boss bestiary quests (the owner sets targets and XP);
  - B) leave them undefined and reword the index "Boss bestiary" row now that kill XP exists.

## Owner decisions — 2026-12-20

The owner decided Q1–Q10 for `0.1.0-alpha.1` ("T3 무기는 이번 배포에서 숨김. 나머지는 추천대로."). Later the same day the owner also hid the six utility items and decided Q11 (B). Hiding removes an item from the creative tabs only (`ReleaseVisibility`); registrations, recipes, loot, mobs and operator commands stay. Nothing new was decided for recipes, drops, spawns or values.

| Q | Decision | What changed |
|---|---|---|
| Q1 | B: keep pending; `deep_sea_pearl` unobtainable in this release | `abyssal_pearl_core`, `mermaid_scale` hidden; `deep_sea_pearl` hidden (was in no tab) |
| Q2 | C: release with `snow_charm` unobtainable | `permafrost_crystal` hidden; `snow_charm` hidden (was in no tab) |
| Q3 | A: wait for ST-07/ST-08 | `void_star_shard`, `void_gravity_core` hidden |
| Q4 | C: keep `/give`-only | the 3 accessories hidden (were in no tab); A-01 stays DECISION in the matrix |
| Q5 | B: suspend the four quests; then also hide the utility items | 4 quests (2,600 XP) `FUTURE`/unregistered; the 6 utility items and `captured_mob_egg` hidden |
| Q6 | A, and hidden: T3 unobtainable | 7 T3 weapons hidden; `/mmt3 give` stays (operator only) |
| Q7 | A: keep the temporary registrations | `rift_core`, `void_rift_gauntlet` hidden (were in no tab); `dark_energy_staff` hidden |
| Q8 | C: keep command-only | `skeleton_king_chain` hidden; `/summonskeletonking` stays (operator only) |
| Q9 | A: wait for the new Nether structure | nothing hidden: no Thanatos material item is registered (name and count are undecided) |
| Q10 | B: keep command-only | nothing hidden: the mod has no spawn eggs; `/mmmob` stays (operator only) |
| Q11 | decided: B (owner 2026-12-20) | no boss bestiary quest in 0.1.0; the index Boss bestiary row now names the boss kill XP |

## Out-of-scope findings

- `forgemaster_summon_ember` and `poseidon_summon_conch` have models in `models/item/` but no item definition in `assets/moreminecrafts/items/`. On 26.x their icons may render as the missing model. Not changed here; item definitions were added in #403.
