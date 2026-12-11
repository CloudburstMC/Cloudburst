package org.cloudburstmc.api.dialog;

import java.util.Objects;

/**
 * An option whose numeric value need not match its position in the dropdown.
 *
 * @param label       the displayed label
 * @param value       the value selected by the client
 * @param description supporting text for this option
 */
public record DropdownItem(String label, double value, String description) {

    public DropdownItem {
        Objects.requireNonNull(label, "label");
        Objects.requireNonNull(description, "description");
        DialogProperty.validate(value);
    }
}
