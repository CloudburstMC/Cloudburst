package org.cloudburstmc.api.util;

/**
 * How a block or an entity reacts to being moved by a piston.
 */
public enum PushReaction {
    /**
     * Pistons push and pull it.
     */
    PUSH_PULL,
    /**
     * Pistons push it but sticky pistons do not pull it, and sticky blocks do not drag it along.
     */
    PUSH,
    /**
     * A piston breaks it and drops its loot instead of moving it.
     */
    POPPED,
    /**
     * Pistons cannot move it and stop when they reach it.
     */
    IMMOVABLE,
    /**
     * Moving pistons and blocks pass through the entity without moving it.
     */
    IGNORE_ENTITY
}
