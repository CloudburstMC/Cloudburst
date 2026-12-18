package org.cloudburstmc.api.entity;

import org.checkerframework.checker.nullness.qual.Nullable;

/**
 * A living entity with autonomous behavior, such as an animal or a monster.
 */
public interface Mob extends EquippedEntity {

    /**
     * Returns the current behavior target, or {@code null} if there is no
     * eligible target. Targets are not saved.
     */
    @Nullable
    LivingEntity getTarget();

    /**
     * Sets the current behavior target, or clears it with {@code null}.
     * Setting a target does not move the mob or attack the target.
     * Fires {@link org.cloudburstmc.api.event.entity.EntityTargetLivingEntityEvent}
     * with the custom reason. Listeners may cancel or replace the target.
     *
     * @throws IllegalArgumentException if the mob cannot target the given entity,
     *                                  such as itself, an entity in another level,
     *                                  or a creative or spectator player
     */
    void setTarget(@Nullable LivingEntity target);

    /**
     * Returns whether this mob acts on its own. Mobs have AI until it is turned off.
     */
    boolean hasAI();

    /**
     * Turns this mob's AI on or off. A mob without AI does not move or act on its own, but gravity and knockback still
     * move it. The setting is saved with the mob.
     */
    void setAI(boolean ai);
}
