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
        // Sea enchanted books are rolled but then pass the existing T1 supply filter (T1LootMixin keeps 0.5% of loot books),
        // so they are not asserted here until the owner decides whether this drop is exempt.
        ctx.assertTrue(tridents > 0, "tridents can drop");
        zombie.discard();
        ctx.succeed();
    }
}
