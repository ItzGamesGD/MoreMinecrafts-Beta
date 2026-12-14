package dev.itzgamesgd.moreminecrafts.mob;

import dev.itzgamesgd.moreminecrafts.mob.elite.EliteMob;
import dev.itzgamesgd.moreminecrafts.registry.ModItems;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/** Owner 2026-12-14 sea elite decisions (Diving-Bell Automaton third skill and rewards, harpooner attack motions). Numbers are temporary and not asserted. */
public final class SeaEliteGameTests {
    private static final String AUTOMATON_LOOT = "moreminecrafts:entities/abyssal_diving_bell_automaton";

    @GameTest
    public void divingBellAutomatonHasThirdSkillAndKeepsSkillBasicSkillRhythm(GameTestHelper ctx) {
        EliteMob bell = (EliteMob) ctx.spawn(NewMobEntities.ABYSSAL_DIVING_BELL_AUTOMATON, new BlockPos(2, 1, 2));
        ctx.assertTrue(bell.isSkillAction(3) && bell.isSkillAction(4) && bell.isSkillAction(5), "automaton has three skills (ids 3-5)");
        ctx.assertTrue(!bell.isSkillAction(1) && !bell.isSkillAction(2), "ids 1-2 stay basic attacks");
        ctx.assertTrue(bell.forceAction(5), "pressure valve release starts");
        ctx.assertTrue(!bell.skillReady(3) && !bell.skillReady(4), "starting one skill holds the other skills so a basic attack fits between them");
        bell.discard();
        ctx.succeed();
    }

    @GameTest
    public void harpoonerHasTwoMeleeMotionsAndNoSkills(GameTestHelper ctx) {
        EliteMob harpooner = (EliteMob) ctx.spawn(NewMobEntities.CORAL_CRESTED_HARPOONER, new BlockPos(2, 1, 2));
        for (int id = 1; id <= 3; id++) {
            ctx.assertTrue(harpooner.hasAction(id), "harpooner defines action " + id);
            ctx.assertTrue(!harpooner.isSkillAction(id), "harpooner action " + id + " is a basic attack, not a skill");
        }
        ctx.assertTrue(!harpooner.hasAction(4) && !harpooner.hasAction(5), "harpooner has no skills");
        harpooner.discard();
        ctx.succeed();
    }

