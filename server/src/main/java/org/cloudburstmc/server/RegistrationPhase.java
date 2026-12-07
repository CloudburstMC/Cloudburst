package org.cloudburstmc.server;

/**
 * Limits a registrar to the server thread while its registration event is being handled.
 */
public class RegistrationPhase implements AutoCloseable {

    private final Thread thread = Thread.currentThread();
    private volatile boolean open = true;

    public void requireOpen() {
        if (Thread.currentThread() != this.thread || !this.open) {
            throw new IllegalStateException("Registration is only available during its startup event on the server thread");
        }
    }

    @Override
    public void close() {
        this.open = false;
    }
}
