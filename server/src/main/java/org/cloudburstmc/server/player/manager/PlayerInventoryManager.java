package org.cloudburstmc.server.player.manager;

import lombok.Getter;
import lombok.extern.log4j.Log4j2;
import net.kyori.adventure.text.Component;
import org.checkerframework.checker.nullness.qual.NonNull;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.dialog.DialogSession;
import org.cloudburstmc.api.event.inventory.InventoryCloseEvent;
import org.cloudburstmc.api.event.inventory.InventoryCloseReason;
import org.cloudburstmc.api.event.inventory.InventoryOpenEvent;
import org.cloudburstmc.api.form.FormCloseReason;
import org.cloudburstmc.api.inventory.slot.SlotGroup;
import org.cloudburstmc.api.inventory.view.VirtualInventoryView;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.protocol.adventure.BedrockLegacyTextSerializer;
import org.cloudburstmc.protocol.bedrock.data.inventory.ContainerId;
import org.cloudburstmc.protocol.bedrock.data.inventory.ContainerType;
import org.cloudburstmc.protocol.bedrock.packet.ContainerClosePacket;
import org.cloudburstmc.protocol.bedrock.packet.ContainerOpenPacket;
import org.cloudburstmc.protocol.bedrock.packet.VirtualContainerClosePacket;
import org.cloudburstmc.protocol.bedrock.packet.VirtualContainerOpenPacket;
import org.cloudburstmc.server.blockentity.ContainerBlockEntity;
import org.cloudburstmc.server.inventory.InventoryStorage;
import org.cloudburstmc.server.inventory.slot.CloudSlotGroup;
import org.cloudburstmc.server.inventory.view.CloudHudView;
import org.cloudburstmc.server.inventory.view.CloudInventoryView;
import org.cloudburstmc.server.inventory.view.CloudVirtualInventoryView;
import org.cloudburstmc.server.item.ItemStackPacketCodec;
import org.cloudburstmc.server.player.CloudPlayer;

import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

/**
 * Owns the player's active view and its network window. The HUD remains underneath it.
 */
@Log4j2
public class PlayerInventoryManager {

    private final CloudPlayer player;
    @Getter
    private final CloudHudView defaultView;
    private @Nullable CloudInventoryView currentView;
    private @Nullable Window window;
    private boolean windowSent;
    private byte nextWindowId = 1;
    private boolean openingView;
    private boolean disconnected;
    private long nextVirtualSessionId = 1;
    private long virtualSessionId;
    private long closingVirtualSessionId;
    private boolean clientClosedVirtual;
    private @Nullable InventoryCloseEvent deferredVirtualClose;
    private @Nullable Byte closingWindowId;
    private @Nullable CloudInventoryView pendingView;

    public PlayerInventoryManager(CloudPlayer player) {
        this.player = player;
        this.defaultView = new CloudHudView(player);
        this.defaultView.setup();
    }

    @NonNull
    public CloudInventoryView getView() {
        return this.currentView == null ? this.defaultView : this.currentView;
    }

    public @Nullable CloudInventoryView getOpenView() {
        return this.currentView;
    }

    public boolean isPendingView(CloudInventoryView view) {
        return this.pendingView == view;
    }

    public boolean isClosingWindow() {
        return this.closingWindowId != null || this.closingVirtualSessionId != 0;
    }

    public boolean isOpeningView() {
        return this.openingView;
    }

