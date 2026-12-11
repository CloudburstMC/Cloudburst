package org.cloudburstmc.api.dialog;

import org.cloudburstmc.api.player.Player;

import java.util.concurrent.CompletionStage;

/**
 * One player's state for a DDUI request. Access on the server thread.
 * Properties remain readable after closing but can no longer be changed.
 */
public interface DialogSession {

    /**
     * Returns the viewer.
     */
    Player getPlayer();

    /**
     * Returns the immutable definition.
     */
    Dialog getDialog();

    /**
     * Returns whether the request has completed.
     */
    boolean isClosed();

    /**
     * Returns this session's value for a property used by the dialog.
     *
     * @throws IllegalArgumentException if the property is absent
     */
    <T> T get(DialogProperty<T> property);

    /**
     * Updates every control bound to a property in this session.
     * Rejects values that do not satisfy the bound controls.
     *
     * @throws IllegalArgumentException if the property is absent or the value is invalid
     * @throws IllegalStateException    if the session has closed
     */
    <T> void set(DialogProperty<T> property, T value);

    /**
     * Returns the final result, completed on the server thread.
     */
    CompletionStage<DialogResult> result();

    /**
     * Ends this request with {@link DialogCloseReason#SERVER_CLOSED}, returning false if it has already ended.
     */
    boolean close();
}
