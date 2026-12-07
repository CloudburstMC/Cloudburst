package org.cloudburstmc.api.registry;

import org.checkerframework.checker.nullness.qual.NonNull;
import org.cloudburstmc.api.item.*;
import org.cloudburstmc.api.util.Identifier;
import org.cloudburstmc.api.util.component.ComponentBuilder;
import org.cloudburstmc.api.util.component.ComponentMap;

import java.util.Collection;

/**
 * Registry for item types, item behaviors, creative inventory entries, and item tags.
 */
public interface ItemRegistry extends ComponentRegistry<ItemType>, KeyedRegistry<ItemType> {

    /**
     * Adds a nonempty item stack to the creative inventory during initialization.
     *
     * @param item     creative inventory entry
     * @param category the tab to list it in
     * @param group    collapsible group within the tab, or blank for none
     * @throws RegistryException if the item type is unknown, the stack is empty or registration has closed
     */
    void registerCreativeItem(ItemStack item, CreativeCategory category, String group);

    /**
     * Returns the resolved component map for an item type.
     *
     * @param type item type
     * @return resolved component map
     * @throws RegistryException if the item type is unknown
     */
    @Override
    @NonNull
    ComponentMap getComponents(ItemType type);

    @Override
    default Identifier getId(ItemType value) {
        return value.getId();
    }

    /**
     * Returns the item tag identified by a key.
     *
     * @param key tag key to resolve
     * @return matching read-only tag
     * @throws IllegalArgumentException if the key is unknown
     */
    ItemTag getTag(ItemTagKey key);

    /**
     * Returns all item tags known to this registry.
     *
     * @return immutable collection of item tags
     */
    Collection<ItemTag> getTags();

    /**
     * Returns a builder for configuring a registered item type during initialization.
     *
     * @param type registered item type
     * @return component builder for the type
     * @throws RegistryException if the type is unknown or registration has closed
     */
    ComponentBuilder configure(ItemType type) throws RegistryException;
}
