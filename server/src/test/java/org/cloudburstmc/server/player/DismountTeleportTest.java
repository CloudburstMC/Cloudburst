package org.cloudburstmc.server.player;

import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockStates;
import org.cloudburstmc.api.entity.EntityType;
import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.event.entity.TeleportCause;
import org.cloudburstmc.api.event.player.PlayerTeleportEvent;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.protocol.bedrock.BedrockServerSession;
import org.cloudburstmc.server.entity.CloudEntity;
import org.cloudburstmc.server.entity.TeleportRequestResult;
import org.cloudburstmc.server.entity.misc.EntityCushion;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.registry.CloudEntityRegistry;
import org.cloudburstmc.server.testutil.HeadlessServer;
import org.cloudburstmc.server.testutil.TestPlayer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;

class DismountTeleportTest {

    private static final Vector3i FLOOR = Vector3i.from(14, 79, 14);

    private CloudLevel level;
    private BlockState previous;
    private TestPlayer connection;
    private EventPlayer player;
    private EntityCushion cushion;

    @BeforeEach
    void mount() {
        this.level = HeadlessServer.level();
        this.connection = TestPlayer.join("DismountEvents", this.level, Vector3f.from(14.5f, 80, 13.5f),
                _ -> {}, EventPlayer::new);
        this.player = (EventPlayer) this.connection.getPlayer();
        this.previous = this.level.getBlockState(FLOOR);
        this.level.setBlockState(FLOOR, BlockStates.STONE, BlockUpdateFlags.CLIENTS | BlockUpdateFlags.SKIP_ALL_SIDE_EFFECTS);
        this.cushion = (EntityCushion) CloudEntityRegistry.get().create(EntityTypes.CUSHION,
                Location.from(Vector3f.from(14.5f, 80, 14.5f), this.level));
        assertTrue(this.cushion.spawnOnSurface());
        assertTrue(this.player.mount(this.cushion));
    }

    @AfterEach
    void cleanup() {
        if (this.cushion != null) {
            this.cushion.close();
        }

        if (this.connection != null) {
            this.connection.leave();
        }

        if (this.previous != null) {
            this.level.setBlockState(FLOOR, this.previous, BlockUpdateFlags.CLIENTS | BlockUpdateFlags.SKIP_ALL_SIDE_EFFECTS);
        }
    }

    @Test
    void cancellationKeepsTheLocationWithoutRestoringTheMount() {
        Vector3f before = this.player.getPosition();
        this.player.response = event -> event.cancellation().cancel();

        assertTrue(this.player.dismount(this.cushion));

        assertNull(this.player.getVehicle());
        assertTrue(this.cushion.getPassengers().isEmpty());
        assertEquals(before, this.player.getPosition());
        assertEquals(1, this.player.requests.size());
        PlayerTeleportEvent event = this.player.requests.getFirst();
        assertSame(TeleportCause.DISMOUNT, event.getCause());
        assertEquals(before, event.getFrom().getPosition());
        assertEquals(80.274f, event.getTo().getY(), 0.00001f);
    }

    @Test
    void aChangedDestinationIsUsedWithoutDiscardingMotion() {
        Vector3f destination = Vector3f.from(16.5f, 81, 14.5f);
        Vector3f motion = Vector3f.from(0.1f, 0.2f, 0.3f);
        this.player.setMotion(motion);
        this.player.response = event -> {
            assertNull(this.player.getVehicle());
            event.setTo(Location.from(destination, 45, 10, this.level));
        };

        assertTrue(this.player.dismount(this.cushion));

        assertEquals(destination, this.player.getPosition());
        assertEquals(motion, this.player.getMotion());
        assertEquals(45f, this.player.getYaw());
        assertEquals(10f, this.player.getPitch());
        assertEquals(1, this.player.requests.size());
        assertSame(TeleportCause.DISMOUNT, this.player.requests.getFirst().getCause());
    }

    @Test
    void cancellationUsesTheChangedStartingLocation() {
        Location replacement = Location.from(Vector3f.from(15.5f, 81, 14.5f), 30, 5, this.level);
        this.player.response = event -> {
            event.setFrom(replacement);
            event.cancellation().cancel();
        };

        assertTrue(this.player.dismount(this.cushion));

        assertNull(this.player.getVehicle());
        assertEquals(replacement, this.player.getLocation());
        assertEquals(1, this.player.requests.size());
    }

    @Test
    void vehiclesUseTheSameDismountTeleportRequest() {
        assertTrue(this.player.dismount(this.cushion));

        for (EntityType<?> type : List.of(EntityTypes.BOAT, EntityTypes.MINECART)) {
            this.player.requests.clear();
            CloudEntity vehicle = (CloudEntity) CloudEntityRegistry.get().create(type,
                    Location.from(Vector3f.from(14.5f, 80, 14.5f), this.level));
            try {
                assertTrue(vehicle.spawn());
                assertTrue(this.player.mount(vehicle));

                assertTrue(this.player.dismount(vehicle));

                assertNull(this.player.getVehicle());
                assertEquals(1, this.player.requests.size());
                assertSame(TeleportCause.DISMOUNT, this.player.requests.getFirst().getCause());
            } finally {
                vehicle.close();
            }
        }
    }

    private static class EventPlayer extends CloudPlayer {

        private final List<PlayerTeleportEvent> requests = new ArrayList<>();
        private Consumer<PlayerTeleportEvent> response = _ -> {};

        private EventPlayer(BedrockServerSession session, AuthenticatedPlayerData data) {
            super(session, data);
        }

        @Override
        protected TeleportRequestResult requestTeleportDestination(Location from, Location to, TeleportCause cause) {
            if (cause != TeleportCause.DISMOUNT) {
                return super.requestTeleportDestination(from, to, cause);
            }

            PlayerTeleportEvent event = new PlayerTeleportEvent(this, from, to, cause);
            this.requests.add(event);
            this.response.accept(event);
            boolean cancelled = event.cancellation().isCancelled();
            return new TeleportRequestResult(cancelled ? event.getFrom() : event.getTo(), cancelled);
        }
    }
}
