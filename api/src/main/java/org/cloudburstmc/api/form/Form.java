package org.cloudburstmc.api.form;

/**
 * An immutable form that can be shown independently to multiple players.
 * Text is sent unchanged to the client.
 *
 * @param <R> the submitted response type
 */
public sealed interface Form<R> permits SimpleForm, ModalForm, CustomForm {

    /**
     * Returns the heading displayed for this form.
     */
    String title();
}
