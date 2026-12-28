package org.cloudburstmc.api.blockentity;

/**
 * The four poses of a copper golem statue, in interaction order.
 */
public enum CopperGolemPose {
    STANDING,
    SITTING,
    RUNNING,
    STAR;

    private static final CopperGolemPose[] POSES = values();

    /**
     * @return the numeric pose saved on statues and their items
     */
    public int getId() {
        return this.ordinal();
    }

    /**
     * @param id the saved pose number
     * @return the corresponding pose, or standing for an unknown number
     */
    public static CopperGolemPose byId(int id) {
        return id >= 0 && id < POSES.length ? POSES[id] : STANDING;
    }

    /**
     * @return the next pose, wrapping from star to standing
     */
    public CopperGolemPose next() {
        return POSES[(this.ordinal() + 1) % POSES.length];
    }
}