    @GameTest(maxTicks = 200)
    public void divingBellAutomatonAlwaysDropsTidalRelicCoreAndEnhancementStone(GameTestHelper ctx) {
        ServerLevel level = ctx.getLevel();
        var zombie = ctx.spawn(net.minecraft.world.entity.EntityTypes.ZOMBIE, new BlockPos(1, 2, 1));
        LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.THIS_ENTITY, zombie)
                .withParameter(LootContextParams.ORIGIN, Vec3.ZERO)
                .withParameter(LootContextParams.DAMAGE_SOURCE, level.damageSources().generic()).create(LootContextParamSets.ENTITY);
        LootTable loot = level.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, Identifier.parse(AUTOMATON_LOOT)));
        int trials = 400, cores = 0, stoneKills = 0, tridents = 0;
        for (int i = 0; i < trials; i++) {
            boolean stone = false;
            for (ItemStack stack : loot.getRandomItems(params, 991L + i)) {
                if (stack.is(ModItems.TIDAL_RELIC_CORE)) cores += stack.getCount();
                if (stack.is(ModItems.ENHANCEMENT_STONE)) stone = true;
                if (stack.is(Items.TRIDENT)) tridents++;
            }
            if (stone) stoneKills++;
        }
        ctx.assertTrue(cores == trials, "tidal relic core: exactly one every kill, got " + cores + "/" + trials);
        ctx.assertTrue(stoneKills == trials, "enhancement stone every kill, got " + stoneKills + "/" + trials);
        ctx.assertTrue(tridents > 0, "tridents can drop");
        zombie.discard();
        ctx.succeed();
    }

    @GameTest
    public void divingBellAutomatonDropsABookOptionBookThirtyPercentOfKills(GameTestHelper ctx) {
        // Owner 2026-12-14: an elite kill reward at a fixed 30%, outside the loot table (no T1 loot-book filter); any Book
        // Option, lower levels twice as common as the next level up.
        var random = net.minecraft.util.RandomSource.create(4242L);
        int trials = 6000, books = 0;
        java.util.Set<String> seen = new java.util.HashSet<>();
        int[] sharpness = new int[6];
        for (int i = 0; i < trials; i++) {
            var book = dev.itzgamesgd.moreminecrafts.mob.elite.EliteRewards.rollAutomatonBook(ctx.getLevel().registryAccess(), random);
            if (book.isEmpty()) continue;
            books++;
            ItemStack stack = book.get();
            var option = dev.itzgamesgd.moreminecrafts.progression.T1Operations.book(stack);
            ctx.assertTrue(option.isPresent(), "the reward is a valid Book Option book");
            seen.add(option.get().id());
            if (option.get().id().equals("minecraft:sharpness")) sharpness[option.get().level()]++;
        }
        double rate = books / (double) trials;
        ctx.assertTrue(Math.abs(rate - 0.30) <= 0.03, "book rate near 30%, got " + rate);
        ctx.assertTrue(seen.size() == dev.itzgamesgd.moreminecrafts.progression.BookOptionRules.MAXIMUMS.size(), "every Book Option can drop, saw " + seen.size());
        ctx.assertTrue(sharpness[1] > sharpness[2] && sharpness[2] > sharpness[3], "lower levels are commoner: " + java.util.Arrays.toString(sharpness));
        // Exact level weights: max 5 -> 16:8:4:2:1.
        int[] lv = new int[6];
        var r2 = net.minecraft.util.RandomSource.create(7L);
        for (int i = 0; i < 31000; i++) lv[dev.itzgamesgd.moreminecrafts.mob.elite.EliteRewards.rollLevel(5, r2)]++;
        ctx.assertTrue(Math.abs(lv[1] / 31000.0 - 16 / 31.0) < 0.02 && Math.abs(lv[5] / 31000.0 - 1 / 31.0) < 0.006, "weights 16:8:4:2:1, got " + java.util.Arrays.toString(lv));
        ctx.assertTrue(dev.itzgamesgd.moreminecrafts.mob.elite.EliteRewards.rollLevel(1, r2) == 1, "single-level options are always level 1");
        ctx.succeed();
    }

    @GameTest
    public void summonConchNowSummonsTheSeaDragon(GameTestHelper ctx) {
        var conch = (dev.itzgamesgd.moreminecrafts.boss.BossSummonItem) ModItems.POSEIDON_SUMMON_CONCH;
        ctx.assertTrue(conch.bossType() == dev.itzgamesgd.moreminecrafts.mob.bone.BoneMobs.HYDROTHERMAL_PRISMARINE_SEA_DRAGON,
                "the conch summons the sea dragon (Deep Sea Poseidon is locked)");
        ctx.assertTrue(dev.itzgamesgd.moreminecrafts.mob.bone.BoneMobs.DEEP_SEA_POSEIDON != null, "Deep Sea Poseidon stays registered");
        // Ocean only: refused on dry ground and in non-ocean water. (The test world's biome is not an ocean, so the
        // accepted case is covered by the rule itself rather than asserted here.)
        BlockPos dry = ctx.absolutePos(new BlockPos(1, 1, 1));
        ctx.assertTrue(!conch.allowsAt(ctx.getLevel(), dry), "refused out of water");
        ctx.setBlock(new BlockPos(2, 1, 2), net.minecraft.world.level.block.Blocks.WATER);
        BlockPos water = ctx.absolutePos(new BlockPos(2, 1, 2));
        boolean oceanBiome = ctx.getLevel().getBiome(water).is(net.minecraft.tags.BiomeTags.IS_OCEAN);
        ctx.assertTrue(conch.allowsAt(ctx.getLevel(), water) == oceanBiome, "in water the rule follows the ocean biome check");
        ctx.assertTrue(((dev.itzgamesgd.moreminecrafts.boss.BossSummonItem) ModItems.FORGEMASTER_SUMMON_EMBER).allowsAt(ctx.getLevel(), dry),
                "summon items without a place rule are unaffected");
        ctx.succeed();
    }
}
