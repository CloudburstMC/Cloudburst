package org.cloudburstmc.api.form;

import java.util.Objects;

/**
 * A two-button dialog. True selects the first button and false selects the second.
 *
 * @param title   the dialog's heading
 * @param content the text displayed above the buttons
 * @param button1 the label for the choice that submits {@code true}
 * @param button2 the label for the choice that submits {@code false}
 */
public record ModalForm(String title, String content, String button1, String button2) implements Form<Boolean> {

    public ModalForm {
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(content, "content");
        Objects.requireNonNull(button1, "button1");
        Objects.requireNonNull(button2, "button2");
    }
}
