package org.cloudburstmc.api.form;

import org.checkerframework.checker.nullness.qual.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Submitted values in element order. Indexes are zero-based and include null entries for labels,
 * headers and dividers.
 * Typed accessors throw {@link IllegalArgumentException} for non-input elements or values of another type.
 *
 * @param values the submitted values, exposed as an unmodifiable list
 */
public record CustomFormResponse(List<@Nullable Object> values) {

    public CustomFormResponse {
        values = Collections.unmodifiableList(new ArrayList<>(values));
    }

    /**
     * Returns the text submitted for the input at the given element index.
     */
    public String input(int index) {
        return this.requireValue(index, String.class);
    }

    /**
     * Returns the on/off state submitted for the toggle at the given element index.
     */
    public boolean toggle(int index) {
        return this.requireValue(index, Boolean.class);
    }

    /**
     * Returns the zero-based selection submitted for the dropdown or step slider at the given element index.
     */
    public int selection(int index) {
        return this.requireValue(index, Integer.class);
    }

    /**
     * Returns the numeric value submitted for the slider at the given element index.
     */
    public float slider(int index) {
        return this.requireValue(index, Float.class);
    }

    private <T> T requireValue(int index, Class<T> type) {
        Object value = this.values.get(index);
        if (!type.isInstance(value)) {
            throw new IllegalArgumentException("Expected " + type.getSimpleName() + " response at element " + index);
        }
        return type.cast(value);
    }
}
