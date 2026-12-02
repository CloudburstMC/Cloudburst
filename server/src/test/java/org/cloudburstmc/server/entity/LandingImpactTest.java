package org.cloudburstmc.server.entity;

import org.cloudburstmc.api.block.LiquidState;
import org.cloudburstmc.api.block.LiquidTypes;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LandingImpactTest {

    @Test
    void shallowFlowingAndSourceWaterAbsorbTheWholeImpact() {
        for (int amount : new int[]{1, 4, 8}) {
            for (boolean source : new boolean[]{false, true}) {
                LiquidState fluid = InterfaceProxy.create(LiquidState.class,
                        Map.of("getType", LiquidTypes.WATER, "getAmount", amount, "isSource", source));
                LandingImpact impact = new LandingImpact(20, fluid);
                assertEquals(20, impact.travelledDistance());
                assertEquals(0, impact.transmittedDistance());
            }
        }
    }

    @Test
    void lavaDoesNotAcquireWaterLandingProtection() {
        LiquidState lava = InterfaceProxy.create(LiquidState.class, Map.of("getType", LiquidTypes.LAVA));
        assertEquals(12.5f, new LandingImpact(12.5f, lava).transmittedDistance());
    }
}
