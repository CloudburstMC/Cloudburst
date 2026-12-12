package org.cloudburstmc.server.player.manager;

import com.google.inject.Injector;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.kyori.adventure.text.Component;
import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.event.Listener;
import org.cloudburstmc.api.event.npc.NpcCommandExecuteEvent;
import org.cloudburstmc.api.event.npc.NpcEditEvent;
import org.cloudburstmc.api.event.npc.dialogue.NpcDialogueActionEvent;
import org.cloudburstmc.api.event.npc.dialogue.NpcDialogueCloseEvent;
import org.cloudburstmc.api.event.npc.dialogue.NpcDialogueOpenEvent;
import org.cloudburstmc.api.form.FormCloseReason;
import org.cloudburstmc.api.form.FormResult;
import org.cloudburstmc.api.form.SimpleForm;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.npc.dialogue.*;
import org.cloudburstmc.api.player.GameMode;
import org.cloudburstmc.api.plugin.PluginContainer;
import org.cloudburstmc.api.plugin.PluginDescription;
import org.cloudburstmc.api.plugin.PluginLoader;
import org.cloudburstmc.api.util.BoundingBox;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtMapBuilder;
import org.cloudburstmc.protocol.bedrock.data.NpcRequestType;
import org.cloudburstmc.protocol.bedrock.data.entity.EntityDataTypes;
import org.cloudburstmc.protocol.bedrock.packet.BedrockPacket;
import org.cloudburstmc.protocol.bedrock.packet.NpcDialoguePacket;
import org.cloudburstmc.protocol.bedrock.packet.NpcRequestPacket;
import org.cloudburstmc.server.ServerJson;
import org.cloudburstmc.server.command.CloudCommandSourceStack;
import org.cloudburstmc.server.command.NpcCommandSourceStack;
import org.cloudburstmc.server.command.argument.CloudTargetSelector;
import org.cloudburstmc.server.command.argument.CloudTargetSelectorParser;
import org.cloudburstmc.server.entity.misc.EntityNpc;
import org.cloudburstmc.server.network.npc.NpcDialogueCodec;
import org.cloudburstmc.server.plugin.CloudPluginManager;
import org.cloudburstmc.server.registry.CloudEntityRegistry;
import org.cloudburstmc.server.testutil.HeadlessServer;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.cloudburstmc.server.testutil.TestPlayer;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.JsonNode;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.PathMatcher;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;

class PlayerNpcDialogueManagerTest {

    private static final Vector3f POSITION = Vector3f.from(8.5f, 80, 8.5f);
    private static final DialogueListeners LISTENERS = new DialogueListeners();
    private static final NpcDialogue DIALOGUE = NpcDialogue.builder("test:main", "Guide")
            .text("Choose an action.").button("next", "Next").button("finish", "Finish").build();

    private final List<BedrockPacket> packets = new ArrayList<>();
    private TestPlayer connection;
    private EntityNpc npc;
    private int tick;

    @BeforeAll
    static void installListeners(@TempDir Path directory) throws IOException {
        CloudPluginManager plugins = (CloudPluginManager) HeadlessServer.get().getPluginManager();
        assertTrue(plugins.registerLoader(DialogueLoader.class, new DialogueLoader()));
        try {
            Files.createFile(directory.resolve("npc-dialogue.fixture"));
            plugins.loadPlugins(directory);
            assertTrue(plugins.isLoaded("npcdialoguefixture"));
        } finally {
            plugins.deregisterLoader(DialogueLoader.class);
        }
    }

    @AfterAll
    static void removeListeners() {
        HeadlessServer.get().getEventManager().deregisterAllListeners(LISTENERS);
    }

    @BeforeEach
    void joinAndSpawnNpc() {
        LISTENERS.onOpen = ignored -> {};
        LISTENERS.onAction = ignored -> {};
        LISTENERS.onEdit = ignored -> {};
        LISTENERS.commands.clear();
        LISTENERS.actions.clear();
        LISTENERS.closed.clear();
        this.connection = TestPlayer.join("NpcDialogueTest", HeadlessServer.level(), POSITION, this.packets::add);
        this.npc = (EntityNpc) CloudEntityRegistry.get().create(EntityTypes.NPC,
                Location.from(POSITION.add(1, 0, 0), HeadlessServer.level()));
        assertTrue(this.npc.spawn());
        this.npc.spawnTo(this.connection.getPlayer());
        assertTrue(this.npc.getViewers().contains(this.connection.getPlayer()));

        this.tick = HeadlessServer.get().getTick();
        this.flush();
        this.packets.clear();
    }

