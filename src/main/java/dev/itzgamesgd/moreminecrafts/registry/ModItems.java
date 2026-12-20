package dev.itzgamesgd.moreminecrafts.registry;

import dev.itzgamesgd.moreminecrafts.MoreMinecrafts;
import dev.itzgamesgd.moreminecrafts.core.ModIds;
import dev.itzgamesgd.moreminecrafts.item.FoundationProbeItem;
import dev.itzgamesgd.moreminecrafts.accessory.AccessoryDefinition;
import dev.itzgamesgd.moreminecrafts.accessory.AccessoryItem;
import dev.itzgamesgd.moreminecrafts.fishing.*;
import java.util.EnumMap;
import java.util.Map;
import dev.itzgamesgd.moreminecrafts.special.flame.FlameSwordItem;
import dev.itzgamesgd.moreminecrafts.special.wind.WindSwordItem;
import dev.itzgamesgd.moreminecrafts.special.elemental.DarkEnergyStaffItem;
import dev.itzgamesgd.moreminecrafts.special.elemental.EarthMaceItem;
import dev.itzgamesgd.moreminecrafts.special.elemental.ElementalSwordItem;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.component.Weapon;
import dev.itzgamesgd.moreminecrafts.equipment.*;
import dev.itzgamesgd.moreminecrafts.bounty.ContractItem;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Unit;

