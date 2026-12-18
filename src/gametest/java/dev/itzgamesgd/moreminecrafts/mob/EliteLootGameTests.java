package dev.itzgamesgd.moreminecrafts.mob;

import dev.itzgamesgd.moreminecrafts.mob.bone.BoneMobs;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/**
 * Rolls the sea/nether roster loot tables (the nine elites plus the harpooner, the piglin bastion executioner and the
 * floating jellyfish) that were written with the pre-26.3 {@code functions}/{@code conditions} keys. Those keys were
 * silently ignored, so 50% drops came every kill and every count stayed 1. Each table is rolled with strided seeds and
 * every pool must show its chance (some kills with, some without) and its full count range.
 */
public final class EliteLootGameTests {
    private static final int TRIALS = 400;

    private record Drop(String item, double chance, int min, int max) {}

    private record Table(EntityType<?> type, String id, List<Drop> drops, boolean allowOtherItems) {}

    private static List<Table> tables() {
        return List.of(
                new Table(NewMobEntities.ABYSSAL_CRAB_JUGGERNAUT, "abyssal_crab_juggernaut", List.of(
                        new Drop("minecraft:prismarine_shard", 1.0, 3, 6),
                        new Drop("minecraft:prismarine_crystals", 0.75, 1, 3),
                        new Drop("minecraft:nautilus_shell", 0.25, 1, 1),
                        new Drop("moreminecrafts:enhancement_stone", 0.35, 1, 1),
                        new Drop("moreminecrafts:tidal_relic_core", 0.4, 1, 1)), false),
                new Table(NewMobEntities.ABYSSAL_DIVING_BELL_AUTOMATON, "abyssal_diving_bell_automaton", List.of(
                        new Drop("minecraft:copper_ingot", 1.0, 3, 6),
                        new Drop("minecraft:prismarine_shard", 0.75, 2, 5),
                        new Drop("moreminecrafts:enhancement_stone", 1.0, 1, 2),
                        new Drop("moreminecrafts:tidal_relic_core", 1.0, 1, 1),
                        new Drop("minecraft:trident", 0.1, 1, 1)), false),
                new Table(NewMobEntities.ABYSSAL_TRIDENT_GUARD, "abyssal_trident_guard", List.of(
                        new Drop("minecraft:prismarine_shard", 1.0, 3, 6),
                        new Drop("minecraft:prismarine_crystals", 0.75, 1, 3),
                        new Drop("minecraft:nautilus_shell", 0.25, 1, 1),
                        new Drop("moreminecrafts:enhancement_stone", 0.35, 1, 1),
                        new Drop("moreminecrafts:tidal_relic_core", 0.4, 1, 1)), false),
                new Table(NewMobEntities.BASALT_COLOSSUS_GOLEM, "basalt_colossus_golem", highTier(nether5(), "basalt_carapace_shard"), false),
                new Table(NewMobEntities.BASALT_RIFT_MARAUDER, "basalt_rift_marauder", highTier(List.of(
                        new Drop("minecraft:magma_cream", 1.0, 2, 4),
                        new Drop("minecraft:basalt", 0.8, 4, 8),
                        new Drop("minecraft:blackstone", 0.65, 3, 6),
                        new Drop("moreminecrafts:enhancement_stone", 0.35, 1, 1),
                        new Drop("moreminecrafts:blazing_relic_core", 0.4, 1, 1)), "rift_horn_fragment"), false),
                new Table(NewMobEntities.CORAL_CRESTED_HARPOONER, "coral_crested_harpooner", List.of(
                        new Drop("minecraft:prismarine_shard", 0.6, 1, 2),
                        new Drop("minecraft:copper_ingot", 0.25, 1, 1),
                        new Drop("moreminecrafts:tidal_relic_core", 0.1, 1, 1)), false),
                new Table(NewMobEntities.CRIMSON_NETHER_GOLEM, "crimson_nether_golem", List.of(
                        new Drop("minecraft:crimson_stem", 1.0, 4, 8),
                        new Drop("minecraft:nether_wart_block", 0.7, 2, 4),
                        new Drop("minecraft:shroomlight", 0.5, 1, 2),
                        new Drop("moreminecrafts:enhancement_stone", 0.2, 1, 1),
                        new Drop("moreminecrafts:blazing_relic_core", 0.25, 1, 1)), false),
                nether5(NewMobEntities.CRIMSON_PYRE_EXECUTIONER, "crimson_pyre_executioner"),
                new Table(BoneMobs.FLOATING_JELLYFISH, "floating_jellyfish", List.of(
                        new Drop("minecraft:glow_ink_sac", 0.75, 1, 2),
                        new Drop("minecraft:glowstone_dust", 0.5, 1, 3)), false),
                new Table(NewMobEntities.MAGMA_CORE_SIEGE_GOLEM, "magma_core_siege_golem", highTier(nether5(), "siege_piston_core"), false),
                nether5(NewMobEntities.MAGMA_WYRM_GUARD, "magma_wyrm_guard"),
                // The executioner also rolls the vanilla piglin table, so items outside its own pools are tolerated.
                new Table(NewMobEntities.PIGLIN_BASTION_EXECUTIONER, "piglin_bastion_executioner", List.of(
                        new Drop("minecraft:gold_ingot", 1.0, 2, 5),
                        new Drop("minecraft:netherite_scrap", 0.25, 1, 1),
                        new Drop("minecraft:ancient_debris", 0.08, 1, 1)), true));
    }

