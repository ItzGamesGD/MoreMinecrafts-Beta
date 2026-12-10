package dev.itzgamesgd.moreminecrafts.progression;

import dev.itzgamesgd.moreminecrafts.equipment.MobCaptureRuntime;
import dev.itzgamesgd.moreminecrafts.registry.ModItems;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Automated gates for the evidence hooks added with {@code xpq.frm.first_capture}, {@code xpq.frm.capture_10},
 * {@code xpq.cmb.elemental_100}, {@code xpq.cmb.gauntlet_50} and {@code xpq.grw.t2_research_5}.
 * Thresholds for the registered quests are also covered by the generic threshold test.
 */
public final class QuestHookBatchGameTests {
    private static XpQuestCatalogData.Spec spec(String id) {
        return XpQuestCatalogData.catalog().quests().stream()
                .filter(q -> q.id().equals(id)).findFirst().orElseThrow();
    }

    private static EntityType<?> type(String id) {
        return BuiltInRegistries.ENTITY_TYPE.getOptional(Identifier.parse(id)).orElseThrow(
                () -> new IllegalStateException("Missing entity type " + id));
    }

    private static LivingEntity spawn(GameTestHelper ctx, String typeId) {
        var level = ctx.getLevel();
        var entity = type(typeId).create(level, EntitySpawnReason.COMMAND);
        BlockPos pos = ctx.absolutePos(new BlockPos(1, 1, 1));
        entity.setPos(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
        level.addFreshEntity(entity);
        return (LivingEntity) entity;
    }

    private static int counter(ServerPlayer player, String key) {
        return QuestRules.counter(KnowledgeRuntime.state(player), key);
    }

    private static void strike(GameTestHelper ctx, ServerPlayer attacker, LivingEntity victim) {
        victim.hurtServer(ctx.getLevel(), attacker.damageSources().playerAttack(attacker), 100_000F);
    }

    @GameTest
    public void captureQuestsCountDistinctCapturedMobTypes(GameTestHelper ctx) {
        String first = "xpq.frm.first_capture";
        String ten = "xpq.frm.capture_10";
        XpQuestTracking.register(spec(first));
        XpQuestTracking.register(spec(ten));
        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        ServerPlayer other = ctx.makeMockServerPlayerInLevel();
        ItemStack tool = new ItemStack(Items.IRON_PICKAXE);

        ctx.assertTrue(MobCaptureRuntime.capture(player, ctx.getLevel(), tool, (Mob) spawn(ctx, "minecraft:zombie")),
                "a zombie is captured");
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(first), first + " completes on the first capture");
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(ten)
                && KnowledgeRuntime.state(player).questProgress(ten) == 1, ten + " counts one type");

        ctx.assertTrue(MobCaptureRuntime.capture(player, ctx.getLevel(), tool, (Mob) spawn(ctx, "minecraft:zombie")),
                "a second zombie is captured");
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(KnowledgeRuntime.state(player).questProgress(ten) == 1, "the same type twice is still one type");

        List<String> more = List.of("minecraft:skeleton", "minecraft:creeper", "minecraft:spider", "minecraft:cow",
                "minecraft:pig", "minecraft:sheep", "minecraft:chicken", "minecraft:rabbit", "minecraft:bat");
        for (String id : more)
            ctx.assertTrue(MobCaptureRuntime.capture(player, ctx.getLevel(), tool, (Mob) spawn(ctx, id)), id + " is captured");
        XpQuestTracking.reconcile(player);
        XpQuestTracking.reconcile(other);
        ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(ten), ten + " completes at ten distinct types");
        ctx.assertTrue(KnowledgeRuntime.state(other).questProgress(ten) == 0, "captures stay isolated per player");
        ctx.succeed();
    }

    @GameTest
    public void elementalAndGauntletKillsNeedTheRightWeaponAndAHostileVictim(GameTestHelper ctx) {
        XpQuestTracking.register(spec("xpq.cmb.elemental_100"));
        XpQuestTracking.register(spec("xpq.cmb.gauntlet_50"));
        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        ServerPlayer other = ctx.makeMockServerPlayerInLevel();

        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD));
        strike(ctx, player, spawn(ctx, "minecraft:zombie"));
        ctx.assertTrue(counter(player, "kills_t2_weapon") == 0 && counter(player, "kills_gauntlet") == 0,
                "an ordinary weapon counts for neither quest");

        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.WIND_SWORD));
        strike(ctx, player, spawn(ctx, "minecraft:zombie"));
        ctx.assertTrue(counter(player, "kills_t2_weapon") == 1 && counter(player, "kills_gauntlet") == 0,
                "a T2 weapon kill counts for elemental_100 only");
        strike(ctx, player, spawn(ctx, "minecraft:cow"));
        ctx.assertTrue(counter(player, "kills_t2_weapon") == 1, "a non-hostile victim never counts");

        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.GAUNTLET));
        strike(ctx, player, spawn(ctx, "minecraft:skeleton"));
        ctx.assertTrue(counter(player, "kills_gauntlet") == 1 && counter(player, "kills_t2_weapon") == 1,
                "a gauntlet kill counts for gauntlet_50 only");
        ctx.assertTrue(counter(other, "kills_t2_weapon") == 0 && counter(other, "kills_gauntlet") == 0,
                "kills stay isolated per player");
        ctx.succeed();
    }

    @GameTest
    public void t2ResearchNeedsFiveTierTwoNodes(GameTestHelper ctx) {
        String id = "xpq.grw.t2_research_5";
        XpQuestTracking.register(spec(id));
        List<ResearchDefinition> t2 = ResearchCatalog.allCatalogEntries().stream()
                .filter(d -> "T2".equals(d.tier())).toList();
        ctx.assertTrue(t2.size() >= 5, "the catalog has at least five T2 nodes, found " + t2.size());
        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        ServerPlayer other = ctx.makeMockServerPlayerInLevel();

        ResearchProgressState s = KnowledgeRuntime.state(player);
        for (int i = 0; i < 4; i++) s = s.with("research." + t2.get(i).id(), 1);
        KnowledgeRuntime.updateState(player, s);
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(id)
                && KnowledgeRuntime.state(player).questProgress(id) == 4, id + " incomplete at four T2 nodes");

        KnowledgeRuntime.updateState(player, KnowledgeRuntime.state(player).with("research." + t2.get(4).id(), 1));
        XpQuestTracking.reconcile(player);
        XpQuestTracking.reconcile(other);
        ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(id), id + " completes at five T2 nodes");
        ctx.assertTrue(KnowledgeRuntime.state(other).questProgress(id) == 0, id + " stays isolated per player");
        ctx.succeed();
    }
}
