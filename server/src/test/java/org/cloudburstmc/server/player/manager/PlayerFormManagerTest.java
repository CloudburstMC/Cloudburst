package org.cloudburstmc.server.player.manager;

import net.kyori.adventure.text.Component;
import org.cloudburstmc.api.form.FormCloseReason;
import org.cloudburstmc.api.form.FormResult;
import org.cloudburstmc.api.form.ModalForm;
import org.cloudburstmc.api.form.SimpleForm;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.protocol.bedrock.data.ModalFormCancelReason;
import org.cloudburstmc.protocol.bedrock.packet.*;
import org.cloudburstmc.server.testutil.HeadlessServer;
import org.cloudburstmc.server.testutil.TestPlayer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;

class PlayerFormManagerTest {

    private final List<BedrockPacket> packets = new ArrayList<>();
    private final SimpleForm form = SimpleForm.builder("Menu").button("One").button("Two").build();
    private TestPlayer connection;
    private int tick;

    @BeforeEach
    void join() {
        this.connection = TestPlayer.join("FormTest", HeadlessServer.level(),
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
    void submissionsCompleteOnceAndIgnoreUnknownIds() {
        CompletableFuture<FormResult<Integer>> result = this.connection.getPlayer().showForm(this.form).toCompletableFuture();
        this.flush();
        int id = this.request().getFormId();
        this.receive(response(id + 1, "0"));
        assertFalse(result.isDone());
        this.receive(response(id, "1"));
        assertEquals(new FormResult.Submitted<>(1), result.join());
        assertNull(this.connection.getPlayer().getOpenForm());
        this.receive(response(id, "0"));
        assertEquals(new FormResult.Submitted<>(1), result.join());
    }

    @Test
    void sameTickReplacementSendsOnlyTheFinalForm() {
        CompletableFuture<FormResult<Integer>> previous = this.connection.getPlayer()
                .showForm(this.form).toCompletableFuture();
        ModalForm modal = new ModalForm("Replacement", "Continue?", "Yes", "No");
        CompletableFuture<FormResult<Boolean>> replacement = this.connection.getPlayer()
                .showForm(modal).toCompletableFuture();
        assertEquals(new FormResult.Closed<>(FormCloseReason.REPLACED), previous.join());

        this.flush();
        List<ModalFormRequestPacket> requests = this.packets.stream()
                .filter(ModalFormRequestPacket.class::isInstance)
                .map(ModalFormRequestPacket.class::cast).toList();
        assertEquals(1, requests.size());
        assertTrue(requests.getFirst().getFormData().contains("Replacement"));
        assertFalse(this.packets.stream().anyMatch(ClientboundCloseFormPacket.class::isInstance));
        this.receive(response(requests.getFirst().getFormId(), "true"));
        assertEquals(new FormResult.Submitted<>(true), replacement.join());
        assertNull(this.connection.getPlayer().getOpenForm());
    }

    @Test
    void replacementRejectsThePreviousResponse() {
        CompletableFuture<FormResult<Integer>> previous = this.connection.getPlayer().showForm(this.form).toCompletableFuture();
        this.flush();
        int oldId = this.request().getFormId();
        this.packets.clear();
        CompletableFuture<FormResult<Integer>> replacement = this.connection.getPlayer().showForm(this.form).toCompletableFuture();
        this.flush();
        int id = this.request().getFormId();
        assertNotEquals(oldId, id);
        assertEquals(new FormResult.Closed<>(FormCloseReason.REPLACED), previous.join());
        assertTrue(this.packets.stream().anyMatch(ClientboundCloseFormPacket.class::isInstance));
        this.receive(response(oldId, "0"));
        assertFalse(replacement.isDone());
        this.receive(response(id, "0"));
        assertEquals(new FormResult.Submitted<>(0), replacement.join());
    }

    @Test
    void callbacksCanOpenTheNextForm() {
        this.connection.getPlayer().showForm(this.form).thenAccept(result -> {
            if (result instanceof FormResult.Submitted<Integer>) {
                this.connection.getPlayer().showForm(new ModalForm("Next", "Continue?", "Yes", "No"));
            }
        });
        this.flush();
        int id = this.request().getFormId();
        this.packets.clear();
        this.receive(response(id, "0"));
        assertInstanceOf(ModalForm.class, this.connection.getPlayer().getOpenForm());
        assertNotEquals(id, this.request().getFormId());
    }

    @Test
    void cancellationAndMalformedResponsesHaveDistinctResults() {
        CompletableFuture<FormResult<Integer>> busy = this.connection.getPlayer().showForm(this.form).toCompletableFuture();
        this.flush();
        ModalFormResponsePacket cancellation = response(this.request().getFormId(), null);
        cancellation.setCancelReason(Optional.of(ModalFormCancelReason.USER_BUSY));
        this.receive(cancellation);
        assertEquals(new FormResult.Closed<>(FormCloseReason.USER_BUSY), busy.join());

        this.packets.clear();
        CompletableFuture<FormResult<Integer>> malformed = this.connection.getPlayer().showForm(this.form).toCompletableFuture();
        this.flush();
        this.receive(response(this.request().getFormId(), "-1"));
        assertEquals(new FormResult.Closed<>(FormCloseReason.INVALID_RESPONSE), malformed.join());
    }

    @Test
    void waitsForVirtualInventoryCloseConfirmation() {
        this.connection.getPlayer().getServer().createVirtualInventory(10, Component.text("Inventory"))
                .open(this.connection.getPlayer());
        this.flush();
        long sessionId = this.packets.stream().filter(VirtualContainerOpenPacket.class::isInstance)
                .map(VirtualContainerOpenPacket.class::cast).findFirst().orElseThrow().getSessionId();
        this.packets.clear();
        this.connection.getPlayer().showForm(this.form);
        this.flush();
        assertFalse(this.packets.stream().anyMatch(ModalFormRequestPacket.class::isInstance));

        VirtualContainerClosePacket closed = new VirtualContainerClosePacket();
        closed.setSessionId(sessionId);
        closed.setKind(VirtualContainerClosePacket.Kind.CLOSED);
        closed.setCause(VirtualContainerClosePacket.Cause.SERVER_REQUESTED);
        this.receive(closed);
        assertNotNull(this.request());
        int confirmation = -1;
        int opening = -1;
        for (int index = 0; index < this.packets.size(); index++) {
            if (this.packets.get(index) instanceof VirtualContainerClosePacket close
                    && close.getKind() == VirtualContainerClosePacket.Kind.CONFIRMED) {
                confirmation = index;
            }
            if (this.packets.get(index) instanceof ModalFormRequestPacket) {
                opening = index;
            }
        }
        assertTrue(confirmation >= 0 && opening > confirmation);
    }

    @Test
    void disconnectCompletesOutstandingForms() {
        CompletableFuture<FormResult<Integer>> result = this.connection.getPlayer().showForm(this.form).toCompletableFuture();
        this.connection.leave();
        this.connection = null;
        assertEquals(new FormResult.Closed<>(FormCloseReason.DISCONNECT), result.join());
    }

    @Test
    void replacementCallbacksCannotLoseTheirNewOpening() {
        ModalForm newer = new ModalForm("Callback", "Continue?", "Yes", "No");
        this.connection.getPlayer().showForm(this.form).thenAccept(result -> {
            if (result.equals(new FormResult.Closed<>(FormCloseReason.REPLACED))) {
                this.connection.getPlayer().showForm(newer);
            }
        });
        CompletableFuture<FormResult<Integer>> replaced = this.connection.getPlayer()
                .showForm(this.form).toCompletableFuture();
        assertEquals(new FormResult.Closed<>(FormCloseReason.REPLACED), replaced.join());
        assertSame(newer, this.connection.getPlayer().getOpenForm());
    }

    @Test
    void serverCloseAndLegacyNullCompleteWithoutSubmission() {
        CompletableFuture<FormResult<Integer>> closed = this.connection.getPlayer().showForm(this.form).toCompletableFuture();
        this.flush();
        assertTrue(this.connection.getPlayer().closeForm());
        assertFalse(this.connection.getPlayer().closeForm());
        assertEquals(new FormResult.Closed<>(FormCloseReason.SERVER_CLOSED), closed.join());

        this.packets.clear();
        CompletableFuture<FormResult<Integer>> legacy = this.connection.getPlayer().showForm(this.form).toCompletableFuture();
        this.flush();
        this.receive(response(this.request().getFormId(), "null\n"));
        assertEquals(new FormResult.Closed<>(FormCloseReason.USER_CLOSED), legacy.join());
    }

    private ModalFormRequestPacket request() {
        return this.packets.stream().filter(ModalFormRequestPacket.class::isInstance)
                .map(ModalFormRequestPacket.class::cast).findFirst().orElseThrow();
    }

    private void receive(BedrockPacket packet) {
        this.connection.receive(packet);
        this.connection.tickBeforeLevels();
        this.flush();
    }

    private void flush() {
        this.connection.tickAfterLevels(++this.tick);
    }

    private static ModalFormResponsePacket response(int id, String json) {
        ModalFormResponsePacket packet = new ModalFormResponsePacket();
        packet.setFormId(id);
        packet.setFormData(json);
        packet.setCancelReason(Optional.empty());
        return packet;
    }
}
