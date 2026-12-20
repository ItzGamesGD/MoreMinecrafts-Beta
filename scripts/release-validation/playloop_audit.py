#!/usr/bin/env python3
"""Play-loop audit: one row per moreminecrafts item (source, use, earliest survival stage, verdict).

Usage: playloop_scan.py first (writes build/playloop_scan.json), then playloop_audit.py.
JSON sources/uses come from the scan; Java-only sources/uses and verdicts below were checked by hand against code and
docs/CONTENT_AUTHORITY_INDEX.md. Creative tabs and commands are never counted as sources.
Writes docs/validation/PLAYLOOP_AUDIT_2026-12-20.tsv (the .md is written by hand around the generated table).
"""
import json
import os
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
scan = json.load(open(os.path.join(ROOT, "build/playloop_scan.json"), encoding="utf-8"))
items = set(scan["items"]) | {"forgemaster_summon_ember", "poseidon_summon_conch", "foundation_probe"}
EXTRA_SRC = {"forgemaster_summon_ember": ["recipe forgemaster_summon_ember"], "poseidon_summon_conch": ["recipe poseidon_summon_conch"]}

# Java-only sources (file and fact).
JSRC = {
    "abyssal_relic_core": "ArtifactCoreDrops: biome mob/elite drops", "earthen_relic_core": "ArtifactCoreDrops: biome mob drops",
    "glacial_relic_core": "ArtifactCoreDrops: biome mob drops",
    "ancient_clock_spring": "T2MaterialDrops: ancient city chest, warden", "ancient_world_tree_sap": "T2MaterialDrops tomb guardian; ST-01 royal chest",
    "skeleton_king_chain": "T2MaterialDrops: Skeleton King drop", "gladiator_blood_crest": "ImmortalGladiator drop (ST-05)",
    "eye_of_typhoon": "T2CoreAcquisition: trial chamber reward 5%", "heart_of_thunder": "T2CoreAcquisition: ominous trial reward 5%",
    "ancient_heart": "T2CoreAcquisition: ancient city 3%", "shimmering_soul_glass": "RoyalChestRewardModel: ST-01 royal chest PRIMARY 50% x1",
    "relic_catalyst": "RoyalChestRewardModel: royal chest 5%", "enhancement_stone": "St03LootManager; RoyalChestRewardModel",
    "sky_feather": "SkyWyvern drop (command-only mob)",
    "gauntlet": "St03PremiumLoot: equipment pick (Manor/Armory/Commander)",
    "t1_combo": "St03PremiumLoot COMBAT_ACCESSORIES", "t1_crisis_escape": "St03PremiumLoot COMBAT_ACCESSORIES",
    "t1_heavy_buffer": "St03PremiumLoot COMBAT_ACCESSORIES", "t1_status_resilience": "St03PremiumLoot COMBAT_ACCESSORIES",
    "star_covenant": "St03PremiumLoot; Sky Tower rooftop vault", "phantom_mirror": "St03PremiumLoot; T2StructureChestAccessories ancient_city 5%",
    "heart_of_gravity": "St03PremiumLoot", "ring_of_time": "St03PremiumLoot; PyramidRoyalChestRewards 20%",
    "blood_covenant": "St03PremiumLoot; T2StructureChestAccessories bastion_treasure 15%",
    "soul_chain": "St03PremiumLoot; T2StructureChestAccessories nether_bridge 5%",
    "ember_ring": "St03PremiumLoot; T2StructureChestAccessories nether_bridge 5%",
    "ring_of_life": "St03PremiumLoot; T2StructureChestAccessories ancient_city 5%",
    "whisper_of_the_sea": "T2StructureChestAccessories shipwreck_treasure 5%",
    "seed_of_life": "PyramidRoyalChestRewards 20%",
    "bounty_contract": "ContractTrades (villager), ContractLootIntegration", "special_contract": "ContractStacks (special roll of a contract)",
}
for f in ["amur_catfish", "arapaima", "atlantic_salmon", "beluga_sturgeon", "blue_marlin", "common_carp", "crucian_carp",
          "largemouth_bass", "northern_pike", "rainbow_trout", "swordfish", "yellowfin_tuna"]:
    JSRC[f] = "FishSpecies: fishing (active 12-species roster)"

