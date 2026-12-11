package org.cloudburstmc.api.inventory.view;

import org.cloudburstmc.api.inventory.InventoryView;
import org.cloudburstmc.api.inventory.slot.HotbarSlotGroup;
import org.cloudburstmc.api.inventory.slot.OffhandSlotGroup;

/**
 * Represents the player's HUD (the always-visible hotbar and offhand slots).
 * This view is open at all times, even when no container is open.
 */
public interface HudView extends InventoryView {

    /**
     * Returns the player's nine hotbar slots.
     */
    HotbarSlotGroup getHotbar();

    /**
     * Returns the player's offhand slot.
     */
    OffhandSlotGroup getOffhand();
}
