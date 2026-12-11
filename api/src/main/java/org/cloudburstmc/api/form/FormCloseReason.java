package org.cloudburstmc.api.form;

import org.cloudburstmc.api.event.form.FormOpenEvent;
import org.cloudburstmc.api.player.Player;

/**
 * Why a form ended without a submitted response.
 */
public enum FormCloseReason {
    /**
     * A listener cancelled {@link FormOpenEvent}.
     */
    CANCELLED,
    /**
     * The player's connection closed before the request could complete.
     */
    DISCONNECT,
    /**
     * The response was malformed, exceeded 64 KiB, or did not match the form's fields or choices.
     */
    INVALID_RESPONSE,
    /**
     * The player has not spawned or finished initializing the client.
     */
    NOT_READY,
    /**
     * Another form was requested before this request ended.
     */
    REPLACED,
    /**
     * Closed through {@link Player#closeForm()} or by opening an inventory.
     */
    SERVER_CLOSED,
    /**
     * The client could not open the form because another screen was in use.
     */
    USER_BUSY,
    /**
     * The player dismissed the form without submitting it.
     */
    USER_CLOSED
}
