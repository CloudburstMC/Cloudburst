package org.cloudburstmc.server.player.manager;

import com.google.inject.Injector;
import org.cloudburstmc.api.event.Listener;
import org.cloudburstmc.api.event.form.FormCloseEvent;
import org.cloudburstmc.api.event.form.ServerSettingsRequestEvent;
import org.cloudburstmc.api.form.*;
import org.cloudburstmc.api.plugin.PluginContainer;
import org.cloudburstmc.api.plugin.PluginDescription;
import org.cloudburstmc.api.plugin.PluginLoader;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.protocol.bedrock.packet.*;
import org.cloudburstmc.server.container.screen.CloudPlayerInventoryScreen;
import org.cloudburstmc.server.plugin.CloudPluginManager;
import org.cloudburstmc.server.testutil.HeadlessServer;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.cloudburstmc.server.testutil.TestPlayer;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.PathMatcher;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class ServerSettingsFormTest {

    private static final SettingsProvider PROVIDER = new SettingsProvider();
    private final List<BedrockPacket> packets = new ArrayList<>();
    private TestPlayer connection;
    private int tick;

    @BeforeAll
    static void installProvider(@TempDir Path directory) throws IOException {
        CloudPluginManager plugins = (CloudPluginManager) HeadlessServer.get().getPluginManager();
        assertTrue(plugins.registerLoader(SettingsLoader.class, new SettingsLoader()));
        try {
            Files.createFile(directory.resolve("settings.fixture"));
            plugins.loadPlugins(directory);
            assertTrue(plugins.isLoaded("serversettingsfixture"));
        } finally {
            plugins.deregisterLoader(SettingsLoader.class);
        }
    }

    @AfterAll
    static void removeProvider() {
        HeadlessServer.get().getEventManager().deregisterAllListeners(PROVIDER);
    }

    @BeforeEach
    void join() {
        this.connection = TestPlayer.join("SettingsTest", HeadlessServer.level(),
                Vector3f.from(8.5f, 80, 8.5f), this.packets::add);
        this.tick = HeadlessServer.get().getTick();
        this.packets.clear();
        PROVIDER.closed.clear();
    }

    @AfterEach
    void leave() {
        if (this.connection != null) {
            this.connection.leave();
        }
    }

    @Test
    void settingsWaitOneRealSecondAndAcceptModalFormResponses() throws InterruptedException {
        long requestedAt = System.nanoTime();
        this.receive(new ServerSettingsRequestPacket());
        this.awaitSettingsResponse();
        assertTrue(System.nanoTime() - requestedAt >= TimeUnit.SECONDS.toNanos(1));
        assertEquals(1, this.settingsPackets().size());
        assertFalse(this.packets.stream().anyMatch(ModalFormRequestPacket.class::isInstance));

        ModalFormResponsePacket response = new ModalFormResponsePacket();
        response.setFormId(this.settingsPackets().getFirst().getFormId());
        response.setFormData("[true]");
        response.setCancelReason(Optional.empty());
        this.receive(response);
        assertEquals(1, PROVIDER.closed.size());
        assertEquals(new FormResult.Submitted<>(new CustomFormResponse(List.of(true))),
                PROVIDER.closed.getFirst().getResult());
        assertNull(this.connection.getPlayer().getOpenForm());
    }

    @Test
    void settingsDoNotCloseOrWaitForThePlayerInventory() throws InterruptedException {
        CloudPlayerInventoryScreen inventory = new CloudPlayerInventoryScreen(this.connection.getPlayer());
        this.connection.getPlayer().getInventoryManager().openScreen(inventory);
        this.flush();
        this.packets.clear();
        this.receive(new ServerSettingsRequestPacket());
        this.awaitSettingsResponse();

        assertEquals(1, this.settingsPackets().size());
        assertSame(inventory, this.connection.getPlayer().getInventoryManager().getOpenContainer());
        assertFalse(this.packets.stream().anyMatch(ContainerClosePacket.class::isInstance));
    }

    @Test
    void replacedSettingsRequestsCannotSendAfterTheirDelay() throws InterruptedException {
        this.receive(new ServerSettingsRequestPacket());
        this.connection.getPlayer().showForm(SimpleForm.builder("New form").button("Continue").build());
        this.flush();
        TimeUnit.MILLISECONDS.sleep(1100);
        this.flush();

        assertTrue(this.settingsPackets().isEmpty());
        assertEquals(1, this.packets.stream().filter(ModalFormRequestPacket.class::isInstance).count());
        assertEquals(new FormResult.Closed<>(FormCloseReason.REPLACED), PROVIDER.closed.getFirst().getResult());
    }

    @Test
    void disconnectDiscardsTheDelayedSettingsResponse() {
        this.receive(new ServerSettingsRequestPacket());
        this.connection.leave();
        this.connection = null;
        assertTrue(this.settingsPackets().isEmpty());
        assertEquals(new FormResult.Closed<>(FormCloseReason.DISCONNECT), PROVIDER.closed.getFirst().getResult());
    }

    private void awaitSettingsResponse() throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (this.settingsPackets().isEmpty() && System.nanoTime() - deadline < 0) {
            TimeUnit.MILLISECONDS.sleep(10);
            this.flush();
        }
        assertFalse(this.settingsPackets().isEmpty(), "Settings response did not arrive");
    }

    private void receive(BedrockPacket packet) {
        this.connection.receive(packet);
        this.connection.tickBeforeLevels();
        this.flush();
    }

    private void flush() {
        this.connection.tickAfterLevels(++this.tick);
    }

    private List<ServerSettingsResponsePacket> settingsPackets() {
        return this.packets.stream().filter(ServerSettingsResponsePacket.class::isInstance)
                .map(ServerSettingsResponsePacket.class::cast).toList();
    }

    public static final class SettingsProvider {
        private final List<FormCloseEvent> closed = new ArrayList<>();

        @Listener
        public void settings(ServerSettingsRequestEvent event) {
            if (event.getPlayer().getName().equals("SettingsTest")) {
                event.setForm(CustomForm.builder("Settings").toggle("Enabled", false).build());
            }
        }

        @Listener
        public void closed(FormCloseEvent event) {
            if (event.getPlayer().getName().equals("SettingsTest")) {
                this.closed.add(event);
            }
        }
    }

    private static final class SettingsLoader implements PluginLoader {
        private final PluginDescription description = InterfaceProxy.create(PluginDescription.class, Map.of(
                "getId", "serversettingsfixture", "getName", "Settings fixture", "getVersion", "1",
                "getDependencies", List.of(), "getPluginLoader", this));

        @Override
        public PluginDescription loadPlugin(Path path) {
            return this.description;
        }

        @Override
        public PluginContainer createPlugin(Injector injector, PluginDescription description) {
            return InterfaceProxy.create(PluginContainer.class, Map.of("getPlugin", PROVIDER, "getDescription", description));
        }

        @Override
        public PathMatcher getPathMatcher() {
            return path -> path.getFileName().toString().equals("settings.fixture");
        }
    }
}
