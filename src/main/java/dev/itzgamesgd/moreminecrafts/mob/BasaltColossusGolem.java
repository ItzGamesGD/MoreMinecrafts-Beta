package dev.itzgamesgd.moreminecrafts.mob;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * Model-preview entity for the Basalt Colossus Golem (basalt_colossus_golem).
 *
 * PREVIEW STUB ONLY: summon-only, no natural spawns, no drops, no combat AI or skills. The attribute values below are
 * placeholders so the entity can exist in a world; they are NOT approved design values (stats, skill, drops and spawn
 * rules are still open design decisions).
 */
public final class BasaltColossusGolem extends Monster {
    public BasaltColossusGolem(EntityType<? extends BasaltColossusGolem> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 120.0)
                .add(Attributes.ATTACK_DAMAGE, 11.0)
                .add(Attributes.MOVEMENT_SPEED, 0.22)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.85)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 12.0F));
        goalSelector.addGoal(2, new RandomLookAroundGoal(this));
    }
}
