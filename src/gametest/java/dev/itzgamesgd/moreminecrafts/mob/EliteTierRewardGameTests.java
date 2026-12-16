package dev.itzgamesgd.moreminecrafts.mob;

import dev.itzgamesgd.moreminecrafts.mob.elite.EliteMob;
import dev.itzgamesgd.moreminecrafts.mob.elite.EliteRewards;
import java.util.Map;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Items;

/**
 * Owner 2026-12-16 elite tiers: low (trident guard, crimson nether golem, diving-bell automaton) unchanged; mid (crab
 * juggernaut, pyre executioner, magma wyrm guard) 15 experience and a Book Option book 20% of kills; high (basalt rift
 * marauder, basalt colossus golem, magma core siege golem) 30 experience and a book 40% of kills. Gold and ancient debris
 * of the high tier are checked in {@link EliteLootGameTests}.
 */
public final class EliteTierRewardGameTests {
    @GameTest(maxTicks = 100)
    public void eliteTiersGiveTheirExperience(GameTestHelper ctx) {
        Map<EntityType<EliteMob>, Integer> expected = Map.of(
                NewMobEntities.ABYSSAL_TRIDENT_GUARD, 5,
                NewMobEntities.CRIMSON_NETHER_GOLEM, 5,
                NewMobEntities.ABYSSAL_DIVING_BELL_AUTOMATON, 5,
                NewMobEntities.ABYSSAL_CRAB_JUGGERNAUT, 15,
                NewMobEntities.CRIMSON_PYRE_EXECUTIONER, 15,
                NewMobEntities.MAGMA_WYRM_GUARD, 15,
                NewMobEntities.BASALT_RIFT_MARAUDER, 30,
                NewMobEntities.BASALT_COLOSSUS_GOLEM, 30,
                NewMobEntities.MAGMA_CORE_SIEGE_GOLEM, 30);
        for (var e : expected.entrySet()) {
            EliteMob mob = ctx.spawn(e.getKey(), new BlockPos(2, 1, 2));
            ctx.assertTrue(mob.killExperience() == e.getValue(),
                    e.getKey() + " experience " + e.getValue() + ", got " + mob.killExperience());
            mob.discard();
        }
        // Regular roster mobs keep the vanilla monster default.
        EliteMob harpooner = ctx.spawn(NewMobEntities.CORAL_CRESTED_HARPOONER, new BlockPos(2, 1, 2));
        ctx.assertTrue(harpooner.killExperience() == 5, "harpooner keeps 5 experience, got " + harpooner.killExperience());
        harpooner.discard();
        ctx.succeed();
    }

    @GameTest
    public void eliteTierBookChances(GameTestHelper ctx) {
        ctx.assertTrue(EliteRewards.tier("abyssal_diving_bell_automaton").bookChance == 0.0F, "low tier adds no book");
        ctx.assertTrue(EliteRewards.tier("crimson_nether_golem").bookChance == 0.0F, "low tier adds no book");
        ctx.assertTrue(EliteRewards.tier("magma_wyrm_guard").bookChance == 0.20F, "mid tier book 20%");
        ctx.assertTrue(EliteRewards.tier("basalt_rift_marauder").bookChance == 0.40F, "high tier book 40%");
        for (float chance : new float[] {0.20F, 0.40F}) {
            RandomSource random = RandomSource.create(4242L + (long) (chance * 100));
            int trials = 4000, books = 0;
            for (int i = 0; i < trials; i++) {
                var book = EliteRewards.rollBook(ctx.getLevel().registryAccess(), random, chance);
                if (book.isPresent()) {
                    ctx.assertTrue(book.get().is(Items.ENCHANTED_BOOK), "tier reward is an enchanted book");
                    books++;
                }
            }
            double rate = books / (double) trials;
            ctx.assertTrue(Math.abs(rate - chance) < 0.04, "book chance " + chance + ", got " + books + "/" + trials);
        }
        ctx.succeed();
    }
}
