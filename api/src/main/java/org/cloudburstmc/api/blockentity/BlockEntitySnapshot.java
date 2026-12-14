package org.cloudburstmc.api.blockentity;

/**
 * An immutable copy of a block entity's persistent contents, without its position.
 */
public interface BlockEntitySnapshot {

    /**
     * @return the captured block entity type
     */
    BlockEntityType<?> getType();

    /**
     * @return an independent editable capture of these contents
     */
    BlockEntityState createState();

    /**
     * Replaces the persistent contents of a block entity of the captured type.
     * The destination keeps its position and level.
     *
     * @param destination the block entity to update
     * @throws IllegalArgumentException if the destination is closed or cannot accept this snapshot
     */
    void applyTo(BlockEntity destination);
}