    @AfterEach
    void leaveAndRemoveNpc() {
        if (this.npc != null) {
            this.npc.close();
        }
        if (this.connection != null) {
            this.connection.getPlayer().setOp(false);
            this.connection.leave();
        }
    }

    @Test
    void closingEditorDuringAnEditDiscardsTheStaleEdit() {
        this.npc.setDialogue(DIALOGUE);
        this.npc.setEditable(true);
        this.connection.getPlayer().setOp(true);
        assertTrue(this.connection.getPlayer().openNpcEditor(this.npc));
        LISTENERS.onEdit = event -> this.connection.getPlayer().getNpcDialogueManager().closeEditor();

        NpcRequestPacket request = this.request(NpcRequestType.SET_INTERACTION_TEXT, 0, "");
        request.setCommand("Stale edit");
        this.receive(request);

        assertSame(DIALOGUE, this.npc.getDialogue());
    }

    @Test
    void editorMetadataAndDefaultDialogueStaySynchronized() {
        this.npc.setDialogue(DIALOGUE);
        assertEquals(DIALOGUE.text(), this.npc.getData().require(EntityDataTypes.INTERACT_TEXT).toString());
        assertEquals(NpcDialogueCodec.encodeActions(DIALOGUE), this.npc.getData().require(EntityDataTypes.ACTIONS));

        JsonNode catalog = ServerJson.MAPPER.readTree(this.npc.getData().require(EntityDataTypes.NPC_DATA));
        assertEquals(60, catalog.get("skin_list").size());
        assertEquals(25, catalog.get("skin_list").get(20).get("variant").intValue());
        assertEquals(20, catalog.get("skin_list").get(30).get("variant").intValue());
        assertEquals(50, catalog.get("skin_list").get(45).get("variant").intValue());
        assertEquals(45, catalog.get("skin_list").get(50).get("variant").intValue());
        assertEquals(1.7, catalog.get("picker_offsets").get("scale").get(0).doubleValue());
        this.npc.setSkin(59);
        assertEquals(59, this.npc.getData().require(EntityDataTypes.VARIANT).intValue());
        assertThrows(IllegalArgumentException.class, () -> this.npc.setSkin(60));

        this.npc.setDialogue(null);
        assertEquals("", this.npc.getData().require(EntityDataTypes.ACTIONS));
        assertEquals("", this.npc.getData().require(EntityDataTypes.INTERACT_TEXT).toString());
    }

    @Test
    void editorRequiresOptInOperatorCreativeVisibilityAndReach() {
        assertFalse(this.connection.getPlayer().openNpcEditor(this.npc));
        this.npc.setEditable(true);
        assertFalse(this.connection.getPlayer().openNpcEditor(this.npc));

        this.connection.getPlayer().setOp(true);
        assertTrue(this.connection.getPlayer().openNpcEditor(this.npc));
        this.connection.getPlayer().setGameMode(GameMode.SURVIVAL);
        assertFalse(this.connection.getPlayer().openNpcEditor(this.npc));
        this.connection.getPlayer().setGameMode(GameMode.CREATIVE);
        this.npc.despawnFrom(this.connection.getPlayer());
        assertFalse(this.connection.getPlayer().openNpcEditor(this.npc));
    }

    @Test
    void editorAppliesValidatedEditsAndSupportsCancellation() {
        this.npc.setDialogue(DIALOGUE);
        this.npc.setEditable(true);
        this.connection.getPlayer().setOp(true);
        assertTrue(this.connection.getPlayer().openNpcEditor(this.npc));
        this.flush();

        NpcDialoguePacket opening = this.opening();
        assertEquals("", opening.getSceneName());
        assertEquals("", opening.getDialogue());
        NpcRequestPacket text = this.request(NpcRequestType.SET_INTERACTION_TEXT, 0, "");
        text.setCommand("Updated text");
        this.receive(text);
        assertEquals("Updated text", this.npc.getDialogue().text());

        this.receive(this.request(NpcRequestType.SET_SKIN, 59, ""));
        assertEquals(59, this.npc.getSkin());
        this.receive(this.request(NpcRequestType.SET_SKIN, 100, ""));
        assertEquals(59, this.npc.getSkin());

        LISTENERS.onEdit = event -> event.cancellation().cancel();
        text.setCommand("Cancelled text");
        this.receive(text);
        assertEquals("Updated text", this.npc.getDialogue().text());

        this.connection.getPlayer().setOp(false);
        text.setCommand("Unauthorized text");
        this.receive(text);
        assertEquals("Updated text", this.npc.getDialogue().text());
    }

