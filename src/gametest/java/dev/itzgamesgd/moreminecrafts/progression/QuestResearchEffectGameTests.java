package dev.itzgamesgd.moreminecrafts.progression;

import dev.itzgamesgd.moreminecrafts.alchemy.ModAlchemy;
import dev.itzgamesgd.moreminecrafts.enchantment.ModEnchantments;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.CustomTestMethodInvoker;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;

/**
 * Gates for the research and alchemy evidence of {@code xpq.frm.villager_discount_20},
 * {@code xpq.frm.soil_study_harvest}, {@code xpq.alc.shock_10}, {@code xpq.eqp.custom_enchant_5} and
 * {@code xpq.eqp.custom_enchant_all}. Research levels are read from online players, as in VillagerTradingGameTests.
 */
public final class QuestResearchEffectGameTests implements CustomTestMethodInvoker {
    private final List<ServerPlayer> players = new ArrayList<>();

    private static XpQuestCatalogData.Spec spec(String id) {
        return XpQuestCatalogData.catalog().quests().stream()
                .filter(q -> q.id().equals(id)).findFirst().orElseThrow();
    }

    private static int counter(ServerPlayer player, String key) {
        return QuestRules.counter(KnowledgeRuntime.state(player), key);
    }

    private ServerPlayer online(GameTestHelper ctx, String researchId, int level) {
        var profile = new com.mojang.authlib.GameProfile(UUID.randomUUID(), "quest-" + players.size());
        var cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(profile, false);
        var player = new ServerPlayer(ctx.getLevel().getServer(), ctx.getLevel(), cookie.gameProfile(), cookie.clientInformation());
        var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(connection);
        ctx.getLevel().getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        player.connection.handleAcceptPlayerLoad(new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket());
        if (level > 0) KnowledgeRuntime.updateState(player, KnowledgeRuntime.state(player).with("research." + researchId, level));
        players.add(player);
        return player;
    }

    @GameTest
    public void discountedTradesCountOnlyWhenTheResearchLowersThePrice(GameTestHelper ctx) {
        XpQuestTracking.register(spec("xpq.frm.villager_discount_20"));
        ServerPlayer researched = online(ctx, ResearchVillagerDiscount.ID, 1);
        ServerPlayer plain = online(ctx, ResearchVillagerDiscount.ID, 0);
        Villager villager = EntityTypes.VILLAGER.create(ctx.getLevel(), EntitySpawnReason.COMMAND);
        ctx.assertTrue(villager != null, "villager is constructible");
        MerchantOffer bread = new MerchantOffer(new ItemCost(Items.EMERALD, 10), new ItemStack(Items.BREAD), 12, 1, 0.0F);
        MerchantOffer cheap = new MerchantOffer(new ItemCost(Items.EMERALD, 1), new ItemStack(Items.STICK), 12, 1, 0.0F);

        QuestVillagerTrade.onTrade(researched, villager, bread);
        ctx.assertTrue(counter(researched, QuestVillagerTrade.DISCOUNTED_TRADES) == 1, "a discounted trade counts");
        QuestVillagerTrade.onTrade(researched, villager, cheap);
        ctx.assertTrue(counter(researched, QuestVillagerTrade.DISCOUNTED_TRADES) == 1,
                "a one-emerald offer cannot be lowered, so it does not count");
        QuestVillagerTrade.onTrade(plain, villager, bread);
        ctx.assertTrue(counter(plain, QuestVillagerTrade.DISCOUNTED_TRADES) == 0, "no research, no discount, no count");
        ctx.succeed();
    }

    @GameTest
    public void soilStudyHarvestsCountMatureCropsOfResearchedPlayers(GameTestHelper ctx) {
        XpQuestTracking.register(spec("xpq.frm.soil_study_harvest"));
        ServerPlayer researched = online(ctx, SoilStudyRuntime.ID, 1);
        ServerPlayer plain = online(ctx, SoilStudyRuntime.ID, 0);
        CropBlock wheat = (CropBlock) Blocks.WHEAT;
        var mature = wheat.getStateForAge(wheat.getMaxAge());
        var young = wheat.getStateForAge(0);

        SoilStudyRuntime.applySeedYield(researched, young, List.of(), List.of(), () -> 0.5D);
        ctx.assertTrue(counter(researched, SoilStudyRuntime.SOIL_STUDY_HARVESTS) == 0, "an unripe crop is not a harvest");
        SoilStudyRuntime.applySeedYield(researched, mature, List.of(), List.of(), () -> 0.5D);
        ctx.assertTrue(counter(researched, SoilStudyRuntime.SOIL_STUDY_HARVESTS) == 1, "a mature harvest with the research counts");
        SoilStudyRuntime.applySeedYield(plain, mature, List.of(), List.of(), () -> 0.5D);
        ctx.assertTrue(counter(plain, SoilStudyRuntime.SOIL_STUDY_HARVESTS) == 0, "no research, no count");
        ctx.succeed();
    }

