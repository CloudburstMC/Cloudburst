package org.cloudburstmc.api.form;

import org.checkerframework.checker.nullness.qual.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * A list of buttons. The response is the selected button's zero-based index.
 *
 * @param title   the form's heading
 * @param content the text displayed above the buttons
 * @param buttons the buttons in display order
 */
public record SimpleForm(String title, String content, List<Button> buttons) implements Form<Integer> {

    public SimpleForm {
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(content, "content");
        buttons = List.copyOf(buttons);
    }

    /**
     * Creates a builder with the given title, empty content and no buttons.
     */
    public static Builder builder(String title) {
        return new Builder(title);
    }

    /**
     * A selectable button with optional artwork.
     *
     * @param text  the button's label
     * @param image the button's image, or {@code null} for text only
     */
    public record Button(String text, @Nullable FormImage image) {
        public Button {
            Objects.requireNonNull(text, "text");
        }
    }

    /**
     * Collects buttons in display and selection order.
     */
    public static final class Builder {
        private final String title;
        private final List<Button> buttons = new ArrayList<>();
        private String content = "";

        private Builder(String title) {
            this.title = Objects.requireNonNull(title, "title");
        }

        /**
         * Sets the text displayed above the buttons, replacing any previous content.
         */
        public Builder content(String content) {
            this.content = Objects.requireNonNull(content, "content");
            return this;
        }

        /**
         * Appends a text-only button.
         */
        public Builder button(String text) {
            return this.button(text, null);
        }

        /**
         * Appends a button with optional artwork. Passing {@code null} creates a text-only button.
         */
        public Builder button(String text, @Nullable FormImage image) {
            this.buttons.add(new Button(text, image));
            return this;
        }

        /**
         * Returns an immutable form unaffected by later changes to this builder.
         */
        public SimpleForm build() {
            return new SimpleForm(this.title, this.content, this.buttons);
        }
    }
}