    @Test
    void commandActionsRoundTripAndRejectMalformedEditorData() {
        NpcDialogue dialogue = NpcDialogue.builder("test:commands", "Guide")
                .commandButton("reward", "Reward", List.of("give @initiator diamond"))
                .openingCommands(List.of("say opened"))
                .closingCommands(List.of("say closed"))
                .build();
        String json = NpcDialogueCodec.encodeActions(dialogue);
        NpcDialogue decoded = NpcDialogueCodec.decodeActions(json, dialogue);
        assertEquals(dialogue.buttons().getFirst().commands(), decoded.buttons().getFirst().commands());
        assertEquals(dialogue.openingCommands(), decoded.openingCommands());
        assertEquals(dialogue.closingCommands(), decoded.closingCommands());
        assertThrows(IllegalArgumentException.class, () -> NpcDialogueCodec.decodeActions("{}", dialogue));
        assertThrows(RuntimeException.class, () -> NpcDialogueCodec.decodeActions(json + " []", dialogue));
        assertThrows(IllegalArgumentException.class, () -> NpcDialogueCodec.decodeActions(
                "[{\"button_name\":\"X\",\"type\":1,\"mode\":7,\"data\":[]}]", dialogue));
        assertThrows(IllegalArgumentException.class, () -> NpcDialogueCodec.decodeActions(
                "[{\"button_name\":\"X\",\"type\":1,\"mode\":0,\"data\":[{\"cmd_line\":\"say x\",\"cmd_ver\":999}]}]", dialogue));
    }

    @Test
    void nativeEditorPreviewUsesStoredCommandsAndIgnoresRequestText() {
        this.npc.setDialogue(NpcDialogue.builder("test:native", "Guide")
                .commandButton("reward", "Reward", List.of("say stored"))
                .build());
        this.npc.setEditable(true);
        this.connection.getPlayer().setOp(true);
        assertTrue(this.connection.getPlayer().openNpcEditor(this.npc));

        NpcRequestPacket preview = this.request(NpcRequestType.EXECUTE_COMMAND_ACTION, 0, "");
        preview.setCommand("op attacker");
        this.receive(preview);
        assertEquals(List.of("say stored"), LISTENERS.commands);

        this.npc.setEditable(false);
        this.receive(preview);
        assertEquals(List.of("say stored"), LISTENERS.commands);
    }

    @Test
    void commandsRunOnceFromStoredDefinitionsRatherThanRequestText() {
        NpcDialogue dialogue = NpcDialogue.builder("test:commands", "Guide")
                .commandButton("reward", "Reward", List.of("say reward"))
                .openingCommands(List.of("say opening"))
                .closingCommands(List.of("say closing"))
                .build();
        this.connection.getPlayer().showNpcDialogue(this.npc, dialogue);
        this.flush();
        String scene = this.opening().getSceneName();
        this.receive(this.request(NpcRequestType.EXECUTE_OPENING_COMMANDS, 0, scene));
        this.receive(this.request(NpcRequestType.EXECUTE_OPENING_COMMANDS, 0, scene));
        NpcRequestPacket selection = this.request(NpcRequestType.EXECUTE_COMMAND_ACTION, 0, scene);
        selection.setCommand("op attacker");
        this.receive(selection);
        this.receive(selection);
        assertEquals(List.of("say opening", "say reward", "say closing"), LISTENERS.commands);
    }

