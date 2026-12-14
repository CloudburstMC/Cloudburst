package org.cloudburstmc.api.blockentity;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.persistence.PersistentDataHolder;

/**
 * Editable captured contents of a block entity.
 * Changes affect only this capture until its snapshot is applied to a block entity.
 */
public interface BlockEntityState extends PersistentDataHolder {

    /**
     * @return the captured type
     */
    BlockEntityType<?> getType();

    /**
     * @return the custom name, or null
     */
    @Nullable
    String getCustomName();

    /**
     * @param name the custom name, or null to remove it
     */
    void setCustomName(@Nullable String name);

    /**
     * @return whether the captured block entity is marked movable
     */
    boolean isMovable();

    /**
     * @param movable whether to mark it movable
     */
    void setMovable(boolean movable);

    /**
     * @return an immutable copy of the edited contents
     */
    BlockEntitySnapshot createSnapshot();
}
