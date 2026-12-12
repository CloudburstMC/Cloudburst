package org.cloudburstmc.server.player.manager;

import lombok.RequiredArgsConstructor;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.dialog.Dialog;
import org.cloudburstmc.api.dialog.DialogCloseReason;
import org.cloudburstmc.api.dialog.DialogSession;
import org.cloudburstmc.api.event.dialog.DialogOpenEvent;
import org.cloudburstmc.protocol.bedrock.packet.ServerboundDataDrivenScreenClosedPacket;
import org.cloudburstmc.protocol.bedrock.packet.ServerboundDataStorePacket;
import org.cloudburstmc.server.dialog.CloudDialogSession;
import org.cloudburstmc.server.player.CloudPlayer;

@RequiredArgsConstructor
public class PlayerDialogManager {

    private final CloudPlayer player;

    private @Nullable CloudDialogSession current;
    private long nextId = 1;
    private boolean disconnected;

    public @Nullable DialogSession getCurrent() {
        this.checkThread();
        return this.current;
    }

    public DialogSession show(Dialog dialog) {
        this.checkThread();

        if (this.nextId > 0xffff_ffffL) {
            throw new IllegalStateException("DDUI dialog IDs exhausted for this connection");
        }

        CloudDialogSession session = new CloudDialogSession(this.player, dialog, (int) this.nextId++, ended -> {
            if (this.current == ended) {
                this.current = null;
            }
        });

        if (this.disconnected || !this.player.isConnected()) {
            session.finish(DialogCloseReason.DISCONNECT, false);
        } else if (!this.player.isSpawned() || !this.player.isClientInitialized()) {
            session.finish(DialogCloseReason.NOT_READY, false);
        } else if (this.current != null
                || this.player.getOpenForm() != null
                || this.player.getOpenNpcDialogue() != null
                || this.player.getInventoryManager().getOpenView() != null
                || this.player.getInventoryManager().isOpeningView()
                || this.player.getInventoryManager().hasPendingView()
                || this.player.getInventoryManager().isClosingWindow()) {
            session.finish(DialogCloseReason.USER_BUSY, false);
        } else {
            this.current = session;

            DialogOpenEvent event = new DialogOpenEvent(session);
            this.player.getServer().getEventManager().fire(event);

            if (this.current == session && event.cancellation().isCancelled()) {
                session.finish(DialogCloseReason.CANCELLED, true);
            } else if (this.current == session) {
                this.player.getNpcDialogueManager().closeEditor();
            }
        }

        return session;
    }

    public void tick() {
        CloudDialogSession session = this.current;
        if (session != null) {
            session.send();
        }
    }

    public void disconnect() {
        this.disconnected = true;

        CloudDialogSession session = this.current;
        if (session != null) {
            session.finish(DialogCloseReason.DISCONNECT, true);
        }
    }

    public void handleUpdate(ServerboundDataStorePacket packet) {
        CloudDialogSession session = this.current;
        if (session != null) {
            session.handleUpdate(packet.getUpdate());
        }
    }

    public void handleClose(ServerboundDataDrivenScreenClosedPacket packet) {
        CloudDialogSession session = this.current;
        if (session != null && packet.getFormId() != null && packet.getFormId() == session.getId()) {
            session.handleClose(packet);
        }
    }

    private void checkThread() {
        if (!this.player.getServer().isPrimaryThread()) {
            throw new IllegalStateException("DDUI dialogs must be accessed on the server thread");
        }
    }
}
