package org.cloudburstmc.server.level;

import lombok.experimental.UtilityClass;

/**
 * Tracks the thread that ticks levels and guards state only it may touch, such as loaded chunks.
 */
@UtilityClass
public class TickThread {

    private static volatile Thread owner;

    /**
     * Makes {@code thread} the tick thread. Until a thread is bound, every thread counts as the tick thread.
     */
    public void bind(Thread thread) {
        owner = thread;
    }

    /**
     * Returns whether the current thread is the tick thread.
     */
    public boolean isTickThread() {
        Thread current = owner;
        return current == null || current == Thread.currentThread();
    }

    /**
     * Throws when called off the tick thread.
     *
     * @param reason what was attempted, used in the exception message
     * @throws IllegalStateException when the current thread is not the tick thread
     */
    public void ensureTickThread(String reason) {
        if (!isTickThread()) {
            throw new IllegalStateException(reason + " must happen on the tick thread, not " + Thread.currentThread().getName());
        }
    }
}
