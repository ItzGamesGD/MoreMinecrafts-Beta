package dev.itzgamesgd.moreminecrafts.release;

import dev.itzgamesgd.moreminecrafts.MoreMinecrafts;
import dev.itzgamesgd.moreminecrafts.enhancement.EnhancementCatalog;
import dev.itzgamesgd.moreminecrafts.enhancement.EnhancementEffects;
import dev.itzgamesgd.moreminecrafts.enhancement.EnhancementOperation;
import dev.itzgamesgd.moreminecrafts.k5probe.mixin.ReleaseEquipmentUpdateInvoker;
import dev.itzgamesgd.moreminecrafts.k5probe.mixin.T3TestAttackStrengthAccessor;
import dev.itzgamesgd.moreminecrafts.mixin.AbstractArrowAccessor;
import dev.itzgamesgd.moreminecrafts.progression.RawXp;
import dev.itzgamesgd.moreminecrafts.progression.T1AnvilModes;
import dev.itzgamesgd.moreminecrafts.registry.ModDataComponents;
import dev.itzgamesgd.moreminecrafts.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Release validation 2026-12-20, matrix ids LV-S3-*, LV-4A-*, LV-4B1-*, LV-4B2-*, LV-4B3-*.
 * Current authority: STAGE_2_GAMEPLAY_RECONCILIATION.md (cap +20, raw-XP table), ENHANCEMENT_2_REDESIGN.md §5
 * (sword curve, mace smash-only, armour 2 % per +20 piece), and the Stage 4B projectile/axe/trident rules that no
 * current document replaces. Numbers the authorities leave open (tool speed) are only logged.
 */
public final class ReleaseEnhancementGameTests {
    private static final double EPS = 1.0E-6;

    private static ServerPlayer survival(GameTestHelper ctx) {
        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        RawXp.setTotal(player, 0);
        player.setScore(0);
        // Same mock-player preparation as T1AccessoryGameTests: a mock player is otherwise invulnerable (not loaded).
        player.getAbilities().invulnerable = false;
        player.setPermanentlyInvulnerable(false);
        player.connection.handleAcceptPlayerLoad(new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket());
        player.setInvulnerableTime(0);
        return player;
    }

    private static ItemStack enhanced(Item item, int level) {
        ItemStack stack = new ItemStack(item);
        if (level > 0) stack.set(ModDataComponents.ENHANCEMENT_LEVEL, level);
        return stack;
    }

    private static void enchant(GameTestHelper ctx, ItemStack stack, ResourceKey<Enchantment> key, int level) {
        var holder = ctx.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
        EnchantmentHelper.updateEnchantments(stack, enchantments -> enchantments.set(holder, level));
    }

