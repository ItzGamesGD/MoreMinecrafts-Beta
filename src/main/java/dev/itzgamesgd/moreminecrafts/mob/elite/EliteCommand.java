package dev.itzgamesgd.moreminecrafts.mob.elite;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;

/**
 * Test hooks for the elite roster (op only):
 * /mmelite act &lt;targets&gt; &lt;id&gt;          runs an action now, ignoring cooldown (1-2 basic, 3-5 skills)
 * /mmelite pose &lt;targets&gt; &lt;id&gt; &lt;pct&gt;   freezes the action's animation pose at pct percent
 * /mmelite pose &lt;targets&gt; 0 0             releases a frozen pose
 * /mmelite target &lt;mobs&gt; &lt;victim&gt;       makes the mobs fight a non-player entity (AI test without a client)
 */
public final class EliteCommand {
    private EliteCommand() {}

    /**
     * Spawn diagnostics at the command position: the biome's MONSTER spawner list with weights, and for every roster
     * type whether its registered placement position and spawn rules pass here. Test aid only.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static int spawnDiag(net.minecraft.commands.CommandSourceStack src) {
        net.minecraft.server.level.ServerLevel level = src.getLevel();
        net.minecraft.core.BlockPos pos = net.minecraft.core.BlockPos.containing(src.getPosition());
        var biome = level.getBiome(pos);
        send(src, "pos=" + pos.toShortString() + " biome=" + biome.unwrapKey().map(k -> k.identifier().toString()).orElse("?")
                + " fluid=" + level.getFluidState(pos).getType() + " below=" + level.getFluidState(pos.below()).getType());
        var mobs = level.getChunkSource().getGenerator().getMobsAt(level, level.structureManager(),
                net.minecraft.world.entity.MobCategory.MONSTER, pos);
        StringBuilder list = new StringBuilder("MONSTER spawners: ");
        for (var w : mobs.unwrap())
            list.append(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(w.value().type()).getPath())
                    .append('=').append(w.weight()).append(' ');
        send(src, list.toString());
        for (net.minecraft.world.entity.EntityType<?> t : java.util.List.of(
                dev.itzgamesgd.moreminecrafts.mob.NewMobEntities.CORAL_CRESTED_HARPOONER,
                dev.itzgamesgd.moreminecrafts.mob.NewMobEntities.ABYSSAL_TRIDENT_GUARD,
                dev.itzgamesgd.moreminecrafts.mob.NewMobEntities.ABYSSAL_CRAB_JUGGERNAUT,
                dev.itzgamesgd.moreminecrafts.mob.NewMobEntities.EMBER_BLAZE_HOUND,
                dev.itzgamesgd.moreminecrafts.mob.NewMobEntities.BASALT_COLOSSUS_GOLEM)) {
            boolean position = net.minecraft.world.entity.SpawnPlacements.isSpawnPositionOk(t, level, pos);
            boolean rules = net.minecraft.world.entity.SpawnPlacements.checkSpawnRules((net.minecraft.world.entity.EntityType) t,
                    level, net.minecraft.world.entity.EntitySpawnReason.NATURAL, pos, level.getRandom());
            send(src, net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(t).getPath()
                    + ": positionOk=" + position + " rulesOk=" + rules);
        }
        return 1;
    }

    private static void send(net.minecraft.commands.CommandSourceStack src, String text) {
        src.sendSuccess(() -> Component.literal(text), false);
    }

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) -> dispatcher.register(
                Commands.literal("mmelite").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.literal("act").then(Commands.argument("targets", EntityArgument.entities())
                                .then(Commands.argument("id", IntegerArgumentType.integer(1, 5)).executes(ctx -> {
                                    int ok = 0;
                                    for (Entity e : EntityArgument.getEntities(ctx, "targets"))
                                        if (e instanceof EliteMob m && m.start(IntegerArgumentType.getInteger(ctx, "id"), true)) ok++;
                                    int n = ok;
                                    ctx.getSource().sendSuccess(() -> Component.literal("Started action on " + n + " mob(s)"), false);
                                    return ok;
                                }))))
                        .then(Commands.literal("target").then(Commands.argument("mobs", EntityArgument.entities())
                                .then(Commands.argument("victim", EntityArgument.entity()).executes(ctx -> {
                                    Entity v = EntityArgument.getEntity(ctx, "victim");
                                    int ok = 0;
                                    if (v instanceof net.minecraft.world.entity.LivingEntity victim)
                                        for (Entity e : EntityArgument.getEntities(ctx, "mobs"))
                                            if (e instanceof EliteMob m) { m.setTarget(victim); ok++; }
                                    return ok;
                                }))))
                        .then(Commands.literal("spawndiag").executes(ctx -> spawnDiag(ctx.getSource())))
                        .then(Commands.literal("pose").then(Commands.argument("targets", EntityArgument.entities())
                                .then(Commands.argument("id", IntegerArgumentType.integer(0, 5))
                                        .then(Commands.argument("pct", IntegerArgumentType.integer(0, 100)).executes(ctx -> {
                                            int ok = 0;
                                            for (Entity e : EntityArgument.getEntities(ctx, "targets"))
                                                if (e instanceof EliteMob m) {
                                                    m.pin(IntegerArgumentType.getInteger(ctx, "id"), IntegerArgumentType.getInteger(ctx, "pct"));
                                                    ok++;
                                                }
                                            return ok;
                                        })))))));
    }
}
