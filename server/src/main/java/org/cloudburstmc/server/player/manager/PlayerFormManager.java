package org.cloudburstmc.server.player.manager;

import lombok.RequiredArgsConstructor;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.event.form.FormCloseEvent;
import org.cloudburstmc.api.event.form.FormOpenEvent;
import org.cloudburstmc.api.event.form.ServerSettingsRequestEvent;
import org.cloudburstmc.api.event.inventory.InventoryCloseReason;
import org.cloudburstmc.api.form.Form;
import org.cloudburstmc.api.form.FormCloseReason;
import org.cloudburstmc.api.form.FormResult;
import org.cloudburstmc.protocol.bedrock.data.ModalFormCancelReason;
import org.cloudburstmc.protocol.bedrock.packet.*;
import org.cloudburstmc.server.inventory.view.CloudPlayerInventoryView;
import org.cloudburstmc.server.network.form.FormCodec;
import org.cloudburstmc.server.player.CloudPlayer;
import tools.jackson.databind.JsonNode;

import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.TimeUnit;

@RequiredArgsConstructor
public class PlayerFormManager {

    private static final long SETTINGS_READY_DELAY_NANOS = TimeUnit.SECONDS.toNanos(1);

    private final CloudPlayer player;
    private @Nullable Opening<?> current;
    private long nextId;
    private long lastSettingsRequest;
    private boolean disconnected;

    public @Nullable Form<?> getOpenForm() {
        this.checkThread();
        return this.current == null ? null : this.current.form;
    }

    public <R> CompletionStage<FormResult<R>> show(Form<R> form) {
        return this.show(form, false);
    }

    public boolean close(FormCloseReason reason) {
        this.checkThread();
        Opening<?> opening = this.current;
        if (opening == null) {
            return false;
        }

        this.current = null;
        try {
            if (opening.sent && this.player.isConnected()) {
                this.player.sendPacket(new ClientboundCloseFormPacket());
            }
        } finally {
            this.complete(opening, new FormResult.Closed<>(reason));
        }

        return true;
    }

    public void disconnect() {
        this.disconnected = true;
        this.close(FormCloseReason.DISCONNECT);
    }

    public void tick() {
        Opening<?> opening = this.current;
        if (opening == null || opening.sent || opening.sending || !this.player.isClientInitialized()) {
            return;
        }

        // The client needs time to construct its settings page (MCPE-94012).
        if (opening.settings && System.nanoTime() - opening.sendAfterNanos < 0) {
            return;
        }

        if (!opening.settings && (this.player.getInventoryManager().getOpenView() != null || this.player.getInventoryManager().isClosingWindow())) {
            return;
        }

        BedrockPacket packet;
        if (opening.settings) {
            ServerSettingsResponsePacket request = new ServerSettingsResponsePacket();
            request.setFormId(opening.id);
            request.setFormData(opening.json);
            packet = request;
        } else {
            ModalFormRequestPacket request = new ModalFormRequestPacket();
            request.setFormId(opening.id);
            request.setFormData(opening.json);
            packet = request;
        }

        opening.sending = true;
        try {
            if (this.player.sendPacket(packet, () -> this.current == opening)) {
                opening.sent = true;
            } else if (this.current == opening) {
                this.close(FormCloseReason.CANCELLED);
            }
        } finally {
            opening.sending = false;
        }
    }

    public void handleResponse(ModalFormResponsePacket packet) {
        Opening<?> opening = this.current;
        if (opening == null || !opening.sent || opening.id != packet.getFormId()) {
            return;
        }

        this.current = null;
        this.respond(opening, packet);
    }

    public void handleSettingsRequest() {
        long now = System.nanoTime();
        if (!this.player.isSpawned() || !this.player.isClientInitialized() || (this.lastSettingsRequest != 0 && now - this.lastSettingsRequest < TimeUnit.SECONDS.toNanos(1))) {
            return;
        }

        this.lastSettingsRequest = now;

        ServerSettingsRequestEvent event = new ServerSettingsRequestEvent(this.player);
        this.player.getServer().getEventManager().fire(event);
        if (event.getForm() != null) {
            this.show(event.getForm(), true);
        }
    }