    @Test
    void npcStateSurvivesAnEntitySaveAndLoad() {
        this.npc.setEditable(true);
        this.npc.setSkin(35);
        this.npc.setDialogue(DIALOGUE);
        NbtMapBuilder builder = NbtMap.builder();
        this.npc.saveAdditionalData(builder);

        EntityNpc restored = (EntityNpc) CloudEntityRegistry.get().create(EntityTypes.NPC,
                Location.from(POSITION, HeadlessServer.level()));
        try {
            restored.loadAdditionalData(builder.build());
            assertTrue(restored.isEditable());
            assertEquals(35, restored.getSkin());
            assertEquals(DIALOGUE, restored.getDialogue());
            assertEquals(DIALOGUE.text(), restored.getData().require(EntityDataTypes.INTERACT_TEXT).toString());

            restored.setDialogue(null);
            NbtMapBuilder cleared = NbtMap.builder();
            restored.saveAdditionalData(cleared);
            assertFalse(cleared.build().containsKey("NpcDialogue"));
        } finally {
            restored.close();
        }
    }

    @Test
    void initiatorIsTheViewerAndSelfRemainsTheNpc() throws CommandSyntaxException {
        NpcCommandSourceStack source = new NpcCommandSourceStack(HeadlessServer.get().getConsoleSender(),
                this.npc, this.npc.getLocation(), this.connection.getPlayer());
        CloudTargetSelector initiator = CloudTargetSelectorParser.parse("@initiator", true, ignored -> true);
        assertEquals(List.of(this.connection.getPlayer()), initiator.resolvePlayers(source));
        assertEquals(List.of(this.npc), CloudTargetSelectorParser.parse("@s", false, ignored -> true).resolveEntities(source));
        assertThrows(CommandSyntaxException.class, () -> initiator.resolvePlayers(
                CloudCommandSourceStack.from(HeadlessServer.get().getConsoleSender())));
        assertSame(this.connection.getPlayer(), source.withLocation(this.npc.getLocation()).initiator());
    }

    @Test
    void npcUsesVanillaDimensionsForItsBoundsAndMetadata() {
        assertEquals(0.6f, this.npc.getWidth());
        assertEquals(2.1f, this.npc.getHeight());
        assertEquals(0.6f, this.npc.getData().require(EntityDataTypes.WIDTH).floatValue());
        assertEquals(2.1f, this.npc.getData().require(EntityDataTypes.HEIGHT).floatValue());

        BoundingBox bounds = this.npc.getBoundingBox();
        assertEquals(0.6f, bounds.getMaxX() - bounds.getMinX(), 0.00001f);
        assertEquals(0.6f, bounds.getMaxZ() - bounds.getMinZ(), 0.00001f);
        assertEquals(2.1f, bounds.getMaxY() - bounds.getMinY(), 0.00001f);
        assertEquals(this.npc.getPosition().getY(), bounds.getMinY());

        this.npc.customName(Component.text("Dialogue Guide"));
        this.npc.setCustomNameVisible(true);
        assertEquals("Dialogue Guide", this.npc.getData().require(EntityDataTypes.NAME).toString());
        assertTrue(this.npc.isCustomNameVisible());
    }

    @Test
    void sendsTheNpcIdentityAndServerDefinedButtons() {
        NpcDialogueSession session = this.connection.getPlayer().showNpcDialogue(this.npc, DIALOGUE);
        assertSame(session, this.connection.getPlayer().getOpenNpcDialogue());
        this.flush();

        NpcDialoguePacket opening = this.opening();
        assertEquals(this.npc.getUniqueId(), opening.getUniqueEntityId());
        assertEquals(DIALOGUE.npcName(), opening.getNpcName());
        assertEquals(DIALOGUE.text(), opening.getDialogue());
        assertTrue(this.npc.getData().require(EntityDataTypes.HAS_NPC));

        JsonNode actions = ServerJson.MAPPER.readTree(opening.getActionJson());
        assertEquals(2, actions.size());
        assertEquals("Next", actions.get(0).get("button_name").stringValue());
        assertEquals("", actions.get(0).get("text").stringValue());
        assertEquals(0, actions.get(0).get("mode").intValue());
        assertEquals(1, actions.get(0).get("type").intValue());
        assertTrue(actions.get(0).get("data").isEmpty());

        JsonNode portrait = ServerJson.MAPPER.readTree(this.npc.getData().require(EntityDataTypes.NPC_DATA))
                .get("portrait_offsets");
        assertEquals(1.75, portrait.get("scale").get(0).doubleValue());
        assertEquals(-7, portrait.get("translate").get(0).intValue());
        assertEquals(50, portrait.get("translate").get(1).intValue());
    }

