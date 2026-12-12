package org.cloudburstmc.server.npc.dialogue;

import lombok.Getter;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.event.npc.dialogue.NpcDialogueActionEvent;
import org.cloudburstmc.api.event.npc.dialogue.NpcDialogueCloseEvent;
import org.cloudburstmc.api.npc.dialogue.*;
import org.cloudburstmc.protocol.bedrock.packet.NpcDialoguePacket;
import org.cloudburstmc.protocol.bedrock.packet.NpcRequestPacket;
import org.cloudburstmc.server.entity.misc.EntityNpc;
import org.cloudburstmc.server.player.CloudPlayer;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

public class CloudNpcDialogueSession implements NpcDialogueSession {

    @Getter
    private final CloudPlayer player;

    @Getter
    private final EntityNpc npc;

    @Getter
    private final NpcDialogue dialogue;

    private final String sceneName;
    private final String actionJson;

    private final BiConsumer<CloudNpcDialogueSession, NpcDialogueCloseReason> onClose;
    private final Consumer<CloudNpcDialogueSession> onShown;
    private final Runnable afterClose;

    private final CompletableFuture<NpcDialogueResult> result = new CompletableFuture<>();
    private final CompletionStage<NpcDialogueResult> resultView = this.result.minimalCompletionStage();

    @Getter
    private boolean closed;
    private boolean sent;
    private boolean sending;
    private boolean openingAcknowledged;

    public CloudNpcDialogueSession(CloudPlayer player, EntityNpc npc, NpcDialogue dialogue,
                                   String sceneName, String actionJson,
                                   BiConsumer<CloudNpcDialogueSession, NpcDialogueCloseReason> onClose,
                                   Consumer<CloudNpcDialogueSession> onShown, Runnable afterClose) {
        this.player = player;
        this.npc = npc;
        this.dialogue = dialogue;
        this.sceneName = sceneName;
        this.actionJson = actionJson;
        this.onClose = onClose;
        this.onShown = onShown;
        this.afterClose = afterClose;
    }

    @Override
    public CompletionStage<NpcDialogueResult> result() {
        return this.resultView;
    }

    public boolean isNpcUnavailable() {
        return !this.npc.isValid() || this.npc.getLevel() != this.player.getLevel() || !this.npc.getViewers().contains(this.player);
    }

    @Override
    public boolean close() {
        this.checkThread();
        return this.finish(NpcDialogueCloseReason.SERVER_CLOSED, null, true);
    }

    public void tick() {
        if (this.closed) {
            return;
        }

        if (this.isNpcUnavailable()) {
            this.finish(NpcDialogueCloseReason.ENTITY_REMOVED, null, true);
            return;
        }

        if (!this.sent && !this.sending) {
            this.sending = true;
            try {
                if (this.player.sendPacket(this.packet(NpcDialoguePacket.Action.OPEN), () -> !this.closed)) {
                    this.sent = true;
                    this.onShown.accept(this);
                } else {
                    this.finish(NpcDialogueCloseReason.CANCELLED, null, true);
                }
            } finally {
                this.sending = false;
            }
        }
    }

    public void handleRequest(NpcRequestPacket packet) {
        if (this.closed || !this.sent || packet.getRuntimeEntityId() != this.npc.getRuntimeId()) {
            return;
        }

        if (!this.sceneName.equals(packet.getSceneName())) {
            return;
        }

        if (this.isNpcUnavailable()) {
            this.finish(NpcDialogueCloseReason.ENTITY_REMOVED, null, true);
            return;
        }

        switch (packet.getRequestType()) {
            case EXECUTE_OPENING_COMMANDS -> {
                if (!this.openingAcknowledged) {
                    this.openingAcknowledged = true;
                    this.npc.executeCommands(this.player, this.dialogue.openingCommands());
                }
            }
            case EXECUTE_COMMAND_ACTION -> {
                int index = packet.getActionType();
                if (index >= 0 && index < this.dialogue.buttons().size()) {
                    this.finish(NpcDialogueCloseReason.SELECTED, this.dialogue.buttons().get(index), true);
                }
            }
            case EXECUTE_CLOSING_COMMANDS -> this.finish(NpcDialogueCloseReason.USER_CLOSED, null, true);
            default -> {}
        }
    }

    public boolean finish(NpcDialogueCloseReason reason, @Nullable NpcDialogueButton button, boolean events) {
        if (this.closed) {
            return false;
        }

        NpcDialogueResult outcome = new NpcDialogueResult(reason, button);
        this.closed = true;
        this.onClose.accept(this, reason);

        try {
            if (events) {
                if (this.sent) {
                    if (button != null) {
                        this.npc.executeCommands(this.player, button.commands());
                    }
                    this.npc.executeCommands(this.player, this.dialogue.closingCommands());
                }

                if (button != null) {
                    this.player.getServer().getEventManager().fire(new NpcDialogueActionEvent(this, button));
                }
            }
        } finally {
            try {
                if (events) {
                    this.player.getServer().getEventManager().fire(new NpcDialogueCloseEvent(this, outcome));
                }
            } finally {
                try {
                    this.result.complete(outcome);
                } finally {
                    this.afterClose.run();
                }
            }
        }

        return true;
    }

    public void sendClose() {
        this.player.sendPacket(this.packet(NpcDialoguePacket.Action.CLOSE));
    }

    private NpcDialoguePacket packet(NpcDialoguePacket.Action action) {
        NpcDialoguePacket packet = new NpcDialoguePacket();
        packet.setUniqueEntityId(this.npc.getUniqueId());
        packet.setAction(action);
        packet.setSceneName(action == NpcDialoguePacket.Action.OPEN ? this.sceneName : "");
        packet.setNpcName(action == NpcDialoguePacket.Action.OPEN ? this.dialogue.npcName() : "");
        packet.setDialogue(action == NpcDialoguePacket.Action.OPEN ? this.dialogue.text() : "");
        packet.setActionJson(action == NpcDialoguePacket.Action.OPEN ? this.actionJson : "");

        return packet;
    }

    private void checkThread() {
        if (!this.player.getServer().isPrimaryThread()) {
            throw new IllegalStateException("NPC dialogues must be accessed on the server thread");
        }
    }
}
