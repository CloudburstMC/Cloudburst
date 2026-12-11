package org.cloudburstmc.api.inventory;

import net.kyori.adventure.text.Component;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.inventory.slot.SlotGroup;
import org.cloudburstmc.api.inventory.slot.SlotGroupType;
import org.cloudburstmc.api.inventory.view.AnvilView;
import org.cloudburstmc.api.inventory.view.FurnaceView;
import org.cloudburstmc.api.inventory.view.StorageView;
import org.cloudburstmc.api.player.Player;

import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * An inventory window shown to one player, containing one or more {@link SlotGroup}s.
 * A chest view, for example, includes the chest storage and the player's main inventory.
 *
 * <p>Typed sub-interfaces such as {@link StorageView}, {@link FurnaceView}, and
 * {@link AnvilView} provide convenient accessors for the slot groups relevant to each
 * container type.</p>
 */
public interface InventoryView {

    /**
     * Returns the player this inventory view is open for.
     *
     * @return the player viewing this view
     */
    Player getPlayer();

    /**
     * Returns the title displayed in the GUI title bar for this view.
     *
     * <p>Uses the backing container's title unless
     * {@link org.cloudburstmc.api.event.inventory.InventoryOpenEvent#setTitleOverride}
     * supplies an override for this opening. For shared virtual inventories,
     * an override affects only this viewer, not the inventory's default title.</p>
     *
     * <p>For HUD and player-inventory views this always returns {@code null}.</p>
     *
     * @return the title of this view, or {@code null} if this view has no title
     */
    @Nullable
    Component getTitle();

    /**
     * Retrieves the type of this inventory view.
     *
     * @return the view type
     */
    InventoryType<?> getType();

    /**
     * Retrieves the slot group types present in this view.
     *
     * @return an unmodifiable set of the slot group types
     */
    Set<SlotGroupType<?>> getSlotGroupTypes();

    /**
     * Retrieves a slot group that is present in this view.
     *
     * @param type the type of slot group
     * @param <T>  the slot group interface type
     * @return the slot group, if present
     */
    <T extends SlotGroup> Optional<T> getSlots(SlotGroupType<T> type);

    /**
     * Returns the slot group with the given type.
     *
     * @throws NoSuchElementException if the group is absent
     */
    default <T extends SlotGroup> T getSlotsOrThrow(SlotGroupType<T> type) {
        return getSlots(type).orElseThrow(() -> new NoSuchElementException("Slot group type " + type + " is not present in this view"));
    }

    /**
     * Returns all slot groups present in this view.
     *
     * @return an unmodifiable set of all slot groups in this view
     */
    Set<SlotGroup> getAllSlotGroups();

    /**
     * Returns all slot groups in this view that are an instance of the given type.
     *
     * @param type the class to filter by
     * @param <T>  the slot group subtype
     * @return an unmodifiable set of all matching slot groups, possibly empty
     */
    default <T extends SlotGroup> Set<T> getAllSlotGroups(Class<T> type) {
        return getAllSlotGroups().stream()
                .filter(type::isInstance)
                .map(type::cast)
                .collect(Collectors.toUnmodifiableSet());
    }
}
