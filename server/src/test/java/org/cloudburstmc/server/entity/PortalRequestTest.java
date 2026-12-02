package org.cloudburstmc.server.entity;

import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.event.entity.EntityPortalRequestEvent;
import org.cloudburstmc.api.event.entity.PortalType;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PortalRequestTest {

    private static final Vector3i PORTAL = Vector3i.from(12, 40, -30);

    @Test
    void rejectedRequestsKeepCooldownUntouchedAndDispatchExactlyOncePerPortal() {
        PortalEntity entity = new PortalEntity();
        assertFalse(entity.enterNetherPortal(PORTAL));
        entity.enterEndPortal(PORTAL);
        entity.enterEndGateway(PORTAL);
        assertEquals(List.of(PortalType.NETHER, PortalType.END, PortalType.END_GATEWAY), entity.requests);
        assertEquals(0, entity.getPortalCooldown());
    }

    @Test
    void endPortalsRejectExistingCooldownAndDeadEntitiesBeforeDispatch() {
        PortalEntity entity = new PortalEntity();
        entity.setPortalCooldown(20);
        entity.enterEndPortal(PORTAL);
        entity.enterEndGateway(PORTAL);
        assertTrue(entity.requests.isEmpty());
        assertEquals(20, entity.getPortalCooldown());

        entity.setPortalCooldown(0);
        entity.alive = false;
        entity.enterEndPortal(PORTAL);
        entity.enterEndGateway(PORTAL);
        assertTrue(entity.requests.isEmpty());
    }

    @Test
    void requestCapturesImmutablePortalContact() {
        PortalEntity entity = new PortalEntity();
        Location location = Location.from(PORTAL, InterfaceProxy.create(Level.class));
        EntityPortalRequestEvent request = new EntityPortalRequestEvent(entity, location, PortalType.END);
        entity.position = PORTAL.add(4, 0, 0).toFloat();
        assertSame(location, request.getLocation());
        assertEquals(PORTAL.toFloat(), request.getLocation().getPosition());
        assertEquals(PortalType.END, request.getPortalType());
        assertSame(entity, request.getEntity());
    }

    private static final class PortalEntity extends CloudEntity {

        private final List<PortalType> requests = new ArrayList<>();
        private boolean alive = true;

        private PortalEntity() {
            super(EntityTypes.PIG, Location.from(InterfaceProxy.create(Level.class)));
        }

        @Override
        public boolean isAlive() {
            return alive;
        }

        @Override
        protected boolean requestPortalEntry(Vector3i position, PortalType type) {
            assertEquals(PORTAL, position);
            this.requests.add(type);
            return false;
        }
    }
}
