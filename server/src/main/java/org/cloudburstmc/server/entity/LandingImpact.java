package org.cloudburstmc.server.entity;

import org.cloudburstmc.api.block.LiquidState;
import org.cloudburstmc.api.block.LiquidTypes;

/**
 * A landing: the distance fallen and the fluid, if any, that softens it.
 */
public record LandingImpact(float travelledDistance, LiquidState fluid) {

    public float transmittedDistance() {
        return fluid.getType().isSameFamily(LiquidTypes.WATER) ? 0 : travelledDistance;
    }
}
