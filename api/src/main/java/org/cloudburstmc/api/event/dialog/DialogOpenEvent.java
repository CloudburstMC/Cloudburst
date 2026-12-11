package org.cloudburstmc.api.event.dialog;

import org.cloudburstmc.api.dialog.DialogSession;
import org.cloudburstmc.api.event.Cancellable;
import org.cloudburstmc.api.event.Cancellation;
import org.cloudburstmc.api.event.player.PlayerEvent;

/**
 * Fired on the server thread before a DDUI request is sent. Cancellation ends the request.
 */
public class DialogOpenEvent extends PlayerEvent implements Cancellable {

    private final DialogSession session;
    private final Cancellation cancellation = new Cancellation();

    public DialogOpenEvent(DialogSession session) {
        super(session.getPlayer());
        this.session = session;
    }

    /**
     * Returns the requested dialog session.
     */
    public DialogSession getSession() {
        return this.session;
    }

    @Override
    public Cancellation cancellation() {
        return this.cancellation;
    }
}