    @Test
    void interactionUsesTheAssignedSceneWithoutChangingAnExistingSession() {
        this.npc.setDialogue(DIALOGUE);
        this.npc.handleInteraction(this.connection.getPlayer(), ItemStack.EMPTY, Vector3f.ZERO);
        NpcDialogueSession session = this.connection.getPlayer().getOpenNpcDialogue();
        assertNotNull(session);
        assertSame(DIALOGUE, session.getDialogue());
        this.npc.setDialogue(null);
        assertSame(DIALOGUE, session.getDialogue());
        session.close();

        this.npc.handleInteraction(this.connection.getPlayer(), ItemStack.EMPTY, Vector3f.ZERO);
        assertNull(this.connection.getPlayer().getOpenNpcDialogue());
    }

    @Test
    void selectsOnlyOnceAndIgnoresTheClientCommandString() {
        NpcDialogueSession session = this.connection.getPlayer().showNpcDialogue(this.npc, DIALOGUE);
        this.flush();
        NpcRequestPacket request = this.request(NpcRequestType.EXECUTE_COMMAND_ACTION, 1, this.opening().getSceneName());
        request.setCommand("op NpcDialogueTest");
        this.receive(request);
        this.receive(request);

        assertEquals(new NpcDialogueResult(NpcDialogueCloseReason.SELECTED, DIALOGUE.buttons().get(1)),
                session.result().toCompletableFuture().join());
        assertFalse(this.connection.getPlayer().isOp());
        assertNull(this.connection.getPlayer().getOpenNpcDialogue());
        assertFalse(session.close());
        assertEquals(List.of("finish"), LISTENERS.actions);
        assertEquals(1, LISTENERS.closed.size());
        assertEquals(1, this.packets.stream().filter(packet -> packet instanceof NpcDialoguePacket dialogue
                && dialogue.getAction() == NpcDialoguePacket.Action.CLOSE).count());
    }

    @Test
    void rejectsUnknownEntitiesScenesIndexesAndEditingRequests() {
        NpcDialogueSession session = this.connection.getPlayer().showNpcDialogue(this.npc, DIALOGUE);
        this.flush();
        String scene = this.opening().getSceneName();

        NpcRequestPacket otherNpc = this.request(NpcRequestType.EXECUTE_COMMAND_ACTION, 0, scene);
        otherNpc.setRuntimeEntityId(this.npc.getRuntimeId() + 1);
        this.receive(otherNpc);
        this.receive(this.request(NpcRequestType.EXECUTE_COMMAND_ACTION, 0, "different"));
        this.receive(this.request(NpcRequestType.EXECUTE_COMMAND_ACTION, -1, scene));
        this.receive(this.request(NpcRequestType.EXECUTE_COMMAND_ACTION, 2, scene));
        this.receive(this.request(NpcRequestType.SET_ACTION, 0, scene));
        this.receive(this.request(NpcRequestType.SET_NAME, 0, scene));
        this.receive(this.request(NpcRequestType.EXECUTE_OPENING_COMMANDS, 0, scene));

        assertFalse(session.isClosed());
        assertSame(DIALOGUE, session.getDialogue());
        assertSame(session, this.connection.getPlayer().getOpenNpcDialogue());
    }

    @Test
    void rejectsAnEmptySceneForANamedDialogue() {
        NpcDialogueSession session = this.connection.getPlayer().showNpcDialogue(this.npc, DIALOGUE);
        this.flush();
        this.receive(this.request(NpcRequestType.EXECUTE_CLOSING_COMMANDS, 0, ""));
        this.receive(this.request(NpcRequestType.EXECUTE_COMMAND_ACTION, 0, ""));

        assertFalse(session.isClosed());
        assertSame(session, this.connection.getPlayer().getOpenNpcDialogue());
    }

    @Test
    void aClientCloseDoesNotSendAnotherClosePacket() {
        NpcDialogueSession session = this.connection.getPlayer().showNpcDialogue(this.npc, DIALOGUE);
        this.flush();
        String scene = this.opening().getSceneName();
        this.packets.clear();
        this.receive(this.request(NpcRequestType.EXECUTE_CLOSING_COMMANDS, 0, scene));

        assertEquals(new NpcDialogueResult(NpcDialogueCloseReason.USER_CLOSED, null),
                session.result().toCompletableFuture().join());
        assertTrue(this.packets.stream().noneMatch(NpcDialoguePacket.class::isInstance));
    }

