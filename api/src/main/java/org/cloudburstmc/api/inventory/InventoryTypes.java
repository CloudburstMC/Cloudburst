package org.cloudburstmc.api.inventory;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.inventory.view.*;
import org.cloudburstmc.api.util.Identifier;

/**
 * Built-in view types.
 *
 * <p>Compare {@code view.getType()} with these constants using {@code ==}.
 * This distinguishes containers that share a view interface, such as barrels and chests.</p>
 */
@UtilityClass
public class InventoryTypes {

    public static final InventoryType<AnvilView> ANVIL = InventoryType.of(Identifier.parse("cloudburstmc:inventory_view_anvil"), AnvilView.class);
    public static final InventoryType<StorageView> BARREL = InventoryType.of(Identifier.parse("cloudburstmc:inventory_view_barrel"), StorageView.class);
    public static final InventoryType<BeaconView> BEACON = InventoryType.of(Identifier.parse("cloudburstmc:inventory_view_beacon"), BeaconView.class);
    public static final InventoryType<FurnaceView> BLAST_FURNACE = InventoryType.of(Identifier.parse("cloudburstmc:inventory_view_blast_furnace"), FurnaceView.class);
    public static final InventoryType<BrewingStandView> BREWING_STAND = InventoryType.of(Identifier.parse("cloudburstmc:inventory_view_brewing_stand"), BrewingStandView.class);
    public static final InventoryType<CartographyView> CARTOGRAPHY = InventoryType.of(Identifier.parse("cloudburstmc:inventory_view_cartography"), CartographyView.class);
    public static final InventoryType<ChestView> CHEST = InventoryType.of(Identifier.parse("cloudburstmc:inventory_view_chest"), ChestView.class);
    public static final InventoryType<CrafterView> CRAFTER = InventoryType.of(Identifier.parse("cloudburstmc:inventory_view_crafter"), CrafterView.class);
    public static final InventoryType<CraftingTableView> CRAFTING_TABLE = InventoryType.of(Identifier.parse("cloudburstmc:inventory_view_crafting_table"), CraftingTableView.class);
    public static final InventoryType<DispenserView> DISPENSER = InventoryType.of(Identifier.parse("cloudburstmc:inventory_view_dispenser"), DispenserView.class);
    public static final InventoryType<ChestView> DOUBLE_CHEST = InventoryType.of(Identifier.parse("cloudburstmc:inventory_view_double_chest"), ChestView.class);
    public static final InventoryType<DropperView> DROPPER = InventoryType.of(Identifier.parse("cloudburstmc:inventory_view_dropper"), DropperView.class);
    public static final InventoryType<EnchantingView> ENCHANTING = InventoryType.of(Identifier.parse("cloudburstmc:inventory_view_enchanting"), EnchantingView.class);
    public static final InventoryType<EnderChestView> ENDER_CHEST = InventoryType.of(Identifier.parse("cloudburstmc:inventory_view_ender_chest"), EnderChestView.class);
    public static final InventoryType<EntityStorageView> ENTITY_STORAGE = InventoryType.of(Identifier.parse("cloudburstmc:inventory_view_entity_storage"), EntityStorageView.class);
    public static final InventoryType<FurnaceView> FURNACE = InventoryType.of(Identifier.parse("cloudburstmc:inventory_view_furnace"), FurnaceView.class);
    public static final InventoryType<GrindstoneView> GRINDSTONE = InventoryType.of(Identifier.parse("cloudburstmc:inventory_view_grindstone"), GrindstoneView.class);
    public static final InventoryType<HopperView> HOPPER = InventoryType.of(Identifier.parse("cloudburstmc:inventory_view_hopper"), HopperView.class);
    public static final InventoryType<HudView> HUD = InventoryType.of(Identifier.parse("cloudburstmc:inventory_view_hud"), HudView.class);
    public static final InventoryType<PlayerInventoryView> INVENTORY = InventoryType.of(Identifier.parse("cloudburstmc:inventory_view_inventory"), PlayerInventoryView.class);
    public static final InventoryType<LecternView> LECTERN = InventoryType.of(Identifier.parse("cloudburstmc:inventory_view_lectern"), LecternView.class);
    public static final InventoryType<LoomView> LOOM = InventoryType.of(Identifier.parse("cloudburstmc:inventory_view_loom"), LoomView.class);
    public static final InventoryType<StorageView> SHULKER_BOX = InventoryType.of(Identifier.parse("cloudburstmc:inventory_view_shulker_box"), StorageView.class);
    public static final InventoryType<SmithingView> SMITHING = InventoryType.of(Identifier.parse("cloudburstmc:inventory_view_smithing"), SmithingView.class);
    public static final InventoryType<FurnaceView> SMOKER = InventoryType.of(Identifier.parse("cloudburstmc:inventory_view_smoker"), FurnaceView.class);
    public static final InventoryType<StonecutterView> STONECUTTER = InventoryType.of(Identifier.parse("cloudburstmc:inventory_view_stonecutter"), StonecutterView.class);
    public static final InventoryType<VirtualInventoryView> VIRTUAL_INVENTORY = InventoryType.of(Identifier.parse("cloudburstmc:inventory_view_virtual_inventory"), VirtualInventoryView.class);
}