public final class ModItems {
    public static final Item BOUNTY_CONTRACT = register("bounty_contract", key ->
            new ContractItem(false, new Item.Properties().stacksTo(1).setId(key)));
    public static final Item SPECIAL_CONTRACT = register("special_contract", key ->
            new ContractItem(true, new Item.Properties().stacksTo(1).setId(key)));
    public static final Item RAW_TITANIUM = material("raw_titanium");
    public static final Item TITANIUM_INGOT = material("titanium_ingot");
    public static final Item MYTHRIL = material("mythril");
    /** Raw drop of the etherium ore; smelted into {@link #ETHERIUM_SHARD}. Not a finished ingot. */
    public static final Item ETHERIUM = material("etherium");
    public static final Item ETHERIUM_SHARD = material("etherium_shard");
    public static final Item ETHERIUM_INGOT = material("etherium_ingot");
    public static final Item GALE_SHARD = material("gale_shard");
    /** Approved T2 sky material (wind sword, wind bow). Acquisition routes are not implemented yet (BLOCKED_DEPENDENCY). */
    public static final Item SKY_FEATHER = material("sky_feather");
    public static final Item ADAMANTIUM_INGOT = fireResistantMaterial("adamantium_ingot");
    public static final Item EYE_OF_TYPHOON = core("eye_of_typhoon");
    public static final Item HEART_OF_THUNDER = core("heart_of_thunder");
    public static final Item BURNING_HEART = core("burning_heart");
    public static final Item HEART_OF_CURRENTS = core("heart_of_currents");
    public static final Item ANCIENT_HEART = core("ancient_heart");
    public static final Item EARTHEN_RELIC_CORE = material("earthen_relic_core");
    public static final Item ABYSSAL_RELIC_CORE = material("abyssal_relic_core");
    public static final Item GLACIAL_RELIC_CORE = material("glacial_relic_core");
    public static final Item TIDAL_RELIC_CORE = material("tidal_relic_core");
    public static final Item BLAZING_RELIC_CORE = fireResistantMaterial("blazing_relic_core");
    /** T2 accessory ingredients (2026-11-13 T2 record). Registry ids are implementation choices pending owner confirmation; textures are placeholders. */
    public static final Item SKELETON_KING_CHAIN = material("skeleton_king_chain");
    public static final Item GLADIATOR_BLOOD_CREST = material("gladiator_blood_crest");
    public static final Item ANCIENT_CLOCK_SPRING = material("ancient_clock_spring");
    public static final Item ANCIENT_WORLD_TREE_SAP = material("ancient_world_tree_sap");
    public static final Item LAVA_HEARTSTONE = material("lava_heartstone");
    /** High-tier elite materials (owner 2026-12-18): four of one craft that elite's accessory. */
    public static final Item BASALT_CARAPACE_SHARD = fireResistantMaterial("basalt_carapace_shard");
    public static final Item SIEGE_PISTON_CORE = fireResistantMaterial("siege_piston_core");
    public static final Item RIFT_HORN_FRAGMENT = fireResistantMaterial("rift_horn_fragment");
    public static final Item PERMAFROST_CRYSTAL = material("permafrost_crystal");
    public static final Item ABYSSAL_PEARL_CORE = material("abyssal_pearl_core");
    public static final Item MERMAID_SCALE = material("mermaid_scale");
    public static final Item VOID_STAR_SHARD = material("void_star_shard");
    public static final Item VOID_GRAVITY_CORE = material("void_gravity_core");
    // Temporary Rift-Weaver reward items (owner 2026-12-09: provisional reward plan, temporary registration).
    // No recipe, drop or use yet; placeholder vanilla textures.
    public static final Item RIFT_CORE = material("rift_core");
    // Owner 2026-12-14: Rift-Weaver summon catalyst (four are placed on the return portal's sides). Placeholder vanilla
    // texture; the ritual is RiftWeaverRitual. Recipe uses end rods in place of void_star_shard for now.
    public static final Item RIFT_EYE = register("rift_eye", key ->
            new dev.itzgamesgd.moreminecrafts.boss.RiftEyeItem(new Item.Properties().setId(key)));
    public static final Item VOID_RIFT_GAUNTLET = register("void_rift_gauntlet", key -> new Item(new Item.Properties().setId(key).stacksTo(1)));
    public static final Item SHIMMERING_SOUL_GLASS = material("shimmering_soul_glass");
    public static final Item FORGEMASTER_SUMMON_EMBER = register("forgemaster_summon_ember", key ->
            new dev.itzgamesgd.moreminecrafts.boss.BossSummonItem(
                    dev.itzgamesgd.moreminecrafts.boss.PiglinForgemasterEntities.PIGLIN_FORGEMASTER,
                    new Item.Properties().setId(key)));
    // Owner 2026-12-14: the conch is temporarily taken over by the sea dragon (Deep Sea Poseidon stays registered but
    // locked). The deep-ocean thermal altar's form and world placement are still being designed, so until then the
    // conch keeps its existing use rules (8 blocks ahead, refused while one is alive), but only in the ocean (owner
    // 2026-12-14: the sea dragon is summoned only in the sea, before and after the altar exists).
    public static final Item POSEIDON_SUMMON_CONCH = register("poseidon_summon_conch", key ->
            new dev.itzgamesgd.moreminecrafts.boss.BossSummonItem(
                    dev.itzgamesgd.moreminecrafts.mob.bone.BoneMobs.HYDROTHERMAL_PRISMARINE_SEA_DRAGON,
                    dev.itzgamesgd.moreminecrafts.boss.BossSummonItem.OCEAN_ONLY,
                    "The sea dragon can only be summoned in the ocean.",
                    new Item.Properties().setId(key)));
    private static final ResourceKey<Item> FOUNDATION_PROBE_KEY =
            ResourceKey.create(Registries.ITEM, ModIds.id("foundation_probe"));
    public static final ResourceKey<Item> ENHANCEMENT_STONE_KEY =
            ResourceKey.create(Registries.ITEM, ModIds.id("enhancement_stone"));
    public static final ResourceKey<Item> FLAME_SWORD_KEY =
            ResourceKey.create(Registries.ITEM, ModIds.id("flame_sword"));
    public static final ResourceKey<Item> WIND_SWORD_KEY =
            ResourceKey.create(Registries.ITEM, ModIds.id("wind_sword"));
    public static final ResourceKey<Item> FLOWING_WATER_SWORD_KEY = key("flowing_water_sword");
    public static final ResourceKey<Item> WIND_ARCHERS_BOW_KEY = key("wind_archers_bow");
    public static final ResourceKey<Item> EARTH_MACE_KEY = key("earth_mace");
    public static final ResourceKey<Item> LIGHTNING_SWORD_KEY = key("lightning_sword");
    public static final ResourceKey<Item> DARK_ENERGY_STAFF_KEY = key("dark_energy_staff");

