package org.cloudburstmc.server.event;

import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.entity.LivingEntity;
import org.cloudburstmc.api.event.entity.EntityTargetEvent;
import org.cloudburstmc.api.event.entity.EntityTargetLivingEntityEvent;
import org.cloudburstmc.api.event.entity.EntityTargetReason;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EntityTargetEventTest {

    @Test
    void livingTargetEventsCanBeCancelledRetargetedAndCleared() {
        Entity owner = InterfaceProxy.create(Entity.class);
        LivingEntity first = InterfaceProxy.create(LivingEntity.class);
        LivingEntity replacement = InterfaceProxy.create(LivingEntity.class);
        EntityTargetEvent event = new EntityTargetLivingEntityEvent(owner, first, EntityTargetReason.CLOSEST_PLAYER);

        event.cancellation().cancel();
        assertTrue(event.cancellation().isCancelled());
        event.setTarget(replacement);
        assertSame(replacement, event.getTarget());
        event.setTarget(InterfaceProxy.create(Entity.class));
        assertSame(replacement, event.getTarget());
        event.setTarget(null);
        assertNull(event.getTarget());
        assertSame(EntityTargetReason.CLOSEST_PLAYER, event.getReason());
    }
}
