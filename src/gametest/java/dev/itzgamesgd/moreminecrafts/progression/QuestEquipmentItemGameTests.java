package dev.itzgamesgd.moreminecrafts.progression;

import dev.itzgamesgd.moreminecrafts.equipment.ItemComponentContainer;
import dev.itzgamesgd.moreminecrafts.equipment.LowerEquipmentRules;
import dev.itzgamesgd.moreminecrafts.equipment.MiningDrillItem;
import dev.itzgamesgd.moreminecrafts.fishing.FishTrapBlockEntity;
import dev.itzgamesgd.moreminecrafts.registry.ModBlocks;
import dev.itzgamesgd.moreminecrafts.registry.ModDataComponents;
import dev.itzgamesgd.moreminecrafts.registry.ModItems;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.CustomTestMethodInvoker;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;

/**
 * Real-path gates for {@code xpq.min.drill_1000}, {@code xpq.alc.injector}, {@code xpq.frm.auto_farm} and
 * {@code xpq.fsh.fish_trap}. The farm and trap credit the player who placed them, so those owners are online players.
 * {@code xpq.fsh.fish_trap} and {@code xpq.cft.portable_furnace} are withheld since 2026-12-20; their evidence hooks stay tested.
 */
public final class QuestEquipmentItemGameTests implements CustomTestMethodInvoker {
    private final List<ServerPlayer> players = new ArrayList<>();

    private static XpQuestCatalogData.Spec spec(String id) {
        return XpQuestCatalogData.catalog().quests().stream()
                .filter(q -> q.id().equals(id)).findFirst().orElseThrow();
    }

    private static int counter(ServerPlayer player, String key) {
        return QuestRules.counter(KnowledgeRuntime.state(player), key);
    }

    private ServerPlayer online(GameTestHelper ctx) {
        var profile = new com.mojang.authlib.GameProfile(UUID.randomUUID(), "owner-" + players.size());
        var cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(profile, false);
        var player = new ServerPlayer(ctx.getLevel().getServer(), ctx.getLevel(), cookie.gameProfile(), cookie.clientInformation());
        var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(connection);
        ctx.getLevel().getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        player.connection.handleAcceptPlayerLoad(new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket());
        players.add(player);
        return player;
    }

    @GameTest
    public void drillCountsOnlyFuelledBlocks(GameTestHelper ctx) {
        XpQuestTracking.register(spec("xpq.min.drill_1000"));
        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        BlockPos pos = ctx.absolutePos(new BlockPos(1, 1, 1));
        ItemStack empty = new ItemStack(ModItems.MINING_DRILL);
        ((MiningDrillItem) ModItems.MINING_DRILL).mineBlock(empty, ctx.getLevel(), Blocks.STONE.defaultBlockState(), pos, player);
        ctx.assertTrue(counter(player, "drill_blocks") == 0, "an unfuelled drill does not count");

        ItemStack fuelled = new ItemStack(ModItems.MINING_DRILL);
        fuelled.set(ModDataComponents.DRILL_FUEL_POINTS, 5);
        ((MiningDrillItem) ModItems.MINING_DRILL).mineBlock(fuelled, ctx.getLevel(), Blocks.STONE.defaultBlockState(), pos, player);
        ctx.assertTrue(counter(player, "drill_blocks") == 1, "a fuelled drill block counts once");
        ctx.succeed();
    }

    @GameTest
    public void injectorCountsAppliedPotions(GameTestHelper ctx) {
        XpQuestTracking.register(spec("xpq.alc.injector"));
        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        ItemStack injector = new ItemStack(ModItems.POTION_INJECTOR);
        player.setItemInHand(InteractionHand.MAIN_HAND, injector);
        ModItems.POTION_INJECTOR.use(ctx.getLevel(), player, InteractionHand.MAIN_HAND);
        ctx.assertTrue(counter(player, "injector_uses") == 0, "an empty injector applies nothing");

        new ItemComponentContainer(player.getMainHandItem(), LowerEquipmentRules.INJECTOR_SLOTS)
                .setItem(0, PotionContents.createItemStack(Items.POTION, Potions.SWIFTNESS));
        ModItems.POTION_INJECTOR.use(ctx.getLevel(), player, InteractionHand.MAIN_HAND);
        ctx.assertTrue(counter(player, "injector_uses") == 1, "one injected potion counts once");
        ctx.succeed();
    }

    @GameTest
    public void autoFarmCreditsThePlacerWhenItHarvests(GameTestHelper ctx) {
        XpQuestTracking.register(spec("xpq.frm.auto_farm"));
        ServerPlayer owner = online(ctx);
        BlockPos farmPos = new BlockPos(4, 1, 4);
        ctx.setBlock(farmPos, ModBlocks.AUTO_FARM);
        AutoFarmBlockEntity farm = (AutoFarmBlockEntity) ctx.getLevel().getBlockEntity(ctx.absolutePos(farmPos));
        ctx.assertTrue(farm != null, "the auto farm has a block entity");
        ModBlocks.AUTO_FARM.setPlacedBy(ctx.getLevel(), ctx.absolutePos(farmPos), ctx.getLevel().getBlockState(ctx.absolutePos(farmPos)),
                owner, new ItemStack(ModBlocks.AUTO_FARM));
        ctx.assertTrue(owner.getUUID().equals(farm.owner()), "placing the farm records its owner");

        farm.setItem(0, new ItemStack(Items.WHEAT_SEEDS, 4));
        BlockPos cropLocal = farmPos.offset(0, 2, 0);
        ctx.setBlock(cropLocal.below(), Blocks.FARMLAND);
        CropBlock wheat = (CropBlock) Blocks.WHEAT;
        ctx.setBlock(cropLocal, wheat.getStateForAge(wheat.getMaxAge()));
        BlockPos crop = ctx.absolutePos(cropLocal);
        ctx.assertTrue(farm.harvest(ctx.getLevel(), crop, ctx.getLevel().getBlockState(crop), wheat), "the farm harvests a mature crop");
        ctx.assertTrue(counter(owner, "auto_farm_harvests") == 1, "the owner is credited for the harvest");
        ctx.succeed();
    }

    @GameTest(maxTicks = 200)
    public void fishTrapCreditsThePlacerWhenItCatches(GameTestHelper ctx) {
        // xpq.fsh.fish_trap is withheld (owner 2026-12-20: FUTURE, unregistered); the trap still records its evidence.
        ServerPlayer owner = online(ctx);
        BlockPos trapPos = new BlockPos(2, 1, 2);
        ctx.setBlock(trapPos, ModBlocks.FISH_TRAP);
        BlockPos absolute = ctx.absolutePos(trapPos);
        FishTrapBlockEntity trap = (FishTrapBlockEntity) ctx.getLevel().getBlockEntity(absolute);
        ctx.assertTrue(trap != null, "the fish trap has a block entity");
        trap.setOwner(owner.getUUID());
        for (int i = 0; i < LowerEquipmentRules.FISH_TRAP_INTERVAL_TICKS; i++)
            FishTrapBlockEntity.serverTick(ctx.getLevel(), absolute, ctx.getLevel().getBlockState(absolute), trap);
        ctx.assertTrue(counter(owner, "fish_trap_catches") == 1, "one catch credits the owner once");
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
