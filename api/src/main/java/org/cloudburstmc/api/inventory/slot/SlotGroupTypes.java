package org.cloudburstmc.api.inventory.slot;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.blockentity.Jukebox;
import org.cloudburstmc.api.util.Identifier;

/**
 * Built-in slot group types, used with
 * {@link org.cloudburstmc.api.inventory.InventoryView#getSlots(SlotGroupType)}.
 */
@UtilityClass
public class SlotGroupTypes {

    public static final SlotGroupType<AnvilSlotGroup> ANVIL = SlotGroupType.of(Identifier.parse("cloudburstmc:slot_group_anvil"), AnvilSlotGroup.class);
    public static final SlotGroupType<ArmorSlotGroup> ARMOR = SlotGroupType.of(Identifier.parse("cloudburstmc:slot_group_armor"), ArmorSlotGroup.class);
    public static final SlotGroupType<BlockStorageSlotGroup> BARREL = SlotGroupType.of(Identifier.parse("cloudburstmc:slot_group_barrel"), BlockStorageSlotGroup.class);
    public static final SlotGroupType<BlockBeaconSlotGroup> BEACON = SlotGroupType.of(Identifier.parse("cloudburstmc:slot_group_beacon"), BlockBeaconSlotGroup.class);
    public static final SlotGroupType<BlockFurnaceSlotGroup> BLAST_FURNACE = SlotGroupType.of(Identifier.parse("cloudburstmc:slot_group_blast_furnace"), BlockFurnaceSlotGroup.class);
    public static final SlotGroupType<BlockBrewingStandSlotGroup> BREWING_STAND = SlotGroupType.of(Identifier.parse("cloudburstmc:slot_group_brewing_stand"), BlockBrewingStandSlotGroup.class);
    public static final SlotGroupType<CartographySlotGroup> CARTOGRAPHY = SlotGroupType.of(Identifier.parse("cloudburstmc:slot_group_cartography"), CartographySlotGroup.class);
    public static final SlotGroupType<BlockStorageSlotGroup> CHEST = SlotGroupType.of(Identifier.parse("cloudburstmc:slot_group_chest"), BlockStorageSlotGroup.class);
    public static final SlotGroupType<ComposterSlotGroup> COMPOSTER = SlotGroupType.of(Identifier.parse("cloudburstmc:slot_group_composter"), ComposterSlotGroup.class);
    public static final SlotGroupType<BlockCrafterSlotGroup> CRAFTER = SlotGroupType.of(Identifier.parse("cloudburstmc:slot_group_crafter"), BlockCrafterSlotGroup.class);
    public static final SlotGroupType<CraftingSlotGroup> CRAFTING = SlotGroupType.of(Identifier.parse("cloudburstmc:slot_group_crafting"), CraftingSlotGroup.class);
    public static final SlotGroupType<CraftingTableSlotGroup> CRAFTING_TABLE = SlotGroupType.of(Identifier.parse("cloudburstmc:slot_group_crafting_table"), CraftingTableSlotGroup.class);
    public static final SlotGroupType<CursorSlotGroup> CURSOR = SlotGroupType.of(Identifier.parse("cloudburstmc:slot_group_cursor"), CursorSlotGroup.class);
    public static final SlotGroupType<BlockDispenserSlotGroup> DISPENSER = SlotGroupType.of(Identifier.parse("cloudburstmc:slot_group_dispenser"), BlockDispenserSlotGroup.class);
    public static final SlotGroupType<BlockStorageSlotGroup> DOUBLE_CHEST = SlotGroupType.of(Identifier.parse("cloudburstmc:slot_group_double_chest"), BlockStorageSlotGroup.class);
    public static final SlotGroupType<BlockDropperSlotGroup> DROPPER = SlotGroupType.of(Identifier.parse("cloudburstmc:slot_group_dropper"), BlockDropperSlotGroup.class);
    public static final SlotGroupType<EnchantingSlotGroup> ENCHANTING = SlotGroupType.of(Identifier.parse("cloudburstmc:slot_group_enchanting"), EnchantingSlotGroup.class);
    public static final SlotGroupType<EnderChestSlotGroup> ENDER_CHEST = SlotGroupType.of(Identifier.parse("cloudburstmc:slot_group_ender_chest"), EnderChestSlotGroup.class);
    public static final SlotGroupType<StorageSlotGroup> ENTITY_STORAGE = SlotGroupType.of(Identifier.parse("cloudburstmc:slot_group_entity_storage"), StorageSlotGroup.class);
    public static final SlotGroupType<BlockFurnaceSlotGroup> FURNACE = SlotGroupType.of(Identifier.parse("cloudburstmc:slot_group_furnace"), BlockFurnaceSlotGroup.class);
    public static final SlotGroupType<GrindstoneSlotGroup> GRINDSTONE = SlotGroupType.of(Identifier.parse("cloudburstmc:slot_group_grindstone"), GrindstoneSlotGroup.class);
    public static final SlotGroupType<BlockHopperSlotGroup> HOPPER = SlotGroupType.of(Identifier.parse("cloudburstmc:slot_group_hopper"), BlockHopperSlotGroup.class);
    public static final SlotGroupType<HotbarSlotGroup> HOTBAR = SlotGroupType.of(Identifier.parse("cloudburstmc:slot_group_hotbar"), HotbarSlotGroup.class);
    public static final SlotGroupType<PlayerInventorySlotGroup> INVENTORY = SlotGroupType.of(Identifier.parse("cloudburstmc:slot_group_inventory"), PlayerInventorySlotGroup.class);
    public static final SlotGroupType<Jukebox> JUKEBOX = SlotGroupType.of(Identifier.parse("cloudburstmc:slot_group_jukebox"), Jukebox.class);
    public static final SlotGroupType<BlockLecternSlotGroup> LECTERN = SlotGroupType.of(Identifier.parse("cloudburstmc:slot_group_lectern"), BlockLecternSlotGroup.class);
    public static final SlotGroupType<LoomSlotGroup> LOOM = SlotGroupType.of(Identifier.parse("cloudburstmc:slot_group_loom"), LoomSlotGroup.class);
    public static final SlotGroupType<OffhandSlotGroup> OFFHAND = SlotGroupType.of(Identifier.parse("cloudburstmc:slot_group_offhand"), OffhandSlotGroup.class);
    public static final SlotGroupType<BlockStorageSlotGroup> SHULKER_BOX = SlotGroupType.of(Identifier.parse("cloudburstmc:slot_group_shulker_box"), BlockStorageSlotGroup.class);
    public static final SlotGroupType<SmithingSlotGroup> SMITHING = SlotGroupType.of(Identifier.parse("cloudburstmc:slot_group_smithing"), SmithingSlotGroup.class);
    public static final SlotGroupType<BlockFurnaceSlotGroup> SMOKER = SlotGroupType.of(Identifier.parse("cloudburstmc:slot_group_smoker"), BlockFurnaceSlotGroup.class);
    public static final SlotGroupType<StonecutterSlotGroup> STONECUTTER = SlotGroupType.of(Identifier.parse("cloudburstmc:slot_group_stonecutter"), StonecutterSlotGroup.class);
    public static final SlotGroupType<StorageSlotGroup> VIRTUAL_INVENTORY = SlotGroupType.of(Identifier.parse("cloudburstmc:slot_group_virtual_inventory"), StorageSlotGroup.class);
}
