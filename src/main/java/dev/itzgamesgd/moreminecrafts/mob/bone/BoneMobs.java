package dev.itzgamesgd.moreminecrafts.mob.bone;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import dev.itzgamesgd.moreminecrafts.boss.DeepSeaPoseidon;
import dev.itzgamesgd.moreminecrafts.core.ModIds;
import dev.itzgamesgd.moreminecrafts.mob.sky.FloatingJellyfish;
import dev.itzgamesgd.moreminecrafts.mob.sky.SkyWyvern;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.Set;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.phys.AABB;

/**
 * Registration of the .bbmodel-animated mobs added on 2026-11-26 (Deep Sea Poseidon, Sky Wyvern, Floating Jellyfish),
 * the Phase 3/4 bosses added on 2026-12-09 (Rift-Weaver with its arms, Ferryman with its skulls, sea dragon)
 * and the operator-only {@code /mmmob} command used to film them. None has a natural spawn yet.
 */
public final class BoneMobs {
    private BoneMobs() {}

    public static final EntityType<DeepSeaPoseidon> DEEP_SEA_POSEIDON = register("deep_sea_poseidon",
            EntityType.Builder.<DeepSeaPoseidon>of(DeepSeaPoseidon::new, MobCategory.MONSTER)
                    .sized(0.9F, 2.6F).eyeHeight(2.3F).clientTrackingRange(12).notInPeaceful());
    public static final EntityType<SkyWyvern> SKY_WYVERN = register("sky_wyvern",
            EntityType.Builder.<SkyWyvern>of(SkyWyvern::new, MobCategory.MONSTER)
                    .sized(2.2F, 1.4F).eyeHeight(1.2F).clientTrackingRange(12).notInPeaceful());
    public static final EntityType<FloatingJellyfish> FLOATING_JELLYFISH = register("floating_jellyfish",
            EntityType.Builder.<FloatingJellyfish>of(FloatingJellyfish::new, MobCategory.CREATURE)
                    .sized(0.9F, 1.5F).eyeHeight(1.0F).clientTrackingRange(8));

    // Phase 3/4 bosses (owner approvals 2026-12-09). No natural spawn or summon item yet: rituals/arenas are deferred.
    public static final EntityType<dev.itzgamesgd.moreminecrafts.boss.CryingObsidianRiftWeaver> CRYING_OBSIDIAN_RIFT_WEAVER = register("crying_obsidian_rift_weaver",
            EntityType.Builder.<dev.itzgamesgd.moreminecrafts.boss.CryingObsidianRiftWeaver>of(dev.itzgamesgd.moreminecrafts.boss.CryingObsidianRiftWeaver::new, MobCategory.MONSTER)
                    .sized(2.4F, 8.6F).eyeHeight(7.1F).clientTrackingRange(16).notInPeaceful());
    public static final EntityType<dev.itzgamesgd.moreminecrafts.boss.RiftWeaverArm> RIFT_WEAVER_ARM = register("rift_weaver_arm",
            EntityType.Builder.<dev.itzgamesgd.moreminecrafts.boss.RiftWeaverArm>of(dev.itzgamesgd.moreminecrafts.boss.RiftWeaverArm::new, MobCategory.MISC)
                    .sized(1.4F, 4.6F).clientTrackingRange(16).updateInterval(1).noSave().noSummon().noLootTable());
    public static final EntityType<dev.itzgamesgd.moreminecrafts.boss.SoulLanternFerryman> SOUL_LANTERN_FERRYMAN = register("soul_lantern_ferryman",
            EntityType.Builder.<dev.itzgamesgd.moreminecrafts.boss.SoulLanternFerryman>of(dev.itzgamesgd.moreminecrafts.boss.SoulLanternFerryman::new, MobCategory.MONSTER)
                    .sized(1.4F, 2.3F).eyeHeight(1.9F).clientTrackingRange(12).notInPeaceful());
    public static final EntityType<dev.itzgamesgd.moreminecrafts.boss.FerrymanSkull> FERRYMAN_SKULL = register("ferryman_skull",
            EntityType.Builder.<dev.itzgamesgd.moreminecrafts.boss.FerrymanSkull>of(dev.itzgamesgd.moreminecrafts.boss.FerrymanSkull::new, MobCategory.MISC)
                    .sized(0.5F, 0.5F).clientTrackingRange(8).updateInterval(1).noSave().noSummon().noLootTable());
    public static final EntityType<dev.itzgamesgd.moreminecrafts.boss.PrismarineSeaDragon> HYDROTHERMAL_PRISMARINE_SEA_DRAGON = register("hydrothermal_prismarine_sea_dragon",
            EntityType.Builder.<dev.itzgamesgd.moreminecrafts.boss.PrismarineSeaDragon>of(dev.itzgamesgd.moreminecrafts.boss.PrismarineSeaDragon::new, MobCategory.MONSTER)
                    .sized(2.0F, 3.8F).eyeHeight(3.0F).clientTrackingRange(16).notInPeaceful());
    /** Never-saved visuals of the Rift-Weaver summoning ritual (eyes, rings, beams, far decor). */
    public static final EntityType<dev.itzgamesgd.moreminecrafts.boss.RiftArenaDisplay> RIFT_ARENA_DISPLAY = register("rift_arena_display",
            EntityType.Builder.<dev.itzgamesgd.moreminecrafts.boss.RiftArenaDisplay>of(dev.itzgamesgd.moreminecrafts.boss.RiftArenaDisplay::new, MobCategory.MISC)
                    .sized(0.0F, 0.0F).clientTrackingRange(16).updateInterval(1).noSave().noSummon().noLootTable());
    /** Never-saved invisible hitboxes along the sea dragon's body (owner 2026-12-15). */
    public static final EntityType<dev.itzgamesgd.moreminecrafts.boss.SeaDragonSegment> SEA_DRAGON_SEGMENT = register("sea_dragon_segment",
            EntityType.Builder.<dev.itzgamesgd.moreminecrafts.boss.SeaDragonSegment>of(dev.itzgamesgd.moreminecrafts.boss.SeaDragonSegment::new, MobCategory.MISC)
                    .sized(1.0F, 1.0F).clientTrackingRange(16).updateInterval(1).noSave().noSummon().noLootTable());
    public static final EntityType<dev.itzgamesgd.moreminecrafts.boss.SeaDragonOrb> SEA_DRAGON_ORB = register("sea_dragon_orb",
            EntityType.Builder.<dev.itzgamesgd.moreminecrafts.boss.SeaDragonOrb>of(dev.itzgamesgd.moreminecrafts.boss.SeaDragonOrb::new, MobCategory.MISC)
                    .sized(1.2F, 1.2F).clientTrackingRange(8).updateInterval(1).noSave().noSummon().noLootTable());

