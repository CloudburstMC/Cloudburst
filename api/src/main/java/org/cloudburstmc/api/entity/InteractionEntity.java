package org.cloudburstmc.api.entity;

/**
 * A stationary target for player interactions. It takes no damage and does not obstruct movement.
 */
public interface InteractionEntity extends Entity {

    /**
     * @return the registered definition
     */
    InteractionEntityDefinition getDefinition();

    /**
     * Shows or hides the custom name without requiring a player to look directly at the entity.
     *
     * @param visible whether to show the custom name
     */
    @Override
    void setCustomNameVisible(boolean visible);
}
