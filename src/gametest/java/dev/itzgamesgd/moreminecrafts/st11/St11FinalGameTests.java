package dev.itzgamesgd.moreminecrafts.st11;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.itzgamesgd.moreminecrafts.mob.NewMobEntities;
import java.io.InputStream;
import java.io.Reader;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.gametest.v1.CustomTestMethodInvoker;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/**
 * ST-11 final Nether structures (design round, not registered in worldgen): the chest loot tables and the eight furnished
 * templates. The rules come from {@code st11_final/test_rules.json}, which st11_final.py writes from the same data as the
 * loot tables, so the test and the tables cannot drift apart. Rolls use fixed seeds, so results are deterministic.
 */
public final class St11FinalGameTests implements CustomTestMethodInvoker {
    private static final String NS = "moreminecrafts-gametest";
    private static final String LOOT_PREFIX = "moreminecrafts:chests/st11/";
    private static final int ROLLS = 600;

    private static JsonObject rules(MinecraftServer server) {
        try (Reader r = server.getResourceManager().openAsReader(Identifier.fromNamespaceAndPath(NS, "st11_final/test_rules.json"))) {
            return JsonParser.parseReader(r).getAsJsonObject();
        } catch (java.io.IOException e) {
            throw new AssertionError("st11_final/test_rules.json missing", e);
        }
    }

