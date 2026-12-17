package org.cloudburstmc.server.inventory;

import lombok.Getter;
import net.kyori.adventure.text.Component;
import org.cloudburstmc.api.Server;
import org.cloudburstmc.api.inventory.VirtualInventory;
import org.cloudburstmc.api.inventory.slot.SlotGroupTypes;
import org.cloudburstmc.api.inventory.slot.StorageSlotGroup;
import org.cloudburstmc.api.inventory.view.VirtualInventoryView;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.protocol.adventure.BedrockLegacyTextSerializer;
import org.cloudburstmc.server.inventory.slot.CloudVirtualStorageSlotGroup;
import org.cloudburstmc.server.inventory.view.CloudVirtualInventoryView;
import org.cloudburstmc.server.player.CloudPlayer;

import java.nio.charset.StandardCharsets;
import java.util.*;

public class CloudVirtualInventory implements VirtualInventory {

    private final Server server;
    private final Component title;
    @Getter
    private final CloudInventory inventoryStorage;
    private final StorageSlotGroup storage;
    private final Map<Player, CloudVirtualInventoryView> openings = new LinkedHashMap<>();
    private final Map<Player, VirtualInventoryView> viewers = new LinkedHashMap<>();

    /**
     * Creates an inventory with its own empty slots.
     */
    public CloudVirtualInventory(Server server, int size, Component title) {
        this(server, title, new CloudInventory(size));
    }

    /**
     * Creates an inventory that shows the slots of the given inventory.
     */
    public CloudVirtualInventory(Server server, Component title, CloudInventory slots) {
        this.server = Objects.requireNonNull(server, "server");
        validateSize(slots.size());
        validateTitle(title);
        this.title = title;
        this.inventoryStorage = slots;
        this.storage = new CloudVirtualStorageSlotGroup(SlotGroupTypes.VIRTUAL_INVENTORY, this.inventoryStorage);
    }

    @Override
    public Component getTitle() {
        return this.title;
    }

    @Override
    public StorageSlotGroup getStorage() {
        return this.storage;
    }

    @Override
    public Set<Player> getViewers() {
        return Collections.unmodifiableSet(new LinkedHashSet<>(this.viewers.keySet()));
    }

    @Override
    public void open(Player player) {
        Objects.requireNonNull(player, "player");
        if (!(player instanceof CloudPlayer viewer) || viewer.getServer() != this.server) {
            throw new IllegalArgumentException("Player belongs to another server");
        }

        VirtualInventoryView existing = this.viewers.get(player);
        if (existing != null && existing.isOpen() || this.openings.containsKey(player)) {
            return;
        }

        CloudVirtualInventoryView view = new CloudVirtualInventoryView(viewer, this);
        this.openings.put(player, view);
        try {
            viewer.openInventory(view);
        } finally {
            if (!view.isOpen() && !viewer.getInventoryManager().isPendingView(view)) {
                this.openings.remove(player, view);
            }
        }
    }

    @Override
    public boolean close(Player player) {
        Objects.requireNonNull(player, "player");
        boolean cancelled = false;
        CloudVirtualInventoryView opening = this.openings.remove(player);
        if (opening != null) {
            opening.cancelOpening();
            ((CloudPlayer) player).getInventoryManager().cancelPendingView(opening);
            cancelled = true;
        }

        VirtualInventoryView view = this.viewers.get(player);
        if (view == null || !view.isOpen()) {
            return cancelled;
        }

        player.closeInventory();
        return true;
    }

    @Override
    public int close() {
        int count = 0;
        Set<Player> targets = new LinkedHashSet<>(this.openings.keySet());
        targets.addAll(this.viewers.keySet());
        for (Player viewer : targets) {
            if (this.close(viewer)) {
                count++;
            }
        }
        return count;
    }

    public void viewerOpened(VirtualInventoryView view) {
        if (view.getInventory() != this) {
            throw new IllegalArgumentException("View belongs to another inventory");
        }

        Player player = view.getPlayer();
        if (this.openings.get(player) == view) {
            this.openings.remove(player);
        }

        this.viewers.put(player, view);
    }

    public void openingCancelled(CloudVirtualInventoryView view) {
        this.openings.remove(view.getPlayer(), view);
    }

    public void viewerClosed(VirtualInventoryView view) {
        this.viewers.remove(view.getPlayer(), view);
    }

    public static void validateSize(int size) {
        if (size < 1 || size > 54) {
            throw new IllegalArgumentException("Virtual inventory size must be between 1 and 54");
        }
    }

    public static void validateTitle(Component title) {
        Objects.requireNonNull(title, "title");
        if (BedrockLegacyTextSerializer.getInstance().serialize(title).getBytes(StandardCharsets.UTF_8).length > 256) {
            throw new IllegalArgumentException("Virtual inventory title exceeds 256 UTF-8 bytes");
        }
    }
}
