package org.cloudburstmc.api.event.form;

import org.cloudburstmc.api.event.player.PlayerEvent;
import org.cloudburstmc.api.form.Form;
import org.cloudburstmc.api.form.FormResult;
import org.cloudburstmc.api.player.Player;

/**
 * Fired once on the server thread when an accepted form request ends, before its completion handlers run.
 */
public class FormCloseEvent extends PlayerEvent {

    private final Form<?> form;
    private final FormResult<?> result;

    public FormCloseEvent(Player player, Form<?> form, FormResult<?> result) {
        super(player);
        this.form = form;
        this.result = result;
    }

    /**
     * Returns the form whose request ended, including forms never sent to the client.
     *
     * @return the completed request's form
     */
    public Form<?> getForm() {
        return this.form;
    }

    /**
     * Returns the submitted response or the reason the form ended without one.
     *
     * @return the form's outcome
     */
    public FormResult<?> getResult() {
        return this.result;
    }
}
