package org.cloudburstmc.server.level.gameevent.vibration;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.entity.projectile.Projectile;
import org.cloudburstmc.api.level.gameevent.GameEvent;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.server.level.CloudLevel;

import java.util.Optional;

/**
 * A vibration on its way to a listener.
 *
 * @param gameEvent         the game event that caused the vibration
 * @param distance          the distance from the source to the listener
 * @param position          where the vibration started
 * @param sourceId          the unique ID of the entity that caused it, or {@link #NO_ENTITY}
 * @param projectileOwnerId the unique ID of the owner when the source is a projectile, or {@link #NO_ENTITY}
 * @param entity            the entity that caused it while it is still known, or {@code null}
 */
public record VibrationInfo(
        GameEvent gameEvent,
        float distance,
        Vector3f position,
        long sourceId,
        long projectileOwnerId,
        @Nullable Entity entity
) {

    /**
     * The entity ID stored when no entity is involved.
     */
    public static final long NO_ENTITY = -1;

    /**
     * Creates a vibration caused by an entity, remembering the owner when the entity is a projectile.
     *
     * @param gameEvent the game event that caused the vibration
     * @param distance  the distance from the source to the listener
     * @param position  where the vibration started
     * @param entity    the entity that caused it, or {@code null}
     */
    public VibrationInfo(GameEvent gameEvent, float distance, Vector3f position, @Nullable Entity entity) {
        this(gameEvent, distance, position,
                entity == null ? NO_ENTITY : entity.getUniqueId(), projectileOwnerId(entity), entity);
    }

    /**
     * Returns the entity that caused the vibration, looking it up by ID once it is no longer known.
     *
     * @param level the level of the listener
     * @return the entity, or empty when there is none
     */
    public Optional<Entity> getEntity(CloudLevel level) {
        if (this.entity != null) {
            return Optional.of(this.entity);
        }

        return this.sourceId == NO_ENTITY ? Optional.empty() : Optional.ofNullable(level.getEntityByRuntimeId(this.sourceId));
    }

    /**
     * Returns the owner of the projectile that caused the vibration.
     *
     * @param level the level of the listener
     * @return the owner, or empty when the source is not an owned projectile
     */
    public Optional<Entity> getProjectileOwner(CloudLevel level) {
        Optional<Entity> owner = this.getEntity(level)
                .filter(Projectile.class::isInstance)
                .map(Entity::getOwner);
        if (owner.isPresent()) {
            return owner;
        }

        return this.projectileOwnerId == NO_ENTITY ? Optional.empty() : Optional.ofNullable(level.getEntityByRuntimeId(this.projectileOwnerId));
    }

    private static long projectileOwnerId(@Nullable Entity entity) {
        if (entity instanceof Projectile projectile && projectile.getOwner() != null) {
            return projectile.getOwner().getUniqueId();
        }

        return NO_ENTITY;
    }
}
