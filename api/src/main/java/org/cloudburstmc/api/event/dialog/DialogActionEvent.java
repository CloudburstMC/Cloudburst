package org.cloudburstmc.api.event.dialog;

import org.cloudburstmc.api.dialog.DialogSession;
import org.cloudburstmc.api.event.player.PlayerEvent;

/**
 * Fired on the server thread for a validated custom-dialog button press. The dialog stays open.
 */
public class DialogActionEvent extends PlayerEvent {

    private final DialogSession session;
    private final String action;

    public DialogActionEvent(DialogSession session, String action) {
        super(session.getPlayer());
        this.session = session;
        this.action = action;
    }

    /**
     * Returns the session containing the button.
     */
    public DialogSession getSession() {
        return this.session;
    }

    /**
     * Returns the button's plugin-defined action ID.
     */
    public String getAction() {
        return this.action;
    }
}
