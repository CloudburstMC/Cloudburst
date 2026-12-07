package org.cloudburstmc.api.blockentity;

/**
 * The arm of a piston base.
 */
public interface Piston extends BlockEntity {

    /**
     * Checks whether the piston pulls blocks back when it retracts.
     *
     * @return whether the piston is sticky
     */
    boolean isSticky();

    /**
     * Checks whether the arm is out or moving out.
     *
     * @return whether the piston is extended
     */
    boolean isExtended();
}
