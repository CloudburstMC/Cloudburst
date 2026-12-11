package org.cloudburstmc.api.dialog;

import java.util.Objects;

/**
 * A two-button dialog. Selecting either button closes it and reports selection 1 or 2.
 *
 * @param title   the heading
 * @param body    the dialog text
 * @param button1 the first button label
 * @param button2 the second button label
 */
public record MessageDialog(DialogValue<String> title, DialogValue<String> body, DialogValue<String> button1, DialogValue<String> button2) implements Dialog {

    public MessageDialog {
        Objects.requireNonNull(title);
        Objects.requireNonNull(body);
        Objects.requireNonNull(button1);
        Objects.requireNonNull(button2);
    }

    /**
     * Creates a message box with constant text.
     */
    public MessageDialog(String title, String body, String button1, String button2) {
        this(DialogValue.constant(title), DialogValue.constant(body), DialogValue.constant(button1), DialogValue.constant(button2));
    }
}
