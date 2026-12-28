package org.cloudburstmc.api.blockentity;

/**
 * A copper golem statue with a pose independent of its facing and oxidation.
 */
public interface CopperGolemStatue extends BlockEntity {

    /**
     * @return the current pose
     */
    CopperGolemPose getPose();

    /**
     * Sets the pose and updates the comparator output to a strength of 1 through 4.
     *
     * @param pose the new pose
     */
    void setPose(CopperGolemPose pose);
}