    public static final Item FOUNDATION_PROBE = Registry.register(
            BuiltInRegistries.ITEM,
            FOUNDATION_PROBE_KEY,
            new FoundationProbeItem(new Item.Properties().setId(FOUNDATION_PROBE_KEY))
    );
    public static final Item ENHANCEMENT_STONE = Registry.register(
            BuiltInRegistries.ITEM,
            ENHANCEMENT_STONE_KEY,
            new Item(new Item.Properties().setId(ENHANCEMENT_STONE_KEY))
    );
    public static final Item RELIC_CATALYST = register("relic_catalyst",
            key -> new Item(new Item.Properties().stacksTo(1).setId(key)));
    public static final Item FLAME_SWORD = Registry.register(
            BuiltInRegistries.ITEM,
            FLAME_SWORD_KEY,
            new FlameSwordItem(new Item.Properties()
                    .sword(ToolMaterial.NETHERITE, 4.0F, -2.6F)
                    .fireResistant()
                    .component(DataComponents.UNBREAKABLE, Unit.INSTANCE)
                    .setId(FLAME_SWORD_KEY))
    );
    public static final Item WIND_SWORD = Registry.register(
            BuiltInRegistries.ITEM,
            WIND_SWORD_KEY,
            new WindSwordItem(new Item.Properties()
                    .sword(ToolMaterial.DIAMOND, 4.0F, -2.2F)
                    .component(DataComponents.UNBREAKABLE, Unit.INSTANCE)
                    .setId(WIND_SWORD_KEY))
    );
    public static final Item FLOWING_WATER_SWORD = Registry.register(BuiltInRegistries.ITEM, FLOWING_WATER_SWORD_KEY,
            new ElementalSwordItem(ElementalSwordItem.Element.WATER, new Item.Properties().sword(ToolMaterial.DIAMOND, 4.0F, -2.0F).component(DataComponents.UNBREAKABLE, Unit.INSTANCE).setId(FLOWING_WATER_SWORD_KEY)));
    public static final Item WIND_ARCHERS_BOW = Registry.register(BuiltInRegistries.ITEM, WIND_ARCHERS_BOW_KEY,
            new BowItem(new Item.Properties().stacksTo(1).enchantable(1).component(DataComponents.UNBREAKABLE, Unit.INSTANCE).setId(WIND_ARCHERS_BOW_KEY)));
    public static final Item EARTH_MACE = Registry.register(BuiltInRegistries.ITEM, EARTH_MACE_KEY,
            new EarthMaceItem(new Item.Properties().stacksTo(1).attributes(MaceItem.createAttributes())
                    .component(DataComponents.WEAPON, new Weapon(1))
                    .component(DataComponents.UNBREAKABLE, Unit.INSTANCE).setId(EARTH_MACE_KEY)));
    public static final Item LIGHTNING_SWORD = Registry.register(BuiltInRegistries.ITEM, LIGHTNING_SWORD_KEY,
            new ElementalSwordItem(ElementalSwordItem.Element.LIGHTNING, new Item.Properties().sword(ToolMaterial.DIAMOND, 4.0F, -2.2F).component(DataComponents.UNBREAKABLE, Unit.INSTANCE).setId(LIGHTNING_SWORD_KEY)));
    public static final Item DARK_ENERGY_STAFF = Registry.register(BuiltInRegistries.ITEM, DARK_ENERGY_STAFF_KEY,
            new DarkEnergyStaffItem(new Item.Properties().durability(420).setId(DARK_ENERGY_STAFF_KEY)));

