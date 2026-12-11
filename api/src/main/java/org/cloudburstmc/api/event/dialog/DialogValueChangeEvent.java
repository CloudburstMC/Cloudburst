package org.cloudburstmc.api.event.dialog;

import org.cloudburstmc.api.dialog.DialogProperty;
import org.cloudburstmc.api.dialog.DialogSession;
import org.cloudburstmc.api.event.Cancellable;
import org.cloudburstmc.api.event.Cancellation;
import org.cloudburstmc.api.event.player.PlayerEvent;

/**
 * Fired on the server thread before a validated client edit is applied.
 * Cancellation restores the previous value. Server-originated changes do not fire this event.
 *
 * @param <T> the property value type
 */
public class DialogValueChangeEvent<T> extends PlayerEvent implements Cancellable {

    private final DialogSession session;
    private final DialogProperty<T> property;
    private final T previousValue;
    private final T value;
    private final Cancellation cancellation = new Cancellation();

    public DialogValueChangeEvent(DialogSession session, DialogProperty<T> property, T previousValue, T value) {
        super(session.getPlayer());
        this.session = session;
        this.property = property;
        this.previousValue = previousValue;
        this.value = value;
    }

    /**
     * Returns the edited session.
     */
    public DialogSession getSession() {
        return this.session;
    }

    /**
     * Returns the edited property.
     */
    public DialogProperty<T> getProperty() {
        return this.property;
    }

    /**
     * Returns the value before this edit.
     */
    public T getPreviousValue() {
        return this.previousValue;
    }

    /**
     * Returns the proposed client value.
     */
    public T getValue() {
        return this.value;
    }

    @Override
    public Cancellation cancellation() {
        return this.cancellation;
    }
}
