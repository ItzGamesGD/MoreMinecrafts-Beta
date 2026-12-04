package dev.itzgamesgd.moreminecrafts.progression;

import dev.itzgamesgd.moreminecrafts.registry.ModItems;
import dev.itzgamesgd.moreminecrafts.skytower.SkyTowerData;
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

/**
 * Automated gate for Chapter 5 S6 (xpq.dim.sky_feathers_2, OWNER_DECISIONS section Z11). The counter must rise only
 * for Sky Feathers ejected from a registered Sky Tower vault, by the number of feathers ejected.
 */
public final class QuestChapterFiveS6GameTests {
    private static final String KEY = "sky_feathers_from_vaults";

    private static XpQuestCatalogData.Spec spec(String id) {
        return XpQuestCatalogData.catalog().quests().stream()
                .filter(q -> q.id().equals(id))
                .findFirst()
                .orElseThrow();
    }

    private static int counter(ServerPlayer player) {
        return QuestRules.counter(KnowledgeRuntime.state(player), KEY);
    }

    @GameTest
    public void skyFeatherCounterRisesOnlyForSkyTowerVaultEjections(GameTestHelper ctx) {
        XpQuestTracking.register(spec("xpq.dim.sky_feathers_2"));
        ServerLevel level = ctx.getLevel();
        ServerPlayer player = ctx.makeMockServerPlayerInLevel();

        // A registered Sky Tower site far from other test towers, so its vault positions are unambiguous.
        int x = 600_000;
        int z = 600_000;
        var site = new SkyTowerLayout.Site(level.dimension().identifier().toString(), x, 80, z, 0);
        var data = level.getServer().overworld().getDataStorage().computeIfAbsent(SkyTowerData.TYPE);
        ctx.assertTrue(data.register(site), "test Sky Tower site registered");
        SkyTowerLayout.Point vault = site.vault(0);
        BlockPos vaultPos = new BlockPos(vault.x(), vault.y(), vault.z());
        BlockPos outside = new BlockPos(x + 200, 80, z + 200);

        int before = counter(player);

        // A Sky Feather from somewhere that is not a Sky Tower vault must not count.
        SkyTowerVaultRewards.recordEjectedRewards(player, level, outside,
                List.of(new ItemStack(ModItems.SKY_FEATHER, 1)));
        ctx.assertTrue(counter(player) == before, "feather outside a Sky Tower vault must not count");

        // A Sky Tower vault ejection without a Sky Feather must not count.
        SkyTowerVaultRewards.recordEjectedRewards(player, level, vaultPos,
                List.of(new ItemStack(Items.DIAMOND, 1)));
        ctx.assertTrue(counter(player) == before, "Sky Tower vault reward without a feather must not count");

        // One feather from one Sky Tower vault opening counts once.
        SkyTowerVaultRewards.recordEjectedRewards(player, level, vaultPos,
                List.of(new ItemStack(ModItems.SKY_FEATHER, 1)));
        ctx.assertTrue(counter(player) == before + 1, "one vault feather must count once");

        // Two feathers ejected from one opening count twice.
        SkyTowerVaultRewards.recordEjectedRewards(player, level, vaultPos,
                List.of(new ItemStack(ModItems.SKY_FEATHER, 2)));
        ctx.assertTrue(counter(player) == before + 3, "two vault feathers must count twice");

        ctx.succeed();
    }
}