    @Test
    void replacesTheSessionAndRejectsItsOldSceneRequests() {
        NpcDialogueSession previous = this.connection.getPlayer().showNpcDialogue(this.npc, DIALOGUE);
        this.flush();
        String previousScene = this.opening().getSceneName();
        this.packets.clear();

        NpcDialogueSession next = this.connection.getPlayer().showNpcDialogue(this.npc, DIALOGUE);
        this.flush();
        assertEquals(NpcDialogueCloseReason.REPLACED, previous.result().toCompletableFuture().join().reason());
        assertNotEquals(previousScene, this.opening().getSceneName());
        this.receive(this.request(NpcRequestType.EXECUTE_CLOSING_COMMANDS, 0, previousScene));
        this.receive(this.request(NpcRequestType.EXECUTE_COMMAND_ACTION, 0, previousScene));

        assertFalse(next.isClosed());
        assertSame(next, this.connection.getPlayer().getOpenNpcDialogue());
        assertTrue(this.packets.stream().filter(NpcDialoguePacket.class::isInstance)
                .map(NpcDialoguePacket.class::cast).noneMatch(packet -> packet.getAction() == NpcDialoguePacket.Action.CLOSE));
    }

    @Test
    void cancellationEndsBeforeAnyPacketIsSent() {
        LISTENERS.onOpen = event -> event.cancellation().cancel();
        NpcDialogueSession session = this.connection.getPlayer().showNpcDialogue(this.npc, DIALOGUE);
        this.flush();

        assertEquals(NpcDialogueCloseReason.CANCELLED, session.result().toCompletableFuture().join().reason());
        assertEquals(1, LISTENERS.closed.size());
        assertNull(this.connection.getPlayer().getOpenNpcDialogue());
        assertTrue(this.packets.stream().noneMatch(NpcDialoguePacket.class::isInstance));
    }

    @Test
    void cancellingAReplacementClosesThePreviouslyDisplayedScene() {
        NpcDialogueSession previous = this.connection.getPlayer().showNpcDialogue(this.npc, DIALOGUE);
        this.flush();
        this.packets.clear();
        LISTENERS.onOpen = event -> event.cancellation().cancel();

        NpcDialogueSession replacement = this.connection.getPlayer().showNpcDialogue(this.npc, DIALOGUE);
        this.flush();

        assertEquals(NpcDialogueCloseReason.REPLACED, previous.result().toCompletableFuture().join().reason());
        assertEquals(NpcDialogueCloseReason.CANCELLED, replacement.result().toCompletableFuture().join().reason());
        assertNull(this.connection.getPlayer().getOpenNpcDialogue());
        List<NpcDialoguePacket> dialoguePackets = this.packets.stream().filter(NpcDialoguePacket.class::isInstance)
                .map(NpcDialoguePacket.class::cast).toList();
        assertEquals(1, dialoguePackets.size());
        assertEquals(NpcDialoguePacket.Action.CLOSE, dialoguePackets.getFirst().getAction());
    }

    @Test
    void actionListenersCanOpenTheNextSceneWithoutAnOldCloseRemovingIt() {
        LISTENERS.onAction = event -> event.getPlayer().showNpcDialogue(this.npc, DIALOGUE);
        NpcDialogueSession first = this.connection.getPlayer().showNpcDialogue(this.npc, DIALOGUE);
        this.flush();
        String oldScene = this.opening().getSceneName();
        this.receive(this.request(NpcRequestType.EXECUTE_COMMAND_ACTION, 0, oldScene));
        NpcDialogueSession next = this.connection.getPlayer().getOpenNpcDialogue();
        assertNotNull(next);
        assertNotSame(first, next);
        this.receive(this.request(NpcRequestType.EXECUTE_CLOSING_COMMANDS, 0, oldScene));
        this.receive(this.request(NpcRequestType.EXECUTE_OPENING_COMMANDS, 0, this.opening().getSceneName()));

        assertFalse(next.isClosed());
        assertEquals(List.of("next"), LISTENERS.actions);
        assertEquals(NpcDialogueCloseReason.SELECTED, first.result().toCompletableFuture().join().reason());
        assertTrue(this.packets.stream().filter(NpcDialoguePacket.class::isInstance)
                .map(NpcDialoguePacket.class::cast).noneMatch(packet -> packet.getAction() == NpcDialoguePacket.Action.CLOSE));
    }

