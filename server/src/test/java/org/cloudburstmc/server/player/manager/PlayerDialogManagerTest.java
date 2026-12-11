package org.cloudburstmc.server.player.manager;

import com.google.inject.Injector;
import org.cloudburstmc.api.dialog.*;
import org.cloudburstmc.api.event.Listener;
import org.cloudburstmc.api.event.dialog.DialogActionEvent;
import org.cloudburstmc.api.event.dialog.DialogCloseEvent;
import org.cloudburstmc.api.event.dialog.DialogOpenEvent;
import org.cloudburstmc.api.event.dialog.DialogValueChangeEvent;
import org.cloudburstmc.api.form.FormCloseReason;
import org.cloudburstmc.api.form.FormResult;
import org.cloudburstmc.api.form.SimpleForm;
import org.cloudburstmc.api.plugin.PluginContainer;
import org.cloudburstmc.api.plugin.PluginDescription;
import org.cloudburstmc.api.plugin.PluginLoader;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.protocol.bedrock.data.datastore.DataStoreChange;
import org.cloudburstmc.protocol.bedrock.data.datastore.DataStoreRemoval;
import org.cloudburstmc.protocol.bedrock.data.datastore.DataStoreUpdate;
import org.cloudburstmc.protocol.bedrock.packet.*;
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
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;

class PlayerDialogManagerTest {

    private static final DialogListeners LISTENERS = new DialogListeners();
    private final List<BedrockPacket> packets = new ArrayList<>();
    private final DialogProperty<String> name = DialogProperty.text("Alex");
    private final DialogProperty<Boolean> disabled = DialogProperty.bool(false);
    private final CustomDialog dialog = CustomDialog.builder("Title")
            .element(new DialogElement.TextField(DialogValue.constant("Name"), this.name,
                    DialogOptions.builder().disabled(this.disabled).build()))
            .label(this.name).button("action", "Press").build();
    private TestPlayer connection;
    private int tick;

    @BeforeAll
    static void installListeners(@TempDir Path directory) throws IOException {
        CloudPluginManager plugins = (CloudPluginManager) HeadlessServer.get().getPluginManager();
        assertTrue(plugins.registerLoader(DialogLoader.class, new DialogLoader()));
        try {
            Files.createFile(directory.resolve("dialog.fixture"));
            plugins.loadPlugins(directory);
            assertTrue(plugins.isLoaded("dialogsfixture"));
        } finally {
            plugins.deregisterLoader(DialogLoader.class);
        }
    }

    @AfterAll
    static void removeListeners() {
        HeadlessServer.get().getEventManager().deregisterAllListeners(LISTENERS);
    }

    @BeforeEach
    void join() {
        LISTENERS.onOpen = ignored -> {};
        LISTENERS.onEdit = ignored -> {};
        LISTENERS.actions.clear();
        LISTENERS.closed.clear();
        this.connection = TestPlayer.join("DialogTest", HeadlessServer.level(),
                Vector3f.from(8.5f, 80, 8.5f), this.packets::add);
        this.tick = HeadlessServer.get().getTick();
        this.packets.clear();
    }

    @AfterEach
    void leave() {
        if (this.connection != null) {
            this.connection.leave();
        }
    }

    @Test
    void sendsDataBeforeTheDialogAndRemovesItOnClose() {
        DialogSession session = this.connection.getPlayer().showDialog(this.dialog);
        assertTrue(this.packets.isEmpty());
        this.flush();
        assertTrue(this.packets.indexOf(this.data()) < this.packets.indexOf(this.opening()));
        assertTrue(this.data().getUpdates().stream().allMatch(update -> update instanceof DataStoreChange change
                && change.getUpdateCount() == 1));
        ClientboundDataDrivenUIShowScreenPacket opening = this.opening();
        assertEquals(opening.getFormId(), opening.getDataInstanceId());
        this.packets.clear();

        this.receive(closed(opening.getFormId() + 1));
        assertFalse(session.isClosed());
        this.receive(closed(opening.getFormId()));
        assertEquals(new DialogResult(DialogCloseReason.USER_CLOSED, null), session.result().toCompletableFuture().join());
        assertTrue(this.data().getUpdates().stream().allMatch(DataStoreRemoval.class::isInstance));
        assertNull(this.connection.getPlayer().getOpenDialog());
        assertFalse(session.close());
    }

    @Test
    void editsUpdateEveryBindingAndRejectReplaysAndReadonlyWrites() {
        DialogSession session = this.connection.getPlayer().showDialog(this.dialog);
        this.flush();
        String prefix = "minecraft.custom_form_data_" + this.opening().getDataInstanceId() + ".";
        this.packets.clear();

        this.receive(update(prefix + "layout[0].text", "Steve", 2));
        assertEquals("Steve", session.get(this.name));
        assertTrue(this.data().getUpdates().stream().anyMatch(action -> action instanceof DataStoreChange change
                && change.getDataStoreName().endsWith("layout[1].text") && change.getNewValue().equals("Steve")));
        this.receive(update(prefix + "layout[0].text", "Replay", 2));
        assertEquals("Steve", session.get(this.name));
        this.receive(update(prefix + "layout[1].text", "Readonly", 3));
        assertEquals("Steve", session.get(this.name));
    }

