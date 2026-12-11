package org.cloudburstmc.server.player.manager;

import org.cloudburstmc.api.form.FormCloseReason;
import org.cloudburstmc.api.form.FormResult;
import org.cloudburstmc.api.form.SimpleForm;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.protocol.bedrock.data.inventory.ContainerId;
import org.cloudburstmc.protocol.bedrock.data.inventory.ContainerType;
import org.cloudburstmc.protocol.bedrock.packet.BedrockPacket;
import org.cloudburstmc.protocol.bedrock.packet.ContainerClosePacket;
import org.cloudburstmc.protocol.bedrock.packet.ModalFormRequestPacket;
import org.cloudburstmc.protocol.bedrock.packet.UpdateBlockPacket;
import org.cloudburstmc.server.container.screen.CloudPlayerInventoryScreen;
import org.cloudburstmc.server.testutil.HeadlessServer;
import org.cloudburstmc.server.testutil.TestPlayer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;

class PlayerInventoryCloseTest {

    private final List<BedrockPacket> packets = new ArrayList<>();
    private TestPlayer connection;
    private CloudPlayerInventoryScreen inventory;
    private int tick;

    @BeforeEach
    void join() {
        this.connection = TestPlayer.join("InventoryClose", HeadlessServer.level(),
                Vector3f.from(8.5f, 80, 8.5f), this.packets::add);
        this.tick = HeadlessServer.get().getTick();
        this.inventory = new CloudPlayerInventoryScreen(this.connection.getPlayer());
        this.connection.getPlayer().getInventoryManager().openScreen(this.inventory);
        this.flush();
        this.packets.clear();
    }

    @AfterEach
    void leave() {
        if (this.connection != null) {
            this.connection.leave();
        }
    }

    @Test
    void formsLeaveThePlayerInventoryOpenUntilTheClientClosesIt() {
        SimpleForm form = SimpleForm.builder("Form").button("Continue").build();
        this.connection.getPlayer().showForm(form);
        this.flush();
        assertSame(this.inventory, this.connection.getPlayer().getInventoryManager().getOpenContainer());
        assertSame(form, this.connection.getPlayer().getOpenForm());
        assertFalse(this.connection.getPlayer().getInventoryManager().isClosingWindow());
        assertFalse(this.packets.stream().anyMatch(ContainerClosePacket.class::isInstance));
        assertFalse(this.packets.stream().anyMatch(UpdateBlockPacket.class::isInstance));
        assertFalse(this.packets.stream().anyMatch(ModalFormRequestPacket.class::isInstance));

        this.closeFromClient();
        assertNull(this.connection.getPlayer().getInventoryManager().getOpenContainer());
        assertEquals(1, this.packets.stream().filter(ModalFormRequestPacket.class::isInstance).count());
        assertFalse(this.packets.stream().anyMatch(UpdateBlockPacket.class::isInstance));
    }

    @Test
    void cancellingAQueuedFormLeavesTheInventoryOpen() {
        CompletableFuture<FormResult<Integer>> result = this.connection.getPlayer()
                .showForm(SimpleForm.builder("Form").button("Continue").build()).toCompletableFuture();
        assertTrue(this.connection.getPlayer().closeForm());
        assertSame(this.inventory, this.connection.getPlayer().getInventoryManager().getOpenContainer());
        this.closeFromClient();
        assertEquals(new FormResult.Closed<>(FormCloseReason.SERVER_CLOSED), result.join());
        assertFalse(this.packets.stream().anyMatch(ModalFormRequestPacket.class::isInstance));
    }

    @Test
    void disconnectCompletesAFormWaitingForTheInventoryToClose() {
        CompletableFuture<FormResult<Integer>> result = this.connection.getPlayer()
                .showForm(SimpleForm.builder("Form").button("Continue").build()).toCompletableFuture();
        this.connection.leave();
        this.connection = null;
        assertEquals(new FormResult.Closed<>(FormCloseReason.DISCONNECT), result.join());
        assertFalse(this.packets.stream().anyMatch(UpdateBlockPacket.class::isInstance));
    }

    private void closeFromClient() {
        ContainerClosePacket packet = new ContainerClosePacket();
        packet.setId((byte) ContainerId.INVENTORY);
        packet.setType(ContainerType.NONE);
        packet.setServerInitiated(false);
        this.connection.receive(packet);
        this.connection.tickBeforeLevels();
        this.flush();
    }

    private void flush() {
        this.connection.tickAfterLevels(++this.tick);
    }
}
