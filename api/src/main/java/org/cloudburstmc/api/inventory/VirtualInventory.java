package org.cloudburstmc.api.inventory;

import net.kyori.adventure.text.Component;
import org.cloudburstmc.api.player.Player;

import java.util.Set;

/**
 * Shared storage that can be opened without a block or entity.
 *
 * <p>Each viewer has a separate view and cursor, but edits the same contents. An inventory made from sections shows
 * and edits the slots of those inventories. Otherwise its contents are its own, are not saved automatically and
 * remain available after viewers close.
 * All access, including changes through {@link #getStorage()}, must be on the server thread.</p>
 */
public interface VirtualInventory extends StorageAccess {

    /**
     * Returns the default title, before any per-viewer open-event override.
     */
    Component getTitle();

    /**
     * Returns an immutable snapshot of viewers. Closing viewers remain until their
     * {@link org.cloudburstmc.api.event.inventory.InventoryCloseEvent} fires.
     * Queued openings are not included.
     */
    Set<Player> getViewers();

    /**
     * Opens this inventory for a player on the same server.
     *
     * <p>Does nothing if the player is already viewing or opening it, or cannot currently open a container.
     * The opening may wait for a previous view to close, and can be canceled through
     * {@link org.cloudburstmc.api.event.inventory.InventoryOpenEvent}.</p>
     *
     * @param player the player to show the inventory to
     */
    void open(Player player);

    /**
     * Requests closure for a viewer or cancels their queued opening.
     *
     * @return true if a close was requested or a queued opening was canceled.
     * Returns false if there is nothing to close or the viewer is already closing
     */
    boolean close(Player player);

    /**
     * Requests closure for all viewers and cancels queued openings without clearing the contents.
     *
     * @return the number of affected players, excluding viewers already closing
     */
    int close();
}