    // T3 Special weapons (design docs/design/T3_WEAPONS_DESIGN_2026-12-13.md). Obtainable only from /mmt3 and the
    // creative tab until their recipes and boss materials are decided. Attack numbers are PROVISIONAL (see each Tuning).
    public static final Item FLAME_AXE = register(dev.itzgamesgd.moreminecrafts.special.t3.FlameAxeItem.ID, key ->
            new dev.itzgamesgd.moreminecrafts.special.t3.FlameAxeItem(new Item.Properties().stacksTo(1)
                    .tool(ToolMaterial.NETHERITE, net.minecraft.tags.BlockTags.MINEABLE_WITH_AXE,
                            dev.itzgamesgd.moreminecrafts.special.t3.FlameAxeItem.Tuning.ATTACK_DAMAGE_BASELINE,
                            dev.itzgamesgd.moreminecrafts.special.t3.FlameAxeItem.Tuning.ATTACK_SPEED_BASELINE, 5.0F)
                    .fireResistant().component(DataComponents.UNBREAKABLE, Unit.INSTANCE).setId(key)));
    public static final Item THUNDER_GODS_AXE = register(dev.itzgamesgd.moreminecrafts.special.t3.ThunderGodsAxeItem.ID, key ->
            new dev.itzgamesgd.moreminecrafts.special.t3.ThunderGodsAxeItem(new Item.Properties().stacksTo(1)
                    .tool(ToolMaterial.NETHERITE, net.minecraft.tags.BlockTags.MINEABLE_WITH_AXE,
                            dev.itzgamesgd.moreminecrafts.special.t3.ThunderGodsAxeItem.Tuning.ATTACK_DAMAGE_BASELINE,
                            dev.itzgamesgd.moreminecrafts.special.t3.ThunderGodsAxeItem.Tuning.ATTACK_SPEED_BASELINE, 5.0F)
                    .fireResistant().component(DataComponents.UNBREAKABLE, Unit.INSTANCE).setId(key)));
    public static final Item HOLY_SWORD_SOLARIS = register(dev.itzgamesgd.moreminecrafts.special.t3.SolarisItem.ID, key ->
            new dev.itzgamesgd.moreminecrafts.special.t3.SolarisItem(new Item.Properties().stacksTo(1)
                    .sword(ToolMaterial.NETHERITE,
                            dev.itzgamesgd.moreminecrafts.special.t3.SolarisItem.Tuning.ATTACK_DAMAGE_BASELINE,
                            dev.itzgamesgd.moreminecrafts.special.t3.SolarisItem.Tuning.ATTACK_SPEED_BASELINE)
                    .fireResistant().component(DataComponents.UNBREAKABLE, Unit.INSTANCE).setId(key)));
    public static final Item THANATOS_MACE = register(dev.itzgamesgd.moreminecrafts.special.t3.ThanatosMaceItem.ID, key ->
            new dev.itzgamesgd.moreminecrafts.special.t3.ThanatosMaceItem(new Item.Properties().stacksTo(1)
                    .attributes(MaceItem.createAttributes()).enchantable(15).component(DataComponents.TOOL, MaceItem.createToolProperties())
                    .component(DataComponents.WEAPON, new Weapon(1))
                    .fireResistant().component(DataComponents.UNBREAKABLE, Unit.INSTANCE).setId(key)));
    public static final Item MOONLIT_AFTERGLOW = register(dev.itzgamesgd.moreminecrafts.special.t3.MoonlitAfterglowItem.ID, key ->
            new dev.itzgamesgd.moreminecrafts.special.t3.MoonlitAfterglowItem(new Item.Properties().stacksTo(1)
                    .sword(ToolMaterial.NETHERITE,
                            dev.itzgamesgd.moreminecrafts.special.t3.MoonlitAfterglowItem.Tuning.ATTACK_DAMAGE_BASELINE,
                            dev.itzgamesgd.moreminecrafts.special.t3.MoonlitAfterglowItem.Tuning.ATTACK_SPEED_BASELINE)
                    .fireResistant().component(DataComponents.UNBREAKABLE, Unit.INSTANCE).setId(key)));
    public static final Item POSEIDON_SPEAR = register(dev.itzgamesgd.moreminecrafts.special.t3.PoseidonSpearItem.ID, key ->
            new dev.itzgamesgd.moreminecrafts.special.t3.PoseidonSpearItem(new Item.Properties().stacksTo(1)
                    .attributes(dev.itzgamesgd.moreminecrafts.special.t3.PoseidonSpearItem.createAttributes())
                    .enchantable(15).component(DataComponents.WEAPON, new Weapon(1))
                    .fireResistant().component(DataComponents.UNBREAKABLE, Unit.INSTANCE).setId(key)));
    public static final Item FROZEN_SWORD = register(dev.itzgamesgd.moreminecrafts.special.t3.FrozenSwordItem.ID, key ->
            new dev.itzgamesgd.moreminecrafts.special.t3.FrozenSwordItem(new Item.Properties().stacksTo(1)
                    .sword(ToolMaterial.NETHERITE,
                            dev.itzgamesgd.moreminecrafts.special.t3.FrozenSwordItem.Tuning.ATTACK_DAMAGE_BASELINE,
                            dev.itzgamesgd.moreminecrafts.special.t3.FrozenSwordItem.Tuning.ATTACK_SPEED_BASELINE)
                    .fireResistant().component(DataComponents.UNBREAKABLE, Unit.INSTANCE).setId(key)));

