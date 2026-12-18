package org.cloudburstmc.api;

import org.cloudburstmc.api.entity.Entity;

/**
 * Controls how fast the server ticks and whether the game is frozen.
 *
 * <p>While the game is frozen, time, weather, block ticks, liquids, block events, block entities and every entity
 * except players and the entities carrying them stop. These settings are not saved. Every method must be called on
 * the server thread.
 */
public interface ServerTickManager {

    /**
     * Returns whether the game runs this tick, which it does unless it is frozen and not stepping.
     */
    boolean isRunningNormally();

    /**
     * Returns whether the game is frozen. It still runs while stepping.
     */
    boolean isFrozen();

    /**
     * Freezes or unfreezes the game. Freezing also stops a step or sprint in progress.
     *
     * @param frozen whether to freeze the game
     */
    void setFrozen(boolean frozen);

    /**
     * Returns whether the frozen game is running ticks given to {@link #stepGameIfFrozen(int)}.
     */
    boolean isStepping();

    /**
     * Runs the frozen game for a number of ticks, replacing a step in progress.
     *
     * @param ticks the ticks to run
     * @return false if the game is not frozen
     * @throws IllegalArgumentException if ticks is below 1
     */
    boolean stepGameIfFrozen(int ticks);

    /**
     * Stops a step in progress, if any.
     */
    void stopStepping();

    /**
     * Returns the target ticks per second.
     */
    float getTickRate();

    /**
     * Changes the target ticks per second.
     *
     * @param tickRate the ticks per second, from 1 to 10000
     * @throws IllegalArgumentException if the rate is outside that range
     */
    void setTickRate(float tickRate);

    /**
     * Returns whether the server is running ticks as fast as it can.
     */
    boolean isSprinting();

    /**
     * Runs a number of ticks as fast as the server can, unfreezing the game until they are done. This replaces a
     * sprint in progress.
     *
     * @param ticks the ticks to run
     * @throws IllegalArgumentException if ticks is below 1
     */
    void requestGameToSprint(int ticks);

    /**
     * Stops a sprint in progress, if any, and freezes the game again if it was frozen before.
     */
    void stopSprinting();

    /**
     * Returns whether an entity is skipped this tick. Players and entities carrying a player always tick.
     *
     * @param entity the entity
     */
    boolean isFrozen(Entity entity);
}
