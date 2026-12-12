package org.cloudburstmc.server.player.manager;

import lombok.RequiredArgsConstructor;
import net.kyori.adventure.text.Component;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.entity.misc.Npc;
import org.cloudburstmc.api.event.npc.NpcEditEvent;
import org.cloudburstmc.api.event.npc.dialogue.NpcDialogueOpenEvent;
import org.cloudburstmc.api.npc.dialogue.NpcDialogue;
import org.cloudburstmc.api.npc.dialogue.NpcDialogueCloseReason;
import org.cloudburstmc.api.npc.dialogue.NpcDialogueSession;
import org.cloudburstmc.api.player.GameMode;
import org.cloudburstmc.protocol.adventure.BedrockLegacyTextSerializer;
import org.cloudburstmc.protocol.bedrock.data.NpcRequestType;
import org.cloudburstmc.protocol.bedrock.data.entity.EntityDataTypes;
import org.cloudburstmc.protocol.bedrock.packet.NpcDialoguePacket;
import org.cloudburstmc.protocol.bedrock.packet.NpcRequestPacket;
import org.cloudburstmc.server.entity.misc.EntityNpc;
import org.cloudburstmc.server.network.npc.NpcDialogueCodec;
import org.cloudburstmc.server.npc.NpcCatalog;
import org.cloudburstmc.server.npc.dialogue.CloudNpcDialogueSession;
import org.cloudburstmc.server.player.CloudPlayer;
import tools.jackson.core.JacksonException;

import java.nio.charset.StandardCharsets;
import java.util.Objects;

@RequiredArgsConstructor
public class PlayerNpcDialogueManager {

    private final CloudPlayer player;

    private @Nullable CloudNpcDialogueSession current;
    private @Nullable CloudNpcDialogueSession displayed;
    private @Nullable EntityNpc editor;
    private long editorGeneration;
    private long nextId;
    private boolean disconnected;
    private boolean opening;

    public @Nullable NpcDialogueSession getCurrent() {
        this.checkThread();
        return this.current;
    }

    public NpcDialogueSession show(Npc npc, NpcDialogue dialogue) {
        this.checkThread();
        Objects.requireNonNull(npc, "npc");
        Objects.requireNonNull(dialogue, "dialogue");

        if (!(npc instanceof EntityNpc entity) || npc.getServer() != this.player.getServer()) {
            throw new IllegalArgumentException("NPC must belong to this server");
        }

        String actions = NpcDialogueCodec.encodeActions(dialogue);
        this.nextId = Math.incrementExact(this.nextId);
        String scene = dialogue.sceneName() + ":" + this.nextId;

        CloudNpcDialogueSession session = new CloudNpcDialogueSession(this.player, entity, dialogue, scene, actions, this::handleClosed, this::handleShown, this::flushClose);

        if (this.disconnected || !this.player.isConnected()) {
            session.finish(NpcDialogueCloseReason.DISCONNECT, null, false);
        } else if (!this.player.isSpawned() || !this.player.isClientInitialized()) {
            session.finish(NpcDialogueCloseReason.NOT_READY, null, false);
        } else if (this.opening || this.isBusy()) {
            session.finish(NpcDialogueCloseReason.USER_BUSY, null, false);
        } else {
            if (session.isNpcUnavailable()) {
                throw new IllegalArgumentException("NPC must be alive and visible in the player's level");
            }

            this.opening = true;
            try {
                CloudNpcDialogueSession previous = this.current;
                this.current = session;

                if (previous != null) {
                    previous.finish(NpcDialogueCloseReason.REPLACED, null, true);
                }

                if (this.current != session) {
                    return session;
                }

                if (!this.player.isConnected() || this.disconnected) {
                    session.finish(NpcDialogueCloseReason.DISCONNECT, null, false);
                    return session;
                }

                if (this.isBusy()) {
                    session.finish(NpcDialogueCloseReason.USER_BUSY, null, false);
                    return session;
                }

                NpcDialogueOpenEvent event = new NpcDialogueOpenEvent(session);
                this.player.getServer().getEventManager().fire(event);

                if (this.current == session && event.cancellation().isCancelled()) {
                    session.finish(NpcDialogueCloseReason.CANCELLED, null, true);
                }
            } finally {
                this.opening = false;
            }
        }

        return session;
    }

