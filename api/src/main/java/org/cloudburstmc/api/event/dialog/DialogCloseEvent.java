package org.cloudburstmc.api.event.dialog;

import org.cloudburstmc.api.dialog.DialogResult;
import org.cloudburstmc.api.dialog.DialogSession;
import org.cloudburstmc.api.event.player.PlayerEvent;

/**
 * Fired once on the server thread before an accepted request's result completes.
 */
public class DialogCloseEvent extends PlayerEvent {

    private final DialogSession session;
    private final DialogResult result;

    public DialogCloseEvent(DialogSession session, DialogResult result) {
        super(session.getPlayer());
        this.session = session;
        this.result = result;
    }

    /**
     * Returns the session that ended, including requests canceled before being shown.
     */
    public DialogSession getSession() {
        return this.session;
    }

    /**
     * Returns why the dialog ended and any message-box selection.
     */
    public DialogResult getResult() {
        return this.result;
    }
}
