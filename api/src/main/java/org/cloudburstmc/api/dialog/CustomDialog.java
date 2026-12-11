package org.cloudburstmc.api.dialog;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * A reactive custom dialog with up to 256 controls and unique button action IDs.
 * Pressing an action button does not close the dialog.
 *
 * @param title       the dialog heading
 * @param elements    controls in display order
 * @param closeButton whether the native close controls are visible
 */
public record CustomDialog(DialogValue<String> title, List<DialogElement> elements, boolean closeButton) implements Dialog {

    public CustomDialog {
        Objects.requireNonNull(title);
        elements = List.copyOf(elements);

        if (elements.size() > 256) {
            throw new IllegalArgumentException("A dialog cannot contain more than 256 controls");
        }

        long actions = elements.stream()
                .filter(DialogElement.Button.class::isInstance)
                .count();
        long distinct = elements.stream()
                .filter(DialogElement.Button.class::isInstance)
                .map(DialogElement.Button.class::cast)
                .map(DialogElement.Button::action)
                .distinct()
                .count();

        if (actions != distinct) {
            throw new IllegalArgumentException("Button action IDs must be unique");
        }
    }

    /**
     * Starts a dialog with a constant heading.
     */
    public static Builder builder(String title) {
        return new Builder(DialogValue.constant(title));
    }

    /**
     * Starts a dialog with a reactive heading.
     */
    public static Builder builder(DialogValue<String> title) {
        return new Builder(title);
    }

    /**
     * Builds an immutable dialog definition.
     */
    public static final class Builder {

        private final DialogValue<String> title;
        private final List<DialogElement> elements = new ArrayList<>();
        private boolean closeButton = true;

        private Builder(DialogValue<String> title) {
            this.title = Objects.requireNonNull(title);
        }

        /**
         * Appends a control, including controls with custom appearance options.
         */
        public Builder element(DialogElement element) {
            this.elements.add(Objects.requireNonNull(element));
            return this;
        }

        /**
         * Appends normal text.
         */
        public Builder label(String text) {
            return this.label(DialogValue.constant(text));
        }

        /**
         * Appends reactive normal text.
         */
        public Builder label(DialogValue<String> text) {
            return this.element(new DialogElement.Label(text, DialogOptions.DEFAULT));
        }

        /**
         * Appends a heading.
         */
        public Builder header(String text) {
            return this.element(new DialogElement.Header(DialogValue.constant(text), DialogOptions.DEFAULT));
        }

        /**
         * Appends a horizontal separator.
         */
        public Builder divider() {
            return this.element(new DialogElement.Divider(DialogOptions.DEFAULT));
        }

        /**
         * Appends vertical spacing.
         */
        public Builder spacer() {
            return this.element(new DialogElement.Spacer(DialogOptions.DEFAULT));
        }

        /**
         * Appends a repeatable action button.
         */
        public Builder button(String action, String label) {
            return this.element(new DialogElement.Button(action, DialogValue.constant(label), DialogOptions.DEFAULT));
        }

        /**
         * Appends an editable text property.
         */
        public Builder textField(String label, DialogProperty<String> value) {
            return this.element(new DialogElement.TextField(DialogValue.constant(label), value, DialogOptions.DEFAULT));
        }

        /**
         * Appends an editable boolean property.
         */
        public Builder toggle(String label, DialogProperty<Boolean> value) {
            return this.element(new DialogElement.Toggle(DialogValue.constant(label), value, DialogOptions.DEFAULT));
        }

        /**
         * Appends an editable numeric selection.
         */
        public Builder dropdown(String label, DialogProperty<Double> value, List<DropdownItem> items) {
            return this.element(new DialogElement.Dropdown(
                    DialogValue.constant(label), value, items, DialogOptions.DEFAULT));
        }

        /**
         * Appends an editable numeric slider.
         */
        public Builder slider(String label, DialogProperty<Double> value, double min, double max, double step) {
            return this.element(new DialogElement.Slider(DialogValue.constant(label), value, min, max, step, DialogOptions.DEFAULT));
        }

        /**
         * Sets whether the native close controls are visible.
         */
        public Builder closeButton(boolean visible) {
            this.closeButton = visible;
            return this;
        }

        /**
         * Creates a snapshot that can be reused for multiple players.
         */
        public CustomDialog build() {
            return new CustomDialog(this.title, this.elements, this.closeButton);
        }
    }
}
