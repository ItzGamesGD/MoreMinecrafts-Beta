package dev.itzgamesgd.moreminecrafts.special.t3;

import java.util.Set;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A T3 Special weapon item. Only items implementing this take the F key away from vanilla swap-hands, and only while
 * they are in the main hand ({@link T3Input}).
 */
public interface T3Weapon {
    /** Registry path, also the {@code /mmt3} name. */
    String weaponId();

    /** The skills this weapon has (for {@code /mmt3 skill} suggestions and validation). */
    Set<T3Skill> skills();

    /** F key pressed with this weapon in the main hand. Returns whether a skill was started. */
    boolean onFKey(ServerPlayer player, ItemStack stack);

    /**
     * Test/command entry: runs {@code skill} through the same code the real input reaches once its input condition
     * (charge length, critical hit, idle timer…) is met. Cooldowns still apply. {@code at} picks the target nearest to
     * that point where the skill needs one ({@code null}: nearest to the player).
     */
    boolean forceSkill(ServerPlayer player, ItemStack stack, T3Skill skill, @Nullable Vec3 at);

    /** One-line state summary for {@code /mmt3 state}. */
    default String describeState(ServerPlayer player) {
        return "";
    }
}
