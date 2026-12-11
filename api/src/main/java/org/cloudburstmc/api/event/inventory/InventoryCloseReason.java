package org.cloudburstmc.api.event.inventory;

/**
 * Why an inventory view closed or its opening was rejected by the client.
 */
public enum InventoryCloseReason {
    /**
     * The container is no longer usable, for example because it was removed or is out of reach.
     */
    CANT_USE,
    /**
     * The client was busy with another view.
     */
    CLIENT_BUSY,
    /**
     * The client could not open a view yet.
     */
    CLIENT_NOT_READY,
    /**
     * The player died.
     */
    DEATH,
    /**
     * The player disconnected.
     */
    DISCONNECT,
    /**
     * The client rejected the initial virtual container contents.
     */
    INVALID_CONTENTS,
    /**
     * Another inventory view replaced this one.
     */
    OPEN_NEW,
    /**
     * The player closed the view.
     */
    PLAYER,
    /**
     * A plugin closed the inventory.
     */
    PLUGIN,
    /**
     * The viewer entered spectator mode.
     */
    SPECTATOR,
    /**
     * The player was teleported.
     */
    TELEPORT,
    /**
     * The client cancelled UI creation.
     */
    UI_CANCELLED,
    /**
     * The client failed to create the inventory UI.
     */
    UI_CREATION_FAILED,
    /**
     * No more specific reason is available.
     */
    UNKNOWN,
    /**
     * The container's chunk or world was unloaded.
     */
    UNLOADED
}
