package org.cloudburstmc.api.npc.dialogue;

/**
 * Why an NPC dialogue request ended.
 */
public enum NpcDialogueCloseReason {
    /**
     * A listener canceled the opening event or suppressed the opening packet.
     */
    CANCELLED,
    /**
     * The player disconnected.
     */
    DISCONNECT,
    /**
     * The NPC was removed, changed level or stopped being visible to the player.
     */
    ENTITY_REMOVED,
    /**
     * The player has not finished joining.
     */
    NOT_READY,
    /**
     * Another NPC dialogue replaced this request.
     */
    REPLACED,
    /**
     * The player selected a button.
     */
    SELECTED,
    /**
     * The server closed the request.
     */
    SERVER_CLOSED,
    /**
     * The player already has an incompatible UI request.
     */
    USER_BUSY,
    /**
     * The player closed the dialogue without selecting a button.
     */
    USER_CLOSED
}