    private static LootTable table(MinecraftServer server, String id) {
        return server.reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, Identifier.parse(id)));
    }

    /** Every always item shows up every roll, chance items at about their chance, every count in range, nothing else. */
    @GameTest(maxTicks = 200)
    public void st11LootTablesRollInsideTheirRules(GameTestHelper ctx) {
        ServerLevel level = ctx.getLevel();
        MinecraftServer server = level.getServer();
        LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.ZERO).create(LootContextParamSets.CHEST);
        JsonObject tables = rules(server).getAsJsonObject("tables");
        // mid and the eight main_<id> tables; main_common is rolled inside every main_<id>, so it is covered there
        ctx.assertTrue(tables.size() == 9, "nine rolled st11 tables in the rules, got " + tables.size());
        ctx.assertTrue(table(server, LOOT_PREFIX + "main_common") != LootTable.EMPTY, "main_common loads from the server registry");
        StringBuilder chanceFailures = new StringBuilder();
        for (Map.Entry<String, JsonElement> te : tables.entrySet()) {
            String id = te.getKey();
            JsonObject items = te.getValue().getAsJsonObject();
            LootTable t = table(server, id);
            ctx.assertTrue(t != LootTable.EMPTY, id + " loads from the server registry");
            Map<String, Integer> seen = new HashMap<>();
            // spread seeds: RandomSource.create on consecutive longs gives correlated first draws (the book pool's
            // 15% chance showed up 0.3% with seeds 7000..7599), so each roll takes a seed from one SplittableRandom
            java.util.SplittableRandom seeds = new java.util.SplittableRandom(7000L);
            for (int i = 0; i < ROLLS; i++) {
                long seed = seeds.nextLong();
                Map<String, Integer> count = new HashMap<>();
                for (ItemStack s : t.getRandomItems(params, seed)) {
                    count.merge(BuiltInRegistries.ITEM.getKey(s.getItem()).toString(), s.getCount(), Integer::sum);
                    // the item modifiers ran: a book holds its enchantment, a potion its contents
                    if (s.is(Items.ENCHANTED_BOOK))
                        ctx.assertTrue(s.has(DataComponents.STORED_ENCHANTMENTS) && !s.get(DataComponents.STORED_ENCHANTMENTS).isEmpty(),
                                id + " rolled an enchanted book with no enchantment");
                    if (s.is(Items.POTION))
                        ctx.assertTrue(s.has(DataComponents.POTION_CONTENTS) && s.get(DataComponents.POTION_CONTENTS).potion().isPresent(),
                                id + " rolled a potion with no contents");
                }
                for (Map.Entry<String, Integer> c : count.entrySet()) {
                    ctx.assertTrue(items.has(c.getKey()), id + " rolled an item outside its rules: " + c.getKey());
                    JsonObject rule = items.getAsJsonObject(c.getKey());
                    ctx.assertTrue(c.getValue() <= rule.get("max").getAsInt(),
                            id + " " + c.getKey() + " count " + c.getValue() + " above " + rule.get("max"));
                    seen.merge(c.getKey(), 1, Integer::sum);
                }
                for (Map.Entry<String, JsonElement> ie : items.entrySet()) {
                    int min = ie.getValue().getAsJsonObject().get("min").getAsInt();
                    int got = count.getOrDefault(ie.getKey(), 0);
                    ctx.assertTrue(got >= min, id + " " + ie.getKey() + " count " + got + " below " + min + " (seed " + seed + ")");
                }
            }
            // every chance item of every table is checked before failing, so one run shows the whole picture
            StringBuilder rates = new StringBuilder();
            boolean off = false;
            for (Map.Entry<String, JsonElement> ie : items.entrySet()) {
                JsonElement chance = ie.getValue().getAsJsonObject().get("chance");
                double rate = seen.getOrDefault(ie.getKey(), 0) / (double) ROLLS;
                rates.append(' ').append(ie.getKey()).append('=').append(String.format(java.util.Locale.ROOT, "%.3f", rate));
                if (chance == null || chance.isJsonNull()) continue;
                rates.append("/~").append(chance.getAsDouble());
                if (Math.abs(rate - chance.getAsDouble()) > 0.07) {
                    rates.append('!');
                    off = true;
                }
            }
            if (off) chanceFailures.append(id).append(':').append(rates).append(" | ");
        }
        ctx.assertTrue(chanceFailures.length() == 0, "st11 chance items off their rate (item=rate/~expected!): " + chanceFailures);
        ctx.succeed();
    }

    /**
     * Each final template (26.x palette entries name their block under "id"; older files used "Name"): no vault, every chest points at an st11 table that loads (one main chest), the elite count of
     * the owner decision (one each, the harbor two) and every guard persistent.
     */
    @GameTest(maxTicks = 200)
    public void st11FinalTemplatesHoldTheirRewardsAndGuards(GameTestHelper ctx) {
        MinecraftServer server = ctx.getLevel().getServer();
        JsonObject expected = rules(server).getAsJsonObject("elites_expected");
        ctx.assertTrue(expected.size() == 8, "eight finals in the rules, got " + expected.size());
        for (Map.Entry<String, JsonElement> fe : expected.entrySet()) {
            String id = fe.getKey();
            CompoundTag tag;
            try (InputStream in = server.getResourceManager().open(Identifier.fromNamespaceAndPath(NS, "structure/st11_final/" + id + ".nbt"))) {
                tag = NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap());
            } catch (java.io.IOException e) {
                throw new AssertionError("template st11_final/" + id + " missing", e);
            }
            ListTag palette = tag.getListOrEmpty("palette"), blocks = tag.getListOrEmpty("blocks");
            int vaults = 0, chests = 0, mains = 0;
            for (int i = 0; i < blocks.size(); i++) {
                CompoundTag b = blocks.getCompoundOrEmpty(i);
                String name = palette.getCompoundOrEmpty(b.getIntOr("state", 0)).getStringOr("id", "");
                if (name.isEmpty()) name = palette.getCompoundOrEmpty(b.getIntOr("state", 0)).getStringOr("Name", "minecraft:air");
                if (name.equals("minecraft:vault")) vaults++;
                if (!name.equals("minecraft:chest") && !name.equals("minecraft:trapped_chest")) continue;
                chests++;
                String loot = b.getCompoundOrEmpty("nbt").getStringOr("LootTable", "");
                ctx.assertTrue(loot.startsWith(LOOT_PREFIX), id + " chest without an st11 loot table: '" + loot + "'");
                ctx.assertTrue(table(server, loot) != LootTable.EMPTY, id + " chest table " + loot + " does not load");
                if (loot.startsWith(LOOT_PREFIX + "main_")) mains++;
            }
            ctx.assertTrue(vaults == 0, id + " still holds " + vaults + " vault blocks");
            ctx.assertTrue(chests >= 4, id + " holds " + chests + " chests, expected the main, two side and at least one mid");
            ctx.assertTrue(mains == 1, id + " holds " + mains + " main chests");
            ListTag entities = tag.getListOrEmpty("entities");
            int elites = 0;
            for (int i = 0; i < entities.size(); i++) {
                CompoundTag nbt = entities.getCompoundOrEmpty(i).getCompoundOrEmpty("nbt");
                String type = nbt.getStringOr("id", "");
                ctx.assertTrue(BuiltInRegistries.ENTITY_TYPE.containsKey(Identifier.parse(type)), id + " guard of unknown type " + type);
                ctx.assertTrue(nbt.getByteOr("PersistenceRequired", (byte) 0) == 1, id + " guard " + type + " is not persistent");
                if (NewMobEntities.ELITE_IDS.contains(type)) elites++;
            }
            ctx.assertTrue(elites == fe.getValue().getAsInt(), id + " holds " + elites + " elites, expected " + fe.getValue());
        }
        ctx.succeed();
    }

    @Override
    public void invokeTestMethod(GameTestHelper context, Method method) throws ReflectiveOperationException {
        method.invoke(this, context);
    }
}
