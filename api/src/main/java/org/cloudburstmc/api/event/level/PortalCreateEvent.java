package org.cloudburstmc.api.event.level;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.BlockChange;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.event.CancellableEvent;
import org.cloudburstmc.api.level.Level;

import java.util.List;
import java.util.Objects;

/**
 * Called before a portal or its arrival platform is created.
 * Cancelling prevents the block changes.
 */
public class PortalCreateEvent extends CancellableEvent {

    private final Level level;
    private final List<BlockChange> blocks;
    private final @Nullable Entity entity;
    private final PortalCreateReason reason;

    /**
     * @param level  the level where the blocks would change
     * @param blocks the proposed block changes
     * @param entity the entity that triggered creation, or {@code null}
     * @param reason why the portal or platform is being created
     */
    public PortalCreateEvent(Level level, List<BlockChange> blocks, @Nullable Entity entity, PortalCreateReason reason) {
        this.level = Objects.requireNonNull(level, "level");
        this.blocks = List.copyOf(blocks);
        this.entity = entity;
        this.reason = Objects.requireNonNull(reason, "reason");
    }

    /**
     * Returns the level where the blocks would change.
     */
    public Level getLevel() {
        return this.level;
    }

    /**
     * Returns the proposed block changes in an unmodifiable list.
     */
    public List<BlockChange> getBlocks() {
        return this.blocks;
    }

    /**
     * Returns the entity that triggered creation, or {@code null} if there was none.
     */
    public @Nullable Entity getEntity() {
        return this.entity;
    }

    /**
     * Returns why the portal or platform is being created.
     */
    public PortalCreateReason getReason() {
        return this.reason;
    }
}
