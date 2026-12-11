package org.cloudburstmc.api.form;

import org.checkerframework.checker.nullness.qual.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * A questionnaire. Response indexes include non-input elements.
 *
 * @param title    the form's heading
 * @param icon     the optional form image, or {@code null}
 * @param elements the controls and presentation elements in display order
 */
public record CustomForm(String title, @Nullable FormImage icon, List<FormElement> elements) implements Form<CustomFormResponse> {

    public CustomForm {
        Objects.requireNonNull(title, "title");
        elements = List.copyOf(elements);
    }

    /**
     * Creates a builder with the given title and no elements.
     */
    public static Builder builder(String title) {
        return new Builder(title);
    }

    /**
     * Collects elements in display and response order.
     */
    public static final class Builder {
        private final String title;
        private final List<FormElement> elements = new ArrayList<>();
        private @Nullable FormImage icon;

        private Builder(String title) {
            this.title = Objects.requireNonNull(title, "title");
        }

        /**
         * Sets the form image, or clears it when passed {@code null}.
         */
        public Builder icon(@Nullable FormImage icon) {
            this.icon = icon;
            return this;
        }

        /**
         * Appends an element. Its position becomes its response index.
         */
        public Builder element(FormElement element) {
            this.elements.add(Objects.requireNonNull(element, "element"));
            return this;
        }

        /**
         * Appends explanatory text without an input control.
         */
        public Builder label(String text) {
            return this.element(new FormElement.Label(text));
        }

        /**
         * Appends a section heading.
         */
        public Builder header(String text) {
            return this.element(new FormElement.Header(text));
        }

        /**
         * Appends a horizontal section divider.
         */
        public Builder divider() {
            return this.element(new FormElement.Divider());
        }

        /**
         * Appends a text field with a placeholder and initial value.
         */
        public Builder input(String text, String placeholder, String defaultValue) {
            return this.element(new FormElement.Input(text, placeholder, defaultValue));
        }

        /**
         * Appends an on/off control with the given initial state.
         */
        public Builder toggle(String text, boolean defaultValue) {
            return this.element(new FormElement.Toggle(text, defaultValue));
        }

        /**
         * Appends a dropdown with a zero-based default option index.
         */
        public Builder dropdown(String text, List<String> options, int defaultValue) {
            return this.element(new FormElement.Dropdown(text, options, defaultValue));
        }

        /**
         * Appends a slider with named steps and a zero-based default step index.
         */
        public Builder stepSlider(String text, List<String> steps, int defaultValue) {
            return this.element(new FormElement.StepSlider(text, steps, defaultValue));
        }

        /**
         * Appends a numeric slider with inclusive bounds, a positive step and an initial value.
         */
        public Builder slider(String text, float min, float max, float step, float defaultValue) {
            return this.element(new FormElement.Slider(text, min, max, step, defaultValue));
        }

        /**
         * Returns an immutable form unaffected by later changes to this builder.
         */
        public CustomForm build() {
            return new CustomForm(this.title, this.icon, this.elements);
        }
    }
}
