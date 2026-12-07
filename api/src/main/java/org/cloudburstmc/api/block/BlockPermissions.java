package org.cloudburstmc.api.block;

import lombok.experimental.UtilityClass;

/**
 * Permission nodes for block interactions.
 */
@UtilityClass
public class BlockPermissions {

    /**
     * Allows modifying blocks inside the protected spawn area.
     */
    public static final String BYPASS_SPAWN_PROTECTION = "cloudburst.spawnprotection.bypass";
}