# Java-only uses / end-use.
JUSE = {
    "relic_catalyst": "accessory enhancement (anvil)", "enhancement_stone": "equipment/accessory enhancement",
    "forgemaster_summon_ember": "summons piglin_forgemaster", "poseidon_summon_conch": "summons the sea dragon (ocean only)",
    "rift_eye": "RiftWeaverRitual catalyst (x4)", "bounty_contract": "contract turn-in", "special_contract": "contract turn-in",
    "miner_lantern": "helmet lantern slot", "captured_mob_egg": "releases the captured mob",
}
for f in [k for k, v in JSRC.items() if v.startswith("FishSpecies")]:
    JUSE[f] = "FishermanFishSale"

RETIRED_FISH = ["abyssal_angler", "ancient_coelacanth", "bluegill", "catfish", "golden_koi", "perch", "pike", "salmon", "sturgeon", "trout"]
RETIRED_MODULES = ["reel_4", "reel_5", "crankbait_4", "crankbait_5", "minnow_4", "minnow_5"]
T3 = ["thanatos_mace", "poseidon_spear", "flame_axe", "thunder_gods_axe", "holy_sword_solaris", "moonlit_afterglow", "frozen_sword"]
UTILITY_NO_RECIPE = ["miner_lantern", "potion_injector", "portable_furnace", "mining_drill", "fish_trap"]

# (verdict, note/minimal fix, question id)
V = {}
for i in RETIRED_FISH:
    V[i] = ("RETIRED", "Stage 3 L14: retired fish id kept for old saves; no change", "")
for i in RETIRED_MODULES:
    V[i] = ("RETIRED", "Stage 3 L16: retired module id, excluded from recipes; no change", "")
for i in T3:
    V[i] = ("TEMP/DEFERRED", "Index L44: no recipe, material or drop; signature materials not named", "Q6")
for i in UTILITY_NO_RECIPE:
    V[i] = ("NO_SOURCE", "Add the recipe once its materials are fixed (Utility Finalization: recipe 'Not yet fixed')", "Q5")
for i in ["tomb_magic_circle", "tomb_statue", "tomb_telegraph_area", "tomb_telegraph_fan_area", "tomb_telegraph_fan_fill", "tomb_telegraph_fill"]:
    V[i] = ("OK", "Tomb Guardian VFX display model (TombVfxDisplay), not a player item", "")
V.update({
    "abyssal_pearl_core": ("TEMP/DEFERRED", "Index L26: sea dragon drop pending owner decision", "Q1"),
    "mermaid_scale": ("TEMP/DEFERRED", "Index L26: sea dragon drop pending owner decision", "Q1"),
    "deep_sea_pearl": ("UNREACHABLE", "Only source is its recipe; abyssal_pearl_core has no source", "Q1"),
    "whisper_of_the_sea": ("OK", "Shipwreck chest 5%; its recipe is blocked (mermaid_scale has no source)", "Q1"),
    "permafrost_crystal": ("TEMP/DEFERRED", "Index L296: snowy natural-spawn boss, identity deferred", "Q2"),
    "snow_charm": ("UNREACHABLE", "Only source is its recipe; permafrost_crystal has no source", "Q2"),
    "void_star_shard": ("TEMP/DEFERRED", "Index L21/L296: waits on End ST-07/ST-08; rift_eye uses end rods meanwhile", "Q3"),
    "void_gravity_core": ("TEMP/DEFERRED", "Index L296: waits on End ST-07/ST-08", "Q3"),
    "star_covenant": ("OK", "St03 + Sky Tower vault; recipe blocked (void_star_shard)", "Q3"),
    "heart_of_gravity": ("OK", "St03 only; recipe blocked (void_gravity_core)", "Q3"),
    "t1_double_jump": ("NO_SOURCE", "Not in St03 COMBAT_ACCESSORIES, no recipe or loot", "Q4"),
    "t1_sprint_acceleration": ("NO_SOURCE", "Not in St03 COMBAT_ACCESSORIES, no recipe or loot", "Q4"),
    "t1_sustained_recovery": ("NO_SOURCE", "Not in St03 COMBAT_ACCESSORIES, no recipe or loot", "Q4"),
    "mob_capture_tool": ("NO_SOURCE", "Research gives mob_capture eligibility only; the tool has no recipe", "Q5"),
    "captured_mob_egg": ("UNREACHABLE", "Made only by mob_capture_tool", "Q5"),
    "rift_core": ("TEMP/DEFERRED", "Index L19: temporary Rift-Weaver reward, no recipe/drop/use", "Q7"),
    "void_rift_gauntlet": ("TEMP/DEFERRED", "Index L19: temporary Rift-Weaver reward, no recipe/drop/use", "Q7"),
    "dark_energy_staff": ("TEMP/DEFERRED", "Index L51: Dark Energy Staff remains deferred/placeholder", "Q7"),
    "foundation_probe": ("COMMAND_ONLY", "Foundation ability probe; reachable only by creative/give", ""),
    "skeleton_king_chain": ("UNREACHABLE", "Only drop of the Skeleton King, which spawns only by command; soul_chain stays reachable via St03/nether_bridge", "Q8"),
    "sky_feather": ("OK", "Sky island chests and vault (JSON); the wyvern drop itself is command-only", ""),
})

