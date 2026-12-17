package org.cloudburstmc.server.player;

import com.google.inject.Injector;
import org.cloudburstmc.api.event.Listener;
import org.cloudburstmc.api.event.player.PlayerClientLoadedWorldEvent;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.level.chunk.Chunk;
import org.cloudburstmc.api.plugin.PluginContainer;
import org.cloudburstmc.api.plugin.PluginDescription;
import org.cloudburstmc.api.plugin.PluginLoader;
import org.cloudburstmc.math.vector.Vector2i;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.level.chunk.system.LevelChunkSystem;
import org.cloudburstmc.server.plugin.CloudPluginManager;
import org.cloudburstmc.server.testutil.HeadlessServer;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.cloudburstmc.server.testutil.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.PathMatcher;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.locks.LockSupport;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.*;

class PlayerArrivalTest {

    private static final Vector3f ORIGIN = Vector3f.from(8.5f, 80, 8.5f);
    private static final long TIMEOUT_NANOS = 30_000_000_000L;
    private static final long TICK_NANOS = 50_000_000L;
    private static final LoadedListener LISTENER = new LoadedListener();

    @BeforeAll
    static void installListener(@TempDir Path directory) throws IOException {
        CloudPluginManager plugins = (CloudPluginManager) HeadlessServer.get().getPluginManager();
        assertTrue(plugins.registerLoader(ArrivalLoader.class, new ArrivalLoader()));
        try {
            Files.createFile(directory.resolve("arrival.fixture"));
            plugins.loadPlugins(directory);
            assertTrue(plugins.isLoaded("arrivalfixture"));
        } finally {
            plugins.deregisterLoader(ArrivalLoader.class);
        }
    }

    @AfterAll
    static void removeListener() {
        HeadlessServer.get().getEventManager().deregisterAllListeners(LISTENER);
    }

    @Test
    void preloadedChunksAreLoadedWhenThePreloadCompletes() {
        CloudLevel level = HeadlessServer.level();
        int centreX = 250;
        int centreZ = -250;

        CompletableFuture<Void> preload = level.preloadChunks(centreX, centreZ, 2);
        await(level, preload::isDone, "finish preloading");

        assertFalse(preload.isCompletedExceptionally());
        assertAreaLoaded(level, centreX, centreZ, 2);
    }

    @Test
    void preloadRejectsRadiiOutsideItsRange() {
        CloudLevel level = HeadlessServer.level();

        assertThrows(IllegalArgumentException.class, () -> level.preloadChunks(0, 0, -1));
        assertThrows(IllegalArgumentException.class,
                () -> level.preloadChunks(0, 0, LevelChunkSystem.MAX_PRELOAD_RADIUS + 1));
    }

    @Test
    void pluginTicketsKeepChunksUntilTheirPluginRemovesThem() {
        CloudLevel level = HeadlessServer.level();
        PluginContainer plugin = InterfaceProxy.create(PluginContainer.class);
        PluginContainer other = InterfaceProxy.create(PluginContainer.class);

        assertTrue(level.addPluginChunkTicket(-300, 300, plugin));
        assertFalse(level.addPluginChunkTicket(-300, 300, plugin));
        assertTrue(level.addPluginChunkTicket(-300, 300, other));
        assertTrue(level.addPluginChunkTicket(-301, 300, plugin));
        assertEquals(Set.of(plugin, other), level.getPluginChunkTickets(-300, 300));

        assertEquals(Map.of(plugin, Set.of(Vector2i.from(-300, 300), Vector2i.from(-301, 300)),
                other, Set.of(Vector2i.from(-300, 300))), level.getPluginChunkTickets());

        assertTrue(level.removePluginChunkTicket(-300, 300, other));
        assertFalse(level.removePluginChunkTicket(-300, 300, other));
        assertEquals(Set.of(plugin), level.getPluginChunkTickets(-300, 300));

        level.removePluginChunkTickets(plugin);
        assertEquals(Set.of(), level.getPluginChunkTickets(-300, 300));
        assertEquals(Set.of(), level.getPluginChunkTickets(-301, 300));
        assertEquals(Map.of(), level.getPluginChunkTickets());
    }

    @Test
    void pluginTicketsLoadTheirChunk() {
        CloudLevel level = HeadlessServer.level();
        PluginContainer plugin = InterfaceProxy.create(PluginContainer.class);
        try {
            assertTrue(level.addPluginChunkTicket(-320, 320, plugin));
            CompletableFuture<?> chunk = level.getChunkFuture(-320, 320);
            await(level, chunk::isDone, "load the ticketed chunk");

            Chunk loaded = level.getLoadedChunk(-320, 320);
            assertNotNull(loaded);
            assertEquals(Set.of(plugin), loaded.getPluginChunkTickets());
            assertTrue(loaded.removePluginChunkTicket(plugin));
            assertTrue(loaded.addPluginChunkTicket(plugin));
        } finally {
            level.removePluginChunkTickets(plugin);
        }
    }