    public static final Item MOB_CAPTURE_TOOL = register("mob_capture_tool", key -> new Item(new Item.Properties().durability(30).setId(key)));
    public static final Item CAPTURED_MOB_EGG = register("captured_mob_egg", key -> new CapturedMobEggItem(new Item.Properties().stacksTo(1).setId(key)));
    public static final Item PARACHUTE = register("parachute", key -> new ParachuteItem(new Item.Properties().stacksTo(16).setId(key)));
    public static final Item MINER_LANTERN = simpleUtility("miner_lantern");
    public static final Item POTION_INJECTOR = register("potion_injector", key -> new PotionInjectorItem(
            new Item.Properties().stacksTo(1).component(DataComponents.CONTAINER,
                    net.minecraft.world.item.component.ItemContainerContents.EMPTY).setId(key)));
    public static final Item PORTABLE_FURNACE = register("portable_furnace", key ->
            new PortableFurnaceItem(new Item.Properties().stacksTo(1).setId(key)));
    public static final Item MINING_DRILL = register("mining_drill", key -> new MiningDrillItem(
            new Item.Properties().pickaxe(ToolMaterial.NETHERITE, 1.0F, -2.8F)
                    .component(DataComponents.UNBREAKABLE, Unit.INSTANCE)
                    .component(DataComponents.CONTAINER, net.minecraft.world.item.component.ItemContainerContents.EMPTY)
                    .component(ModDataComponents.DRILL_FUEL_POINTS, 0).setId(key)));
    public static final Item SMALL_BACKPACK = backpack("small_backpack", 9);
    public static final Item BACKPACK = backpack("backpack", 27);
    public static final Item LARGE_BACKPACK = backpack("large_backpack", 54);
    public static final Map<WeaponBalance.Tier, Item> DAGGERS = new EnumMap<>(WeaponBalance.Tier.class);
    public static final Map<WeaponBalance.Tier, Item> GREATSWORDS = new EnumMap<>(WeaponBalance.Tier.class);
    public static final Item GAUNTLET;


