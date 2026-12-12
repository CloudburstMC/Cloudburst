package org.cloudburstmc.server.player.manager;

import com.google.inject.Injector;
import net.kyori.adventure.text.Component;
import org.cloudburstmc.api.dialog.CustomDialog;
import org.cloudburstmc.api.dialog.DialogCloseReason;
import org.cloudburstmc.api.dialog.DialogResult;
import org.cloudburstmc.api.dialog.DialogSession;
import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.event.Listener;
import org.cloudburstmc.api.event.inventory.InventoryCloseEvent;
import org.cloudburstmc.api.event.inventory.InventoryOpenEvent;
import org.cloudburstmc.api.event.player.PlayerQuitEvent;
import org.cloudburstmc.api.form.FormCloseReason;
import org.cloudburstmc.api.form.FormResult;
import org.cloudburstmc.api.form.SimpleForm;
import org.cloudburstmc.api.inventory.VirtualInventory;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.npc.dialogue.NpcDialogue;
import org.cloudburstmc.api.npc.dialogue.NpcDialogueCloseReason;
import org.cloudburstmc.api.npc.dialogue.NpcDialogueResult;
import org.cloudburstmc.api.npc.dialogue.NpcDialogueSession;
import org.cloudburstmc.api.plugin.PluginContainer;
import org.cloudburstmc.api.plugin.PluginDescription;
import org.cloudburstmc.api.plugin.PluginLoader;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.protocol.bedrock.data.datastore.DataStoreRemoval;
import org.cloudburstmc.protocol.bedrock.packet.*;
import org.cloudburstmc.server.entity.misc.EntityNpc;
import org.cloudburstmc.server.event.server.PlayerPacketSendEvent;
import org.cloudburstmc.server.inventory.view.CloudPlayerInventoryView;
import org.cloudburstmc.server.player.CloudPlayer;
import org.cloudburstmc.server.plugin.CloudPluginManager;
import org.cloudburstmc.server.registry.CloudEntityRegistry;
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
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;

class PlayerUiLifecycleTest {

    private static final Vector3f POSITION = Vector3f.from(8.5f, 80, 8.5f);
    private static final UiListeners LISTENERS = new UiListeners();
    private static final SimpleForm FORM = SimpleForm.builder("Menu").button("Continue").build();
    private static final CustomDialog DIALOG = CustomDialog.builder("Menu").label("Hello").build();
    private static final NpcDialogue DIALOGUE = NpcDialogue.builder("test:lifecycle", "Guide").build();

    private final List<BedrockPacket> packets = new ArrayList<>();
    private TestPlayer connection;
    private EntityNpc npc;
    private int tick;

    @BeforeAll
    static void installListeners(@TempDir Path directory) throws IOException {
        CloudPluginManager plugins = (CloudPluginManager) HeadlessServer.get().getPluginManager();
        assertTrue(plugins.registerLoader(UiLoader.class, new UiLoader()));
        try {
            Files.createFile(directory.resolve("ui-lifecycle.fixture"));
            plugins.loadPlugins(directory);
            assertTrue(plugins.isLoaded("uilifecyclefixture"));
        } finally {
            plugins.deregisterLoader(UiLoader.class);
        }
    }

    @AfterAll
    static void removeListeners() {
        HeadlessServer.get().getEventManager().deregisterAllListeners(LISTENERS);
    }

    @BeforeEach
    void join() {
        LISTENERS.onOpen = ignored -> {};
        LISTENERS.onClose = ignored -> {};
        LISTENERS.onSend = ignored -> {};
        LISTENERS.onQuit = ignored -> {};
        this.connection = TestPlayer.join("UiLifecycleTest", HeadlessServer.level(), POSITION, this.packets::add);
        this.npc = (EntityNpc) CloudEntityRegistry.get().create(EntityTypes.NPC,
                Location.from(POSITION.add(1, 0, 0), HeadlessServer.level()));
        assertTrue(this.npc.spawn());
        this.npc.spawnTo(this.player());
        this.tick = HeadlessServer.get().getTick();
        this.packets.clear();
    }