    private static Table nether5(EntityType<?> type, String id) {
        return new Table(type, id, nether5(), false);
    }

    /** Owner 2026-12-16/18: high-tier elites also drop 1-2 diamonds on 30% of kills (replacing gold) and ancient debris on 8%. */
    private static List<Drop> highTier(List<Drop> base, String eliteMaterial) {
        var all = new java.util.ArrayList<>(base);
        all.add(new Drop("minecraft:diamond", 0.3, 1, 2));
        all.add(new Drop("minecraft:ancient_debris", 0.08, 1, 1));
        // Owner 2026-12-18: each high elite also drops its own accessory material on 30% of kills.
        all.add(new Drop("moreminecrafts:" + eliteMaterial, 0.3, 1, 1));
        return List.copyOf(all);
    }

    /** Shared drop list of the four fire elites (golem, executioner, siege golem, wyrm guard). */
    private static List<Drop> nether5() {
        return List.of(
                new Drop("minecraft:magma_cream", 1.0, 2, 4),
                new Drop("minecraft:blackstone", 0.8, 4, 8),
                new Drop("minecraft:blaze_rod", 0.4, 1, 2),
                new Drop("moreminecrafts:enhancement_stone", 0.35, 1, 1),
                new Drop("moreminecrafts:blazing_relic_core", 0.4, 1, 1));
    }

    @GameTest(maxTicks = 400)
    public void rosterLootTablesHonourChanceAndCount(GameTestHelper ctx) {
        ServerLevel level = ctx.getLevel();
        var zombie = ctx.spawn(net.minecraft.world.entity.EntityTypes.ZOMBIE, new BlockPos(1, 2, 1));
        LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.THIS_ENTITY, zombie)
                .withParameter(LootContextParams.ORIGIN, Vec3.ZERO)
                .withParameter(LootContextParams.DAMAGE_SOURCE, level.damageSources().generic())
                .create(LootContextParamSets.ENTITY);

        long base = 7000L;
        for (Table t : tables()) {
            var key = t.type().getDefaultLootTable().orElseThrow();
            ctx.assertTrue(key.identifier().toString().equals("moreminecrafts:entities/" + t.id()),
                    t.id() + " default loot table key: " + key.identifier());
            LootTable table = level.getServer().reloadableRegistries().getLootTable(key);

            Map<String, Integer> killsWith = new HashMap<>();
            Map<String, Integer> seenMin = new HashMap<>();
            Map<String, Integer> seenMax = new HashMap<>();
            int damagedTridents = 0, tridents = 0;
            for (int i = 0; i < TRIALS; i++) {
                Map<String, Integer> perKill = new HashMap<>();
                for (ItemStack stack : table.getRandomItems(params, base + i * 0x9E3779B97F4A7C15L)) {
                    String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
                    perKill.merge(id, stack.getCount(), Integer::sum);
                    if (stack.is(Items.TRIDENT)) {
                        tridents++;
                        int max = stack.getMaxDamage();
                        int dmg = stack.getDamageValue();
                        if (dmg >= Math.floor(max * 0.25) - 1 && dmg <= Math.ceil(max * 0.75) + 1) damagedTridents++;
                    }
                }
                for (var e : perKill.entrySet()) {
                    Drop d = find(t, e.getKey());
                    if (d == null) {
                        ctx.assertTrue(t.allowOtherItems(), t.id() + " unexpected drop: " + e.getKey());
                        continue;
                    }
                    int n = e.getValue();
                    ctx.assertTrue(n >= d.min() && n <= d.max(),
                            t.id() + " " + d.item() + " count " + d.min() + ".." + d.max() + ", got " + n);
                    killsWith.merge(d.item(), 1, Integer::sum);
                    seenMin.merge(d.item(), n, Math::min);
                    seenMax.merge(d.item(), n, Math::max);
                }
            }
            for (Drop d : t.drops()) {
                int with = killsWith.getOrDefault(d.item(), 0);
                if (d.chance() >= 1.0) {
                    ctx.assertTrue(with == TRIALS, t.id() + " " + d.item() + " drops every kill, got " + with + "/" + TRIALS);
                } else {
                    double rate = with / (double) TRIALS;
                    double tolerance = Math.max(0.06, 5.0 * Math.sqrt(d.chance() * (1.0 - d.chance()) / TRIALS));
                    ctx.assertTrue(with > 0 && with < TRIALS && Math.abs(rate - d.chance()) <= tolerance,
                            t.id() + " " + d.item() + " is a " + d.chance() + " chance, got " + with + "/" + TRIALS);
                }
                if (d.max() > d.min()) {
                    ctx.assertTrue(seenMin.getOrDefault(d.item(), -1) == d.min() && seenMax.getOrDefault(d.item(), -1) == d.max(),
                            t.id() + " " + d.item() + " rolls the full count range " + d.min() + ".." + d.max()
                                    + ", saw " + seenMin.get(d.item()) + ".." + seenMax.get(d.item()));
                }
            }
            if (tridents > 0) {
                ctx.assertTrue(damagedTridents == tridents,
                        t.id() + " tridents drop 25-75% damaged, " + damagedTridents + "/" + tridents + " were");
            }
            base += 100_000L;
        }
        zombie.discard();
        ctx.succeed();
    }

    private static Drop find(Table t, String item) {
        for (Drop d : t.drops()) if (d.item().equals(item)) return d;
        return null;
    }
}
