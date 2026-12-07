package org.cloudburstmc.api.event.block;

import com.google.common.base.Preconditions;
import org.cloudburstmc.api.entity.projectile.Projectile;
import org.cloudburstmc.api.event.entity.ProjectileHitEvent;
import org.cloudburstmc.api.util.BlockHitResult;

/**
 * Called when a projectile hits a target block, before the block puts out its signal.
 * Cancelling it keeps the block from putting out a signal.
 */
public class TargetHitEvent extends ProjectileHitEvent {

    private int signalStrength;

    public TargetHitEvent(Projectile projectile, BlockHitResult hit, int signalStrength) {
        super(projectile, hit);
        this.signalStrength = signalStrength;
    }

    /**
     * Gets the signal the block will put out.
     *
     * @return the signal strength, from 0 to 15
     */
    public int getSignalStrength() {
        return this.signalStrength;
    }

    /**
     * Changes the signal the block will put out.
     *
     * @param signalStrength the signal strength, from 0 to 15
     */
    public void setSignalStrength(int signalStrength) {
        Preconditions.checkArgument(signalStrength >= 0 && signalStrength <= 15, "Signal strength out of range (%s), must be in range [0,15]", signalStrength);
        this.signalStrength = signalStrength;
    }
}
