package org.cloudburstmc.server.dispenser;

/**
 * What came of a fired dispense event.
 */
public enum DispenseOutcome {
    /**
     * A listener cancelled the dispense.
     */
    CANCELLED,
    /**
     * A listener changed the item and the behaviors of the new item dispensed it.
     */
    REROUTED,
    /**
     * A listener changed the item and the firing behavior dispenses the new item itself.
     */
    ITEM_CHANGED,
    /**
     * The item is unchanged.
     */
    UNCHANGED;

    /**
     * Returns whether the firing behavior must stop and leave the stack as it was.
     *
     * @return whether the dispense is over
     */
    public boolean isHandled() {
        return this == CANCELLED || this == REROUTED;
    }
}
