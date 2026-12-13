package dev.itzgamesgd.moreminecrafts.progression;

import dev.itzgamesgd.moreminecrafts.registry.ModBlocks;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

/**
 * xpq.exp.sleeping_bag_biomes: sleep through the night in an exploration sleeping bag in distinct biomes.
 * A night counts when the player wakes on a later day than the one they lay down in (the night was skipped).
 */
public final class QuestSleepingBagBiomes {
    static final String BIOMES_SET = "set.sleeping_bag_biomes";
    private static final long DAY_TICKS = 24_000L;
    private static final Map<UUID, Long> SLEPT_ON_DAY = new HashMap<>();

    private QuestSleepingBagBiomes() {}

    static void initialize() {
        EntitySleepEvents.START_SLEEPING.register((entity, pos) -> {
            if (entity instanceof ServerPlayer player)
                SLEPT_ON_DAY.put(player.getUUID(), player.level().getOverworldClockTime() / DAY_TICKS);
        });
        EntitySleepEvents.STOP_SLEEPING.register((entity, pos) -> {
            if (entity instanceof ServerPlayer player) {
                Long day = SLEPT_ON_DAY.remove(player.getUUID());
                if (day != null) woke(player, pos, day, player.level().getOverworldClockTime() / DAY_TICKS);
            }
        });
    }

    /** Records the biome of a sleeping bag the player slept in through to a new day. */
    static void woke(ServerPlayer player, BlockPos bed, long sleptOnDay, long wokeOnDay) {
        if (wokeOnDay <= sleptOnDay || !player.level().getBlockState(bed).is(ModBlocks.EXPLORATION_SLEEPING_BAG)) return;
        player.level().getBiome(bed).unwrapKey().ifPresent(biome -> {
            ResearchProgressState before = KnowledgeRuntime.state(player);
            ResearchProgressState next = QuestRules.observeDistinct(before, BIOMES_SET, biome.identifier().toString());
            if (!next.equals(before)) KnowledgeRuntime.updateState(player, next);
        });
    }
}
