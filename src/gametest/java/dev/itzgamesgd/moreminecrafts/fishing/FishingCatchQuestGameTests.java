package dev.itzgamesgd.moreminecrafts.fishing;

import dev.itzgamesgd.moreminecrafts.progression.KnowledgeRuntime;
import dev.itzgamesgd.moreminecrafts.progression.XpQuestTracking;
import dev.itzgamesgd.moreminecrafts.registry.ModDataComponents;
import dev.itzgamesgd.moreminecrafts.registry.ModItems;
import java.lang.reflect.Method;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.CustomTestMethodInvoker;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

/**
 * Real-path gate for the catch quests: a successful custom-fishing catch, through the same award step the minigame
 * runs on success, advances {@code xpq.fsh.first_catch}, {@code catch_500}, {@code freshwater_4} and
 * {@code water_biomes_8} without any counter being written by the test.
 */
public final class FishingCatchQuestGameTests implements CustomTestMethodInvoker {
    private static int progress(ServerPlayer player, String quest) {
        return KnowledgeRuntime.state(player).questProgress(quest);
    }

    @GameTest
    public void aCaughtFreshwaterFishAdvancesEveryCatchQuest(GameTestHelper ctx) {
        ServerPlayer angler = ctx.makeMockServerPlayerInLevel();
        angler.setGameMode(GameType.SURVIVAL);
        ItemStack rod = new ItemStack(Items.FISHING_ROD);
        rod.set(ModDataComponents.ROD_EQUIPMENT, new RodEquipment(
                new ItemStack(ModItems.equipmentItem(FishingEquipmentFamily.REEL, 1)),
                new ItemStack(ModItems.equipmentItem(FishingEquipmentFamily.CRANKBAIT, 1)),
                new ItemStack(ModItems.equipmentItem(FishingEquipmentFamily.MINNOW, 1))));
        angler.setItemInHand(InteractionHand.MAIN_HAND, rod);
        FishSpecies carp = FishSpecies.CRUCIAN_CARP;
        var challenge = new FishingChallenges.Challenge(angler.level().getGameTime(), carp, List.of(carp),
                1, 1, null, angler.level(), rod, 0);

        FishingChallenges.awardIfPermitted(angler, challenge);
        ctx.assertTrue(angler.getInventory().countItem(ModItems.fishItem(carp)) == 1, "the caught carp reaches the angler");
        XpQuestTracking.reconcile(angler);
        ctx.assertTrue(progress(angler, "xpq.fsh.first_catch") == 1, "first_catch counts the catch: "
                + progress(angler, "xpq.fsh.first_catch"));
        ctx.assertTrue(progress(angler, "xpq.fsh.catch_500") == 1, "catch_500 counts the catch");
        ctx.assertTrue(progress(angler, "xpq.fsh.freshwater_4") == 1, "freshwater_4 sees the crucian carp");
        ctx.assertTrue(progress(angler, "xpq.fsh.water_biomes_8") == 1, "water_biomes_8 sees the biome fished in");

        FishingChallenges.awardIfPermitted(angler, challenge);
        XpQuestTracking.reconcile(angler);
        ctx.assertTrue(progress(angler, "xpq.fsh.catch_500") == 2, "a second catch counts again");
        ctx.assertTrue(progress(angler, "xpq.fsh.freshwater_4") == 1 && progress(angler, "xpq.fsh.water_biomes_8") == 1,
                "the same species and biome are not counted twice");
        ctx.succeed();
    }

    @Override
    public void invokeTestMethod(GameTestHelper ctx, Method method) throws ReflectiveOperationException {
        method.invoke(this, ctx);
    }
}
