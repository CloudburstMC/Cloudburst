package org.cloudburstmc.api.event.form;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.event.player.PlayerEvent;
import org.cloudburstmc.api.form.CustomForm;
import org.cloudburstmc.api.player.Player;

/**
 * Fired on the server thread when the client requests server settings.
 * Supply a form for the settings page with {@link #setForm(CustomForm)}.
 * Its outcome is reported through {@link FormCloseEvent}.
 */
public class ServerSettingsRequestEvent extends PlayerEvent {

    private @Nullable CustomForm form;

    public ServerSettingsRequestEvent(Player player) {
        super(player);
    }

    /**
     * Returns the form supplied for the settings page, or {@code null} if none has been set.
     *
     * @return the settings form, or {@code null}
     */
    public @Nullable CustomForm getForm() {
        return this.form;
    }

    /**
     * Sets the form for the settings page. Passing {@code null} leaves the request unanswered.
     *
     * @param form the settings form, or {@code null}
     */
    public void setForm(@Nullable CustomForm form) {
        this.form = form;
    }
}
