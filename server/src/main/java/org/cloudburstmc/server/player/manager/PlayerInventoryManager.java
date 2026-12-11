package org.cloudburstmc.server.player.manager;

import lombok.Getter;
import lombok.extern.log4j.Log4j2;
import net.kyori.adventure.text.Component;
import org.checkerframework.checker.nullness.qual.NonNull;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.event.inventory.InventoryCloseEvent;
import org.cloudburstmc.api.event.inventory.InventoryCloseReason;
import org.cloudburstmc.api.event.inventory.InventoryOpenEvent;
import org.cloudburstmc.api.form.FormCloseReason;
import org.cloudburstmc.api.inventory.VirtualInventoryScreen;
import org.cloudburstmc.api.inventory.view.SlotGroup;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.protocol.adventure.BedrockLegacyTextSerializer;
import org.cloudburstmc.protocol.bedrock.data.inventory.ContainerId;
import org.cloudburstmc.protocol.bedrock.data.inventory.ContainerType;
import org.cloudburstmc.protocol.bedrock.packet.ContainerClosePacket;
import org.cloudburstmc.protocol.bedrock.packet.ContainerOpenPacket;
import org.cloudburstmc.protocol.bedrock.packet.VirtualContainerClosePacket;
import org.cloudburstmc.protocol.bedrock.packet.VirtualContainerOpenPacket;
import org.cloudburstmc.server.blockentity.ContainerBlockEntity;
import org.cloudburstmc.server.container.Container;
import org.cloudburstmc.server.container.screen.CloudHudScreen;
import org.cloudburstmc.server.container.screen.CloudInventoryScreen;
import org.cloudburstmc.server.container.screen.CloudVirtualInventoryScreen;
import org.cloudburstmc.server.container.view.CloudSlotGroupBase;
import org.cloudburstmc.server.item.ItemStackPacketCodec;
import org.cloudburstmc.server.player.CloudPlayer;

import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

/**
 * Owns the player's active screen and its network window. The HUD remains underneath it.
 */
@Log4j2
public class PlayerInventoryManager {

    private final CloudPlayer player;
    @Getter
    private final CloudHudScreen defaultScreen;
    private @Nullable CloudInventoryScreen currentScreen;
    private @Nullable Window window;
    private byte nextWindowId = 1;
    private boolean openingScreen;
    private boolean disconnected;
    private long nextVirtualSessionId = 1;
    private long virtualSessionId;
    private long closingVirtualSessionId;
    private boolean clientClosedVirtual;
    private @Nullable InventoryCloseEvent deferredVirtualClose;
    private @Nullable Byte closingWindowId;
    private @Nullable CloudInventoryScreen pendingScreen;

    public PlayerInventoryManager(CloudPlayer player) {
        this.player = player;
        this.defaultScreen = new CloudHudScreen(player);
        this.defaultScreen.setup();
    }

    @NonNull
    public CloudInventoryScreen getScreen() {
        return this.currentScreen == null ? this.defaultScreen : this.currentScreen;
    }

    public @Nullable CloudInventoryScreen getOpenContainer() {
        return this.currentScreen;
    }

    public boolean isPendingScreen(CloudInventoryScreen screen) {
        return this.pendingScreen == screen;
    }

    public boolean isClosingWindow() {
        return this.closingWindowId != null || this.closingVirtualSessionId != 0;
    }

    /**
     * Returns the id of the open window, as the client knows it.
     *
     * @return the window id, or none when no window is open
     */
    public int getOpenWindowId() {
        Window active = this.window;
        return active != null ? active.id() : ContainerId.NONE;
    }

    public int getWindowId(Container container) {
        Window active = this.window;
        return active != null && active.storage() == container ? active.id() : ContainerId.NONE;
    }

    public Set<Container> getAllInventories() {
        Set<Container> inventories = new LinkedHashSet<>();
        collectInventories(this.defaultScreen, inventories);
        if (this.currentScreen != null) {
            collectInventories(this.currentScreen, inventories);
        }
        return inventories;
    }

