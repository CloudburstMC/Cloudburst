package org.cloudburstmc.api.command;

import lombok.experimental.UtilityClass;

/**
 * Permission nodes used by the command framework.
 */
@UtilityClass
public class CommandPermissions {

    /**
     * Allows granting a higher level than the sender's own or removing a higher-level operator.
     */
    public static final String MANAGE_HIGHER_OPERATORS = "cloudburst.command.op.manage-higher-levels";

    /**
     * Allows target selectors such as {@code @a}, {@code @e}, and {@code @s} to be resolved.
     */
    public static final String TARGET_SELECTORS = "cloudburst.command.selector";

    /**
     * Allows teleport commands.
     */
    public static final String TELEPORT = "cloudburst.command.teleport";
}
