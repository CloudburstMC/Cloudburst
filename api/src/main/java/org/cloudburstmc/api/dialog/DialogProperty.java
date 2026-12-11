package org.cloudburstmc.api.dialog;

import java.nio.charset.StandardCharsets;

/**
 * A typed property shared by controls in one dialog definition.
 * Each viewer receives independent state. Only input controls permit client writes.
 *
 * @param <T> the property's value type
 */
public final class DialogProperty<T> implements DialogValue<T> {

    private final T initialValue;

    private DialogProperty(T initialValue) {
        validate(initialValue);
        this.initialValue = initialValue;
    }

    /**
     * Creates a text property, limited to 5,000 UTF-8 bytes.
     */
    public static DialogProperty<String> text(String value) {
        return new DialogProperty<>(value);
    }

    /**
     * Creates a boolean property.
     */
    public static DialogProperty<Boolean> bool(boolean value) {
        return new DialogProperty<>(value);
    }

    /**
     * Creates a finite numeric property.
     */
    public static DialogProperty<Double> number(double value) {
        return new DialogProperty<>(value);
    }

    @Override
    public T initialValue() {
        return this.initialValue;
    }

    static void validate(Object value) {
        if (value instanceof String text) {
            if (text.getBytes(StandardCharsets.UTF_8).length > 5000) {
                throw new IllegalArgumentException("UI text exceeds 5,000 UTF-8 bytes");
            }
        } else if (!(value instanceof Boolean) && (!(value instanceof Double number) || !Double.isFinite(number))) {
            throw new IllegalArgumentException("UI values must be strings, booleans or finite doubles");
        }
    }
}
