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
