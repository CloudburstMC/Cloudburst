package org.cloudburstmc.api.dialog;

import java.util.List;
import java.util.Objects;

/**
 * A control in a custom dialog, in display order.
 */
public sealed interface DialogElement {

    /**
     * Returns the control's reactive appearance.
     */
    DialogOptions options();

    /**
     * Normal read-only text.
     */
    record Label(DialogValue<String> text, DialogOptions options) implements DialogElement {

        public Label {
            Objects.requireNonNull(text);
            Objects.requireNonNull(options);
        }
    }

    /**
     * Emphasized read-only text.
     */
    record Header(DialogValue<String> text, DialogOptions options) implements DialogElement {

        public Header {
            Objects.requireNonNull(text);
            Objects.requireNonNull(options);
        }
    }

    /**
     * A horizontal separator.
     */
    record Divider(DialogOptions options) implements DialogElement {

        public Divider {
            Objects.requireNonNull(options);
        }
    }

    /**
     * Vertical space between controls.
     */
    record Spacer(DialogOptions options) implements DialogElement {

        public Spacer {
            Objects.requireNonNull(options);
        }
    }

    /**
     * A repeatable action with a non-blank, plugin-defined ID that cannot start with {@code $}.
     */
    record Button(String action, DialogValue<String> label, DialogOptions options) implements DialogElement {

        public Button {
            if (action == null || action.isBlank() || action.startsWith("$")) {
                throw new IllegalArgumentException("Button action must be non-empty and cannot start with $");
            }

            Objects.requireNonNull(label);
            Objects.requireNonNull(options);
        }
    }

    /**
     * A text input bound to a client-editable property.
     */
    record TextField(DialogValue<String> label, DialogProperty<String> value, DialogOptions options) implements DialogElement {

        public TextField {
            Objects.requireNonNull(label);
            Objects.requireNonNull(value);
            Objects.requireNonNull(options);
        }
    }

    /**
     * An on/off input bound to a client-editable property.
     */
    record Toggle(DialogValue<String> label, DialogProperty<Boolean> value, DialogOptions options) implements DialogElement {

        public Toggle {
            Objects.requireNonNull(label);
            Objects.requireNonNull(value);
            Objects.requireNonNull(options);
        }
    }

    /**
     * A numeric selection with distinct option values and an initial value matching one option.
     */
    record Dropdown(DialogValue<String> label, DialogProperty<Double> value, List<DropdownItem> items, DialogOptions options) implements DialogElement {

        public Dropdown {
            Objects.requireNonNull(label);
            Objects.requireNonNull(value);
            Objects.requireNonNull(options);

            items = List.copyOf(items);

            if (items.isEmpty() || items.stream().map(item -> item.value() == 0 ? 0.0 : item.value()).distinct().count() != items.size()
                    || items.stream().noneMatch(item -> item.value() == value.initialValue())) {
                throw new IllegalArgumentException("Dropdown needs distinct values and a matching initial selection");
            }
        }
    }

    /**
     * A finite numeric input with inclusive bounds and a positive step.
     */
    record Slider(DialogValue<String> label, DialogProperty<Double> value, double min, double max, double step, DialogOptions options) implements DialogElement {

        public Slider {
            Objects.requireNonNull(label);
            Objects.requireNonNull(value);
            Objects.requireNonNull(options);

            if (!Double.isFinite(min) || !Double.isFinite(max) || min >= max || !Double.isFinite(step) || step <= 0 || value.initialValue() < min || value.initialValue() > max) {
                throw new IllegalArgumentException("Invalid slider bounds, step or initial value");
            }
        }
    }
}