    public void openScreen(@NonNull CloudInventoryScreen screen) {
        Objects.requireNonNull(screen, "screen");
        if (screen.getPlayer() != this.player) {
            throw new IllegalArgumentException("Screen belongs to another player");
        }

        if (this.currentScreen == screen) {
            return;
        }

        if (this.disconnected || this.openingScreen || !screen.canOpen()) {
            if (screen instanceof CloudVirtualInventoryScreen virtual) {
                virtual.cancelOpening();
            }

            return;
        }

        this.openingScreen = true;
        try {
            this.player.getFormManager().close(FormCloseReason.SERVER_CLOSED);

            // A close handler may have requested another form.
            if (this.player.getOpenForm() != null) {
                return;
            }

            this.closeScreen(InventoryCloseReason.OPEN_NEW);
            if (this.isClosingWindow()) {
                this.pendingScreen = screen;
                return;
            }

            screen.setup();
            InventoryOpenEvent event = new InventoryOpenEvent(screen);
            this.player.getServer().getEventManager().fire(event);
            if (event.cancellation().isCancelled() || !this.player.isConnected() || !screen.canOpen()) {
                return;
            }

            if (event.getTitleOverride() != null) {
                screen.setTitleOverride(event.getTitleOverride());
            }

            this.currentScreen = screen;

            try {
                screen.open();
            } catch (Exception e) {
                try {
                    if (this.currentScreen == screen) {
                        this.closeScreen(InventoryCloseReason.CANT_USE);
                    }
                } catch (Exception cleanupFailure) {
                    e.addSuppressed(cleanupFailure);
                }

                log.error("Failed to open screen {} for player {}", screen.getClass().getSimpleName(), player.getName(), e);
            }
        } finally {
            this.openingScreen = false;
            if (screen != this.currentScreen && screen != this.pendingScreen && screen instanceof CloudVirtualInventoryScreen virtual) {
                virtual.cancelOpening();
            }
        }
    }

    public void closeScreen(InventoryCloseReason reason) {
        if (reason == InventoryCloseReason.DISCONNECT) {
            this.disconnected = true;
        }

        if (this.pendingScreen instanceof CloudVirtualInventoryScreen virtual) {
            virtual.cancelOpening();
        }

        this.pendingScreen = null;
        if (reason == InventoryCloseReason.DISCONNECT) {
            this.closingWindowId = null;
            this.closingVirtualSessionId = 0;
            this.fireDeferredVirtualClose();
        }

        this.closeScreen(reason, null);
    }

    public boolean closeUnavailableScreen() {
        CloudInventoryScreen screen = this.currentScreen;
        if (screen == null || screen.canKeepOpen()) {
            return false;
        }

        this.closeScreen(screen instanceof VirtualInventoryScreen && this.player.isSpectator()
                ? InventoryCloseReason.SPECTATOR : InventoryCloseReason.CANT_USE);
        return true;
    }

    public void cancelPendingScreen(CloudInventoryScreen screen) {
        if (this.pendingScreen == screen) {
            this.pendingScreen = null;
        }
    }

    public void sendAllInventories() {
        for (Container inv : this.getAllInventories()) {
            this.player.onInventoryContentsChange(inv);
        }
    }

    public void openWindow(CloudInventoryScreen screen, ContainerOpenPacket packet, @Nullable Container storage) {
        if (this.currentScreen != screen || this.window != null) {
            throw new IllegalStateException("Only the active screen can open its window");
        }

        ContainerType type = Objects.requireNonNull(packet.getType(), "container type");
        byte id = (byte) ContainerId.INVENTORY;
        if (type != ContainerType.INVENTORY) {
            id = this.nextWindowId;
            this.nextWindowId = (byte) (id == 99 ? 1 : id + 1);
        }

        this.window = new Window(id, type, storage);
        packet.setId(id);
        this.player.sendPacket(packet);
    }