    @AfterEach
    void leave() {
        LISTENERS.onOpen = ignored -> {};
        LISTENERS.onClose = ignored -> {};
        LISTENERS.onSend = ignored -> {};
        LISTENERS.onQuit = ignored -> {};
        if (this.npc != null) {
            this.npc.close();
        }
        if (this.connection != null) {
            this.connection.leave();
        }
    }

    @Test
    void inventoryOpenEventCannotOpenCompetingScreens() {
        List<Object> results = new ArrayList<>();
        LISTENERS.onOpen = event -> {
            results.add(this.player().showForm(FORM).toCompletableFuture().getNow(null));
            results.add(this.player().showDialog(DIALOG).result().toCompletableFuture().getNow(null));
            results.add(this.player().showNpcDialogue(this.npc, DIALOGUE).result().toCompletableFuture().getNow(null));
        };

        VirtualInventory inventory = this.inventory();
        inventory.open(this.player());
        assertEquals(3, results.size());
        assertEquals(new FormResult.Closed<>(FormCloseReason.USER_BUSY), results.get(0));
        assertEquals(DialogCloseReason.USER_BUSY,
                assertInstanceOf(DialogResult.class, results.get(1)).reason());
        assertEquals(NpcDialogueCloseReason.USER_BUSY,
                assertInstanceOf(NpcDialogueResult.class, results.get(2)).reason());
        assertEquals(1, inventory.getViewers().size());
        assertNull(this.player().getOpenForm());
        assertNull(this.player().getOpenDialog());
        assertNull(this.player().getOpenNpcDialogue());
    }

    @Test
    void cancelledVirtualOpenDoesNotWaitForAnUnsentWindowToClose() {
        LISTENERS.onSend = event -> {
            if (event.getPacket() instanceof VirtualContainerOpenPacket) {
                event.cancellation().cancel();
            }
        };

        VirtualInventory inventory = this.inventory();
        inventory.open(this.player());
        this.flush();
        assertTrue(inventory.getViewers().isEmpty());
        assertNull(this.player().getInventoryManager().getOpenView());
        assertFalse(this.player().getInventoryManager().isClosingWindow());
        assertFalse(this.packets.stream().anyMatch(VirtualContainerClosePacket.class::isInstance));

        LISTENERS.onSend = ignored -> {};
        inventory.open(this.player());
        assertEquals(1, inventory.getViewers().size());
    }

    @Test
    void cancelledFormPacketCompletesTheRequest() {
        LISTENERS.onSend = event -> {
            if (event.getPacket() instanceof ModalFormRequestPacket) {
                event.cancellation().cancel();
            }
        };

        CompletableFuture<FormResult<Integer>> result = this.player().showForm(FORM).toCompletableFuture();
        this.flush();
        assertTrue(result.isDone());
        assertEquals(new FormResult.Closed<>(FormCloseReason.CANCELLED), result.join());
        assertNull(this.player().getOpenForm());
        assertFalse(this.packets.stream().anyMatch(ModalFormRequestPacket.class::isInstance));
    }

    @Test
    void closingFormDuringItsSendPreventsTheStaleRequest() {
        LISTENERS.onSend = event -> {
            if (event.getPacket() instanceof ModalFormRequestPacket) {
                this.player().closeForm();
            }
        };

        CompletableFuture<FormResult<Integer>> result = this.player().showForm(FORM).toCompletableFuture();
        this.flush();
        assertTrue(result.isDone());
        assertEquals(new FormResult.Closed<>(FormCloseReason.SERVER_CLOSED), result.join());
        assertFalse(this.packets.stream().anyMatch(ModalFormRequestPacket.class::isInstance));
    }

    @Test
    void closingDialogDuringDataSendDoesNotPublishTheScreenOrData() {
        DialogSession session = this.player().showDialog(DIALOG);
        LISTENERS.onSend = event -> {
            if (event.getPacket() instanceof ClientboundDataStorePacket) {
                session.close();
            }
        };

        this.flush();
        assertTrue(session.result().toCompletableFuture().isDone());
        assertEquals(DialogCloseReason.SERVER_CLOSED, session.result().toCompletableFuture().join().reason());
        assertNull(this.player().getOpenDialog());
        assertFalse(this.packets.stream().anyMatch(packet -> packet instanceof ClientboundDataStorePacket
                || packet instanceof ClientboundDataDrivenUIShowScreenPacket));
    }

