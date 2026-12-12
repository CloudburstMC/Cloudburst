package org.cloudburstmc.api.form;

import org.cloudburstmc.api.event.form.FormOpenEvent;
import org.cloudburstmc.api.player.Player;

/**
 * Why a form ended without a submitted response.
 */
public enum FormCloseReason {
    /**
     * A listener cancelled {@link FormOpenEvent} or suppressed the opening packet.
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
     * Another UI request or a busy client prevented the form from opening.
     */
    USER_BUSY,
    /**
     * The player dismissed the form without submitting it.
     */
    USER_CLOSED
}
