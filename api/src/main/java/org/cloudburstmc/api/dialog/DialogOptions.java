package org.cloudburstmc.api.dialog;

import lombok.Builder;

import java.util.Objects;

/**
 * Reactive control appearance. Presentation elements use visibility only.
 * Null options use the defaults in {@link #DEFAULT}.
 *
 * @param visible     whether the control is displayed
 * @param disabled    whether the control rejects input
 * @param description supporting text for an input
 * @param tooltip     text shown when hovering over a button
 */
@Builder
public record DialogOptions(DialogValue<Boolean> visible, DialogValue<Boolean> disabled, DialogValue<String> description, DialogValue<String> tooltip) {

    /**
     * Visible, enabled controls without supporting text or tooltips.
     */
    public static final DialogOptions DEFAULT = new DialogOptions(null, null, null, null);

    public DialogOptions {
        visible = Objects.requireNonNullElseGet(visible, () -> DialogValue.constant(true));
        disabled = Objects.requireNonNullElseGet(disabled, () -> DialogValue.constant(false));
        description = Objects.requireNonNullElseGet(description, () -> DialogValue.constant(""));
        tooltip = Objects.requireNonNullElseGet(tooltip, () -> DialogValue.constant(""));
    }
}
