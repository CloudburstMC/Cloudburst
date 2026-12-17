package org.cloudburstmc.server.level.chunk.system;

/**
 * How urgently chunk work runs. Work at a more urgent priority always starts first.
 */
public enum TaskPriority {
    /**
     * Something is waiting on the tick thread for the chunk.
     */
    BLOCKING,
    /**
     * Wanted soon: chunks preloaded for an arrival or held by a plugin, and light updates.
     */
    HIGH,
    /**
     * Chunks players can see, and chunks requested without anything waiting on them.
     */
    NORMAL,
    /**
     * Chunks nothing wants any more.
     */
    LOW;

    /**
     * Returns whether work at this priority starts before work at {@code other}.
     */
    public boolean isMoreUrgentThan(TaskPriority other) {
        return this.ordinal() < other.ordinal();
    }
}
