package dev.itzgamesgd.moreminecrafts.release;

import com.mojang.authlib.GameProfile;
import dev.itzgamesgd.moreminecrafts.ability.AbilityAttachments;
import dev.itzgamesgd.moreminecrafts.ability.AbilityCooldowns;
import dev.itzgamesgd.moreminecrafts.ability.FoundationProbeAbility;
import dev.itzgamesgd.moreminecrafts.enhancement.EnhancementEffects;
import dev.itzgamesgd.moreminecrafts.enhancement.EnhancementOperation;
import dev.itzgamesgd.moreminecrafts.fishing.FishSpecies;
import dev.itzgamesgd.moreminecrafts.fishing.FishingEquipmentFamily;
import dev.itzgamesgd.moreminecrafts.fishing.RodEquipment;
import dev.itzgamesgd.moreminecrafts.registry.ModDataComponents;
import dev.itzgamesgd.moreminecrafts.registry.ModItems;
import dev.itzgamesgd.moreminecrafts.special.flame.FlameCleaveAbility;
import dev.itzgamesgd.moreminecrafts.special.wind.WindBladeAbility;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.storage.TagValueInput;

/**
 * Release validation 2026-12-20 restart harness (one dedicated GameTest server process per phase, see
 * .github/workflows/release-validation-restart.yml). Phase {@code write} seeds one real player with enhanced
 * equipment, the three legacy ability cooldowns (foundation probe, Flame Cleave, Wind Blade), two fishing rods with
 * different loadouts and a data-bearing fish, then saves; phase {@code verify} runs in a new JVM, reloads the saved
 * player data and checks every value. Matrix ids: LV-S3-07, LV-4A-10, LV-4B1-11, LV-4B3-14, LV-4C-07/08,
 * LV-5A-19/20, LV-5B-17, LV-7-*-rod/fish persistence. Without the phase property the test is a no-op.
 */
public final class ReleaseRestartGameTests {
    private static final UUID PLAYER = UUID.fromString("7d3c3c55-2f1e-4a8e-9d60-20261220aa01");
    private static final String PHASE = "moreminecrafts.release.restart.phase";

    private static ItemStack rod(int reel, int crankbait, int minnow) {
        ItemStack rod = new ItemStack(Items.FISHING_ROD);
        rod.set(ModDataComponents.ROD_EQUIPMENT, new RodEquipment(
                new ItemStack(ModItems.equipmentItem(FishingEquipmentFamily.REEL, reel)),
                new ItemStack(ModItems.equipmentItem(FishingEquipmentFamily.CRANKBAIT, crankbait)),
                new ItemStack(ModItems.equipmentItem(FishingEquipmentFamily.MINNOW, minnow))));
        return rod;
    }

    private static long readyAt(ServerPlayer p, net.minecraft.resources.Identifier id) {
        return p.getAttachedOrCreate(AbilityAttachments.COOLDOWNS).readyAtTicks().getOrDefault(id.toString(), -1L);
    }