    private static String name(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).getPath();
    }

    private static AnvilMenu anvil(GameTestHelper ctx, ServerPlayer player, BlockPos pos) {
        ctx.getLevel().setBlock(pos, Blocks.ANVIL.defaultBlockState(), 3);
        player.setPos(pos.getX() + .5, pos.getY() + 1, pos.getZ() + .5);
        return new AnvilMenu(1, player.getInventory(), ContainerLevelAccess.create(ctx.getLevel(), pos));
    }

    private static ItemStack roundTrip(GameTestHelper ctx, ItemStack stack) {
        var ops = RegistryOps.create(NbtOps.INSTANCE, ctx.getLevel().registryAccess());
        return ItemStack.CODEC.parse(ops, ItemStack.CODEC.encodeStart(ops, stack).getOrThrow()).getOrThrow();
    }

    private static double enhancementModifier(ItemStack stack) {
        double[] total = {0};
        stack.forEachModifier(EquipmentSlot.MAINHAND, (attr, mod) -> {
            if (attr.is(Attributes.ATTACK_DAMAGE) && mod.id().getPath().equals("enhancement_attack_damage")) total[0] += mod.amount();
        });
        return total[0];
    }

    /** Hold {@code stack} in the main hand and run vanilla's own equipment diff so attribute modifiers follow it. */
    private static void hold(ServerPlayer player, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        ((ReleaseEquipmentUpdateInvoker) player).moreminecrafts$detectEquipmentUpdates();
    }

    private static void wear(ServerPlayer player, EquipmentSlot slot, ItemStack stack) {
        player.setItemSlot(slot, stack);
        ((ReleaseEquipmentUpdateInvoker) player).moreminecrafts$detectEquipmentUpdates();
    }

    /** Health a fresh no-armour cow loses from one fully charged, non-critical melee swing with {@code weapon}. */
    private static float meleeDamage(GameTestHelper ctx, ItemStack weapon, double x) {
        ServerPlayer player = survival(ctx);
        player.snapTo(ctx.absoluteVec(new Vec3(x, 1.0, 1.5)), 0.0F, 0.0F);
        player.setOnGround(true);
        hold(player, weapon);
        Cow cow = ctx.spawn(EntityTypes.COW, new Vec3(x, 1.0, 3.0));
        cow.setNoAi(true);
        cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100.0D);
        cow.setHealth(100.0F);
        ((T3TestAttackStrengthAccessor) player).moreminecrafts$setAttackStrengthTicker(1000);
        player.attack(cow);
        float lost = 100.0F - cow.getHealth();
        cow.discard();
        player.discard();
        return lost;
    }

    // ---------------------------------------------------------------- Stage 3 / Stage 4A (anvil transaction)

    /**
     * Matrix ids: LV-S3-01, LV-S3-02, LV-S3-03, LV-S3-04, LV-4A-07, LV-4A-09.
     * the Enhance tab enhances an Iron Sword in place, charges exactly one stone from
     * a stack and 40 raw XP (STAGE_2 raw-XP table; the old "one level" rule is superseded), adds the +0.10 sword bonus
     * at +1 (ENHANCEMENT_2_REDESIGN §5.1), and keeps name, damage, enchantment and lore.
     */
    @GameTest
    public void anvilEnhancesIronSwordInPlaceAndKeepsUnrelatedComponents(GameTestHelper ctx) {
        ServerPlayer player = survival(ctx);
        BlockPos pos = ctx.absolutePos(new BlockPos(1, 1, 1));
        AnvilMenu menu = anvil(ctx, player, pos);
        RawXp.setTotal(player, 100);
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        sword.set(DataComponents.CUSTOM_NAME, Component.literal("Release Blade"));
        sword.setDamageValue(17);
        enchant(ctx, sword, Enchantments.SHARPNESS, 2);
        sword.set(DataComponents.LORE, new net.minecraft.world.item.component.ItemLore(List.of(Component.literal("kept"))));
        ItemStack before = sword.copy();
        menu.getSlot(0).set(sword);
        menu.getSlot(1).set(new ItemStack(ModItems.ENHANCEMENT_STONE, 64));
        menu.createResult();
        ctx.assertTrue(((T1AnvilModes) menu).moreminecrafts$button(player, 3), "the Enhance action succeeds");
        ItemStack result = menu.getSlot(0).getItem();
        ctx.assertTrue(result.is(Items.IRON_SWORD) && EnhancementOperation.level(result) == 1, "the Iron Sword itself becomes +1");
        ctx.assertTrue(menu.getSlot(1).getItem().getCount() == 63, "exactly one stone is taken from a stack of 64");
        ctx.assertTrue(RawXp.available(player) == 60 && player.totalExperience == 60, "exactly 40 raw XP is charged");
        ctx.assertTrue(Math.abs(enhancementModifier(result) - 0.10) < EPS, "+1 sword gives +0.10 attack damage: " + enhancementModifier(result));
        ctx.assertTrue(result.getHoverName().getString().equals("Release Blade") && result.getDamageValue() == 17
                        && EnchantmentHelper.getEnchantmentsForCrafting(result).size() == 1
                        && result.get(DataComponents.LORE).lines().size() == 1,
                "name, damage, enchantment and lore survive enhancement");
        ItemStack stripped = result.copy();
        stripped.remove(ModDataComponents.ENHANCEMENT_LEVEL);
        ctx.assertTrue(ItemStack.isSameItemSameComponents(stripped, before), "the enhancement level is the only component that changed");
        ctx.succeed();
    }

    /**
     * Matrix ids: LV-4A-01, LV-4A-02, LV-4A-03, LV-4C-14, LV-5A-26, LV-5B-20, LV-6-27, LV-7-25.
     * REWRITE (cost bands; +20 cap, historical +30 superseded): one sword through all twenty steps
     * on the real anvil, charging 40/70/110/160 raw XP per band and two stones at +5/+10/+15/+20; +20 offers nothing more.
     */
    @GameTest
    public void anvilWalksASwordToPlusTwentyWithTheApprovedCostBands(GameTestHelper ctx) {
        ServerPlayer player = survival(ctx);
        BlockPos pos = ctx.absolutePos(new BlockPos(1, 1, 1));
        int[] expectedXp = new int[21];
        for (int t = 1; t <= 20; t++) expectedXp[t] = t <= 5 ? 40 : t <= 10 ? 70 : t <= 15 ? 110 : 160;
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        RawXp.setTotal(player, 5_000);
        for (int target = 1; target <= 20; target++) {
            AnvilMenu menu = anvil(ctx, player, pos);
            menu.getSlot(0).set(sword);
            menu.getSlot(1).set(new ItemStack(ModItems.ENHANCEMENT_STONE, 10));
            menu.createResult();
            int xpBefore = RawXp.available(player);
            ctx.assertTrue(((T1AnvilModes) menu).moreminecrafts$button(player, 3), "step to +" + target);
            sword = menu.getSlot(0).getItem();
            int stones = 10 - menu.getSlot(1).getItem().getCount();
            ctx.assertTrue(EnhancementOperation.level(sword) == target, "level is +" + target);
            ctx.assertTrue(xpBefore - RawXp.available(player) == expectedXp[target],
                    "+" + target + " costs " + expectedXp[target] + " raw XP, got " + (xpBefore - RawXp.available(player)));
            ctx.assertTrue(stones == (target % 5 == 0 ? 2 : 1), "+" + target + " takes " + (target % 5 == 0 ? 2 : 1) + " stone(s)");
            menu.getSlot(0).set(ItemStack.EMPTY);
        }
        ctx.assertTrue(5_000 - RawXp.available(player) == 1_900, "+0 -> +20 totals 1,900 raw XP");
        AnvilMenu capped = anvil(ctx, player, pos);
        capped.getSlot(0).set(sword);
        capped.getSlot(1).set(new ItemStack(ModItems.ENHANCEMENT_STONE, 10));
        capped.createResult();
        int xp = RawXp.available(player);
        ctx.assertTrue(!((T1AnvilModes) capped).moreminecrafts$button(player, 3) && EnhancementOperation.level(capped.getSlot(0).getItem()) == 20
                && capped.getSlot(1).getItem().getCount() == 10 && RawXp.available(player) == xp, "+20 exposes no +21 and charges nothing");
        ctx.assertTrue(EnhancementOperation.preview(sword, new ItemStack(ModItems.ENHANCEMENT_STONE, 64)).isEmpty(), "no +21 preview");
        ctx.succeed();
    }

    /** Matrix ids: LV-4A-04, LV-4A-05, LV-4A-06, LV-4B1-10. (Elytra level, no stat): every supported family previews +1; Shield and other items never do. */
    @GameTest
    public void everySupportedFamilyPreviewsAndUnsupportedItemsDoNot(GameTestHelper ctx) {
        ItemStack stones = new ItemStack(ModItems.ENHANCEMENT_STONE, 64);
        List<Item> supported = List.of(Items.WOODEN_SWORD, Items.NETHERITE_SWORD, Items.MACE, Items.BOW, Items.CROSSBOW, Items.TRIDENT,
                Items.IRON_SPEAR, Items.LEATHER_HELMET, Items.DIAMOND_CHESTPLATE, Items.IRON_LEGGINGS, Items.GOLDEN_BOOTS, Items.TURTLE_HELMET,
                Items.STONE_PICKAXE, Items.IRON_SHOVEL, Items.DIAMOND_HOE, Items.NETHERITE_AXE, Items.ELYTRA);
        for (Item item : supported) {
            var preview = EnhancementOperation.preview(new ItemStack(item), stones);
            ctx.assertTrue(preview.isPresent() && preview.get().targetLevel() == 1 && preview.get().rawXpCost() == 40,
                    name(item) + " has a valid +1 preview costing 40 raw XP");
        }
        for (Item item : List.of(Items.SHIELD, Items.FISHING_ROD, Items.STICK, Items.CARROT_ON_A_STICK, Items.FLINT_AND_STEEL, Items.SHEARS, Items.BRUSH)) {
            ctx.assertTrue(EnhancementOperation.preview(new ItemStack(item), stones).isEmpty() && EnhancementCatalog.definition(item).isEmpty(),
                    name(item) + " has no enhancement result");
        }
        ItemStack elytra = enhanced(Items.ELYTRA, 10);
        ctx.assertTrue(EnhancementOperation.level(elytra) == 10, "Elytra carries its enhancement level");
        ctx.assertTrue(EnhancementEffects.damageReduction(elytra) == 0.0 && EnhancementOperation.attackDamageBonus(elytra) == 0.0
                && EnhancementEffects.projectileDamage(elytra) == 0.0, "Elytra gains no enhancement stat");
        ctx.succeed();
    }

    /** Matrix ids: LV-S3-05, LV-4A-08. REWRITE per T1 finalization §491: vanilla rename and material repair still work without a stone. */
    @GameTest
    public void vanillaRenameAndRepairStillWorkWithoutAStone(GameTestHelper ctx) {
        ServerPlayer player = survival(ctx);
        BlockPos pos = ctx.absolutePos(new BlockPos(1, 1, 1));
        RawXp.setTotal(player, 1_000);
        AnvilMenu menu = anvil(ctx, player, pos);
        ctx.assertTrue(((T1AnvilModes) menu).moreminecrafts$button(player, 1), "switch to the normal anvil tab");
        ItemStack worn = enhanced(Items.IRON_SWORD, 3);
        worn.setDamageValue(200);
        menu.getSlot(0).set(worn);
        menu.getSlot(1).set(new ItemStack(Items.IRON_INGOT, 2));
        menu.createResult();
        ItemStack repaired = menu.getSlot(2).getItem();
        ctx.assertTrue(repaired.is(Items.IRON_SWORD) && repaired.getDamageValue() < 200, "iron ingots repair the sword in the normal tab");
        ctx.assertTrue(EnhancementOperation.level(repaired) == 3, "repair keeps the enhancement level");
        AnvilMenu rename = anvil(ctx, player, pos);
        ((T1AnvilModes) rename).moreminecrafts$button(player, 1);
        rename.getSlot(0).set(enhanced(Items.DIAMOND_SWORD, 7));
        rename.setItemName("Renamed");
        rename.createResult();
        ItemStack named = rename.getSlot(2).getItem();
        ctx.assertTrue(named.is(Items.DIAMOND_SWORD) && named.getHoverName().getString().equals("Renamed")
                && EnhancementOperation.level(named) == 7, "renaming works and keeps +7");
        ctx.succeed();
    }

    /**
     * Matrix ids: LV-S3-06, LV-4B1-11, LV-4B3-14.
     * container movement and the
     * ItemStack save codec keep the level and the bonus (the dedicated-server restart is the release restart workflow).
     */
    @GameTest
    public void containerMovementAndSaveCodecKeepTheLevelAndBonus(GameTestHelper ctx) {
        ServerPlayer player = survival(ctx);
        ItemStack sword = enhanced(Items.IRON_SWORD, 12);
        SimpleContainer chest = new SimpleContainer(27);
        player.getInventory().setItem(5, sword);
        chest.setItem(13, player.getInventory().removeItemNoUpdate(5));
        ItemStack back = chest.removeItemNoUpdate(13);
        player.getInventory().setItem(20, back);
        ItemStack moved = player.getInventory().getItem(20);
        ItemStack restored = roundTrip(ctx, moved);
        ctx.assertTrue(EnhancementOperation.level(moved) == 12 && EnhancementOperation.level(restored) == 12, "level survives movement and save/load");
        ctx.assertTrue(Math.abs(enhancementModifier(restored) - EnhancementEffects.value(restored, dev.itzgamesgd.moreminecrafts.enhancement.EnhancementEffect.Target.ATTACK_DAMAGE)) < EPS
                && enhancementModifier(restored) > 1.1, "bonus is recomputed from the level after load: " + enhancementModifier(restored));
        ctx.succeed();
    }

    // ---------------------------------------------------------------- Stage 4B-1 (melee / tools)

    /**
     * Matrix ids: LV-4B1-01, LV-4B1-02, LV-4B1-03, LV-4B1-04, LV-4B1-08, LV-4B1-09, LV-4B1-10, LV-4B2-12, LV-4B3-15, LV-4C-15, LV-5A-26, LV-5A-27.
     * REWRITE: §5.1 curve: (trident melee +0.09/level) (axe +0.10/level)
     * actual health lost by a target from one swing.
     */
    @GameTest(maxTicks = 200)
    public void enhancedMeleeDealsTheCurrentBonusOnARealSwing(GameTestHelper ctx) {
        record Case(Item item, int level, double bonus) {}
        double x = 0.5;
        for (Case c : List.of(new Case(Items.IRON_SWORD, 5, 0.50), new Case(Items.IRON_SWORD, 10, 1.10), new Case(Items.IRON_SWORD, 20, 2.60),
                new Case(Items.TRIDENT, 10, 0.90), new Case(Items.IRON_AXE, 10, 1.00), new Case(Items.IRON_SPEAR, 10, 0.90))) {
            float vanilla = meleeDamage(ctx, new ItemStack(c.item()), x);
            float boosted = meleeDamage(ctx, enhanced(c.item(), c.level()), x + 2.0);
            x = x >= 4.0 ? 0.5 : x + 0.5;
            MoreMinecrafts.LOGGER.info("RELEASE_MELEE item={} level={} vanilla={} enhanced={}", name(c.item()), c.level(), vanilla, boosted);
            ctx.assertTrue(Math.abs((boosted - vanilla) - c.bonus()) < 1.0E-3,
                    name(c.item()) + " +" + c.level() + " adds " + c.bonus() + " melee damage, measured " + (boosted - vanilla));
        }
        float stick = meleeDamage(ctx, new ItemStack(Items.STICK), 0.5);
        float stickTagged = meleeDamage(ctx, enhanced(Items.STICK, 10), 2.5);
        ctx.assertTrue(stick == stickTagged, "an unsupported item carrying a level stays vanilla");
        float mace = meleeDamage(ctx, new ItemStack(Items.MACE), 0.5);
        float maceEnhanced = meleeDamage(ctx, enhanced(Items.MACE, 10), 2.5);
        ctx.assertTrue(mace == maceEnhanced, "a grounded mace swing gains no generic melee bonus (ENHANCEMENT_2_REDESIGN §5.2)");
        ctx.succeed();
    }

    /** Matrix ids: LV-4B1-12. repeated equip / unequip / slot moves never stack the enhancement attack modifier. */
    @GameTest
    public void repeatedEquipCyclesNeverDuplicateTheModifier(GameTestHelper ctx) {
        ServerPlayer player = survival(ctx);
        double base = player.getAttributeValue(Attributes.ATTACK_DAMAGE);
        ItemStack sword = enhanced(Items.DIAMOND_SWORD, 20);
        for (int i = 0; i < 6; i++) {
            hold(player, sword);
            hold(player, ItemStack.EMPTY);
            player.getInventory().setItem(3, sword);
            player.getInventory().setSelectedSlot(3);
            ((ReleaseEquipmentUpdateInvoker) player).moreminecrafts$detectEquipmentUpdates();
            player.getInventory().setSelectedSlot(0);
            ((ReleaseEquipmentUpdateInvoker) player).moreminecrafts$detectEquipmentUpdates();
            player.getInventory().setItem(3, ItemStack.EMPTY);
        }
        hold(player, sword);
        var attr = player.getAttribute(Attributes.ATTACK_DAMAGE);
        long enhancementModifiers = attr.getModifiers().stream().filter(m -> m.id().getPath().equals("enhancement_attack_damage")).count();
        ctx.assertTrue(enhancementModifiers == 1, "exactly one enhancement modifier after cycles, found " + enhancementModifiers);
        ctx.assertTrue(Math.abs(player.getAttributeValue(Attributes.ATTACK_DAMAGE) - (base + 6.0 + 2.6)) < EPS,
                "diamond sword +20 attack = base + 6 + 2.6, got " + player.getAttributeValue(Attributes.ATTACK_DAMAGE));
        hold(player, ItemStack.EMPTY);
        ctx.assertTrue(Math.abs(player.getAttributeValue(Attributes.ATTACK_DAMAGE) - base) < EPS, "unequipping removes every bonus");
        ctx.succeed();
    }

    /**
     * Matrix ids: LV-4B1-05, LV-4B1-06, LV-4B1-07, LV-4B1-08, LV-4B3-15, LV-4C-15.
     * Tool speed exists only on effective blocks. The per-level number is +0.10 (GrowthCurve.TOOL_SPEED),
     * adopted by the owner on 2026-12-20 as the correct value over the backlog's +0.65.
     */
    @GameTest
    public void enhancedToolsMineEffectiveBlocksFasterOnly(GameTestHelper ctx) {
        record Case(Item item, net.minecraft.world.level.block.state.BlockState effective, net.minecraft.world.level.block.state.BlockState other) {}
        for (Case c : List.of(new Case(Items.IRON_PICKAXE, Blocks.STONE.defaultBlockState(), Blocks.OAK_PLANKS.defaultBlockState()),
                new Case(Items.IRON_SHOVEL, Blocks.DIRT.defaultBlockState(), Blocks.STONE.defaultBlockState()),
                new Case(Items.IRON_HOE, Blocks.HAY_BLOCK.defaultBlockState(), Blocks.STONE.defaultBlockState()),
                new Case(Items.IRON_AXE, Blocks.OAK_PLANKS.defaultBlockState(), Blocks.STONE.defaultBlockState()))) {
            float vanilla = new ItemStack(c.item()).getDestroySpeed(c.effective());
            float plus10 = enhanced(c.item(), 10).getDestroySpeed(c.effective());
            float plus20 = enhanced(c.item(), 20).getDestroySpeed(c.effective());
            MoreMinecrafts.LOGGER.info("RELEASE_TOOL_SPEED item={} vanilla={} plus10={} plus20={} per_level={}", name(c.item()), vanilla, plus10, plus20, (plus20 - vanilla) / 20.0F);
            ctx.assertTrue(plus10 > vanilla && plus20 > plus10, name(c.item()) + " mines its effective block faster when enhanced");
            ctx.assertTrue(Math.abs((plus10 - vanilla) - 1.0F) < 1.0E-3F && Math.abs((plus20 - vanilla) - 2.0F) < 1.0E-3F,
                    name(c.item()) + " gains exactly +0.10 mining speed per level: +10 -> " + (plus10 - vanilla) + ", +20 -> " + (plus20 - vanilla));
            ctx.assertTrue(new ItemStack(c.item()).getDestroySpeed(c.other()) == enhanced(c.item(), 20).getDestroySpeed(c.other()),
                    name(c.item()) + " gains nothing on a block it is not effective on");
        }
        ItemStack axe = enhanced(Items.IRON_AXE, 10);
        ctx.assertTrue(enhancementModifier(axe) > 0 && axe.getDestroySpeed(Blocks.OAK_LOG.defaultBlockState()) > new ItemStack(Items.IRON_AXE).getDestroySpeed(Blocks.OAK_LOG.defaultBlockState()),
                "the axe receives both mining and melee bonuses");
        ctx.succeed();
    }

    // ---------------------------------------------------------------- Stage 4B-2 (projectiles)

    private static List<AbstractArrow> arrowsNear(GameTestHelper ctx, ServerPlayer shooter) {
        return ctx.getLevel().getEntitiesOfClass(AbstractArrow.class, new AABB(shooter.blockPosition()).inflate(8), a -> a.getOwner() == shooter);
    }

    private static double base(AbstractArrow arrow) {
        return ((AbstractArrowAccessor) arrow).moreminecrafts$getBaseDamage();
    }

    private static List<Double> fireBow(GameTestHelper ctx, ItemStack bow, double x) {
        ServerPlayer player = survival(ctx);
        player.snapTo(ctx.absoluteVec(new Vec3(x, 1.0, 1.5)), 0.0F, -80.0F);
        player.getInventory().setItem(9, new ItemStack(Items.ARROW, 16));
        player.setItemInHand(InteractionHand.MAIN_HAND, bow);
        ((BowItem) Items.BOW).releaseUsing(bow, ctx.getLevel(), player, bow.getUseDuration(player) - 30);
        player.setItemInHand(InteractionHand.MAIN_HAND, enhanced(Items.BOW, 20)); // switching after firing must not matter
        List<Double> out = new ArrayList<>();
        for (AbstractArrow a : arrowsNear(ctx, player)) { out.add(base(a)); a.discard(); }
        player.discard();
        return out;
    }

    private static List<Double> fireCrossbow(GameTestHelper ctx, ItemStack crossbow, int arrows, double x) {
        ServerPlayer player = survival(ctx);
        player.snapTo(ctx.absoluteVec(new Vec3(x, 1.0, 1.5)), 0.0F, -80.0F);
        List<ItemStack> loaded = new ArrayList<>();
        for (int i = 0; i < arrows; i++) loaded.add(new ItemStack(Items.ARROW));
        crossbow.set(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.ofNonEmpty(loaded));
        player.setItemInHand(InteractionHand.MAIN_HAND, crossbow);
        ((CrossbowItem) Items.CROSSBOW).performShooting(ctx.getLevel(), player, InteractionHand.MAIN_HAND, crossbow, 3.15F, 1.0F, null);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        List<Double> out = new ArrayList<>();
        for (AbstractArrow a : arrowsNear(ctx, player)) { out.add(base(a)); a.discard(); }
        player.discard();
        return out;
    }

    /**
     * Matrix ids: LV-4B2-01, LV-4B2-02, LV-4B2-04, LV-4B2-05, LV-4B2-07, LV-4B2-08, LV-4B2-09, LV-4B2-10, LV-4B2-13, LV-4B2-14, LV-4B3-16, LV-4C-16.
     * Bow and Crossbow +10 add exactly +0.80 base damage to each arrow, once
     * snapshotted at launch; +0 is vanilla; every Multishot arrow gets one bonus.
     */
    @GameTest(maxTicks = 200)
    public void bowAndCrossbowArrowsCarryTheBonusExactlyOnce(GameTestHelper ctx) {
        List<Double> plainBow = fireBow(ctx, new ItemStack(Items.BOW), 0.5);
        List<Double> bow10 = fireBow(ctx, enhanced(Items.BOW, 10), 3.5);
        ctx.assertTrue(plainBow.size() == 1 && bow10.size() == 1, "one arrow per bow shot: " + plainBow + " / " + bow10);
        ctx.assertTrue(Math.abs(bow10.getFirst() - plainBow.getFirst() - 0.80) < EPS, "Bow +10 adds exactly +0.80: " + bow10 + " vs " + plainBow);
        ctx.assertTrue(Math.abs(plainBow.getFirst() - 2.0) < EPS, "Bow +0 is vanilla 2.0 base damage: " + plainBow);
        List<Double> plainXbow = fireCrossbow(ctx, new ItemStack(Items.CROSSBOW), 1, 5.5);
        List<Double> xbow10 = fireCrossbow(ctx, enhanced(Items.CROSSBOW, 10), 1, 6.5);
        ctx.assertTrue(plainXbow.size() == 1 && xbow10.size() == 1, "one crossbow bolt: " + plainXbow + " / " + xbow10);
        ctx.assertTrue(Math.abs(xbow10.getFirst() - plainXbow.getFirst() - 0.80) < EPS, "Crossbow +10 adds exactly +0.80: " + xbow10 + " vs " + plainXbow);
        ItemStack multishot = enhanced(Items.CROSSBOW, 10);
        enchant(ctx, multishot, Enchantments.MULTISHOT, 1);
        List<Double> multi = fireCrossbow(ctx, multishot, 3, 1.5);
        ctx.assertTrue(multi.size() == 3, "Multishot fires three arrows: " + multi);
        for (double d : multi) ctx.assertTrue(Math.abs(d - plainXbow.getFirst() - 0.80) < EPS, "each Multishot arrow carries one +0.80 bonus: " + multi);
        ctx.succeed();
    }

    /** Matrix ids: LV-4B1-03, LV-4B2-03, LV-4B2-06, LV-4B2-11, LV-4B2-15, LV-4B3-16. thrown Trident damage gains +0.90 at +10 exactly once and the returned item keeps its level. */
    @GameTest(maxTicks = 200)
    public void thrownTridentCarriesItsWeaponLevel(GameTestHelper ctx) {
        ServerPlayer player = survival(ctx);
        ItemStack trident = enhanced(Items.TRIDENT, 10);
        var thrown = new net.minecraft.world.entity.projectile.arrow.ThrownTrident(ctx.getLevel(), player, trident);
        ctx.assertTrue(EnhancementOperation.level(thrown.getWeaponItem()) == 10, "the thrown entity snapshots the +10 weapon");
        ctx.assertTrue(Math.abs(EnhancementEffects.projectileDamage(thrown.getWeaponItem()) - 0.90) < EPS, "thrown +10 contribution is +0.90");
        ctx.assertTrue(EnhancementEffects.projectileDamage(new ItemStack(Items.TRIDENT)) == 0.0, "thrown +0 is vanilla");
        ItemStack pickup = roundTrip(ctx, thrown.getWeaponItem());
        ctx.assertTrue(EnhancementOperation.level(pickup) == 10, "a returned or picked-up trident keeps enhancement_level");
        float vanillaMelee = meleeDamage(ctx, new ItemStack(Items.TRIDENT), 0.5);
        float melee = meleeDamage(ctx, enhanced(Items.TRIDENT, 10), 2.5);
        ctx.assertTrue(Math.abs(melee - vanillaMelee - 0.90) < 1.0E-3, "trident melee keeps its Stage 4B-1 +0.90 at +10");
        ctx.succeed();
    }

    // ---------------------------------------------------------------- Stage 4B-3 (armour)

    private static float hurtPlayer(GameTestHelper ctx, ServerPlayer player, DamageSource source, float amount) {
        player.setHealth(player.getMaxHealth());
        player.setInvulnerableTime(0);
        player.damageCooldownTime = 0;
        float before = player.getHealth();
        player.hurtServer(ctx.getLevel(), source, amount);
        return before - player.getHealth();
    }

    /**
     * Matrix ids: LV-4A-06, LV-4B3-01, LV-4B3-02, LV-4B3-03, LV-4B3-04, LV-4B3-06, LV-4B3-07, LV-4B3-08, LV-4B3-10, LV-4B3-11, LV-4B3-12, LV-4B3-13, LV-4C-17.
     * (+10 piece: 1 %) (REWRITE: +20 piece 2 %, full set 8 %, ENHANCEMENT_2_REDESIGN §5.5)
     * real damage through hurtServer, before vanilla armour, bypassed by
     * armour-bypassing damage, none from Elytra or hand-held armour, and immediate on equip/unequip.
     */
    @GameTest(maxTicks = 200)
    public void enhancedArmourReducesIncomingDamageBeforeVanillaArmour(GameTestHelper ctx) {
        ServerPlayer player = survival(ctx);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200.0D);
        // Cactus damage is armour-affected and not difficulty-scaled (generic bypasses armour in vanilla tags).
        DamageSource mob = ctx.getLevel().damageSources().cactus();
        float none = hurtPlayer(ctx, player, mob, 100.0F);
        ctx.assertTrue(Math.abs(none - 100.0F) < 1.0E-3, "bare player takes the full 100: " + none);
        // Leather chestplate +0 vs +10: same vanilla armour, so the ratio isolates the enhancement factor.
        wear(player, EquipmentSlot.CHEST, new ItemStack(Items.LEATHER_CHESTPLATE));
        float leather0 = hurtPlayer(ctx, player, mob, 100.0F);
        wear(player, EquipmentSlot.CHEST, enhanced(Items.LEATHER_CHESTPLATE, 10));
        float leather10 = hurtPlayer(ctx, player, mob, 100.0F);
        ctx.assertTrue(Math.abs(leather10 / leather0 - 0.99) < 1.0E-4, "+10 piece removes 1 % before armour: " + leather10 + " / " + leather0);
        wear(player, EquipmentSlot.CHEST, enhanced(Items.LEATHER_CHESTPLATE, 30));
        float leather30 = hurtPlayer(ctx, player, mob, 100.0F);
        ctx.assertTrue(Math.abs(leather30 / leather0 - 0.98) < 1.0E-4, "a level above +20 counts as +20 (2 %), not 3 %: " + leather30);
        for (EquipmentSlot slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) {
            Item piece = switch (slot) { case HEAD -> Items.LEATHER_HELMET; case CHEST -> Items.LEATHER_CHESTPLATE; case LEGS -> Items.LEATHER_LEGGINGS; default -> Items.LEATHER_BOOTS; };
            wear(player, slot, new ItemStack(piece));
        }
        float set0 = hurtPlayer(ctx, player, mob, 100.0F);
        for (EquipmentSlot slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) {
            ItemStack worn = player.getItemBySlot(slot).copy();
            worn.set(ModDataComponents.ENHANCEMENT_LEVEL, 20);
            wear(player, slot, worn);
        }
        float set20 = hurtPlayer(ctx, player, mob, 100.0F);
        ctx.assertTrue(Math.abs(set20 / set0 - 0.92) < 1.0E-4, "four +20 pieces remove 8 %: " + set20 + " / " + set0);
        float bypass0 = hurtPlayer(ctx, player, ctx.getLevel().damageSources().starve(), 10.0F);
        ctx.assertTrue(Math.abs(bypass0 - 10.0F) < 1.0E-3, "armour-bypassing damage ignores enhancement reduction: " + bypass0);
        for (EquipmentSlot slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) wear(player, slot, ItemStack.EMPTY);
        ctx.assertTrue(Math.abs(hurtPlayer(ctx, player, mob, 100.0F) - 100.0F) < 1.0E-3, "removing the armour removes the reduction at once");
        wear(player, EquipmentSlot.CHEST, enhanced(Items.ELYTRA, 20));
        ctx.assertTrue(Math.abs(hurtPlayer(ctx, player, mob, 100.0F) - 100.0F) < 1.0E-3, "an enhanced Elytra gives no reduction");
        wear(player, EquipmentSlot.CHEST, ItemStack.EMPTY);
        hold(player, enhanced(Items.DIAMOND_CHESTPLATE, 20));
        player.setItemInHand(InteractionHand.OFF_HAND, enhanced(Items.DIAMOND_HELMET, 20));
        ((ReleaseEquipmentUpdateInvoker) player).moreminecrafts$detectEquipmentUpdates();
        ctx.assertTrue(Math.abs(hurtPlayer(ctx, player, mob, 100.0F) - 100.0F) < 1.0E-3, "armour held in either hand gives no reduction");
        ctx.succeed();
    }

    /** Matrix ids: LV-4B3-05. Protection and Resistance keep working through their own vanilla paths on top of the enhancement factor. */
    @GameTest(maxTicks = 200)
    public void protectionAndResistanceStackWithEnhancedArmour(GameTestHelper ctx) {
        ServerPlayer player = survival(ctx);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200.0D);
        DamageSource mob = ctx.getLevel().damageSources().cactus();
        wear(player, EquipmentSlot.CHEST, new ItemStack(Items.LEATHER_CHESTPLATE));
        float plain = hurtPlayer(ctx, player, mob, 100.0F);
        ItemStack protected0 = new ItemStack(Items.LEATHER_CHESTPLATE);
        enchant(ctx, protected0, Enchantments.PROTECTION, 4);
        wear(player, EquipmentSlot.CHEST, protected0);
        float protection0 = hurtPlayer(ctx, player, mob, 100.0F);
        ItemStack protected10 = protected0.copy();
        protected10.set(ModDataComponents.ENHANCEMENT_LEVEL, 10);
        wear(player, EquipmentSlot.CHEST, protected10);
        float protection10 = hurtPlayer(ctx, player, mob, 100.0F);
        ctx.assertTrue(protection0 < plain - 1.0F, "Protection IV still lowers damage: " + protection0 + " vs " + plain);
        ctx.assertTrue(Math.abs(protection10 / protection0 - 0.99) < 1.0E-4, "the +10 factor multiplies the Protection result: " + protection10 + " / " + protection0);
        player.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.RESISTANCE, 200, 0));
        float resisted10 = hurtPlayer(ctx, player, mob, 100.0F);
        wear(player, EquipmentSlot.CHEST, protected0);
        float resisted0 = hurtPlayer(ctx, player, mob, 100.0F);
        ctx.assertTrue(resisted0 < protection0 - 1.0F, "Resistance I still lowers damage: " + resisted0 + " vs " + protection0);
        ctx.assertTrue(Math.abs(resisted10 / resisted0 - 0.99) < 1.0E-4, "the +10 factor also holds under Resistance: " + resisted10 + " / " + resisted0);
        System.out.println("RELEASE_ARMOUR_STACK plain=" + plain + " prot0=" + protection0 + " prot10=" + protection10 + " res0=" + resisted0 + " res10=" + resisted10);
        ctx.succeed();
    }

    /** Matrix ids: LV-4B2-16. A fired arrow keeps its enhancement contribution through an entity save and reload. */
    @GameTest(maxTicks = 200)
    public void firedArrowKeepsItsBonusThroughEntitySaveAndLoad(GameTestHelper ctx) {
        ServerPlayer player = survival(ctx);
        ItemStack bow = enhanced(Items.BOW, 10);
        player.snapTo(ctx.absoluteVec(new Vec3(1.5, 1.0, 1.5)), 0.0F, -80.0F);
        player.getInventory().setItem(9, new ItemStack(Items.ARROW, 16));
        player.setItemInHand(InteractionHand.MAIN_HAND, bow);
        ((BowItem) Items.BOW).releaseUsing(bow, ctx.getLevel(), player, bow.getUseDuration(player) - 30);
        List<AbstractArrow> arrows = arrowsNear(ctx, player);
        ctx.assertTrue(arrows.size() == 1, "one arrow is fired: " + arrows.size());
        AbstractArrow fired = arrows.get(0);
        double before = ((AbstractArrowAccessor) fired).moreminecrafts$getBaseDamage();
        net.minecraft.world.level.storage.TagValueOutput out = net.minecraft.world.level.storage.TagValueOutput.createWithContext(
                net.minecraft.util.ProblemReporter.DISCARDING, ctx.getLevel().registryAccess());
        fired.saveWithoutId(out);
        AbstractArrow copy = (AbstractArrow) fired.getType().create(ctx.getLevel(), net.minecraft.world.entity.EntitySpawnReason.LOAD);
        copy.load(net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING,
                ctx.getLevel().registryAccess(), out.buildResult()));
        double after = ((AbstractArrowAccessor) copy).moreminecrafts$getBaseDamage();
        ctx.assertTrue(Math.abs(after - before) < 1.0E-9, "the bonus is neither lost nor added again on reload: " + before + " -> " + after);
        System.out.println("RELEASE_ARROW_RELOAD before=" + before + " after=" + after);
        ctx.succeed();
    }
}
