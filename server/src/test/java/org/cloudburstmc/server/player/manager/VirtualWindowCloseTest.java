package org.cloudburstmc.server.player.manager;

import net.kyori.adventure.text.Component;
import org.cloudburstmc.api.inventory.VirtualInventory;
import org.cloudburstmc.api.inventory.VirtualInventoryScreen;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.protocol.bedrock.packet.BedrockPacket;
import org.cloudburstmc.protocol.bedrock.packet.VirtualContainerClosePacket;
import org.cloudburstmc.protocol.bedrock.packet.VirtualContainerOpenPacket;
import org.cloudburstmc.server.testutil.HeadlessServer;
import org.cloudburstmc.server.testutil.TestPlayer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class VirtualWindowCloseTest {

    private final List<BedrockPacket> sentPackets = new ArrayList<>();
    private TestPlayer connection;
    private VirtualInventory inventory;
    private int tick;

    @BeforeEach
    void join() {
        this.connection = TestPlayer.join("VirtualClose", HeadlessServer.level(),
                Vector3f.from(8.5f, 80, 8.5f), this.sentPackets::add);
        this.inventory = HeadlessServer.get().createVirtualInventory(9, Component.text("Close test"));
        this.tick = HeadlessServer.get().getTick();
        this.sentPackets.clear();
    }

    @AfterEach
    void leave() {
        if (this.connection != null) {
            this.connection.leave();
        }
    }

    @Test
    void clientCloseRemovesTheViewerAndSendsConfirmation() {
        VirtualContainerOpenPacket opening = this.open();
        assertTrue(this.inventory.getViewers().contains(this.connection.getPlayer()));

        this.receive(closePacket(opening.getSessionId(), VirtualContainerClosePacket.Kind.CLOSED,
                VirtualContainerClosePacket.Cause.USER_CLOSED));

        assertNull(this.connection.getPlayer().getInventoryManager().getOpenContainer());
        assertTrue(this.inventory.getViewers().isEmpty());
        this.assertConfirmed(opening.getSessionId());
    }

    @Test
    void serverCloseWaitsForTheMatchingClientAcknowledgement() {
        VirtualContainerOpenPacket opening = this.open();

        assertTrue(this.inventory.close(this.connection.getPlayer()));
        this.flush();

        assertNull(this.connection.getPlayer().getInventoryManager().getOpenContainer());
        assertTrue(this.inventory.getViewers().contains(this.connection.getPlayer()));
        VirtualContainerClosePacket request = this.closePackets().getFirst();
        assertEquals(VirtualContainerClosePacket.Kind.REQUEST, request.getKind());
        assertEquals(VirtualContainerClosePacket.Cause.SERVER_REQUESTED, request.getCause());
        assertEquals(opening.getSessionId(), request.getSessionId());

        this.sentPackets.clear();
        this.receive(closePacket(opening.getSessionId(), VirtualContainerClosePacket.Kind.CLOSED,
                VirtualContainerClosePacket.Cause.SERVER_REQUESTED));

        assertTrue(this.inventory.getViewers().isEmpty());
        this.assertConfirmed(opening.getSessionId());
    }

    @Test
    void staleAndUnassignedIdsCannotCloseTheActiveScreen() {
        VirtualContainerOpenPacket opening = this.open();
        VirtualInventoryScreen screen = assertInstanceOf(VirtualInventoryScreen.class,
                this.connection.getPlayer().getInventoryManager().getOpenContainer());

        this.receive(closePacket(opening.getSessionId() + 1, VirtualContainerClosePacket.Kind.CLOSED,
                VirtualContainerClosePacket.Cause.USER_CLOSED));
        this.receive(closePacket(0, VirtualContainerClosePacket.Kind.CLOSED,
                VirtualContainerClosePacket.Cause.USER_CLOSED));

        assertSame(screen, this.connection.getPlayer().getInventoryManager().getOpenContainer());
        assertTrue(this.inventory.getViewers().contains(this.connection.getPlayer()));
        assertTrue(this.closePackets().isEmpty());
    }

    @Test
    void aPreviousOpeningCannotCloseItsReplacement() {
        VirtualContainerOpenPacket previous = this.open();
        this.receive(closePacket(previous.getSessionId(), VirtualContainerClosePacket.Kind.CLOSED,
                VirtualContainerClosePacket.Cause.USER_CLOSED));
        VirtualContainerOpenPacket replacement = this.open();
        assertNotEquals(previous.getSessionId(), replacement.getSessionId());
        VirtualInventoryScreen screen = assertInstanceOf(VirtualInventoryScreen.class,
                this.connection.getPlayer().getInventoryManager().getOpenContainer());

        this.receive(closePacket(previous.getSessionId(), VirtualContainerClosePacket.Kind.CLOSED,
                VirtualContainerClosePacket.Cause.USER_CLOSED));

        assertSame(screen, this.connection.getPlayer().getInventoryManager().getOpenContainer());
        assertTrue(this.inventory.getViewers().contains(this.connection.getPlayer()));
        assertTrue(this.closePackets().isEmpty());
    }

    @Test
    void serverOnlyKindsFromClientsCannotCloseTheScreen() {
        VirtualContainerOpenPacket opening = this.open();
        VirtualInventoryScreen screen = assertInstanceOf(VirtualInventoryScreen.class,
                this.connection.getPlayer().getInventoryManager().getOpenContainer());

        for (VirtualContainerClosePacket.Kind kind : List.of(
                VirtualContainerClosePacket.Kind.REQUEST, VirtualContainerClosePacket.Kind.CONFIRMED)) {
            this.receive(closePacket(opening.getSessionId(), kind, VirtualContainerClosePacket.Cause.UNKNOWN));
        }

        assertSame(screen, this.connection.getPlayer().getInventoryManager().getOpenContainer());
        assertTrue(this.inventory.getViewers().contains(this.connection.getPlayer()));
        assertTrue(this.closePackets().isEmpty());
    }

    private VirtualContainerOpenPacket open() {
        this.sentPackets.clear();
        this.inventory.open(this.connection.getPlayer());
        this.flush();
        VirtualContainerOpenPacket opening = this.sentPackets.stream()
                .filter(VirtualContainerOpenPacket.class::isInstance)
                .map(VirtualContainerOpenPacket.class::cast)
                .findFirst().orElseThrow();
        assertNotEquals(0, opening.getSessionId());
        this.sentPackets.clear();
        return opening;
    }

    private void receive(VirtualContainerClosePacket packet) {
        this.connection.receive(packet);
        this.connection.tickBeforeLevels();
        this.flush();
    }

    private void flush() {
        this.connection.tickAfterLevels(++this.tick);
    }

    private List<VirtualContainerClosePacket> closePackets() {
        return this.sentPackets.stream()
                .filter(VirtualContainerClosePacket.class::isInstance)
                .map(VirtualContainerClosePacket.class::cast)
                .toList();
    }

    private void assertConfirmed(long sessionId) {
        List<VirtualContainerClosePacket> packets = this.closePackets();
        assertEquals(1, packets.size());
        VirtualContainerClosePacket confirmation = packets.getFirst();
        assertEquals(sessionId, confirmation.getSessionId());
        assertEquals(VirtualContainerClosePacket.Kind.CONFIRMED, confirmation.getKind());
        assertEquals(VirtualContainerClosePacket.Cause.UNKNOWN, confirmation.getCause());
    }

    private static VirtualContainerClosePacket closePacket(long sessionId,
                                                          VirtualContainerClosePacket.Kind kind,
                                                          VirtualContainerClosePacket.Cause cause) {
        VirtualContainerClosePacket packet = new VirtualContainerClosePacket();
        packet.setSessionId(sessionId);
        packet.setKind(kind);
        packet.setCause(cause);
        return packet;
    }
}