    @Test
    void cancelledDialogShowRemovesAlreadyPublishedData() {
        LISTENERS.onSend = event -> {
            if (event.getPacket() instanceof ClientboundDataDrivenUIShowScreenPacket) {
                event.cancellation().cancel();
            }
        };

        DialogSession session = this.player().showDialog(DIALOG);
        this.flush();
        assertTrue(session.result().toCompletableFuture().isDone());
        assertEquals(DialogCloseReason.CANCELLED, session.result().toCompletableFuture().join().reason());
        List<ClientboundDataStorePacket> data = this.packets.stream()
                .filter(ClientboundDataStorePacket.class::isInstance).map(ClientboundDataStorePacket.class::cast).toList();
        assertEquals(2, data.size());
        assertTrue(data.getLast().getUpdates().stream()
                .allMatch(DataStoreRemoval.class::isInstance));
    }

    @Test
    void closingNpcDialogueDuringSendPreventsTheStaleOpening() {
        NpcDialogueSession session = this.player().showNpcDialogue(this.npc, DIALOGUE);
        LISTENERS.onSend = event -> {
            if (event.getPacket() instanceof NpcDialoguePacket packet && packet.getAction() == NpcDialoguePacket.Action.OPEN) {
                session.close();
            }
        };

        this.flush();
        assertTrue(session.result().toCompletableFuture().isDone());
        assertEquals(NpcDialogueCloseReason.SERVER_CLOSED, session.result().toCompletableFuture().join().reason());
        assertNull(this.player().getOpenNpcDialogue());
        assertFalse(this.packets.stream().anyMatch(NpcDialoguePacket.class::isInstance));
    }

    @Test
    void cancelledNpcOpeningCompletesTheRequest() {
        LISTENERS.onSend = event -> {
            if (event.getPacket() instanceof NpcDialoguePacket packet && packet.getAction() == NpcDialoguePacket.Action.OPEN) {
                event.cancellation().cancel();
            }
        };

        NpcDialogueSession session = this.player().showNpcDialogue(this.npc, DIALOGUE);
        this.flush();
        assertTrue(session.result().toCompletableFuture().isDone());
        assertEquals(NpcDialogueCloseReason.CANCELLED, session.result().toCompletableFuture().join().reason());
        assertNull(this.player().getOpenNpcDialogue());
    }

    @Test
    void deferredCloseListenerCanReplaceThePendingInventoryWithAForm() {
        VirtualInventory first = this.inventory();
        VirtualInventory second = this.inventory();
        first.open(this.player());
        this.flush();
        long id = this.packets.stream().filter(VirtualContainerOpenPacket.class::isInstance)
                .map(VirtualContainerOpenPacket.class::cast).findFirst().orElseThrow().getSessionId();
        second.open(this.player());
        LISTENERS.onClose = event -> this.player().showForm(FORM);
        this.packets.clear();

        VirtualContainerClosePacket closed = new VirtualContainerClosePacket();
        closed.setSessionId(id);
        closed.setKind(VirtualContainerClosePacket.Kind.CLOSED);
        closed.setCause(VirtualContainerClosePacket.Cause.SERVER_REQUESTED);
        this.connection.receive(closed);
        this.connection.tickBeforeLevels();
        this.flush();

        assertSame(FORM, this.player().getOpenForm());
        assertTrue(first.getViewers().isEmpty());
        assertTrue(second.getViewers().isEmpty());
        assertFalse(this.player().getInventoryManager().hasPendingView());
        assertFalse(this.packets.stream().anyMatch(VirtualContainerOpenPacket.class::isInstance));
    }

