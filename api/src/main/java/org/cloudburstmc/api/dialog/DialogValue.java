package org.cloudburstmc.api.dialog;

/**
 * A constant or a property whose value can change independently in each dialog session.
 *
 * @param <T> the string, boolean or double value type
 */
public sealed interface DialogValue<T> permits DialogProperty, DialogValue.Constant, DialogValue.Translated {

    /**
     * Creates an immutable value that cannot be changed by a session.
     */
    static <T> DialogValue<T> constant(T value) {
        DialogProperty.validate(value);
        return new Constant<>(value);
    }

    /**
     * Creates text resolved from a translation key by the client.
     */
    static DialogValue<String> translated(String key) {
        return new Translated(key);
    }

    /**
     * Returns the value used when a dialog session opens.
     */
    T initialValue();

    /**
     * A client-localized translation key.
     */
    record Translated(String initialValue) implements DialogValue<String> {

        public Translated {
            DialogProperty.validate(initialValue);
        }
    }

    /**
     * An immutable UI value.
     */
    record Constant<T>(T initialValue) implements DialogValue<T> {

        public Constant {
            DialogProperty.validate(initialValue);
        }
    }
}
