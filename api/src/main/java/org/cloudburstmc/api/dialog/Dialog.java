package org.cloudburstmc.api.dialog;

/**
 * An immutable DDUI definition that can be shown independently to multiple players.
 */
public sealed interface Dialog permits CustomDialog, MessageDialog {

    /**
     * Returns the heading displayed at the top of the dialog.
     */
    DialogValue<String> title();
}