    private <R> CompletionStage<FormResult<R>> show(Form<R> form, boolean settings) {
        this.checkThread();
        Objects.requireNonNull(form, "form");

        if (this.disconnected || !this.player.isConnected()) {
            return CompletableFuture.completedStage(new FormResult.Closed<>(FormCloseReason.DISCONNECT));
        }

        if (!this.player.isSpawned() || !this.player.isClientInitialized()) {
            return CompletableFuture.completedStage(new FormResult.Closed<>(FormCloseReason.NOT_READY));
        }

        if (this.player.getOpenDialog() != null || this.player.getOpenNpcDialogue() != null || this.player.getInventoryManager().isOpeningView()) {
            return CompletableFuture.completedStage(new FormResult.Closed<>(FormCloseReason.USER_BUSY));
        }

        if (this.nextId > 0xffff_ffffL) {
            throw new IllegalStateException("Form IDs exhausted for this connection");
        }

        Opening<R> opening = new Opening<>((int) this.nextId++, form, FormCodec.encode(form), settings, settings ? System.nanoTime() + SETTINGS_READY_DELAY_NANOS : 0);
        Opening<?> previous = this.current;
        this.current = opening;

        if (previous != null) {
            if (previous.sent) {
                this.player.sendPacket(new ClientboundCloseFormPacket());
            }

            this.complete(previous, new FormResult.Closed<>(FormCloseReason.REPLACED));
        }

        // Event and completion handlers may have replaced the current request.
        if (this.current == opening) {
            FormOpenEvent event = new FormOpenEvent(this.player, form);
            this.player.getServer().getEventManager().fire(event);

            if (this.current == opening) {
                if (event.cancellation().isCancelled()) {
                    this.close(FormCloseReason.CANCELLED);
                } else {
                    this.player.getNpcDialogueManager().closeEditor();
                    if (this.current == opening && !settings && !(this.player.getInventoryManager().getOpenView() instanceof CloudPlayerInventoryView)) {
                        this.player.getInventoryManager().closeView(InventoryCloseReason.OPEN_NEW);
                    }
                }
            }
        }

        return opening.result.minimalCompletionStage();
    }

    private <R> void respond(Opening<R> opening, ModalFormResponsePacket packet) {
        FormResult<R> result;
        try {
            if (packet.getCancelReason() != null && packet.getCancelReason().isPresent()) {
                result = new FormResult.Closed<>(packet.getCancelReason().get() == ModalFormCancelReason.USER_BUSY ? FormCloseReason.USER_BUSY : FormCloseReason.USER_CLOSED);
            } else if (packet.getFormData() == null) {
                result = new FormResult.Closed<>(FormCloseReason.INVALID_RESPONSE);
            } else {
                JsonNode value = FormCodec.readResponse(packet.getFormData());
                result = value.isNull() ? new FormResult.Closed<>(FormCloseReason.USER_CLOSED) : new FormResult.Submitted<>(FormCodec.decode(opening.form, value));
            }
        } catch (RuntimeException exception) {
            result = new FormResult.Closed<>(FormCloseReason.INVALID_RESPONSE);
        }

        this.complete(opening, result);
    }

    private <R> void complete(Opening<R> opening, FormResult<R> result) {
        try {
            this.player.getServer().getEventManager().fire(new FormCloseEvent(this.player, opening.form, result));
        } finally {
            opening.result.complete(result);
        }
    }

    private void checkThread() {
        if (!this.player.getServer().isPrimaryThread()) {
            throw new IllegalStateException("Forms must be accessed on the server thread");
        }
    }

    @RequiredArgsConstructor
    private static final class Opening<R> {

        private final int id;
        private final Form<R> form;
        private final String json;
        private final boolean settings;
        private final long sendAfterNanos;
        private final CompletableFuture<FormResult<R>> result = new CompletableFuture<>();
        private boolean sent;
        private boolean sending;
    }
}
