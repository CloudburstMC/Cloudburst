package org.cloudburstmc.api.inventory.view;

import org.cloudburstmc.api.inventory.ContainerView;
import org.cloudburstmc.api.inventory.slot.BlockDropperSlotGroup;

/**
 * Represents an open dropper view.
 *
 * <p>Although a dropper and dispenser share the same 3×3 slot layout, they are
 * distinct block types with different behavior. This interface is therefore
 * separate from {@link DispenserView} rather than extending it.</p>
 *
 * @see DispenserView
 */
public interface DropperView extends ContainerView {

    /**
     * Returns the 3×3 item grid section of this container.
     *
     * @return the dropper slot group
     */
    BlockDropperSlotGroup getDropper();
}
