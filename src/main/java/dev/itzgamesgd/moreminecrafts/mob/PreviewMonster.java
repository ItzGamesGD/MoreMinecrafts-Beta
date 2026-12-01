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
 * Model-preview entity for custom-geometry mobs: summon-only, no natural spawns, no drops, no combat AI or skills.
 * Attribute values are placeholders so the entity can exist in a world; they are NOT approved design values.
 */
public final class PreviewMonster extends Monster {
    public PreviewMonster(EntityType<? extends PreviewMonster> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes(double health, double attack, double speed, double knockbackResistance) {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, health)
                .add(Attributes.ATTACK_DAMAGE, attack)
                .add(Attributes.MOVEMENT_SPEED, speed)
                .add(Attributes.KNOCKBACK_RESISTANCE, knockbackResistance)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 12.0F));
        goalSelector.addGoal(2, new RandomLookAroundGoal(this));
    }
}
