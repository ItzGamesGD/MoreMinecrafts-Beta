package dev.itzgamesgd.moreminecrafts.progression;

import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;

/**
 * Chapter 4 structure combat tracking (OWNER_DECISIONS Z10 Decisions E and F):
 * <ul>
 *   <li>M5 ({@code xpq.cmb.structure_guardians}): distinct hostile mob types ({@code MobCategory.MONSTER}) killed inside
 *       any grand structure in {@link QuestStructureEntry#GRAND_STRUCTURES}.</li>
 *   <li>Clear conquest ({@code xpq.boss.grand_structure_conquest}): killing an Evoker inside {@code minecraft:mansion}
 *       (in addition to opening an ST-01 Royal Chest in {@link XpQuestHooks#royalChestOpened}).</li>
 * </ul>
 */
public final class QuestGrandStructureCombat {
    static final String HOSTILES_SET = "set.grand_structure_hostiles_killed";
    static final String CONQUEST_COUNTER = "grand_structure_conquest";
    private static final int RECENT_LIMIT = 512;
    private static final Set<UUID> RECENT = new LinkedHashSet<>();

    private QuestGrandStructureCombat() {}

    public static void initialize() {
        ServerLivingEntityEvents.AFTER_DEATH.register(QuestGrandStructureCombat::died);
    }

    static void died(LivingEntity victim, DamageSource source) {
        if (victim instanceof Player || victim.level().isClientSide()) return;
        if (victim.getType().getCategory() != MobCategory.MONSTER) return;
        if (!(victim.getKillCredit() instanceof ServerPlayer player)) return;
        if (!player.isAlive() || player.isSpectator() || player.level() != victim.level()) return;
        if (!firstTime(victim.getUUID())) return;

        ServerLevel level = (ServerLevel) victim.level();
        boolean inGrandStructure = QuestStructureEntry.isInsideAnyStructure(level, victim.blockPosition(), QuestStructureEntry.GRAND_STRUCTURES)
                || QuestStructureEntry.isInsideAnyStructure(level, player.blockPosition(), QuestStructureEntry.GRAND_STRUCTURES);
        boolean evokerInMansion = victim.getType() == EntityTypes.EVOKER
                && (QuestStructureEntry.isInsideStructure(level, victim.blockPosition(), QuestStructureEntry.MANSION)
                    || QuestStructureEntry.isInsideStructure(level, player.blockPosition(), QuestStructureEntry.MANSION));
        if (!inGrandStructure && !evokerInMansion) return;

        ResearchProgressState before = KnowledgeRuntime.state(player);
        ResearchProgressState next = before;
        if (inGrandStructure) {
            String mobId = BuiltInRegistries.ENTITY_TYPE.getKey(victim.getType()).toString();
            next = QuestRules.observeDistinct(next, HOSTILES_SET, mobId);
        }
        if (evokerInMansion) {
            next = QuestRules.seedCounter(next, CONQUEST_COUNTER, 1);
        }
        if (!next.equals(before)) {
            KnowledgeRuntime.updateState(player, next);
            XpQuestTracking.reconcile(player);
        }
    }

    private static synchronized boolean firstTime(UUID victim) {
        if (!RECENT.add(victim)) return false;
        if (RECENT.size() > RECENT_LIMIT) {
            Iterator<UUID> it = RECENT.iterator();
            if (it.hasNext()) { it.next(); it.remove(); }
        }
        return true;
    }
}