    @Test
    void asyncTeleportMovesThePlayerOnceTheArrivalAreaHasLoaded() {
        CloudLevel level = HeadlessServer.level();
        TestPlayer connection = TestPlayer.join("ArrivalAsync", level, ORIGIN);
        try {
            CloudPlayer player = connection.getPlayer();
            Vector3f destination = Vector3f.from(6000.5f, 80, 6000.5f);

            CompletableFuture<Boolean> teleport = player.teleportAsync(Location.from(destination, level));
            await(level, teleport::isDone, "finish the asynchronous teleport");

            assertTrue(teleport.join());
            assertEquals(destination, player.getPosition());
            int radius = player.getChunkLoader().getArrivalRadius(level);
            assertTrue(radius > 0, "players preload more than the chunk they land in");
            assertAreaLoaded(level, destination.getFloorX() >> 4, destination.getFloorZ() >> 4, radius);
        } finally {
            connection.leave();
        }
    }

    @Test
    void asyncTeleportToAnInvalidLocationFailsWithoutMoving() {
        CloudLevel level = HeadlessServer.level();
        TestPlayer connection = TestPlayer.join("ArrivalInvalid", level, ORIGIN);
        try {
            CloudPlayer player = connection.getPlayer();
            Vector3f before = player.getPosition();

            CompletableFuture<Boolean> teleport = player.teleportAsync(
                    Location.from(Vector3f.from(Float.NaN, 80, 0), level));

            assertTrue(teleport.isDone());
            assertFalse(teleport.join());
            assertEquals(before, player.getPosition());
        } finally {
            connection.leave();
        }
    }

    @Test
    void loadedEventFiresOnceTheArrivalAreaHasBeenSent() {
        CloudLevel level = HeadlessServer.level();
        TestPlayer connection = TestPlayer.join("ArrivalLoad", level, ORIGIN);
        try {
            CloudPlayer player = connection.getPlayer();
            int[] tick = {HeadlessServer.get().getTick()};
            tickUntil(connection, level, tick, () -> LISTENER.loaded(player) == 1, "finish loading after joining");

            Vector3f destination = Vector3f.from(-6000.5f, 80, 3000.5f);
            assertTrue(player.teleport(Location.from(destination, level)));

            tickUntil(connection, level, tick, () -> {
                player.acknowledgeTeleport(destination);
                return LISTENER.loaded(player) == 2;
            }, "finish loading after the teleport");

            assertFalse(LISTENER.timedOut(player), "the arrival area loaded before the timeout");
            assertFalse(player.getChunkLoader().isArriving());
            assertTrue(player.isChunkSent(destination.getFloorX() >> 4, destination.getFloorZ() >> 4));
        } finally {
            connection.leave();
        }
    }

    private static void assertAreaLoaded(CloudLevel level, int centreX, int centreZ, int radius) {
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (dx * dx + dz * dz <= radius * radius) {
                    assertNotNull(level.getLoadedChunk(centreX + dx, centreZ + dz),
                            "chunk " + (centreX + dx) + ", " + (centreZ + dz) + " is loaded");
                }
            }
        }
    }

    private static void await(CloudLevel level, BooleanSupplier done, String step) {
        long deadline = System.nanoTime() + TIMEOUT_NANOS;
        while (!done.getAsBoolean()) {
            if (System.nanoTime() > deadline) {
                fail("Did not " + step + " in time");
            }
            level.promoteReadyChunks();
            Thread.onSpinWait();
        }
    }

    /**
     * Runs server ticks for the player at the real tick rate, so tick-counted timeouts match wall-clock loading.
     */
    private static void tickUntil(TestPlayer connection, CloudLevel level, int[] tick, BooleanSupplier done,
                                  String step) {
        long deadline = System.nanoTime() + TIMEOUT_NANOS;
        while (!done.getAsBoolean()) {
            if (System.nanoTime() > deadline) {
                fail("Did not " + step + " in time");
            }
            connection.tickBeforeLevels();
            level.promoteReadyChunks();
            connection.tickAfterLevels(++tick[0]);
            LockSupport.parkNanos(TICK_NANOS);
        }
    }

    /**
     * Records the loaded event for every player.
     */
    public static final class LoadedListener {

        private final List<PlayerClientLoadedWorldEvent> events = new ArrayList<>();

        @Listener
        public void loaded(PlayerClientLoadedWorldEvent event) {
            this.events.add(event);
        }

        private long loaded(CloudPlayer player) {
            return this.events.stream().filter(event -> event.getPlayer() == player).count();
        }

        private boolean timedOut(CloudPlayer player) {
            return this.events.stream().anyMatch(event -> event.getPlayer() == player && event.isTimeout());
        }
    }

    /**
     * Loads {@link #LISTENER} as a plugin, so it receives events from the running server.
     */
    private static final class ArrivalLoader implements PluginLoader {

        private final PluginDescription description = InterfaceProxy.create(PluginDescription.class, Map.of(
                "getId", "arrivalfixture", "getName", "Arrival fixture", "getVersion", "1",
                "getDependencies", List.of(), "getPluginLoader", this));

        @Override
        public PluginDescription loadPlugin(Path path) {
            return this.description;
        }

        @Override
        public PluginContainer createPlugin(Injector injector, PluginDescription description) {
            return InterfaceProxy.create(PluginContainer.class, Map.of("getPlugin", LISTENER, "getDescription", description));
        }

        @Override
        public PathMatcher getPathMatcher() {
            return path -> path.getFileName().toString().equals("arrival.fixture");
        }
    }
}
