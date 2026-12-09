package org.cloudburstmc.server.container;

import lombok.Getter;
import net.kyori.adventure.text.Component;
import org.cloudburstmc.api.Server;
import org.cloudburstmc.api.inventory.VirtualInventory;
import org.cloudburstmc.api.inventory.VirtualInventoryScreen;
import org.cloudburstmc.api.inventory.view.SlotGroupTypes;
import org.cloudburstmc.api.inventory.view.StorageView;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.protocol.adventure.BedrockLegacyTextSerializer;
import org.cloudburstmc.server.container.screen.CloudVirtualInventoryScreen;
import org.cloudburstmc.server.container.view.CloudVirtualStorageSection;
import org.cloudburstmc.server.player.CloudPlayer;

import java.nio.charset.StandardCharsets;
import java.util.*;

public class CloudVirtualInventory implements VirtualInventory {

    private final Server server;
    private final Component title;
    @Getter
    private final CloudContainer container;
    private final StorageView storage;
    private final Map<Player, CloudVirtualInventoryScreen> openings = new LinkedHashMap<>();
    private final Map<Player, VirtualInventoryScreen> viewers = new LinkedHashMap<>();

    public CloudVirtualInventory(Server server, int size, Component title) {
        this.server = Objects.requireNonNull(server, "server");
        validateSize(size);
        validateTitle(title);
        this.title = title;
        this.container = new CloudContainer(size);
        this.storage = new CloudVirtualStorageSection(SlotGroupTypes.VIRTUAL_INVENTORY, this.container);
    }

    @Override
    public Component getTitle() {
        return this.title;
    }

    @Override
    public StorageView getStorage() {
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

        VirtualInventoryScreen existing = this.viewers.get(player);
        if (existing != null && existing.isOpen() || this.openings.containsKey(player)) {
            return;
        }

        CloudVirtualInventoryScreen screen = new CloudVirtualInventoryScreen(viewer, this);
        this.openings.put(player, screen);
        try {
            viewer.openInventory(screen);
        } finally {
            if (!screen.isOpen() && !viewer.getInventoryManager().isPendingScreen(screen)) {
                this.openings.remove(player, screen);
            }
        }
    }

    @Override
    public boolean close(Player player) {
        Objects.requireNonNull(player, "player");
        boolean cancelled = false;
        CloudVirtualInventoryScreen opening = this.openings.remove(player);
        if (opening != null) {
            opening.cancelOpening();
            ((CloudPlayer) player).getInventoryManager().cancelPendingScreen(opening);
            cancelled = true;
        }

        VirtualInventoryScreen screen = this.viewers.get(player);
        if (screen == null || !screen.isOpen()) {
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

    public void viewerOpened(VirtualInventoryScreen screen) {
        if (screen.getInventory() != this) {
            throw new IllegalArgumentException("Screen belongs to another inventory");
        }

        Player player = screen.getPlayer();
        if (this.openings.get(player) == screen) {
            this.openings.remove(player);
        }

        this.viewers.put(player, screen);
    }

    public void openingCancelled(CloudVirtualInventoryScreen screen) {
        this.openings.remove(screen.getPlayer(), screen);
    }

    public void viewerClosed(VirtualInventoryScreen screen) {
        this.viewers.remove(screen.getPlayer(), screen);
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