    @GameTest
    public void shockCountsDistinctCreaturesThePlayerShocked(GameTestHelper ctx) {
        String id = "xpq.alc.shock_10";
        XpQuestTracking.register(spec(id));
        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        LivingEntity first = (LivingEntity) EntityTypes.ZOMBIE.create(ctx.getLevel(), EntitySpawnReason.COMMAND);
        LivingEntity second = (LivingEntity) EntityTypes.SKELETON.create(ctx.getLevel(), EntitySpawnReason.COMMAND);
        ctx.getLevel().addFreshEntity(first);
        ctx.getLevel().addFreshEntity(second);

        first.addEffect(new MobEffectInstance(ModAlchemy.SHOCK, 100), null);
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(KnowledgeRuntime.state(player).questProgress(id) == 0, "a shock with no player source does not count");

        first.addEffect(new MobEffectInstance(ModAlchemy.SHOCK, 100), player);
        first.addEffect(new MobEffectInstance(ModAlchemy.SHOCK, 200), player);
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(KnowledgeRuntime.state(player).questProgress(id) == 1, "shocking the same creature twice counts once");

        second.addEffect(new MobEffectInstance(ModAlchemy.SHOCK, 100), player);
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(KnowledgeRuntime.state(player).questProgress(id) == 2, "a second creature counts");
        ctx.succeed();
    }

    @GameTest
    public void customEnchantQuestsCountDistinctMoreMinecraftsEnchantmentsHeld(GameTestHelper ctx) {
        String five = "xpq.eqp.custom_enchant_5";
        String all = "xpq.eqp.custom_enchant_all";
        XpQuestTracking.register(spec(five));
        XpQuestTracking.register(spec(all));
        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        var registry = ctx.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        List<ResourceKey<Enchantment>> keys = List.of(ModEnchantments.MULTI_SHOT, ModEnchantments.CROSSBOW_BARRAGE,
                ModEnchantments.VEIN_MINING, ModEnchantments.AUTO_REPLANT, ModEnchantments.AUTO_SMELT,
                ModEnchantments.LUMBERJACK, ModEnchantments.ELYTRA_LAUNCH, ModEnchantments.EXPLOSIVE_MACE,
                ModEnchantments.FEATHER_BOOTS, ModEnchantments.JET_BOOTS, ModEnchantments.MULTI_CATCH);
        ctx.assertTrue(keys.size() == spec(all).target(), "the all-enchantments quest target matches the 11 registered");

        ItemStack vanilla = new ItemStack(Items.STICK);
        vanilla.enchant(ctx.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(net.minecraft.world.item.enchantment.Enchantments.SHARPNESS), 1);
        player.getInventory().setItem(0, vanilla);
        for (int i = 0; i < 5; i++) {
            ItemStack stack = new ItemStack(Items.STICK);
            stack.enchant(registry.getOrThrow(keys.get(i)), 1);
            player.getInventory().setItem(1 + i, stack);
        }
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(five), five + " completes at five distinct enchantments");
        ctx.assertTrue(KnowledgeRuntime.state(player).questProgress(all) == 5, "a vanilla enchantment never counts");

        for (int i = 0; i < 9; i++) player.getInventory().setItem(i, ItemStack.EMPTY);
        for (int i = 5; i < keys.size(); i++) {
            ItemStack stack = new ItemStack(Items.STICK);
            stack.enchant(registry.getOrThrow(keys.get(i)), 1);
            player.getInventory().setItem(i, stack);
        }
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(all), all + " completes once all eleven were held");
        ctx.succeed();
    }

    @Override
    public void invokeTestMethod(GameTestHelper ctx, Method method) throws ReflectiveOperationException {
        try {
            method.invoke(this, ctx);
        } finally {
            for (ServerPlayer player : players) ctx.getLevel().getServer().getPlayerList().remove(player);
            players.clear();
        }
    }
}