    public static final Map<FishSpecies, Item> FISH = new EnumMap<>(FishSpecies.class);
    public static final Item[][] FISHING_EQUIPMENT = new Item[FishingEquipmentFamily.values().length][FishingEquipmentTier.MAX];
    public static final Map<AccessoryDefinition, AccessoryItem> ACCESSORIES = new EnumMap<>(AccessoryDefinition.class);
    static {
        for (AccessoryDefinition definition : AccessoryDefinition.ALL) {
            ResourceKey<Item> accessoryKey = key(definition.registryId());
            ACCESSORIES.put(definition, Registry.register(BuiltInRegistries.ITEM, accessoryKey,
                    new AccessoryItem(definition, new Item.Properties().stacksTo(1).setId(accessoryKey))));
        }
        for (WeaponBalance.Values value : WeaponBalance.VALUES) {
            String tier = value.tier().name().toLowerCase();
            DAGGERS.put(value.tier(), register(tier + "_dagger", key -> new BasicWeaponItem(BasicWeaponItem.Kind.DAGGER,
                    WeaponProperties.tierProperties(WeaponProperties.create(key, value.daggerDamage(), WeaponBalance.DAGGER_ATTACK_SPEED,
                            LowerEquipmentRules.DAGGER_REACH), value.tier()))));
            GREATSWORDS.put(value.tier(), register(tier + "_greatsword", key -> new GreatswordItem(
                    WeaponProperties.tierProperties(WeaponProperties.create(key, value.greatswordDamage(), WeaponBalance.GREATSWORD_ATTACK_SPEED,
                            LowerEquipmentRules.GREATSWORD_REACH), value.tier()))));
        }
        GAUNTLET = register("gauntlet", key -> new GauntletItem(WeaponProperties.create(key,
                LowerEquipmentRules.GAUNTLET_DIRECT_DAMAGE, WeaponBalance.GAUNTLET_ATTACK_SPEED,
                LowerEquipmentRules.GAUNTLET_REACH)));
        for (FishSpecies species : FishSpecies.values()) FISH.put(species, fish(species));
        for (FishingEquipmentFamily family : FishingEquipmentFamily.values())
            for (int tier=1; tier<=FishingEquipmentTier.MAX; tier++) FISHING_EQUIPMENT[family.ordinal()][tier-1]=equipment(family,tier);

        // Keep old save identifiers decodable without restoring them to active catch or module logic.
        String[] legacyFishIds = {
                "bluegill", "perch", "trout", "catfish", "salmon",
                "pike", "sturgeon", "golden_koi", "abyssal_angler", "ancient_coelacanth"
        };
        for (String id : legacyFishIds) {
            register(id, key -> new Item(new Item.Properties().stacksTo(1).setId(key)));
        }
        for (FishingEquipmentFamily family : FishingEquipmentFamily.values()) {
            for (int tier = FishingEquipmentTier.MAX + 1; tier <= 5; tier++) {
                String id = family.name().toLowerCase() + "_" + tier;
                int maxDamage = 96 + tier * 48;
                register(id, key -> new Item(new Item.Properties()
                        .stacksTo(1).durability(maxDamage).setId(key)));
            }
        }
    }
    public static Item fishItem(FishSpecies species) { return FISH.get(species); }
    public static Item equipmentItem(FishingEquipmentFamily family,int tier){return FISHING_EQUIPMENT[family.ordinal()][FishingEquipmentTier.requireValid(tier)-1];}
    private static Item fish(FishSpecies species){
        ResourceKey<Item> key=ResourceKey.create(Registries.ITEM,ModIds.id(species.id()));
        return Registry.register(BuiltInRegistries.ITEM,key,new FishItem(species,new Item.Properties().stacksTo(1).setId(key)));
    }
    private static Item equipment(FishingEquipmentFamily family,int tier){
        String path=family.name().toLowerCase()+"_"+tier;
        ResourceKey<Item> key=ResourceKey.create(Registries.ITEM,ModIds.id(path));
        int durability = (family == FishingEquipmentFamily.REEL ? 240 : 96) + tier * 48;
        return Registry.register(BuiltInRegistries.ITEM,key,new FishingEquipmentItem(family,tier,new Item.Properties().durability(durability).setId(key)));
    }

    private ModItems() {
    }

    private static ResourceKey<Item> key(String path) { return ResourceKey.create(Registries.ITEM, ModIds.id(path)); }