    @GameTest(maxTicks = 100)
    public void releaseStateSurvivesProcessRestart(GameTestHelper ctx) {
        String phase = System.getProperty(PHASE);
        if (phase == null || phase.isBlank()) { ctx.succeed(); return; }
        var server = ctx.getLevel().getServer();
        var cookie = CommonListenerCookie.createInitial(new GameProfile(PLAYER, "release-restart"), false);
        ServerPlayer player = new ServerPlayer(server, ctx.getLevel(), cookie.gameProfile(), cookie.clientInformation());
        long now = ctx.getLevel().getGameTime();
        if ("verify".equals(phase)) {
            var saved = server.getPlayerList().loadPlayerData(player.nameAndId());
            ctx.assertTrue(saved.isPresent(), "the write process saved this player");
            player.load(TagValueInput.create(ProblemReporter.DISCARDING, player.registryAccess(), saved.orElseThrow()));
        }
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
        var inv = player.getInventory();
        if ("write".equals(phase)) {
            ItemStack sword = new ItemStack(Items.IRON_SWORD);
            sword.set(ModDataComponents.ENHANCEMENT_LEVEL, 12);
            sword.set(DataComponents.CUSTOM_NAME, Component.literal("Restart Blade"));
            var sharp = ctx.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS);
            EnchantmentHelper.updateEnchantments(sword, e -> e.set(sharp, 2));
            inv.setItem(0, sword);
            ItemStack elytra = new ItemStack(Items.ELYTRA);
            elytra.set(ModDataComponents.ENHANCEMENT_LEVEL, 5);
            inv.setItem(1, elytra);
            ItemStack bow = new ItemStack(Items.BOW);
            bow.set(ModDataComponents.ENHANCEMENT_LEVEL, 10);
            inv.setItem(2, bow);
            inv.setItem(3, rod(2, 1, 3));
            inv.setItem(4, rod(1, 3, 1));
            ItemStack fish = new ItemStack(ModItems.fishItem(FishSpecies.COMMON_CARP));
            fish.set(ModDataComponents.FISH_GRADE, 4);
            fish.set(ModDataComponents.FISH_LENGTH_TENTHS_CM, 523);
            fish.set(ModDataComponents.FISH_WEIGHT_TENTHS_KG, 41);
            inv.setItem(5, fish);
            ItemStack chest = new ItemStack(Items.DIAMOND_CHESTPLATE);
            chest.set(ModDataComponents.ENHANCEMENT_LEVEL, 20);
            player.setItemSlot(EquipmentSlot.CHEST, chest);
            AbilityCooldowns c = AbilityCooldowns.EMPTY
                    .start(FoundationProbeAbility.ID.toString(), now, FoundationProbeAbility.COOLDOWN_TICKS)
                    .start(FlameCleaveAbility.ID.toString(), now, FlameCleaveAbility.COOLDOWN_TICKS)
                    .start(WindBladeAbility.ID.toString(), now, WindBladeAbility.COOLDOWN_TICKS);
            player.setAttached(AbilityAttachments.COOLDOWNS, c);
        } else {
            ItemStack sword = inv.getItem(0);
            ctx.assertTrue(sword.is(Items.IRON_SWORD) && EnhancementOperation.level(sword) == 12
                    && sword.getHoverName().getString().equals("Restart Blade") && EnchantmentHelper.getEnchantmentsForCrafting(sword).size() == 1,
                    "the +12 sword keeps its level, name and enchantment across restart");
            ctx.assertTrue(Math.abs(EnhancementOperation.attackDamageBonus(sword) - 1.38) < 1.0E-9, "and its +1.38 bonus (§5.1 curve)");
            ctx.assertTrue(EnhancementOperation.level(inv.getItem(1)) == 5 && EnhancementEffects.damageReduction(inv.getItem(1)) == 0.0,
                    "Elytra keeps +5 and still gives no stat");
            ctx.assertTrue(Math.abs(EnhancementEffects.projectileDamage(inv.getItem(2)) - 0.80) < 1.0E-9, "Bow +10 keeps +0.80");
            ctx.assertTrue(Math.abs(EnhancementEffects.damageReduction(player.getItemBySlot(EquipmentSlot.CHEST)) - 0.02) < 1.0E-9,
                    "worn +20 chestplate keeps 2 %");
            RodEquipment a = inv.getItem(3).get(ModDataComponents.ROD_EQUIPMENT);
            RodEquipment b = inv.getItem(4).get(ModDataComponents.ROD_EQUIPMENT);
            ctx.assertTrue(a != null && b != null, "both rods keep their equipment component");
            ctx.assertTrue(a.tier(FishingEquipmentFamily.REEL) == 2 && a.tier(FishingEquipmentFamily.CRANKBAIT) == 1 && a.tier(FishingEquipmentFamily.MINNOW) == 3,
                    "rod A keeps reel II / crankbait I / minnow III");
            ctx.assertTrue(b.tier(FishingEquipmentFamily.REEL) == 1 && b.tier(FishingEquipmentFamily.CRANKBAIT) == 3 && b.tier(FishingEquipmentFamily.MINNOW) == 1,
                    "rod B keeps its own independent loadout");
            ItemStack fish = inv.getItem(5);
            ctx.assertTrue(fish.is(ModItems.fishItem(FishSpecies.COMMON_CARP)) && fish.getOrDefault(ModDataComponents.FISH_GRADE, 0) == 4
                    && fish.getOrDefault(ModDataComponents.FISH_LENGTH_TENTHS_CM, 0) == 523
                    && fish.getOrDefault(ModDataComponents.FISH_WEIGHT_TENTHS_KG, 0) == 41,
                    "the fish keeps species, grade, length and weight");
            long probe = readyAt(player, FoundationProbeAbility.ID);
            long cleave = readyAt(player, FlameCleaveAbility.ID);
            long blade = readyAt(player, WindBladeAbility.ID);
            ctx.assertTrue(probe > 0 && cleave - probe == FlameCleaveAbility.COOLDOWN_TICKS - FoundationProbeAbility.COOLDOWN_TICKS
                    && blade - probe == WindBladeAbility.COOLDOWN_TICKS - FoundationProbeAbility.COOLDOWN_TICKS,
                    "all three cooldown deadlines survive the restart unchanged: " + probe + "/" + cleave + "/" + blade);
            long startedAt = probe - FoundationProbeAbility.COOLDOWN_TICKS;
            System.out.println("RELEASE_RESTART_COOLDOWN started_at=" + startedAt + " verify_game_time=" + now
                    + " cleave_remaining=" + Math.max(0, cleave - now) + " blade_remaining=" + Math.max(0, blade - now)
                    + " level_time_persisted=" + (now >= startedAt));
        }
        server.getPlayerList().saveAll();
        System.out.println("RELEASE_RESTART_" + phase.toUpperCase() + "_OK game_time=" + now);
        ctx.succeed();
    }
}