    @Test
    void playerInventoryCloseReturnsCursorAndCraftingItemsExactlyOnce() {
        CloudPlayerInventoryView view = new CloudPlayerInventoryView(this.player());
        this.player().openInventory(view);
        this.player().getInventoryStorage().clear();
        view.getCursor().setItem(0, ItemStack.from(ItemTypes.DIAMOND, 2));
        view.getCraftingGrid().setItem(0, ItemStack.from(ItemTypes.DIRT, 3));

        this.player().closeInventory();
        assertTrue(view.getCursor().getItem(0).isEmpty());
        assertTrue(view.getCraftingGrid().getItem(0).isEmpty());
        assertEquals(5, this.storedItemCount());
        view.close();
        assertEquals(5, this.storedItemCount());
    }

    @Test
    void cursorCleanupStillRunsWhenTheViewCloseHookFails() {
        CloudPlayerInventoryView view = new CloudPlayerInventoryView(this.player()) {
            @Override
            protected void onClose() {
                throw new IllegalStateException("Close hook failed");
            }
        };
        view.setup();
        this.player().getInventoryStorage().clear();
        view.getCursor().setItem(0, ItemStack.from(ItemTypes.DIAMOND, 2));

        assertThrows(IllegalStateException.class, view::close);
        assertTrue(view.getCursor().getItem(0).isEmpty());
        assertEquals(2, this.storedItemCount());
    }

    @Test
    void disconnectReturnsTemporaryItemsBeforeSaving() {
        CloudPlayerInventoryView view = new CloudPlayerInventoryView(this.player());
        this.player().openInventory(view);
        this.player().getInventoryStorage().clear();
        view.getCursor().setItem(0, ItemStack.from(ItemTypes.DIAMOND, 2));
        view.getCraftingGrid().setItem(0, ItemStack.from(ItemTypes.DIRT, 3));
        CloudPlayer player = this.player();
        List<Integer> countsAtQuit = new ArrayList<>();
        LISTENERS.onQuit = event -> countsAtQuit.add(this.storedItemCount());
        this.connection.leave();
        this.connection = null;

        assertTrue(view.getCursor().getItem(0).isEmpty());
        assertTrue(view.getCraftingGrid().getItem(0).isEmpty());
        assertEquals(List.of(5), countsAtQuit);
        assertEquals(5, Arrays.stream(player.getInventoryStorage().getContents()).mapToInt(ItemStack::getCount).sum());
    }

    private CloudPlayer player() {
        return this.connection.getPlayer();
    }

    private VirtualInventory inventory() {
        return this.player().getServer().createVirtualInventory(10, Component.text("Inventory"));
    }

    private int storedItemCount() {
        return Arrays.stream(this.player().getInventoryStorage().getContents()).mapToInt(ItemStack::getCount).sum();
    }

    private void flush() {
        this.connection.tickAfterLevels(++this.tick);
    }

    public static final class UiListeners {

        private Consumer<InventoryOpenEvent> onOpen = ignored -> {};
        private Consumer<InventoryCloseEvent> onClose = ignored -> {};
        private Consumer<PlayerPacketSendEvent> onSend = ignored -> {};
        private Consumer<PlayerQuitEvent> onQuit = ignored -> {};

        @Listener
        public void opened(InventoryOpenEvent event) {
            if (event.getPlayer().getName().equals("UiLifecycleTest")) {
                this.onOpen.accept(event);
            }
        }

        @Listener
        public void closed(InventoryCloseEvent event) {
            if (event.getPlayer().getName().equals("UiLifecycleTest")) {
                this.onClose.accept(event);
            }
        }

        @Listener
        public void sent(PlayerPacketSendEvent event) {
            if (event.getPlayer().getName().equals("UiLifecycleTest")) {
                this.onSend.accept(event);
            }
        }

        @Listener
        public void quit(PlayerQuitEvent event) {
            if (event.getPlayer().getName().equals("UiLifecycleTest")) {
                this.onQuit.accept(event);
            }
        }
    }

    private static final class UiLoader implements PluginLoader {

        private final PluginDescription description = InterfaceProxy.create(PluginDescription.class, Map.of(
                "getId", "uilifecyclefixture", "getName", "UI lifecycle fixture", "getVersion", "1",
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
            return path -> path.getFileName().toString().equals("ui-lifecycle.fixture");
        }
    }
}