    public void openVirtualWindow(CloudInventoryScreen screen, Container storage, Component title) {
        if (this.currentScreen != screen || this.window != null || this.virtualSessionId != 0) {
            throw new IllegalStateException("Only the active screen can open a virtual window");
        }

        byte id = this.nextWindowId;
        this.nextWindowId = (byte) (id == 99 ? 1 : id + 1);
        long sessionId = this.nextVirtualSessionId++;
        if (sessionId == 0) {
            sessionId = this.nextVirtualSessionId++;
        }

        VirtualContainerOpenPacket packet = new VirtualContainerOpenPacket();
        packet.setContainerId(Byte.toUnsignedInt(id));
        packet.setSessionId(sessionId);
        packet.setTitle(BedrockLegacyTextSerializer.getInstance().serialize(title));

        for (ItemStack item : storage.getContents()) {
            packet.getSlots().add(ItemStackPacketCodec.toNetwork(item, this.player.getItemStackNetworkIds().get(item)));
        }

        this.window = new Window(id, ContainerType.VIRTUAL_CONTAINER, storage);
        this.virtualSessionId = sessionId;
        this.player.sendPacket(packet);
    }

    public void handleWindowClose(ContainerClosePacket packet) {
        if (this.virtualSessionId != 0 || this.closingVirtualSessionId != 0) {
            return;
        }

        if (this.closingWindowId != null && this.closingWindowId == packet.getId()) {
            this.closingWindowId = null;
            this.player.sendPacket(packet);

            CloudInventoryScreen pending = this.pendingScreen;
            this.pendingScreen = null;
            if (pending != null) {
                this.openScreen(pending);
            }

            return;
        }

        Window active = this.window;
        if (active != null && (active.id() == packet.getId() || packet.getId() == ContainerId.NONE)) {
            boolean rejected = packet.getId() == ContainerId.NONE;
            this.closeScreen(rejected ? InventoryCloseReason.CANT_USE : InventoryCloseReason.PLAYER, packet);
        } else {
            this.player.sendPacket(packet);
        }
    }

    public void handleVirtualWindowClose(VirtualContainerClosePacket packet) {
        if (!matchesVirtualClose(this.virtualSessionId, this.closingVirtualSessionId, packet)) {
            return;
        }

        long sessionId = packet.getSessionId();
        this.player.getInventoryRequestQueue().afterRequests(() -> {
            if (sessionId == this.virtualSessionId) {
                this.closingVirtualSessionId = sessionId;
                this.clientClosedVirtual = true;
                try {
                    this.closeScreen(virtualCloseReason(packet.getCause()), null);
                } finally {
                    this.clientClosedVirtual = false;
                    this.closingVirtualSessionId = 0;
                }
            } else if (sessionId == this.closingVirtualSessionId) {
                this.closingVirtualSessionId = 0;
            } else {
                return;
            }

            VirtualContainerClosePacket confirmed = new VirtualContainerClosePacket();
            confirmed.setSessionId(sessionId);
            confirmed.setKind(VirtualContainerClosePacket.Kind.CONFIRMED);
            confirmed.setCause(VirtualContainerClosePacket.Cause.UNKNOWN);
            this.player.sendPacket(confirmed);

            CloudInventoryScreen pending = this.pendingScreen;
            this.pendingScreen = null;
            this.fireDeferredVirtualClose();
            if (pending != null && this.currentScreen == null && this.closingVirtualSessionId == 0) {
                this.openScreen(pending);
            }
        });
    }

    private void closeScreen(InventoryCloseReason reason, @Nullable ContainerClosePacket request) {
        CloudInventoryScreen screen = this.currentScreen;
        if (screen == null) {
            return;
        }

        this.currentScreen = null;
        try {
            this.closeWindow(request, reason);
        } finally {
            try {
                screen.stopObservingContainers();
            } finally {
                try {
                    screen.close();
                } finally {
                    InventoryCloseEvent event = new InventoryCloseEvent(screen, reason);
                    if (this.closingVirtualSessionId != 0) {
                        this.deferredVirtualClose = event;
                    } else {
                        this.fireCloseEvent(event);
                    }
                }
            }
        }
    }