    @Test
    void aServerCloseUsesEmptyFieldsAndTheNpcUniqueId() {
        NpcDialogueSession session = this.connection.getPlayer().showNpcDialogue(this.npc, DIALOGUE);
        this.flush();
        this.packets.clear();
        assertTrue(session.close());
        this.flush();

        NpcDialoguePacket close = this.packets.stream().filter(NpcDialoguePacket.class::isInstance)
                .map(NpcDialoguePacket.class::cast).findFirst().orElseThrow();
        assertEquals(NpcDialoguePacket.Action.CLOSE, close.getAction());
        assertEquals(this.npc.getUniqueId(), close.getUniqueEntityId());
        assertEquals("", close.getSceneName());
        assertEquals("", close.getNpcName());
        assertEquals("", close.getDialogue());
        assertEquals("", close.getActionJson());
    }

    @Test
    void aSceneWithoutButtonsUsesAnEmptyActionString() {
        NpcDialogue dialogue = NpcDialogue.builder("test:empty", "Guide").text("No buttons.").build();
        this.connection.getPlayer().showNpcDialogue(this.npc, dialogue);
        this.flush();

        assertEquals("", this.opening().getActionJson());
    }

    @Test
    void viewersHaveIndependentSessionsForTheSameNpcAndScene() {
        TestPlayer other = TestPlayer.join("OtherNpcViewer", HeadlessServer.level(), POSITION);
        try {
            this.npc.spawnTo(other.getPlayer());
            NpcDialogueSession first = this.connection.getPlayer().showNpcDialogue(this.npc, DIALOGUE);
            NpcDialogueSession second = other.getPlayer().showNpcDialogue(this.npc, DIALOGUE);
            first.close();

            assertFalse(second.isClosed());
            assertSame(second, other.getPlayer().getOpenNpcDialogue());
            assertSame(DIALOGUE, second.getDialogue());
        } finally {
            other.leave();
        }
    }

    @Test
    void endsWhenTheNpcStopsBeingVisible() {
        NpcDialogueSession session = this.connection.getPlayer().showNpcDialogue(this.npc, DIALOGUE);
        this.flush();
        this.npc.despawnFrom(this.connection.getPlayer());
        this.flush();

        assertEquals(NpcDialogueCloseReason.ENTITY_REMOVED, session.result().toCompletableFuture().join().reason());
        assertNull(this.connection.getPlayer().getOpenNpcDialogue());
    }

    @Test
    void disconnectCompletesTheSessionWithoutSendingAClosePacket() {
        NpcDialogueSession session = this.connection.getPlayer().showNpcDialogue(this.npc, DIALOGUE);
        this.flush();
        this.packets.clear();
        this.connection.leave();
        this.connection = null;

        assertEquals(NpcDialogueCloseReason.DISCONNECT, session.result().toCompletableFuture().join().reason());
        assertTrue(this.packets.stream().noneMatch(NpcDialoguePacket.class::isInstance));
    }

    @Test
    void doesNotOpenOverAFormOrAllowAFormOverTheDialogue() {
        SimpleForm form = SimpleForm.builder("Form").button("OK").build();
        this.connection.getPlayer().showForm(form);
        NpcDialogueSession rejected = this.connection.getPlayer().showNpcDialogue(this.npc, DIALOGUE);
        assertEquals(NpcDialogueCloseReason.USER_BUSY, rejected.result().toCompletableFuture().join().reason());
        this.connection.getPlayer().closeForm();

        NpcDialogueSession accepted = this.connection.getPlayer().showNpcDialogue(this.npc, DIALOGUE);
        assertFalse(accepted.isClosed());
        assertEquals(new FormResult.Closed<Integer>(FormCloseReason.USER_BUSY),
                this.connection.getPlayer().showForm(form).toCompletableFuture().join());
    }

