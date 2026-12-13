package org.cloudburstmc.server.entity;

import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.event.entity.EntityDismountEvent;
import org.cloudburstmc.api.event.entity.EntityMountEvent;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EntityRidingEventTest {

    @Test
    void anyEntityCanParticipateInTheGenericRidingEvents() {
        Entity rider = InterfaceProxy.create(Entity.class);
        Entity mount = InterfaceProxy.create(Entity.class);
        EntityMountEvent entering = new EntityMountEvent(rider, mount);
        EntityDismountEvent leaving = new EntityDismountEvent(rider, mount, true);

        assertSame(rider, entering.getEntity());
        assertSame(mount, entering.getMount());
        assertSame(rider, leaving.getEntity());
        assertSame(mount, leaving.getDismounted());
        entering.cancellation().cancel();
        leaving.cancellation().cancel();
        assertTrue(entering.cancellation().isCancelled());
        assertTrue(leaving.cancellation().isCancelled());
    }

    @Test
    void forcedDismountsCannotBeCancelled() {
        Entity entity = InterfaceProxy.create(Entity.class);
        EntityDismountEvent event = new EntityDismountEvent(entity, entity, false);

        event.cancellation().cancel();

        assertFalse(event.isCancellable());
        assertFalse(event.cancellation().isCancelled());
    }
}
