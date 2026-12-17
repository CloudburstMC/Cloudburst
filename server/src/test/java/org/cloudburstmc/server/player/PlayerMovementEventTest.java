package org.cloudburstmc.server.player;

import org.cloudburstmc.api.event.entity.TeleportCause;
import org.cloudburstmc.api.event.player.PlayerMoveEvent;
import org.cloudburstmc.api.event.player.PlayerTeleportEvent;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PlayerMovementEventTest {

    @Test
    void teleportEventsAreNotMovement() {
        Player player = InterfaceProxy.create(Player.class);
        Level level = InterfaceProxy.create(Level.class);
        Location from = Location.from(Vector3f.ZERO, level);
        Location to = Location.from(Vector3f.ONE, level);
        PlayerTeleportEvent teleport = new PlayerTeleportEvent(player, from, to, TeleportCause.DISMOUNT);
        Location replacement = Location.from(Vector3f.from(2, 3, 4), level);

        teleport.setFrom(replacement);
        teleport.setTo(from);
        teleport.cancellation().cancel();

        assertFalse(PlayerMoveEvent.class.isAssignableFrom(PlayerTeleportEvent.class));
        assertSame(replacement, teleport.getFrom());
        assertSame(from, teleport.getTo());
        assertTrue(teleport.cancellation().isCancelled());
        assertSame(TeleportCause.DISMOUNT, teleport.getCause());
        assertThrows(NullPointerException.class, () -> teleport.setTo(null));
    }

    @Test
    void changeQueriesDistinguishPositionBlocksLevelAndOrientation() {
        Player player = InterfaceProxy.create(Player.class);
        Level level = InterfaceProxy.create(Level.class);
        Location from = Location.from(Vector3f.from(-0.1f, 64, 0), level);
        PlayerMoveEvent event = new PlayerMoveEvent(player, from,
                Location.from(Vector3f.from(-0.9f, 64, 0), 90, 0, level));

        assertTrue(event.hasChangedPosition());
        assertFalse(event.hasChangedBlock());
        assertTrue(event.hasChangedOrientation());

        event.setTo(Location.from(Vector3f.from(0.1f, 64, 0), level));
        assertTrue(event.hasExplicitlyChangedBlock());

        event.setTo(Location.from(from.getPosition(), InterfaceProxy.create(Level.class)));
        assertTrue(event.hasChangedPosition());
        assertTrue(event.hasChangedBlock());
        assertFalse(event.hasExplicitlyChangedPosition());
        assertFalse(event.hasExplicitlyChangedBlock());
        assertFalse(event.hasChangedOrientation());
    }
}
