package org.cloudburstmc.api.event.server;

import java.util.Objects;

/**
 * Fired once on the server thread during startup to open a registration phase. Register entries through
 * {@link #getRegistrar()} while handling the event.
 *
 * @param <R> the registrar type
 */
public abstract class RegistrationEvent<R> extends ServerEvent {

    private final R registrar;

    protected RegistrationEvent(R registrar) {
        this.registrar = Objects.requireNonNull(registrar, "registrar");
    }

    /**
     * @return the registrar for this phase
     */
    public R getRegistrar() {
        return this.registrar;
    }
}
