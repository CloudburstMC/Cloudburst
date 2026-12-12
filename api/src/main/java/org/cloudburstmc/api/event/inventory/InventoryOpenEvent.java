package org.cloudburstmc.api.event.inventory;

import net.kyori.adventure.text.Component;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.inventory.InventoryView;

/**
 * Called before an inventory view opens. Cancelling prevents it from opening.
 * Competing UI opens are rejected while this event is being handled. Schedule them
 * for a later server tick instead.
 */
public class InventoryOpenEvent extends CancellableInventoryEvent {

    @Nullable
    private Component titleOverride;

    public InventoryOpenEvent(InventoryView view) {
        super(view);
    }

    /**
     * Returns the title override set by a plugin, or {@code null} if no override
     * has been set and the view's default title will be used.
     *
     * @return the title override, or {@code null}
     */
    @Nullable
    public Component getTitleOverride() {
        return titleOverride;
    }

    /**
     * Overrides the title shown to the player when this view opens.
     * Pass {@code null} to clear any existing override and use the default title.
     *
     * @param title the title to display, or {@code null} to clear the override
     */
    public void setTitleOverride(@Nullable Component title) {
        this.titleOverride = title;
    }
}