    public boolean hasPendingView() {
        return this.pendingView != null;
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

    public int getWindowId(InventoryStorage inventory) {
        Window active = this.window;
        return active != null && active.storage() == inventory ? active.id() : ContainerId.NONE;
    }

    public Set<InventoryStorage> getAllInventories() {
        Set<InventoryStorage> inventories = new LinkedHashSet<>();
        collectInventories(this.defaultView, inventories);
        if (this.currentView != null) {
            collectInventories(this.currentView, inventories);
        }
        return inventories;
    }

    public void openView(@NonNull CloudInventoryView view) {
        this.checkThread();
        Objects.requireNonNull(view, "view");
        if (view.getPlayer() != this.player) {
            throw new IllegalArgumentException("View belongs to another player");
        }

        if (this.currentView == view) {
            return;
        }

        if (this.disconnected || !this.player.isConnected() || !this.player.isSpawned() || !this.player.isClientInitialized() || this.openingView || !view.canOpen()) {
            if (view instanceof CloudVirtualInventoryView virtual) {
                virtual.cancelOpening();
            }

            return;
        }

        this.openingView = true;
        try {
            DialogSession dataDriven = this.player.getOpenDialog();
            if (dataDriven != null) {
                dataDriven.close();
            }

            this.player.getNpcDialogueManager().close();
            this.player.getFormManager().close(FormCloseReason.SERVER_CLOSED);

            if (this.player.getOpenForm() != null || this.player.getOpenDialog() != null || this.player.getOpenNpcDialogue() != null) {
                return;
            }

            this.closeView(InventoryCloseReason.OPEN_NEW);
            if (this.disconnected || !this.player.isConnected()) {
                return;
            }

            if (this.isClosingWindow()) {
                this.pendingView = view;
                return;
            }

            view.setup();
            InventoryOpenEvent event = new InventoryOpenEvent(view);
            this.player.getServer().getEventManager().fire(event);
            if (event.cancellation().isCancelled() || !this.player.isConnected() || !view.canOpen()) {
                return;
            }

            if (event.getTitleOverride() != null) {
                view.setTitleOverride(event.getTitleOverride());
            }

            this.currentView = view;

            try {
                view.open();
            } catch (WindowOpenRejectedException ignored) {
                if (this.currentView == view) {
                    this.closeView(InventoryCloseReason.CANT_USE);
                }
            } catch (Exception e) {
                try {
                    if (this.currentView == view) {
                        this.closeView(InventoryCloseReason.CANT_USE);
                    }
                } catch (Exception cleanupFailure) {
                    e.addSuppressed(cleanupFailure);
                }

                log.error("Failed to open view {} for player {}", view.getClass().getSimpleName(), player.getName(), e);
            }
        } finally {
            this.openingView = false;
            if (view != this.currentView && view != this.pendingView && view instanceof CloudVirtualInventoryView virtual) {
                virtual.cancelOpening();
            }
        }
    }

    public void closeView(InventoryCloseReason reason) {
        this.checkThread();
        if (reason == InventoryCloseReason.DISCONNECT) {
            this.disconnected = true;
        }

        if (this.pendingView instanceof CloudVirtualInventoryView virtual) {
            virtual.cancelOpening();
        }

        this.pendingView = null;
        if (reason == InventoryCloseReason.DISCONNECT) {
            this.closingWindowId = null;
            this.closingVirtualSessionId = 0;
            this.fireDeferredVirtualClose();
        }

        this.closeView(reason, null);
    }

    public boolean closeUnavailableView() {
        CloudInventoryView view = this.currentView;
        if (view == null || view.canKeepOpen()) {
            return false;
        }

        this.closeView(view instanceof VirtualInventoryView && this.player.isSpectator()
                ? InventoryCloseReason.SPECTATOR : InventoryCloseReason.CANT_USE);
        return true;
    }

    public void cancelPendingView(CloudInventoryView view) {
        if (this.pendingView == view) {
            this.pendingView = null;
        }
    }

    public void sendAllInventories() {
        for (InventoryStorage inv : this.getAllInventories()) {
            this.player.onInventoryContentsChange(inv);
        }
    }

    public void openWindow(CloudInventoryView view, ContainerOpenPacket packet, @Nullable InventoryStorage storage) {
        if (this.currentView != view || this.window != null) {
            throw new IllegalStateException("Only the active view can open its window");
        }

        ContainerType type = Objects.requireNonNull(packet.getType(), "container type");
        byte id = (byte) ContainerId.INVENTORY;
        if (type != ContainerType.INVENTORY) {
            id = this.nextWindowId;
            this.nextWindowId = (byte) (id == 99 ? 1 : id + 1);
        }

        Window opening = new Window(id, type, storage);
        this.window = opening;
        this.windowSent = false;
        packet.setId(id);
        if (!this.player.sendPacket(packet, () -> this.currentView == view && this.window == opening)) {
            throw new WindowOpenRejectedException();
        }
        this.windowSent = true;
    }

    public void openVirtualWindow(CloudInventoryView view, InventoryStorage storage, Component title) {
        if (this.currentView != view || this.window != null || this.virtualSessionId != 0) {
            throw new IllegalStateException("Only the active view can open a virtual window");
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

        Window opening = new Window(id, ContainerType.VIRTUAL_CONTAINER, storage);
        this.window = opening;
        this.windowSent = false;
        this.virtualSessionId = sessionId;
        if (!this.player.sendPacket(packet, () -> this.currentView == view && this.window == opening)) {
            throw new WindowOpenRejectedException();
        }
        this.windowSent = true;
    }

    public void handleWindowClose(ContainerClosePacket packet) {
        if (this.virtualSessionId != 0 || this.closingVirtualSessionId != 0) {
            return;
        }

        if (this.closingWindowId != null && this.closingWindowId == packet.getId()) {
            this.closingWindowId = null;
            this.player.sendPacket(packet);

            CloudInventoryView pending = this.pendingView;
            this.pendingView = null;
            if (pending != null) {
                this.openView(pending);
            }

            return;
        }

        Window active = this.window;
        if (active != null && (active.id() == packet.getId() || packet.getId() == ContainerId.NONE)) {
            boolean rejected = packet.getId() == ContainerId.NONE;
            this.closeView(rejected ? InventoryCloseReason.CANT_USE : InventoryCloseReason.PLAYER, packet);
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
                    this.closeView(virtualCloseReason(packet.getCause()), null);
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

            CloudInventoryView pending = this.pendingView;
            this.fireDeferredVirtualClose();
            if (pending != null && this.pendingView == pending && this.currentView == null && this.closingVirtualSessionId == 0) {
                this.pendingView = null;
                this.openView(pending);
            }
        });
    }

    private void closeView(InventoryCloseReason reason, @Nullable ContainerClosePacket request) {
        CloudInventoryView view = this.currentView;
        if (view == null) {
            return;
        }

        this.currentView = null;
        try {
            this.closeWindow(request, reason);
        } finally {
            try {
                view.stopObservingInventories();
            } finally {
                try {
                    view.close();
                } finally {
                    InventoryCloseEvent event = new InventoryCloseEvent(view, reason);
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
        boolean sent = this.windowSent;
        this.window = null;
        this.windowSent = false;
        if (active == null || active.type() == ContainerType.LECTERN) {
            return;
        }

        if (active.type() == ContainerType.VIRTUAL_CONTAINER) {
            long sessionId = this.virtualSessionId;
            this.virtualSessionId = 0;
            if (sent && !this.clientClosedVirtual && reason != InventoryCloseReason.DISCONNECT && this.player.isConnected()) {
                this.closingVirtualSessionId = sessionId;
                VirtualContainerClosePacket packet = new VirtualContainerClosePacket();
                packet.setSessionId(sessionId);
                packet.setKind(VirtualContainerClosePacket.Kind.REQUEST);
                packet.setCause(VirtualContainerClosePacket.Cause.SERVER_REQUESTED);
                this.player.sendPacket(packet);
            }

            return;
        }

        if (!sent) {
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
        if (event.getView() instanceof CloudVirtualInventoryView virtual) {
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

    private static void collectInventories(CloudInventoryView view, Set<InventoryStorage> inventories) {
        for (SlotGroup group : view.getAllSlotGroups()) {
            if (group instanceof CloudSlotGroup section) {
                inventories.add(section.getInventoryStorage());
            } else if (group instanceof ContainerBlockEntity blockEntity) {
                inventories.add(blockEntity.getInventoryStorage());
            }
        }
    }

    private void checkThread() {
        if (!this.player.getServer().isPrimaryThread()) {
            throw new IllegalStateException("Inventories must be accessed on the server thread");
        }
    }

    private static final class WindowOpenRejectedException extends RuntimeException {
    }

    private record Window(byte id, ContainerType type, @Nullable InventoryStorage storage) {
    }
}
