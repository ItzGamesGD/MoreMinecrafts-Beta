package dev.itzgamesgd.moreminecrafts.special.t3;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.Locale;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * Operator test harness for the T3 weapons (same pattern as {@code /mmmob skill} and {@code /mmforge skill}):
 * <ul>
 *   <li>{@code /mmt3 give <weapon|all>} - give implemented T3 weapons.</li>
 *   <li>{@code /mmt3 skill <weapon> <passive|right|charge|f|special> [x y z]} - put the weapon in your main hand and run
 *       the skill through the same code its input reaches (cooldowns apply); the point picks the nearest target.</li>
 *   <li>{@code /mmt3 cooldown reset} - clear your T3 cooldowns.</li>
 *   <li>{@code /mmt3 state} - cooldowns and running skill parts of the held (or every) T3 weapon.</li>
 * </ul>
 */
final class T3DebugCommand {
    private T3DebugCommand() {}

    static void initialize() {
        CommandRegistrationCallback.EVENT.register((dispatcher, context, environment) -> dispatcher.register(
                Commands.literal("mmt3")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.literal("give")
                                .then(Commands.argument("weapon", StringArgumentType.word())
                                        .suggests((c, b) -> {
                                            b.suggest("all");
                                            T3Weapons.items().forEach(i -> b.suggest(((T3Weapon) i).weaponId()));
                                            return b.buildFuture();
                                        })
                                        .executes(T3DebugCommand::give)))
                        .then(Commands.literal("skill")
                                .then(Commands.argument("weapon", StringArgumentType.word())
                                        .suggests((c, b) -> {
                                            T3Weapons.items().forEach(i -> b.suggest(((T3Weapon) i).weaponId()));
                                            return b.buildFuture();
                                        })
                                        .then(Commands.argument("skill", StringArgumentType.word())
                                                .suggests((c, b) -> {
                                                    T3Weapons.byId(StringArgumentType.getString(c, "weapon")).ifPresent(w ->
                                                            w.skills().forEach(s -> b.suggest(s.id())));
                                                    return b.buildFuture();
                                                })
                                                .executes(c -> skill(c, null))
                                                .then(Commands.argument("at", Vec3Argument.vec3())
                                                        .executes(c -> skill(c, Vec3Argument.getVec3(c, "at")))))))
                        .then(Commands.literal("cooldown").then(Commands.literal("reset").executes(T3DebugCommand::resetCooldowns)))
                        .then(Commands.literal("frost").then(Commands.literal("restore").executes(T3DebugCommand::frostRestore)))
                        .then(Commands.literal("state").executes(T3DebugCommand::state))));
    }

    private static int give(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer player = c.getSource().getPlayerOrException();
        String id = StringArgumentType.getString(c, "weapon");
        int given = 0;
        for (Item item : T3Weapons.items()) {
            if (id.equals("all") || ((T3Weapon) item).weaponId().equals(id)) {
                ItemStack stack = new ItemStack(item);
                player.getInventory().placeItemBackInInventory(stack, net.minecraft.util.Prediction.SERVER_ONLY);
                given++;
            }
        }
        if (given == 0) {
            c.getSource().sendFailure(Component.literal("Unknown or not yet implemented T3 weapon: " + id));
            return 0;
        }
        int n = given;
        c.getSource().sendSuccess(() -> Component.literal("Gave " + n + " T3 weapon(s)"), true);
        return given;
    }

    private static int skill(CommandContext<CommandSourceStack> c, Vec3 at) throws CommandSyntaxException {
        ServerPlayer player = c.getSource().getPlayerOrException();
        String id = StringArgumentType.getString(c, "weapon");
        T3Weapon weapon = T3Weapons.byId(id).orElse(null);
        if (weapon == null) {
            c.getSource().sendFailure(Component.literal("Unknown or not yet implemented T3 weapon: " + id));
            return 0;
        }
        T3Skill skill;
        try {
            skill = T3Skill.valueOf(StringArgumentType.getString(c, "skill").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            c.getSource().sendFailure(Component.literal("Skills: passive, right, charge, f, special"));
            return 0;
        }
        if (!weapon.skills().contains(skill)) {
            c.getSource().sendFailure(Component.literal(id + " has no " + skill.id() + " skill; it has " + weapon.skills()));
            return 0;
        }
        ItemStack held = player.getMainHandItem();
        if (held.getItem() != weapon) {
            held = new ItemStack((Item) weapon);
            player.setItemInHand(InteractionHand.MAIN_HAND, held);
        }
        boolean ok = weapon.forceSkill(player, held, skill, at);
        c.getSource().sendSuccess(() -> Component.literal(id + " " + skill.id() + (ok ? " started" : " refused (cooldown or no target)")), true);
        return ok ? 1 : 0;
    }

    private static int resetCooldowns(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        int cleared = T3Ability.resetAll(c.getSource().getPlayerOrException());
        c.getSource().sendSuccess(() -> Component.literal("Cleared " + cleared + " T3 cooldown(s)"), true);
        return 1;
    }

    private static int frostRestore(CommandContext<CommandSourceStack> c) {
        int restored = FrostDomainManager.forceRestoreLevel(c.getSource().getLevel());
        c.getSource().sendSuccess(() -> Component.literal("Restored " + restored + " Frozen Sword glacier domain block(s)"), true);
        return restored;
    }

    private static int state(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer player = c.getSource().getPlayerOrException();
        for (Item item : T3Weapons.items()) {
            T3Weapon weapon = (T3Weapon) item;
            boolean held = player.getMainHandItem().getItem() == item;
            String line = (held ? "* " : "  ") + weapon.weaponId() + ": " + weapon.describeState(player);
            c.getSource().sendSuccess(() -> Component.literal(line), false);
        }
        return 1;
    }
}
