package org.cloudburstmc.server.level.gameevent.vibration;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.BlockTags;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.entity.hostile.Warden;
import org.cloudburstmc.api.entity.misc.DroppedItem;
import org.cloudburstmc.api.item.ItemTags;
import org.cloudburstmc.api.level.gameevent.GameEvent;
import org.cloudburstmc.api.level.gameevent.GameEventContext;
import org.cloudburstmc.api.level.gameevent.GameEventTag;
import org.cloudburstmc.api.level.gameevent.GameEventTags;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.level.gameevent.PositionSource;
import org.cloudburstmc.server.registry.CloudItemRegistry;

/**
 * How a vibration listener decides which vibrations it hears and what it does with them.
 */
public interface VibrationUser {

    /**
     * Returns the radius in blocks within which the listener hears vibrations.
     *
     * @return the radius
     */
    int getListenerRadius();

    /**
     * Returns where the listener is.
     *
     * @return the position source
     */
    PositionSource getPositionSource();

    /**
     * Checks whether the listener hears a vibration in its current state.
     *
     * @param level    the level of the listener
     * @param position the block where the vibration started
     * @param event    the game event that caused it
     * @param context  what caused the event
     * @return whether the listener hears the vibration
     */
    boolean canReceiveVibration(CloudLevel level, Vector3i position, GameEvent event, GameEventContext context);

    /**
     * Reacts to a vibration that reached the listener.
     *
     * @param level             the level of the listener
     * @param position          the block where the vibration started
     * @param event             the game event that caused it
     * @param sourceEntity      the entity that caused it, or {@code null}
     * @param projectileOwner   the owner when the source is a projectile, or {@code null}
     * @param receivingDistance the distance in blocks between the source and the listener
     */
    void onReceiveVibration(CloudLevel level, Vector3i position, GameEvent event, @Nullable Entity sourceEntity, @Nullable Entity projectileOwner, float receivingDistance);

    /**
     * Returns the game events the listener hears.
     *
     * @return the tag of the game events
     */
    default GameEventTag getListenableEvents() {
        return GameEventTags.VIBRATIONS;
    }

    /**
     * Returns whether a vibration is only received while the chunks around the listener are loaded.
     *
     * @return whether the surrounding chunks are required
     */
    default boolean requiresAdjacentChunksToBeTicking() {
        return false;
    }

    /**
     * Returns how many ticks a vibration takes to travel a distance.
     *
     * @param distance the distance in blocks
     * @return the travel time
     */
    default int calculateTravelTimeInTicks(float distance) {
        return (int) Math.floor(distance);
    }

    /**
     * Checks whether a game event makes a vibration this listener can hear, ignoring spectators,
     * sneaking entities for quiet events and anything that dampens vibrations.
     *
     * @param event   the game event
     * @param context what caused the event
     * @return whether the event makes a valid vibration
     */
    default boolean isValidVibration(GameEvent event, GameEventContext context) {
        if (!event.is(this.getListenableEvents())) {
            return false;
        }

        Entity sourceEntity = context.sourceEntity();
        if (sourceEntity != null) {
            if (sourceEntity instanceof Player player && player.isSpectator()) {
                return false;
            }

            if (sourceEntity instanceof Player player && player.isSneaking()
                    && event.is(GameEventTags.IGNORE_VIBRATIONS_SNEAKING)) {
                return false;
            }

            if (dampensVibrations(sourceEntity)) {
                return false;
            }
        }

        return context.affectedState() == null || !context.affectedState().is(BlockTags.DAMPENS_VIBRATIONS);
    }

    /**
     * Called when the vibration state changed and needs saving.
     */
    default void onDataChanged() {
    }

    /**
     * Checks whether an entity makes no vibrations at all.
     *
     * @param entity the entity
     * @return whether the entity dampens its vibrations
     */
    static boolean dampensVibrations(Entity entity) {
        if (entity instanceof Warden) {
            return true;
        }

        return entity instanceof DroppedItem item && CloudItemRegistry.get().getTag(ItemTags.DAMPENS_VIBRATIONS).isTagged(item.getItem().getType());
    }
}
