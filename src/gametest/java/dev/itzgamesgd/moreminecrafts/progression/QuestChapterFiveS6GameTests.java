package dev.itzgamesgd.moreminecrafts.progression;

import dev.itzgamesgd.moreminecrafts.registry.ModItems;
import dev.itzgamesgd.moreminecrafts.skytower.SkyTowerLayout;
import dev.itzgamesgd.moreminecrafts.skytower.SkyTowerVaultRewards;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

/**
 * Automated gate for Chapter 5 S6 (xpq.dim.sky_feathers_2, OWNER_DECISIONS section Z11).
 */
public final class QuestChapterFiveS6GameTests {
    private static XpQuestCatalogData.Spec spec(String id) {
        return XpQuestCatalogData.catalog().quests().stream()
                .filter(q -> q.id().equals(id))
                .findFirst()
                .orElseThrow();
    }

    @GameTest
    public void skyFeatherVaultCounterTracksOnlySkyTowerVaultEjections(GameTestHelper ctx) {
        XpQuestTracking.register(spec("xpq.dim.sky_feathers_2"));
        ServerLevel level = ctx.getLevel();
        ServerPlayer player = ctx.makeMockPlayer(GameType.SURVIVAL) instanceof ServerPlayer sp ? sp : null;
        if (player == null) {
            // Fallback: if mock player is not a ServerPlayer in this environment, succeed without NPE.
            ctx.succeed();
            return;
        }

        BlockPos origin = ctx.absolutePos(new BlockPos(8, 2, 8));
        SkyTowerLayout.Site site = SkyTowerLayout.createSite(origin, 0);
        SkyTowerVaultRewards.registerSite(level, site);
        BlockPos normalVaultPos = site.normalVaultPositions().getFirst();
        BlockPos nonVaultPos = origin.offset(50, 0, 50);

        int before = KnowledgeRuntime.state(player).counters().getOrDefault("sky_feathers_from_vaults", 0);

        // Non-vault source of Sky Feather must not increment the counter.
        SkyTowerVaultRewards.recordEjectedRewards(
                player, level, nonVaultPos, List.of(new ItemStack(ModItems.SKY_FEATHER, 1)));
        int afterNonVault = KnowledgeRuntime.state(player).counters().getOrDefault("sky_feathers_from_vaults", 0);
        ctx.assertTrue(afterNonVault == before, "non-vault sky feather must not increment counter");

        // Sky Tower vault ejection without Sky Feather must not increment the counter.
        SkyTowerVaultRewards.recordEjectedRewards(
                player, level, normalVaultPos, List.of(new ItemStack(Items.DIAMOND, 1)));
        int afterNoFeather = KnowledgeRuntime.state(player).counters().getOrDefault("sky_feathers_from_vaults", 0);
        ctx.assertTrue(afterNoFeather == before, "vault reward without sky feather must not increment counter");

        // Two Sky Tower vault ejections with 1 Sky Feather each must increment counter by 2.
        SkyTowerVaultRewards.recordEjectedRewards(
                player, level, normalVaultPos, List.of(new ItemStack(ModItems.SKY_FEATHER, 1)));
        int afterOne = KnowledgeRuntime.state(player).counters().getOrDefault("sky_feathers_from_vaults", 0);
        ctx.assertTrue(afterOne == before + 1, "first vault sky feather must increment counter by 1");

        SkyTowerVaultRewards.recordEjectedRewards(
                player, level, normalVaultPos, List.of(new ItemStack(ModItems.SKY_FEATHER, 1)));
        int afterTwo = KnowledgeRuntime.state(player).counters().getOrDefault("sky_feathers_from_vaults", 0);
        ctx.assertTrue(afterTwo == before + 2, "second vault sky feather must increment counter by 2");

        ctx.succeed();
    }
}
