package org.cloudburstmc.api.entity;

/**
 * A stationary target for player interactions. It takes no damage and does not obstruct movement.
 */
public interface InteractionEntity extends Entity {

    /**
     * @return the registered definition
     */
    InteractionEntityDefinition getDefinition();
}
