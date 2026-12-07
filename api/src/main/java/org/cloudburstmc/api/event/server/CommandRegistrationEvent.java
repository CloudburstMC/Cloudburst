package org.cloudburstmc.api.event.server;

import org.cloudburstmc.api.command.Commands;

/**
 * Opens command registration. Register Brigadier command trees through the registrar.
 */
public class CommandRegistrationEvent extends RegistrationEvent<Commands> {

    public CommandRegistrationEvent(Commands commands) {
        super(commands);
    }
}
