package org.cloudburstmc.server.inventory;

import org.cloudburstmc.api.inventory.InventoryType;
import org.cloudburstmc.api.inventory.InventoryTypes;
import org.cloudburstmc.protocol.bedrock.data.inventory.ContainerType;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Maps API {@link InventoryType} constants to the protocol
 * {@link ContainerType} values used in {@code ContainerOpenPacket}.
 */
public final class InventoryTypeRegistry {

    private static final Map<InventoryType<?>, ContainerType> REGISTRY = new IdentityHashMap<>();

    static {
        register(InventoryTypes.VIRTUAL_INVENTORY, ContainerType.VIRTUAL_CONTAINER);
        register(InventoryTypes.ANVIL, ContainerType.ANVIL);
        register(InventoryTypes.BARREL, ContainerType.CONTAINER);
        register(InventoryTypes.BEACON, ContainerType.BEACON);
        register(InventoryTypes.BLAST_FURNACE, ContainerType.BLAST_FURNACE);
        register(InventoryTypes.BREWING_STAND, ContainerType.BREWING_STAND);
        register(InventoryTypes.CARTOGRAPHY, ContainerType.CARTOGRAPHY);
        register(InventoryTypes.CHEST, ContainerType.CONTAINER);
        register(InventoryTypes.CRAFTER, ContainerType.CRAFTER);
        register(InventoryTypes.CRAFTING_TABLE, ContainerType.WORKBENCH);
        register(InventoryTypes.DISPENSER, ContainerType.DISPENSER);
        register(InventoryTypes.DOUBLE_CHEST, ContainerType.CONTAINER);
        register(InventoryTypes.DROPPER, ContainerType.DROPPER);
        register(InventoryTypes.ENCHANTING, ContainerType.ENCHANTMENT);
        register(InventoryTypes.ENDER_CHEST, ContainerType.CONTAINER);
        register(InventoryTypes.FURNACE, ContainerType.FURNACE);
        register(InventoryTypes.GRINDSTONE, ContainerType.GRINDSTONE);
        register(InventoryTypes.HOPPER, ContainerType.HOPPER);
        register(InventoryTypes.LECTERN, ContainerType.LECTERN);
        register(InventoryTypes.LOOM, ContainerType.LOOM);
        register(InventoryTypes.SHULKER_BOX, ContainerType.CONTAINER);
        register(InventoryTypes.SMITHING, ContainerType.SMITHING_TABLE);
        register(InventoryTypes.SMOKER, ContainerType.SMOKER);
        register(InventoryTypes.STONECUTTER, ContainerType.STONECUTTER);
    }

    private InventoryTypeRegistry() {
    }

    private static void register(InventoryType<?> inventoryType, ContainerType containerType) {
        REGISTRY.put(inventoryType, containerType);
    }

    /**
     * Registers a custom {@link InventoryType} → {@link ContainerType} mapping.
     *
     * <p>Plugins that introduce custom virtual views backed by a specific container
     * type should call this during server start-up to ensure that
     * {@link org.cloudburstmc.server.inventory.view.CloudBlockInventoryView} sends the correct
     * {@code ContainerOpenPacket} type for their view.</p>
     *
     * <p>If a mapping for the given {@code inventoryType} already exists it will be silently
     * overwritten (last writer wins).</p>
     *
     * @param inventoryType    the view type token (must be non-null, identity-keyed)
     * @param containerType the container type to send in the open packet
     */
    public static void registerCustom(InventoryType<?> inventoryType, ContainerType containerType) {
        Objects.requireNonNull(inventoryType, "inventoryType");
        Objects.requireNonNull(containerType, "containerType");
        REGISTRY.put(inventoryType, containerType);
    }

    /**
     * Returns the protocol {@link ContainerType} for the given view type,
     * or {@link ContainerType#CONTAINER} as a fallback.
     */
    public static ContainerType get(InventoryType<?> inventoryType) {
        return REGISTRY.getOrDefault(inventoryType, ContainerType.CONTAINER);
    }
}