    public static final EntityType<dev.itzgamesgd.moreminecrafts.boss.PoseidonTrident> POSEIDON_TRIDENT = register("poseidon_trident",
            EntityType.Builder.<dev.itzgamesgd.moreminecrafts.boss.PoseidonTrident>of(dev.itzgamesgd.moreminecrafts.boss.PoseidonTrident::new, MobCategory.MISC)
                    .sized(0.5F, 0.5F).clientTrackingRange(8).updateInterval(1).noSave().noSummon().noLootTable());

    private static <T extends net.minecraft.world.entity.Entity> EntityType<T> register(String path, EntityType.Builder<T> builder) {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, ModIds.id(path));
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
    }

    public static void initialize() {
        FabricDefaultAttributeRegistry.register(DEEP_SEA_POSEIDON, DeepSeaPoseidon.createAttributes());
        FabricDefaultAttributeRegistry.register(SKY_WYVERN, SkyWyvern.createAttributes());
        FabricDefaultAttributeRegistry.register(FLOATING_JELLYFISH, FloatingJellyfish.createAttributes());
        FabricDefaultAttributeRegistry.register(CRYING_OBSIDIAN_RIFT_WEAVER, dev.itzgamesgd.moreminecrafts.boss.CryingObsidianRiftWeaver.createAttributes());
        FabricDefaultAttributeRegistry.register(RIFT_WEAVER_ARM, dev.itzgamesgd.moreminecrafts.boss.RiftWeaverArm.createAttributes());
        FabricDefaultAttributeRegistry.register(SOUL_LANTERN_FERRYMAN, dev.itzgamesgd.moreminecrafts.boss.SoulLanternFerryman.createAttributes());
        FabricDefaultAttributeRegistry.register(FERRYMAN_SKULL, dev.itzgamesgd.moreminecrafts.boss.FerrymanSkull.createAttributes());
        FabricDefaultAttributeRegistry.register(HYDROTHERMAL_PRISMARINE_SEA_DRAGON, dev.itzgamesgd.moreminecrafts.boss.PrismarineSeaDragon.createAttributes());
        FabricDefaultAttributeRegistry.register(SEA_DRAGON_ORB, dev.itzgamesgd.moreminecrafts.boss.SeaDragonOrb.createAttributes());
        dev.itzgamesgd.moreminecrafts.boss.RiftWeaverRitual.initialize();
        CommandRegistrationCallback.EVENT.register((dispatcher, context, environment) -> dispatcher.register(
                Commands.literal("mmmob")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.literal("scripted")
                                .then(Commands.argument("value", BoolArgumentType.bool()).executes(BoneMobs::scripted)))
                        .then(Commands.literal("swimto")
                                .then(Commands.argument("x", com.mojang.brigadier.arguments.DoubleArgumentType.doubleArg())
                                        .then(Commands.argument("y", com.mojang.brigadier.arguments.DoubleArgumentType.doubleArg())
                                                .then(Commands.argument("z", com.mojang.brigadier.arguments.DoubleArgumentType.doubleArg())
                                                        .executes(BoneMobs::swimTo)))))
                        .then(Commands.literal("skill")
                                .then(Commands.argument("name", StringArgumentType.word())
                                        .suggests((c, b) -> {
                                            Set<String> names = new LinkedHashSet<>();
                                            names.addAll(DeepSeaPoseidon.SKILLS);
                                            names.addAll(SkyWyvern.SKILLS);
                                            names.addAll(FloatingJellyfish.SKILLS);
                                            names.addAll(dev.itzgamesgd.moreminecrafts.boss.CryingObsidianRiftWeaver.SKILLS);
                                            names.addAll(dev.itzgamesgd.moreminecrafts.boss.SoulLanternFerryman.SKILLS);
                                            names.addAll(dev.itzgamesgd.moreminecrafts.boss.PrismarineSeaDragon.SKILLS);
                                            names.forEach(b::suggest);
                                            return b.buildFuture();
                                        })
                                        .executes(BoneMobs::skill)))));
    }

    private static BoneSkillMonster nearest(CommandSourceStack source) {
        return source.getLevel().getEntitiesOfClass(BoneSkillMonster.class, AABB.ofSize(source.getPosition(), 128, 128, 128)).stream()
                .min(Comparator.comparingDouble(m -> m.distanceToSqr(source.getPosition()))).orElse(null);
    }

    private static int scripted(CommandContext<CommandSourceStack> c) {
        BoneSkillMonster mob = nearest(c.getSource());
        if (mob == null) {
            c.getSource().sendFailure(Component.literal("No animated mob within 64 blocks"));
            return 0;
        }
        boolean value = BoolArgumentType.getBool(c, "value");
        mob.setScripted(value);
        c.getSource().sendSuccess(() -> Component.literal(mob.getName().getString() + " scripted=" + value), true);
        return 1;
    }

    /** Sends the nearest sea dragon to a point (capture/debug of forward, sideways and diagonal swimming). */
    private static int swimTo(CommandContext<CommandSourceStack> c) {
        dev.itzgamesgd.moreminecrafts.boss.PrismarineSeaDragon dragon = c.getSource().getLevel()
                .getEntitiesOfClass(dev.itzgamesgd.moreminecrafts.boss.PrismarineSeaDragon.class, AABB.ofSize(c.getSource().getPosition(), 128, 128, 128))
                .stream().min(Comparator.comparingDouble(m -> m.distanceToSqr(c.getSource().getPosition()))).orElse(null);
        if (dragon == null) {
            c.getSource().sendFailure(Component.literal("No sea dragon within 64 blocks"));
            return 0;
        }
        net.minecraft.world.phys.Vec3 goal = new net.minecraft.world.phys.Vec3(
                com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(c, "x"),
                com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(c, "y"),
                com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(c, "z"));
        dragon.swimTo(goal);
        c.getSource().sendSuccess(() -> Component.literal("sea dragon swimto " + goal), true);
        return 1;
    }

    private static int skill(CommandContext<CommandSourceStack> c) {
        BoneSkillMonster mob = nearest(c.getSource());
        if (mob == null) {
            c.getSource().sendFailure(Component.literal("No animated mob within 64 blocks"));
            return 0;
        }
        String name = StringArgumentType.getString(c, "name");
        boolean ok = mob.forceSkill(name, c.getSource().getPosition());
        if (!ok) {
            c.getSource().sendFailure(Component.literal(mob.getName().getString() + " has no skill " + name + " (" + mob.skillNames() + ")"));
            return 0;
        }
        c.getSource().sendSuccess(() -> Component.literal(mob.getName().getString() + " " + name), true);
        return 1;
    }
}