    @Test
    void disabledControlsRejectInputAndServerUpdatesAreValidated() {
        DialogSession session = this.connection.getPlayer().showDialog(this.dialog);
        this.flush();
        String path = "minecraft.custom_form_data_" + this.opening().getDataInstanceId() + ".layout[0].text";
        session.set(this.disabled, true);
        this.receive(update(path, "Rejected", 2));
        assertEquals("Alex", session.get(this.name));
        assertThrows(IllegalArgumentException.class, () -> session.set(this.name, "x".repeat(5001)));
        assertThrows(IllegalArgumentException.class, () -> session.get(DialogProperty.text("Absent")));
        session.close();
        assertThrows(IllegalStateException.class, () -> session.set(this.name, "Closed"));
        assertEquals("Alex", session.get(this.name));
    }

    @Test
    void remembersMessageBoxSelectionUntilClientClose() {
        DialogSession session = this.connection.getPlayer().showDialog(new MessageDialog("Title", "Body", "Yes", "No"));
        this.flush();
        int id = this.opening().getFormId();
        this.receive(update("minecraft.message_box_data_" + id + ".button2.onClick", 1.0, 2));
        assertFalse(session.result().toCompletableFuture().isDone());
        this.receive(closed(id));
        assertEquals(new DialogResult(DialogCloseReason.USER_CLOSED, 2), session.result().toCompletableFuture().join());
    }

    @Test
    void rejectsUnknownVariablesAndInvalidNumericValues() {
        DialogProperty<Double> value = DialogProperty.number(5);
        DialogSession session = this.connection.getPlayer().showDialog(CustomDialog.builder("Title")
                .slider("Amount", value, 0, 10, 0.5).build());
        this.flush();
        String path = "minecraft.custom_form_data_" + this.opening().getFormId() + ".layout[0].value";
        this.receive(update("unknown.variable", 6.0, 2));
        this.receive(update(path, Double.NaN, 2));
        assertEquals(5.0, session.get(value));
        this.receive(update(path, 11.0, 4));
        assertEquals(5.0, session.get(value));
        assertThrows(IllegalArgumentException.class, () -> session.set(value, -1.0));
    }

    @Test
    void busyRequestsDoNotReplaceTheActiveSessionOrLegacyForm() {
        DialogSession first = this.connection.getPlayer().showDialog(this.dialog);
        DialogSession second = this.connection.getPlayer().showDialog(this.dialog);
        assertEquals(DialogCloseReason.USER_BUSY, second.result().toCompletableFuture().join().reason());
        assertSame(first, this.connection.getPlayer().getOpenDialog());
        assertEquals(new FormResult.Closed<>(FormCloseReason.USER_BUSY), this.connection.getPlayer()
                .showForm(SimpleForm.builder("Legacy").button("One").build()).toCompletableFuture().join());
        first.close();
        this.connection.getPlayer().showForm(SimpleForm.builder("Legacy").button("One").build());
        DialogSession rejected = this.connection.getPlayer().showDialog(this.dialog);
        assertEquals(DialogCloseReason.USER_BUSY, rejected.result().toCompletableFuture().join().reason());
    }

    @Test
    void sharesDefinitionsButNotViewerValues() {
        DialogSession first = this.connection.getPlayer().showDialog(this.dialog);
        TestPlayer other = TestPlayer.join("OtherDialogTest", HeadlessServer.level(),
                Vector3f.from(9.5f, 80, 8.5f), ignored -> {});
        try {
            DialogSession second = other.getPlayer().showDialog(this.dialog);
            first.set(this.name, "Independent");
            assertEquals("Alex", second.get(this.name));
            assertSame(first.getDialog(), second.getDialog());
        } finally {
            other.leave();
        }
    }

    @Test
    void disconnectEndsTheSessionWithoutClosePackets() {
        DialogSession session = this.connection.getPlayer().showDialog(this.dialog);
        this.flush();
        this.packets.clear();
        this.connection.leave();
        this.connection = null;
        assertEquals(DialogCloseReason.DISCONNECT, session.result().toCompletableFuture().join().reason());
        assertFalse(this.packets.stream().anyMatch(ClientboundDataDrivenUICloseScreenPacket.class::isInstance));
    }

    @Test
    void cancelledOpenFiresCloseOnceWithoutSendingData() {
        LISTENERS.onOpen = event -> event.cancellation().cancel();
        DialogSession session = this.connection.getPlayer().showDialog(this.dialog);
        this.flush();

        DialogResult expected = new DialogResult(DialogCloseReason.CANCELLED, null);
        assertEquals(expected, session.result().toCompletableFuture().join());
        assertTrue(session.isClosed());
        assertNull(this.connection.getPlayer().getOpenDialog());
        assertFalse(session.close());
        this.flush();

        assertEquals(List.of(expected), LISTENERS.closed);
        List<BedrockPacket> dialogPackets = this.packets.stream()
                .filter(packet -> packet instanceof ClientboundDataStorePacket
                        || packet instanceof ClientboundDataDrivenUIShowScreenPacket
                        || packet instanceof ClientboundDataDrivenUICloseScreenPacket
                        || packet instanceof ClientboundDataDrivenUIReloadPacket)
                .toList();
        assertEquals(List.of(), dialogPackets);
    }

