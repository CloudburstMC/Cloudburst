package org.cloudburstmc.api.dialog;

/**
 * Why a DDUI request ended.
 */
public enum DialogCloseReason {
    /**
     * A listener canceled the opening event or suppressed an opening packet.
     */
    CANCELLED,
    /**
     * The player disconnected.
     */
    DISCONNECT,
    /**
     * The client rejected the layout or data.
     */
    INVALID_SCREEN,
    /**
     * The player has not finished joining.
     */
    NOT_READY,
    /**
     * A plugin or another managed UI closed this dialog.
     */
    SERVER_CLOSED,
    /**
     * The client reported a programmatic close-all operation.
     */
    SERVER_CLOSED_ALL,
    /**
     * Another UI prevented this dialog from opening.
     */
    USER_BUSY,
    /**
     * The player dismissed the dialog or selected a message-box button.
     */
    USER_CLOSED
}
