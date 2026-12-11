package org.cloudburstmc.api.event.inventory;

import org.cloudburstmc.api.inventory.view.GrindstoneView;
import org.cloudburstmc.api.item.ItemStack;

/**
 * Fired when the result of a grindstone is recalculated.
 */
public class PrepareGrindstoneEvent extends PrepareResultEvent {

    /**
     * @param view the grindstone view
     * @param result the calculated result, or an empty stack
     */
    public PrepareGrindstoneEvent(GrindstoneView view, ItemStack result) {
        super(view, result);
    }

    @Override
    public GrindstoneView getView() {
        return (GrindstoneView) super.getView();
    }
}