    private void closeWindow(@Nullable ContainerClosePacket request, InventoryCloseReason reason) {
        Window active = this.window;
        this.window = null;
        if (active == null || active.type() == ContainerType.LECTERN) {
            return;
        }

        if (active.type() == ContainerType.VIRTUAL_CONTAINER) {
            long sessionId = this.virtualSessionId;
            this.virtualSessionId = 0;
            if (!this.clientClosedVirtual && reason != InventoryCloseReason.DISCONNECT && this.player.isConnected()) {
                this.closingVirtualSessionId = sessionId;
                VirtualContainerClosePacket packet = new VirtualContainerClosePacket();
                packet.setSessionId(sessionId);
                packet.setKind(VirtualContainerClosePacket.Kind.REQUEST);
                packet.setCause(VirtualContainerClosePacket.Cause.SERVER_REQUESTED);
                this.player.sendPacket(packet);
            }

            return;
        }

        boolean serverInitiated = request == null;
        if (serverInitiated) {
            if (reason == InventoryCloseReason.DISCONNECT || !this.player.isConnected()) {
                return;
            }

            this.closingWindowId = active.id();
        }

        ContainerClosePacket packet = new ContainerClosePacket();
        packet.setId(serverInitiated ? active.id() : request.getId());
        packet.setType(serverInitiated ? active.type() : Objects.requireNonNullElse(request.getType(), ContainerType.NONE));
        packet.setServerInitiated(serverInitiated);
        this.player.sendPacket(packet);
    }

    private void fireDeferredVirtualClose() {
        InventoryCloseEvent event = this.deferredVirtualClose;
        this.deferredVirtualClose = null;
        if (event != null) {
            this.fireCloseEvent(event);
        }
    }

    private void fireCloseEvent(InventoryCloseEvent event) {
        if (event.getScreen() instanceof CloudVirtualInventoryScreen virtual) {
            virtual.viewerClosed();
        }

        this.player.getServer().getEventManager().fire(event);
    }

    private static InventoryCloseReason virtualCloseReason(VirtualContainerClosePacket.Cause cause) {
        if (cause == null) {
            return InventoryCloseReason.UNKNOWN;
        }

        return switch (cause) {
            case USER_CLOSED -> InventoryCloseReason.PLAYER;
            case SERVER_REQUESTED -> InventoryCloseReason.PLUGIN;
            case USER_BUSY -> InventoryCloseReason.CLIENT_BUSY;
            case CLIENT_NOT_READY -> InventoryCloseReason.CLIENT_NOT_READY;
            case INVALID_CONTENTS -> InventoryCloseReason.INVALID_CONTENTS;
            case UI_CREATION_FAILED -> InventoryCloseReason.UI_CREATION_FAILED;
            case UI_CANCELLED -> InventoryCloseReason.UI_CANCELLED;
            case UNKNOWN -> InventoryCloseReason.UNKNOWN;
        };
    }

    private static boolean matchesVirtualClose(long activeSessionId, long closingSessionId, VirtualContainerClosePacket packet) {
        return packet.getKind() == VirtualContainerClosePacket.Kind.CLOSED
                && packet.getSessionId() != 0
                && (packet.getSessionId() == activeSessionId || packet.getSessionId() == closingSessionId);
    }

    private static void collectInventories(CloudInventoryScreen screen, Set<Container> inventories) {
        for (SlotGroup view : screen.getAllSlotGroups()) {
            if (view instanceof CloudSlotGroupBase section) {
                inventories.add(section.getContainer());
            } else if (view instanceof ContainerBlockEntity blockEntity) {
                inventories.add(blockEntity.getContainer());
            }
        }
    }

    private record Window(byte id, ContainerType type, @Nullable Container storage) {
    }
}