    @Test
    void repeatedActionsAreDeliveredButReplayDoesNotRepeatThem() {
        DialogSession session = this.connection.getPlayer().showDialog(this.dialog);
        this.flush();
        String path = "minecraft.custom_form_data_" + this.opening().getFormId() + ".layout[2].onClick";
        this.receive(update(path, 1.0, 2));
        this.receive(update(path, 2.0, 3));
        this.receive(update(path, 2.0, 3));
        assertEquals(List.of("action", "action"), LISTENERS.actions);
        assertFalse(session.isClosed());
    }

    @Test
    void cancellationAndReentrantWritesPreserveServerState() {
        DialogSession session = this.connection.getPlayer().showDialog(this.dialog);
        this.flush();
        String path = "minecraft.custom_form_data_" + this.opening().getFormId() + ".layout[0].text";
        LISTENERS.onEdit = event -> event.cancellation().cancel();
        this.receive(update(path, "Cancelled", 2));
        assertEquals("Alex", session.get(this.name));

        LISTENERS.onEdit = event -> event.getSession().set(this.name, "Server choice");
        this.receive(update(path, "Client choice", 4));
        assertEquals("Server choice", session.get(this.name));
        assertEquals("Server choice", ((DataStoreChange) this.data().getUpdates().getFirst()).getNewValue());
    }

    private void receive(BedrockPacket packet) {
        this.connection.receive(packet);
        this.connection.tickBeforeLevels();
        this.flush();
    }

    private void flush() {
        this.connection.tickAfterLevels(++this.tick);
    }

    private ClientboundDataDrivenUIShowScreenPacket opening() {
        return this.packets.stream().filter(ClientboundDataDrivenUIShowScreenPacket.class::isInstance)
                .map(ClientboundDataDrivenUIShowScreenPacket.class::cast).findFirst().orElseThrow();
    }

    private ClientboundDataStorePacket data() {
        return this.packets.stream().filter(ClientboundDataStorePacket.class::isInstance)
                .map(ClientboundDataStorePacket.class::cast).reduce((first, second) -> second).orElseThrow();
    }

    private static ServerboundDataStorePacket update(String path, Object value, int count) {
        DataStoreUpdate update = new DataStoreUpdate();
        update.setDataStoreName(path);
        update.setData(value);
        update.setUpdateCount(count);
        ServerboundDataStorePacket packet = new ServerboundDataStorePacket();
        packet.setUpdate(update);
        return packet;
    }

    private static ServerboundDataDrivenScreenClosedPacket closed(int id) {
        ServerboundDataDrivenScreenClosedPacket packet = new ServerboundDataDrivenScreenClosedPacket();
        packet.setFormId(id);
        packet.setCloseReason(ServerboundDataDrivenScreenClosedPacket.CloseReason.CLIENT_CANCELED);
        return packet;
    }

    public static final class DialogListeners {
        private Consumer<DialogOpenEvent> onOpen = ignored -> {};
        private Consumer<DialogValueChangeEvent<?>> onEdit = ignored -> {};
        private final List<String> actions = new ArrayList<>();
        private final List<DialogResult> closed = new ArrayList<>();

        @Listener
        public void opened(DialogOpenEvent event) {
            if (event.getPlayer().getName().equals("DialogTest")) {
                this.onOpen.accept(event);
            }
        }

        @Listener
        public void edited(DialogValueChangeEvent<?> event) {
            if (event.getPlayer().getName().equals("DialogTest")) {
                this.onEdit.accept(event);
            }
        }

        @Listener
        public void acted(DialogActionEvent event) {
            if (event.getPlayer().getName().equals("DialogTest")) {
                this.actions.add(event.getAction());
            }
        }

        @Listener
        public void closed(DialogCloseEvent event) {
            if (event.getPlayer().getName().equals("DialogTest")) {
                this.closed.add(event.getResult());
            }
        }
    }

    private static final class DialogLoader implements PluginLoader {
        private final PluginDescription description = InterfaceProxy.create(PluginDescription.class, Map.of(
                "getId", "dialogsfixture", "getName", "Screens fixture", "getVersion", "1",
                "getDependencies", List.of(), "getPluginLoader", this));

        @Override
        public PluginDescription loadPlugin(Path path) {
            return this.description;
        }

        @Override
        public PluginContainer createPlugin(Injector injector, PluginDescription description) {
            return InterfaceProxy.create(PluginContainer.class, Map.of("getPlugin", LISTENERS, "getDescription", description));
        }

        @Override
        public PathMatcher getPathMatcher() {
            return path -> path.getFileName().toString().equals("dialog.fixture");
        }
    }
}
