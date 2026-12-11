package org.cloudburstmc.api.event.form;

import org.cloudburstmc.api.event.Cancellable;
import org.cloudburstmc.api.event.Cancellation;
import org.cloudburstmc.api.event.player.PlayerEvent;
import org.cloudburstmc.api.form.Form;
import org.cloudburstmc.api.form.FormCloseReason;
import org.cloudburstmc.api.player.Player;

/**
 * Fired on the server thread when a form is requested, before it is sent to the client.
 * Cancelling completes the request with {@link FormCloseReason#CANCELLED}.
 */
public class FormOpenEvent extends PlayerEvent implements Cancellable {

    private final Form<?> form;
    private final Cancellation cancellation = new Cancellation();

    public FormOpenEvent(Player player, Form<?> form) {
        super(player);
        this.form = form;
    }

    /**
     * Returns the form requested for this player.
     *
     * @return the requested form
     */
    public Form<?> getForm() {
        return this.form;
    }

    @Override
    public Cancellation cancellation() {
        return this.cancellation;
    }
}
