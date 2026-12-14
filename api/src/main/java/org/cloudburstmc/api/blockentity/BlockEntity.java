package org.cloudburstmc.api.blockentity;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.persistence.PersistentDataHolder;
import org.cloudburstmc.math.vector.Vector3i;

import java.util.Optional;

/**
 * Persistent data and behaviour associated with a block in a level.
 */
public interface BlockEntity extends PersistentDataHolder {

    /**
     * @return the block entity type
     */
    BlockEntityType<?> getType();

    /**
     * @return the block position in its level
     */
    Vector3i getPosition();

    /**
     * @return the level containing this block entity
     */
    Level getLevel();

    /**
     * @return whether the current block supports this block entity's type
     */
    boolean isValid();

    /**
     * @return whether this block entity has been removed from the level
     */
    boolean isClosed();

    /**
     * Removes this block entity without changing its block or releasing its contents.
     */
    void close();

    /**
     * @return whether this block entity is marked as movable
     */
    boolean isMovable();

    /**
     * @param movable whether this block entity is marked as movable
     */
    void setMovable(boolean movable);

    /**
     * @return the custom name, or {@code null} when unnamed
     */
    @Nullable
    String getCustomName();

    /**
     * @param customName the custom name, or {@code null} to remove it
     */
    void setCustomName(@Nullable String customName);

    /**
     * @return whether a custom name is set
     */
    boolean hasCustomName();

    /**
     * @return whether this block entity provides data to clients
     */
    boolean isSpawnable();

    /**
     * @return the current block at this block entity's position
     */
    Block getBlock();

    /**
     * @return the current state of its block
     */
    BlockState getBlockState();

    /**
     * Captures persistent contents without changing the block entity.
     *
     * @return an immutable snapshot, or empty when a snapshot is unavailable
     */
    Optional<BlockEntitySnapshot> createSnapshot();

    /**
     * Schedules this block entity to tick.
     */
    void scheduleUpdate();

    /**
     * Marks persistent contents as changed so they are saved.
     */
    void setDirty();

    /**
     * Performs one block entity tick.
     *
     * @return whether ticking should continue
     */
    boolean onUpdate();

    /**
     * Handles block-breaking effects, such as releasing stored items.
     */
    void onBreak();
}
