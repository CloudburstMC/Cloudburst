package org.cloudburstmc.api.dialog;

import org.checkerframework.checker.nullness.qual.Nullable;

import java.util.Objects;

/**
 * The final dialog result.
 *
 * @param reason    why the request ended
 * @param selection 1 or 2 for a message-box button, otherwise null
 */
public record DialogResult(DialogCloseReason reason, @Nullable Integer selection) {

    public DialogResult {
        Objects.requireNonNull(reason);
        if (selection != null && selection != 1 && selection != 2) {
            throw new IllegalArgumentException("Message-box selection must be 1 or 2");
        }
    }
}
