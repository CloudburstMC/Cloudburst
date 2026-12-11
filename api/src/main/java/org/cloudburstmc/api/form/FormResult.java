package org.cloudburstmc.api.form;

import java.util.Objects;

/**
 * The single outcome of showing a form.
 *
 * @param <R> the submitted response type
 */
public sealed interface FormResult<R> {

    /**
     * A response submitted by the player and validated against the form.
     *
     * @param <R>      the submitted response type
     * @param response the submitted value
     */
    record Submitted<R>(R response) implements FormResult<R> {
        public Submitted {
            Objects.requireNonNull(response, "response");
        }
    }

    /**
     * A request that ended without a submitted response.
     *
     * @param <R>    the form's response type
     * @param reason why the request ended
     */
    record Closed<R>(FormCloseReason reason) implements FormResult<R> {
        public Closed {
            Objects.requireNonNull(reason, "reason");
        }
    }
}
