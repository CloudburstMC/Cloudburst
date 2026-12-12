package org.cloudburstmc.api.event.level;

/**
 * Why a portal or its arrival platform is being created.
 */
public enum PortalCreateReason {
    /**
     * A Nether portal frame is being lit.
     */
    FIRE,
    /**
     * A destination Nether portal is being built.
     */
    NETHER_PAIR,
    /**
     * The End arrival platform is being built or repaired.
     */
    END_PLATFORM
}
