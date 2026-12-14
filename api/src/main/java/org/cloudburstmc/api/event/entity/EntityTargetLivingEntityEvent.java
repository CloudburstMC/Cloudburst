package org.cloudburstmc.api.event.entity;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.entity.LivingEntity;

/**
 * A target change for an entity that can target only living entities.
 */
public class EntityTargetLivingEntityEvent extends EntityTargetEvent {

    /**
     * @param entity the entity choosing a target
     * @param target the proposed living target, or null
     * @param reason why the target is changing
     */
    public EntityTargetLivingEntityEvent(Entity entity, @Nullable LivingEntity target, EntityTargetReason reason) {
        super(entity, target, reason);
    }

    @Override
    public @Nullable LivingEntity getTarget() {
        return (LivingEntity) super.getTarget();
    }

    /**
     * Sets the proposed living target. Non-living entities are ignored.
     *
     * @param target the replacement target, or null to clear it
     */
    @Override
    public void setTarget(@Nullable Entity target) {
        if (target == null || target instanceof LivingEntity) {
            super.setTarget(target);
        }
    }
}
