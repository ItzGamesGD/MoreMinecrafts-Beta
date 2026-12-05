package dev.itzgamesgd.moreminecrafts.progression;

import dev.itzgamesgd.moreminecrafts.registry.ModItems;
import dev.itzgamesgd.moreminecrafts.special.elemental.ElementalCombat;
import dev.itzgamesgd.moreminecrafts.special.wind.WindBladeAbility;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;

/**
 * Automated gate for Chapter 5 T3 (xpq.cmb.elemental_skills, OWNER_DECISIONS sections Z and Z14):
 * kill 30 hostile mobs with T2 weapon right-click active skills.
 */
public final class QuestChapterFiveT3GameTests {
    private static final String QUEST_ID = "xpq.cmb.elemental_skills";

    private static XpQuestCatalogData.Spec spec(String id) {
        return XpQuestCatalogData.catalog().quests().stream()
                .filter(q -> q.id().equals(id))
                .findFirst()
                .orElseThrow();
    }

    private static Zombie spawnZombie(ServerLevel level, BlockPos pos, float hp) {
        Zombie zombie = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
        zombie.setPos(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
        zombie.setHealth(hp);
        level.addFreshEntity(zombie);
        return zombie;
    }

    @GameTest
    public void elementalSkillsQuestCompletesAt30HostileActiveSkillKills(GameTestHelper ctx) {
        XpQuestTracking.register(spec(QUEST_ID));
        ServerLevel level = ctx.getLevel();
        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        ServerPlayer other = ctx.makeMockServerPlayerInLevel();
        BlockPos origin = ctx.absolutePos(new BlockPos(2, 2, 2));
        player.setPos(origin.getX() + 0.5D, origin.getY(), origin.getZ() + 0.5D);
        player.setYRot(0.0F);
        player.setXRot(0.0F);

        XpQuestTracking.reconcile(player);
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(QUEST_ID)
                && KnowledgeRuntime.state(player).questProgress(QUEST_ID) == 0,
                "T3 starts incomplete with 0 progress");

        // Passive mob killed by an active skill must NOT count.
        LivingEntity cow = EntityTypes.COW.create(level, EntitySpawnReason.COMMAND);
        cow.setPos(origin.getX() + 0.5D, origin.getY(), origin.getZ() + 3.5D);
        cow.setHealth(1.0F);
        level.addFreshEntity(cow);
        ElementalCombat.hurtByActiveSkill(level, player, cow, 10.0F);
        ctx.assertTrue(!cow.isAlive(), "passive mob died");
        ctx.assertTrue(KnowledgeRuntime.state(player).questProgress(QUEST_ID) == 0,
                "passive mob kill by active skill must not count for T3");

        // Hostile mob killed by a non-skill attack must NOT count.
        Zombie meleeVictim = spawnZombie(level, origin.offset(0, 0, 3), 1.0F);
        meleeVictim.hurtServer(level, player.damageSources().playerAttack(player), 10.0F);
        ctx.assertTrue(!meleeVictim.isAlive(), "melee victim died");
        ctx.assertTrue(KnowledgeRuntime.state(player).questProgress(QUEST_ID) == 0,
                "non-skill kill must not count for T3");

        // Hostile mob damaged but surviving an active skill must NOT count.
        Zombie survivor = spawnZombie(level, origin.offset(0, 0, 3), 20.0F);
        ElementalCombat.hurtByActiveSkill(level, player, survivor, 5.0F);
        ctx.assertTrue(survivor.isAlive(), "survivor stayed alive");
        ctx.assertTrue(KnowledgeRuntime.state(player).questProgress(QUEST_ID) == 0,
                "non-lethal active skill hit must not count for T3");
        survivor.discard();

        // 29 hostile active-skill kills: incomplete with exact progress 29.
        for (int i = 0; i < 29; i++) {
            Zombie victim = spawnZombie(level, origin.offset(0, 0, 3), 1.0F);
            ElementalCombat.hurtByActiveSkill(level, player, victim, 10.0F);
            ctx.assertTrue(!victim.isAlive(), "zombie " + i + " died to active skill");
        }
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(QUEST_ID)
                && KnowledgeRuntime.state(player).questProgress(QUEST_ID) == 29,
                "T3 must be incomplete with progress 29 at 29 kills");

        // 30th kill via real WindBladeAbility activation completes T3.
        Zombie finalVictim = spawnZombie(level, origin.offset(0, 0, 3), 1.0F);
        WindBladeAbility.INSTANCE.activate(player, new ItemStack(ModItems.WIND_SWORD));
        ctx.assertTrue(!finalVictim.isAlive(), "30th zombie died to WindBladeAbility");

        XpQuestTracking.reconcile(player);
        XpQuestTracking.reconcile(other);
        ResearchProgressState after = KnowledgeRuntime.state(player);
        ctx.assertTrue(after.questComplete(QUEST_ID) && after.questProgress(QUEST_ID) == 30,
                "T3 must complete at 30 active-skill hostile kills");
        ctx.assertTrue(!KnowledgeRuntime.state(other).questComplete(QUEST_ID)
                && KnowledgeRuntime.state(other).questProgress(QUEST_ID) == 0,
                "T3 must stay isolated from other players");

        // Re-reconciling causes no state change.
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(KnowledgeRuntime.state(player).equals(after),
                "T3 reconciliation must be idempotent");

        ctx.succeed();
    }
}
