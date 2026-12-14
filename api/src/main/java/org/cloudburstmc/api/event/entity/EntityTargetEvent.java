package org.cloudburstmc.api.event.entity;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.entity.Entity;

import java.util.Objects;

/**
 * Called before an entity changes its target.
 * Cancellation keeps the previous target. Setting the target to null clears it instead.
 */
public class EntityTargetEvent extends CancellableEntityEvent {

    private @Nullable Entity target;
    private final EntityTargetReason reason;

    /**
     * @param entity the entity choosing a target
     * @param target the proposed target, or null to clear it
     * @param reason why the target is changing
     */
    public EntityTargetEvent(Entity entity, @Nullable Entity target, EntityTargetReason reason) {
        this.entity = Objects.requireNonNull(entity, "entity");
        this.target = target;
        this.reason = Objects.requireNonNull(reason, "reason");
    }

    /**
     * @return the proposed target, or null
     */
    public @Nullable Entity getTarget() {
        return this.target;
    }

    /**
     * @param target the replacement target, or null to clear it
     */
    public void setTarget(@Nullable Entity target) {
        this.target = target;
    }

    /**
     * @return why the target is changing
     */
    public EntityTargetReason getReason() {
        return this.reason;
    }
}
