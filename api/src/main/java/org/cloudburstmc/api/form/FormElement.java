package org.cloudburstmc.api.form;

import java.util.List;
import java.util.Objects;

/**
 * An element of a custom form. Labels, headers and dividers do not accept input.
 */
public sealed interface FormElement {

    /**
     * Explanatory text without an input control.
     */
    record Label(String text) implements FormElement {
        public Label {
            Objects.requireNonNull(text, "text");
        }
    }

    /**
     * A section heading.
     */
    record Header(String text) implements FormElement {
        public Header {
            Objects.requireNonNull(text, "text");
        }
    }

    /**
     * A horizontal section divider.
     */
    record Divider() implements FormElement {
    }

    /**
     * A text field with a label, placeholder and initial value.
     */
    record Input(String text, String placeholder, String defaultValue) implements FormElement {
        public Input {
            Objects.requireNonNull(text, "text");
            Objects.requireNonNull(placeholder, "placeholder");
            Objects.requireNonNull(defaultValue, "defaultValue");
        }
    }

    /**
     * An on/off control with a label and initial state.
     */
    record Toggle(String text, boolean defaultValue) implements FormElement {
        public Toggle {
            Objects.requireNonNull(text, "text");
        }
    }

    /**
     * A choice from a nonempty list of options. The default value is a zero-based option index.
     */
    record Dropdown(String text, List<String> options, int defaultValue) implements FormElement {
        public Dropdown {
            Objects.requireNonNull(text, "text");
            options = List.copyOf(options);
            if (options.isEmpty() || defaultValue < 0 || defaultValue >= options.size()) {
                throw new IllegalArgumentException("Default option must name an available option");
            }
        }
    }

    /**
     * A slider with named steps. The default value is a zero-based index into the nonempty step list.
     */
    record StepSlider(String text, List<String> steps, int defaultValue) implements FormElement {
        public StepSlider {
            Objects.requireNonNull(text, "text");
            steps = List.copyOf(steps);
            if (steps.isEmpty() || defaultValue < 0 || defaultValue >= steps.size()) {
                throw new IllegalArgumentException("Default step must name an available step");
            }
        }
    }

    /**
     * A numeric slider with inclusive bounds and a positive step. All values must be finite,
     * the minimum must be less than the maximum, and the default must be within the range.
     */
    record Slider(String text, float min, float max, float step, float defaultValue) implements FormElement {
        public Slider {
            Objects.requireNonNull(text, "text");
            if (!Float.isFinite(min) || !Float.isFinite(max) || !Float.isFinite(step) || !Float.isFinite(defaultValue) || min >= max || step <= 0 || defaultValue < min || defaultValue > max) {
                throw new IllegalArgumentException("Slider requires a finite range, positive step and an in-range default");
            }
        }
    }
}
