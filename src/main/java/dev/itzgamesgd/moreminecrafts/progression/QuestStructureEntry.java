package dev.itzgamesgd.moreminecrafts.progression;

import dev.itzgamesgd.moreminecrafts.mixin.TemplateStructurePieceAccessor;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/**
 * Player-attributed structure entry evidence. A player has entered a structure only while standing inside
 * one of its generated pieces (the same {@code getStructureWithPieceAt} test vanilla location predicates
 * use); chunk-level structure references, whole-structure bounding boxes, biomes and mere proximity do not
 * count. Each structure type is recorded once, and end cities are additionally keyed by dimension and the
 * structure's start chunk so three genuinely different cities are required.
 */
public final class QuestStructureEntry {
    static final String TYPES = "set.structure_types_entered";
    static final String SUBSTRUCTURES = "set.substructures_entered";
    static final String END_CITIES = "set.end_city_starts";
    static final String END_SHIP_SUBSTRUCTURE = "minecraft:end_city/ship";
    static final String ELYTRA_IN_SHIP = "elytra_obtained_in_end_ship";
    static final Identifier ST03_HQ = Identifier.parse("moreminecrafts:st03_pillager_headquarters");
    static final Identifier MANSION = Identifier.withDefaultNamespace("mansion");
    static final java.util.Set<Identifier> GRAND_STRUCTURES = java.util.Set.of(
            Identifier.parse("moreminecrafts:st01_pyramid"),
            ST03_HQ,
            MANSION,
            Identifier.withDefaultNamespace("monument"),
            Identifier.withDefaultNamespace("trial_chambers"));
    private static final Identifier END_CITY = Identifier.withDefaultNamespace("end_city");
    private static final Identifier END_SHIP_TEMPLATE = Identifier.withDefaultNamespace("end_city/ship");
    private static final int END_CITY_TARGET = 3;
    private static final int INTERVAL_TICKS = 10;

    static boolean isInsideStructure(ServerLevel level, BlockPos pos, Identifier structureId) {
        return isInsideAnyStructure(level, pos, java.util.Set.of(structureId));
    }

    static boolean isInsideAnyStructure(ServerLevel level, BlockPos pos, java.util.Set<Identifier> structureIds) {
        var structures = level.structureManager();
        var registry = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        for (var structure : structures.getAllStructuresAt(pos).keySet()) {
            Identifier id = registry.getKey(structure);
            if (id == null || !structureIds.contains(id)) continue;
            StructureStart start = structures.getStructureWithPieceAt(pos.getX(), pos.getY(), pos.getZ(), structure);
            if (start.isValid()) return true;
        }
        return false;
    }

    private record ElytraSnapshot(int pickedUpStat, int inventoryCount) {}
    private static final Map<UUID, ElytraSnapshot> LAST_ELYTRA = new ConcurrentHashMap<>();

    private QuestStructureEntry() {}

