package org.cloudburstmc.server.entity;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.event.entity.EntityPlaceEvent;
import org.cloudburstmc.api.item.EquipmentSlot;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EntityPlaceEventTest {

    @Test
    void placementRecordsTheExplicitHand() {
        Entity entity = InterfaceProxy.create(Entity.class);
        Block block = InterfaceProxy.create(Block.class);
        for (EquipmentSlot hand : List.of(EquipmentSlot.MAIN_HAND, EquipmentSlot.OFF_HAND)) {
            EntityPlaceEvent event = new EntityPlaceEvent(entity, null, block, Direction.UP, hand);
            assertSame(hand, event.getHand());
            assertSame(entity, event.getEntity());
            assertNull(event.getPlayer());
        }

        assertThrows(IllegalArgumentException.class,
                () -> new EntityPlaceEvent(entity, null, block, Direction.UP, EquipmentSlot.HEAD));
    }
}