    public boolean openEditor(Npc npc) {
        this.checkThread();
        if (!(npc instanceof EntityNpc entity) || this.cannotEdit(entity) || this.isBusy()) {
            return false;
        }

        this.close();
        if (this.current != null || this.isBusy() || this.cannotEdit(entity)) {
            return false;
        }

        this.editor = entity;
        long generation = ++this.editorGeneration;
        if (!entity.sendData(this.player, () -> this.canSendEditor(entity, generation))) {
            if (this.editorGeneration == generation) {
                this.editor = null;
            }
            return false;
        }

        NpcDialoguePacket packet = new NpcDialoguePacket();
        packet.setUniqueEntityId(entity.getUniqueId());
        packet.setAction(NpcDialoguePacket.Action.OPEN);
        packet.setSceneName("");
        packet.setDialogue("");
        packet.setNpcName("");
        packet.setActionJson("");

        boolean sent = this.player.sendPacket(packet, () -> this.canSendEditor(entity, generation));
        if (!sent && this.editorGeneration == generation) {
            this.editor = null;
        }

        return sent;
    }

    public void close() {
        this.closeEditor();

        CloudNpcDialogueSession session = this.current;
        if (session != null) {
            session.close();
        }

        this.flushClose();
    }

    public void closeEditor() {
        EntityNpc npc = this.editor;
        this.editor = null;

        if (npc == null || !this.player.isConnected()) {
            return;
        }

        NpcDialoguePacket packet = new NpcDialoguePacket();
        packet.setUniqueEntityId(npc.getUniqueId());
        packet.setAction(NpcDialoguePacket.Action.CLOSE);
        packet.setSceneName("");
        packet.setDialogue("");
        packet.setNpcName("");
        packet.setActionJson("");

        this.player.sendPacket(packet);
    }

    public void tick() {
        if (this.editor != null && this.cannotEdit(this.editor)) {
            this.closeEditor();
        }

        CloudNpcDialogueSession session = this.current;
        if (session != null) {
            session.tick();
        }
    }

    public void handleRequest(NpcRequestPacket packet) {
        if (packet.getSceneName() != null && packet.getSceneName().isEmpty() && this.editor != null) {
            this.handleEditorRequest(packet);
            return;
        }

        CloudNpcDialogueSession session = this.current;
        if (session != null) {
            session.handleRequest(packet);
        }
    }

    public void disconnect() {
        this.disconnected = true;
        this.editor = null;

        CloudNpcDialogueSession session = this.current;
        if (session != null) {
            session.finish(NpcDialogueCloseReason.DISCONNECT, null, true);
        }

        this.displayed = null;
    }

    private void handleEditorRequest(NpcRequestPacket packet) {
        EntityNpc npc = this.editor;
        if (npc == null || this.current != null || packet.getRuntimeEntityId() != npc.getRuntimeId() || this.cannotEdit(npc) || this.isBusy()) {
            return;
        }

        if (packet.getRequestType() == NpcRequestType.EXECUTE_CLOSING_COMMANDS) {
            NpcDialogue dialogue = npc.getDialogue();
            if (dialogue != null) {
                npc.executeCommands(this.player, dialogue.closingCommands());
            }
            return;
        }

        if (packet.getRequestType() == NpcRequestType.EXECUTE_OPENING_COMMANDS) {
            NpcDialogue dialogue = npc.getDialogue();
            if (dialogue != null) {
                npc.executeCommands(this.player, dialogue.openingCommands());
            }
            return;
        }

        if (packet.getRequestType() == NpcRequestType.EXECUTE_COMMAND_ACTION) {
            NpcDialogue dialogue = npc.getDialogue();
            int index = packet.getActionType();
            if (dialogue != null && index >= 0 && index < dialogue.buttons().size()) {
                npc.executeCommands(this.player, dialogue.buttons().get(index).commands());
            }
            return;
        }

        NpcDialogue original = npc.getDialogue();
        Component originalName = npc.customName();
        NpcDialogue previous = this.editorSnapshot(npc);
        int previousSkin = npc.getSkin();
        long generation = this.editorGeneration;

        EditorChange change;
        try {
            change = this.prepareEdit(previous, previousSkin, packet);
        } catch (IllegalArgumentException | JacksonException exception) {
            npc.sendData(this.player);
            return;
        }

        if (change == null) {
            return;
        }

        NpcEditEvent event = new NpcEditEvent(this.player, npc, previous, previousSkin, change.dialogue(), change.skin());
        this.player.getServer().getEventManager().fire(event);

        if (event.cancellation().isCancelled()
                || !this.canSendEditor(npc, generation)
                || npc.getDialogue() != original
                || npc.getSkin() != previousSkin
                || !Objects.equals(npc.customName(), originalName)) {
            npc.sendData(this.player);
            return;
        }

        NpcDialogueCodec.encodeActions(event.getDialogue());
        if (NpcCatalog.isUnknownSkin(event.getSkin())) {
            throw new IllegalArgumentException("NPC edit listener supplied an unknown skin: " + event.getSkin());
        }

        npc.setDialogue(event.getDialogue());
        npc.setSkin(event.getSkin());
        npc.customName(BedrockLegacyTextSerializer.getInstance().deserialize(event.getDialogue().npcName()));
        npc.flushEntityData();
    }