    private static Item material(String path) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, ModIds.id(path));
        return Registry.register(BuiltInRegistries.ITEM, key, new Item(new Item.Properties().setId(key)));
    }

    private static Item fireResistantMaterial(String path) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, ModIds.id(path));
        return Registry.register(BuiltInRegistries.ITEM, key,
                new Item(new Item.Properties().fireResistant().setId(key)));
    }

    private static Item simpleUtility(String path) {
        return register(path, key -> new Item(new Item.Properties().stacksTo(1).setId(key)));
    }
    private static Item core(String path) {
        return register(path, key -> new Item(new Item.Properties().stacksTo(1).fireResistant().setId(key)));
    }
    private static Item backpack(String path, int capacity) {
        return register(path, key -> new BackpackItem(capacity, new Item.Properties().stacksTo(1).setId(key)));
    }
    private static Item register(String path, java.util.function.Function<ResourceKey<Item>, Item> factory) {
        ResourceKey<Item> key = key(path);
        return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(key));
    }

    public static void initialize() {
        for (AccessoryDefinition definition : AccessoryDefinition.ALL) {
            Item item = ACCESSORIES.get(definition);
            if (!(item instanceof AccessoryItem accessory)
                    || accessory.definition() != definition
                    || !ModIds.id(definition.registryId()).equals(BuiltInRegistries.ITEM.getKey(item))) {
                throw new IllegalStateException("Accessory registration mismatch for " + definition.registryId());
            }
        }

        var registeredId = BuiltInRegistries.ITEM.getKey(FOUNDATION_PROBE);

        if (!ModIds.id("foundation_probe").equals(registeredId)) {
            throw new IllegalStateException("MoreMinecrafts foundation registry probe was not registered correctly.");
        }

        MoreMinecrafts.LOGGER.info("Registry probe OK: {}", registeredId);

        var enhancementStoneId = BuiltInRegistries.ITEM.getKey(ENHANCEMENT_STONE);

        if (!ModIds.id("enhancement_stone").equals(enhancementStoneId)) {
            throw new IllegalStateException("MoreMinecrafts enhancement stone was not registered correctly.");
        }

        MoreMinecrafts.LOGGER.info("Item registration OK: {}", enhancementStoneId);

        if (!ModIds.id("relic_catalyst").equals(BuiltInRegistries.ITEM.getKey(RELIC_CATALYST))) {
            throw new IllegalStateException("MoreMinecrafts relic catalyst was not registered correctly.");
        }

        var flameSwordId = BuiltInRegistries.ITEM.getKey(FLAME_SWORD);
        if (!ModIds.id("flame_sword").equals(flameSwordId)) {
            throw new IllegalStateException("MoreMinecrafts Flame Sword was not registered correctly.");
        }
        MoreMinecrafts.LOGGER.info("Item registration OK: {}", flameSwordId);

        var windSwordId = BuiltInRegistries.ITEM.getKey(WIND_SWORD);
        if (!ModIds.id("wind_sword").equals(windSwordId)) {
            throw new IllegalStateException("MoreMinecrafts Wind Sword was not registered correctly.");
        }
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT).register(tabOutput -> {
            var entries = ReleaseVisibility.filtered(tabOutput);
            entries.accept(FLAME_SWORD);
            entries.accept(FLOWING_WATER_SWORD);
            entries.accept(WIND_SWORD);
            entries.accept(WIND_ARCHERS_BOW);
            entries.accept(EARTH_MACE);
            entries.accept(LIGHTNING_SWORD);
            entries.accept(DARK_ENERGY_STAFF);
            entries.accept(FLAME_AXE);
            entries.accept(THUNDER_GODS_AXE);
            entries.accept(HOLY_SWORD_SOLARIS);
            entries.accept(THANATOS_MACE);
            entries.accept(MOONLIT_AFTERGLOW);
            entries.accept(POSEIDON_SPEAR);
            entries.accept(FROZEN_SWORD);
            DAGGERS.values().forEach(entries::accept);
            GREATSWORDS.values().forEach(entries::accept);
            entries.accept(GAUNTLET);
        });
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS).register(tabOutput -> {
            var entries = ReleaseVisibility.filtered(tabOutput);
            FISH.values().forEach(entries::accept);
            for (Item[] family : FISHING_EQUIPMENT) for (Item item : family) entries.accept(item);
            entries.accept(RAW_TITANIUM);
            entries.accept(TITANIUM_INGOT);
            entries.accept(MYTHRIL);
            entries.accept(ETHERIUM);
            entries.accept(ETHERIUM_SHARD);
            entries.accept(ETHERIUM_INGOT);
            entries.accept(GALE_SHARD);
            entries.accept(SKY_FEATHER);
            entries.accept(ADAMANTIUM_INGOT);
            entries.accept(MINER_LANTERN);
            entries.accept(PARACHUTE);
            entries.accept(MOB_CAPTURE_TOOL);
            entries.accept(ModBlocks.AUTO_FARM.asItem());
            entries.accept(CAPTURED_MOB_EGG);
            entries.accept(POTION_INJECTOR);
            entries.accept(PORTABLE_FURNACE);
            entries.accept(MINING_DRILL);
            entries.accept(SMALL_BACKPACK);
            entries.accept(BACKPACK);
            entries.accept(LARGE_BACKPACK);
            entries.accept(EYE_OF_TYPHOON);
            entries.accept(HEART_OF_THUNDER);
            entries.accept(BURNING_HEART);
            entries.accept(HEART_OF_CURRENTS);
            entries.accept(ANCIENT_HEART);
            entries.accept(EARTHEN_RELIC_CORE);
            entries.accept(ABYSSAL_RELIC_CORE);
            entries.accept(GLACIAL_RELIC_CORE);
            entries.accept(TIDAL_RELIC_CORE);
            entries.accept(BLAZING_RELIC_CORE);
            entries.accept(SKELETON_KING_CHAIN);
            entries.accept(GLADIATOR_BLOOD_CREST);
            entries.accept(ANCIENT_CLOCK_SPRING);
            entries.accept(ANCIENT_WORLD_TREE_SAP);
            entries.accept(LAVA_HEARTSTONE);
            entries.accept(BASALT_CARAPACE_SHARD);
            entries.accept(SIEGE_PISTON_CORE);
            entries.accept(RIFT_HORN_FRAGMENT);
            entries.accept(PERMAFROST_CRYSTAL);
            entries.accept(ABYSSAL_PEARL_CORE);
            entries.accept(MERMAID_SCALE);
            entries.accept(VOID_STAR_SHARD);
            entries.accept(VOID_GRAVITY_CORE);
            entries.accept(SHIMMERING_SOUL_GLASS);
            entries.accept(FORGEMASTER_SUMMON_EMBER);
            entries.accept(POSEIDON_SUMMON_CONCH);
        });
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.NATURAL_BLOCKS).register(tabOutput -> {
            var entries = ReleaseVisibility.filtered(tabOutput);
            entries.accept(ModBlocks.TITANIUM_ORE);
            entries.accept(ModBlocks.DEEPSLATE_TITANIUM_ORE);
            entries.accept(ModBlocks.MYTHRIL_ORE);
            entries.accept(ModBlocks.DEEPSLATE_MYTHRIL_ORE);
            entries.accept(ModBlocks.ETHERIUM_ORE);
            entries.accept(ModBlocks.DEEPSLATE_ETHERIUM_ORE);
            entries.accept(ModBlocks.ADAMANTIUM_DEBRIS);
            entries.accept(ModBlocks.TITANIUM_BLOCK);
            entries.accept(ModBlocks.MYTHRIL_BLOCK);
            entries.accept(ModBlocks.ETHERIUM_BLOCK);
            entries.accept(ModBlocks.ADAMANTIUM_BLOCK);
            entries.accept(ModBlocks.EXPLORATION_SLEEPING_BAG);
            entries.accept(ModBlocks.FISH_TRAP);
        });
        MoreMinecrafts.LOGGER.info("Item registration OK: {}", windSwordId);
    }
}