    public static void initialize() {
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                LAST_ELYTRA.put(handler.player.getUUID(), snapshot(handler.player)));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                LAST_ELYTRA.remove(handler.player.getUUID()));
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            boolean fullObserve = server.getTickCount() % INTERVAL_TICKS == 0;
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (fullObserve) observe(player);
                else observeElytraTick(player);
            }
        });
    }

    static boolean isInsideEndShip(StructureStart start, BlockPos pos) {
        for (var piece : start.getPieces()) {
            if (piece instanceof TemplateStructurePieceAccessor tpl
                    && END_SHIP_TEMPLATE.equals(tpl.moreminecrafts$templateLocation())
                    && piece.getBoundingBox().isInside(pos)) {
                return true;
            }
        }
        return false;
    }

    static boolean isInsideAnyEndShip(ServerLevel level, BlockPos pos) {
        var structures = level.structureManager();
        var registry = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        for (var structure : structures.getAllStructuresAt(pos).keySet()) {
            Identifier id = registry.getKey(structure);
            if (!END_CITY.equals(id)) continue;
            StructureStart start = structures.getStructureWithPieceAt(pos.getX(), pos.getY(), pos.getZ(), structure);
            if (start.isValid() && isInsideEndShip(start, pos)) return true;
        }
        return false;
    }

    private static ElytraSnapshot snapshot(ServerPlayer player) {
        int stat = player.getStats().getValue(Stats.ITEM_PICKED_UP.get(Items.ELYTRA));
        int count = player.getInventory().countItem(Items.ELYTRA);
        if (!player.containerMenu.getCarried().isEmpty() && player.containerMenu.getCarried().is(Items.ELYTRA)) {
            count += player.containerMenu.getCarried().getCount();
        }
        return new ElytraSnapshot(stat, count);
    }

    private static void observeElytraTick(ServerPlayer player) {
        if (player == null || !player.isAlive() || player.isSpectator() || player.hasDisconnected()) return;
        if (!(player.level() instanceof ServerLevel level)) return;
        ElytraSnapshot current = snapshot(player);
        ElytraSnapshot previous = LAST_ELYTRA.put(player.getUUID(), current);
        if (previous == null || (current.pickedUpStat() <= previous.pickedUpStat()
                && current.inventoryCount() <= previous.inventoryCount())) {
            return;
        }
        if (!isInsideAnyEndShip(level, player.blockPosition())) return;
        ResearchProgressState before = KnowledgeRuntime.state(player);
        ResearchProgressState next = QuestRules.seedCounter(before, ELYTRA_IN_SHIP, 1);
        if (!next.equals(before)) {
            KnowledgeRuntime.updateState(player, next);
            XpQuestTracking.reconcile(player);
        }
    }

    static void observe(ServerPlayer player) {
        if (player == null || !player.isAlive() || player.isSpectator() || player.hasDisconnected()) {
            if (player != null && !player.isAlive()) {
                ResearchProgressState before = KnowledgeRuntime.state(player);
                ResearchProgressState next = QuestEndCityVisit.updateVisit(player, before);
                if (!next.equals(before)) {
                    KnowledgeRuntime.updateState(player, next);
                    XpQuestTracking.reconcile(player);
                }
            }
            return;
        }
        if (!(player.level() instanceof ServerLevel level)) return;
        BlockPos pos = player.blockPosition();
        var structures = level.structureManager();
        var registry = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        ResearchProgressState before = KnowledgeRuntime.state(player);
        ResearchProgressState next = before;
        boolean inEndShip = false;
        for (var structure : structures.getAllStructuresAt(pos).keySet()) {
            StructureStart start = structures.getStructureWithPieceAt(pos.getX(), pos.getY(), pos.getZ(), structure);
            if (!start.isValid()) continue;
            Identifier id = registry.getKey(structure);
            if (id == null) continue;
            next = QuestRules.observeDistinct(next, TYPES, id.toString());
            if (id.equals(END_CITY)) {
                if (QuestRules.distinctCount(next, END_CITIES) < END_CITY_TARGET) {
                    next = QuestRules.observeDistinct(next, END_CITIES,
                            level.dimension().identifier() + ":" + start.getChunkPos().pack());
                }
                if (isInsideEndShip(start, pos)) {
                    inEndShip = true;
                    next = QuestRules.observeDistinct(next, SUBSTRUCTURES, END_SHIP_SUBSTRUCTURE);
                }
            }
        }
        ElytraSnapshot current = snapshot(player);
        ElytraSnapshot previous = LAST_ELYTRA.put(player.getUUID(), current);
        if (previous != null && inEndShip && (current.pickedUpStat() > previous.pickedUpStat()
                || current.inventoryCount() > previous.inventoryCount())) {
            next = QuestRules.seedCounter(next, ELYTRA_IN_SHIP, 1);
        }
        next = QuestEndCityVisit.updateVisit(player, next);
        next = QuestSkyIslandTracker.observe(player, next);
        if (!next.equals(before)) {
            KnowledgeRuntime.updateState(player, next);
            XpQuestTracking.reconcile(player);
        }
    }
}
