package org.cloudburstmc.api.event.entity;

import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.entity.misc.DroppedItem;
import org.cloudburstmc.api.entity.projectile.Egg;
import org.cloudburstmc.api.event.player.PlayerEggThrowEvent;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EggAndDropEventTest {

    @Test
    void playerAndGeneralHatchEventsExposeTheEggAndEditableResult() {
        Player player = InterfaceProxy.create(Player.class);
        Egg egg = InterfaceProxy.create(Egg.class);
        PlayerEggThrowEvent playerEvent = new PlayerEggThrowEvent(
                player, egg, false, (byte) 0, EntityTypes.CHICKEN
        );

        playerEvent.setHatching(true);
        playerEvent.setNumHatches((byte) 2);
        playerEvent.setHatchingType(EntityTypes.COW);

        assertSame(player, playerEvent.getPlayer());
        ThrownEggHatchEvent event = new ThrownEggHatchEvent(
                playerEvent.getEgg(),
                playerEvent.isHatching(),
                playerEvent.getNumHatches(),
                playerEvent.getHatchingType()
        );

        assertSame(egg, event.getEgg());
        assertTrue(event.isHatching());
        assertEquals(2, event.getNumHatches());
        assertSame(EntityTypes.COW, event.getHatchingType());

        assertThrows(IllegalArgumentException.class, () -> event.setNumHatches((byte) -1));
        assertThrows(IllegalArgumentException.class, () -> event.setHatchingType(EntityTypes.PLAYER));
    }

    @Test
    void dropEventExposesTheSourceAndPreparedItem() {
        Entity source = InterfaceProxy.create(Entity.class);
        DroppedItem drop = InterfaceProxy.create(DroppedItem.class);
        EntityDropItemEvent event = new EntityDropItemEvent(source, drop);

        event.cancellation().cancel();

        assertSame(source, event.getEntity());
        assertSame(drop, event.getItemDrop());
        assertTrue(event.cancellation().isCancelled());
    }
}