STAGE_RULES = [
    (("wood_", "stone_"), "S0"), (("copper_", "iron_", "gold_", "reel_", "crankbait_", "minnow_", "small_backpack", "exploration_sleeping_bag"), "S1"),
    (("diamond_", "mythril", "titanium", "etherium", "deepslate_", "raw_titanium", "large_backpack", "backpack", "parachute", "auto_farm"), "S2"),
    (("netherite_", "adamantium", "blazing_", "burning_heart", "lava_heartstone", "forgemaster", "basalt_", "siege_", "rift_horn", "t1_basalt", "t1_piston", "t1_rift", "ember_ring", "soul_chain", "blood_covenant"), "S3"),
]


def stage(i, verdict):
    if verdict in ("NO_SOURCE", "UNREACHABLE", "TEMP/DEFERRED", "RETIRED", "COMMAND_ONLY"):
        return "-"
    if i.startswith("tomb_"):
        return "-"
    for prefixes, s in STAGE_RULES:
        if i.startswith(prefixes):
            return s
    if i in JSRC and JSRC[i].startswith("FishSpecies"):
        return "S1"
    return "S4"


rows = []
for i in sorted(items):
    src = [s.replace("moreminecrafts:", "") for s in (scan["src"].get(i) or [])] + EXTRA_SRC.get(i, [])
    if i in JSRC:
        src.append(JSRC[i])
    use = [u.replace("moreminecrafts:", "") for u in (scan["use"].get(i) or [])]
    if i in JUSE:
        use.append(JUSE[i])
    if i in V:
        verdict, note, q = V[i]
    elif not src:
        verdict, note, q = "NO_SOURCE", "UNREVIEWED", ""
    elif not use:
        verdict, note, q = "OK", "end item (equip/use)", ""
    else:
        verdict, note, q = "OK", "", ""
    rows.append((i, "; ".join(src) or "-", "; ".join(use) or "(end item)", stage(i, verdict), verdict, note, q))

unreviewed = [r[0] for r in rows if r[5] == "UNREVIEWED"]
if unreviewed:
    sys.exit("unreviewed items without source: " + ", ".join(unreviewed))
out = os.path.join(ROOT, "docs/validation/PLAYLOOP_AUDIT_2026-12-20.tsv")
with open(out, "w", encoding="utf-8") as f:
    f.write("item\tsource\tuse\tearliest_stage\tverdict\tnote_or_minimal_fix\towner_question\n")
    for r in rows:
        f.write("\t".join(x.replace("\t", " ") for x in r) + "\n")
from collections import Counter
print(len(rows), Counter(r[4] for r in rows))