    @Test
    void validatesDefinitionsAndCopiesTheirButtons() {
        List<NpcDialogueButton> buttons = new ArrayList<>();
        buttons.add(new NpcDialogueButton("one", "One", List.of()));
        NpcDialogue scene = new NpcDialogue("test:copy", "Guide", "", buttons, List.of(), List.of());
        buttons.clear();

        assertEquals(1, scene.buttons().size());
        assertThrows(UnsupportedOperationException.class, () -> scene.buttons().clear());

        assertThrows(IllegalArgumentException.class, () -> NpcDialogue.builder("", "Guide").build());
        assertThrows(IllegalArgumentException.class, () -> NpcDialogue.builder("test:duplicate", "Guide")
                .button("same", "First").button("same", "Second").build());

        NpcDialogue.Builder builder = NpcDialogue.builder("test:limit", "Guide");
        for (int i = 0; i < 7; i++) {
            builder.button(Integer.toString(i), "Button");
        }

        assertThrows(IllegalArgumentException.class, builder::build);
        assertThrows(IllegalArgumentException.class, () -> NpcDialogueCodec.encodeActions(
                NpcDialogue.builder("test:size", "Guide").text("x".repeat(1024 * 1024)).build()));
    }

    @Test
    void onlySelectedResultsHaveAButton() {
        NpcDialogueButton button = DIALOGUE.buttons().getFirst();
        assertSame(button, new NpcDialogueResult(NpcDialogueCloseReason.SELECTED, button).button());
        assertThrows(IllegalArgumentException.class, () -> new NpcDialogueResult(NpcDialogueCloseReason.SELECTED, null));

        for (NpcDialogueCloseReason reason : NpcDialogueCloseReason.values()) {
            if (reason == NpcDialogueCloseReason.SELECTED) {
                continue;
            }

            assertNull(new NpcDialogueResult(reason, null).button());
            assertThrows(IllegalArgumentException.class, () -> new NpcDialogueResult(reason, button));
        }
    }

    private NpcRequestPacket request(NpcRequestType type, int index, String scene) {
        NpcRequestPacket packet = new NpcRequestPacket();
        packet.setRuntimeEntityId(this.npc.getRuntimeId());
        packet.setRequestType(type);
        packet.setCommand("");
        packet.setActionType(index);
        packet.setSceneName(scene);
        return packet;
    }

    private NpcDialoguePacket opening() {
        return this.packets.stream().filter(NpcDialoguePacket.class::isInstance)
                .map(NpcDialoguePacket.class::cast)
                .filter(packet -> packet.getAction() == NpcDialoguePacket.Action.OPEN)
                .reduce((first, second) -> second).orElseThrow();
    }

    private void receive(NpcRequestPacket packet) {
        this.connection.receive(packet);
        this.connection.tickBeforeLevels();
        this.flush();
    }

    private void flush() {
        this.connection.tickAfterLevels(++this.tick);
    }

    public static final class DialogueListeners {

        private Consumer<NpcDialogueOpenEvent> onOpen = ignored -> {};
        private Consumer<NpcDialogueActionEvent> onAction = ignored -> {};
        private Consumer<NpcEditEvent> onEdit = ignored -> {};
        private final List<String> commands = new ArrayList<>();
        private final List<String> actions = new ArrayList<>();
        private final List<NpcDialogueResult> closed = new ArrayList<>();

        @Listener
        public void edited(NpcEditEvent event) {
            if (event.getPlayer().getName().equals("NpcDialogueTest")) {
                this.onEdit.accept(event);
            }
        }

        @Listener
        public void command(NpcCommandExecuteEvent event) {
            if (event.getPlayer().getName().equals("NpcDialogueTest")) {
                this.commands.add(event.getCommand());
                event.cancellation().cancel();
            }
        }

        @Listener
        public void opened(NpcDialogueOpenEvent event) {
            if (event.getPlayer().getName().equals("NpcDialogueTest")) {
                this.onOpen.accept(event);
            }
        }

        @Listener
        public void acted(NpcDialogueActionEvent event) {
            if (event.getPlayer().getName().equals("NpcDialogueTest")) {
                this.actions.add(event.getButton().id());
                this.onAction.accept(event);
            }
        }

        @Listener
        public void closed(NpcDialogueCloseEvent event) {
            if (event.getPlayer().getName().equals("NpcDialogueTest")) {
                this.closed.add(event.getResult());
            }
        }
    }

    private static final class DialogueLoader implements PluginLoader {

        private final PluginDescription description = InterfaceProxy.create(PluginDescription.class, Map.of(
                "getId", "npcdialoguefixture", "getName", "NPC dialogue fixture", "getVersion", "1",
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
            return path -> path.getFileName().toString().equals("npc-dialogue.fixture");
        }
    }
}