    private NpcDialogue editorSnapshot(EntityNpc npc) {
        NpcDialogue dialogue = npc.getDialogue();
        CharSequence nameplate = npc.getData().get(EntityDataTypes.NAME);
        String name = nameplate == null ? npc.getName() : nameplate.toString();

        if (dialogue == null) {
            return NpcDialogue.builder("cloudburst:default", name).build();
        }

        return new NpcDialogue(dialogue.sceneName(), name, dialogue.text(), dialogue.buttons(), dialogue.openingCommands(), dialogue.closingCommands());
    }

    private @Nullable EditorChange prepareEdit(NpcDialogue previous, int skin, NpcRequestPacket packet) {
        String input = packet.getCommand();
        if (input == null || input.getBytes(StandardCharsets.UTF_8).length > 1024 * 1024) {
            throw new IllegalArgumentException("NPC edit exceeds 1 MiB");
        }

        NpcDialogue dialogue = switch (packet.getRequestType()) {
            case SET_NAME -> new NpcDialogue(previous.sceneName(), input, previous.text(), previous.buttons(), previous.openingCommands(), previous.closingCommands());
            case SET_INTERACTION_TEXT -> new NpcDialogue(previous.sceneName(), previous.npcName(), input, previous.buttons(), previous.openingCommands(), previous.closingCommands());
            case SET_ACTION -> NpcDialogueCodec.decodeActions(input, previous);
            case SET_SKIN -> previous;
            default -> null;
        };

        if (dialogue == null) {
            return null;
        }

        int proposedSkin = packet.getRequestType() == NpcRequestType.SET_SKIN ? packet.getActionType() : skin;
        if (NpcCatalog.isUnknownSkin(proposedSkin)) {
            throw new IllegalArgumentException("Unknown NPC skin: " + proposedSkin);
        }

        NpcDialogueCodec.encodeActions(dialogue);
        return new EditorChange(dialogue, proposedSkin);
    }

    private boolean canSendEditor(EntityNpc npc, long generation) {
        return this.editor == npc
                && this.editorGeneration == generation
                && this.current == null
                && !this.cannotEdit(npc)
                && !this.isBusy();
    }

    private boolean cannotEdit(EntityNpc npc) {
        return this.disconnected
                || !this.player.isConnected()
                || !this.player.isSpawned()
                || !this.player.isClientInitialized()
                || this.player.getGameMode() != GameMode.CREATIVE
                || !this.player.isOp()
                || !npc.isEditable()
                || !npc.isValid()
                || npc.getServer() != this.player.getServer()
                || npc.getLevel() != this.player.getLevel()
                || !npc.getViewers().contains(this.player)
                || this.player.isEntityOutOfReach(npc);
    }

    private void handleShown(CloudNpcDialogueSession session) {
        this.editor = null;
        this.displayed = session;
    }

    private void handleClosed(CloudNpcDialogueSession session, NpcDialogueCloseReason reason) {
        if (this.current == session) {
            this.current = null;
        }

        if (this.displayed == session && reason == NpcDialogueCloseReason.USER_CLOSED) {
            this.displayed = null;
        }
    }

    private void flushClose() {
        if (this.current != null) {
            return;
        }

        CloudNpcDialogueSession session = this.displayed;
        this.displayed = null;

        if (session != null && !this.disconnected && this.player.isConnected()) {
            session.sendClose();
        }
    }

    private boolean isBusy() {
        return this.player.getOpenForm() != null
                || this.player.getOpenDialog() != null
                || this.player.getInventoryManager().getOpenView() != null
                || this.player.getInventoryManager().isOpeningView()
                || this.player.getInventoryManager().hasPendingView()
                || this.player.getInventoryManager().isClosingWindow();
    }

    private void checkThread() {
        if (!this.player.getServer().isPrimaryThread()) {
            throw new IllegalStateException("NPC dialogues must be accessed on the server thread");
        }
    }

    private record EditorChange(NpcDialogue dialogue, int skin) {}
}
