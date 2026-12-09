package org.cloudburstmc.api.inventory;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.util.Identifier;

/**
 * Built-in screen types.
 *
 * <p>Compare {@code screen.getType()} with these constants using {@code ==}.
 * This distinguishes containers that share a screen interface, such as barrels and chests.</p>
 */
@UtilityClass
public class ScreenTypes {
    public static final ScreenType<AnvilScreen> ANVIL = ScreenType.of(Identifier.parse("cloudburstmc:screen_anvil"), AnvilScreen.class);
    public static final ScreenType<BeaconScreen> BEACON = ScreenType.of(Identifier.parse("cloudburstmc:screen_beacon"), BeaconScreen.class);
    public static final ScreenType<BrewingStandScreen> BREWING_STAND = ScreenType.of(Identifier.parse("cloudburstmc:screen_brewing_stand"), BrewingStandScreen.class);
    public static final ScreenType<CartographyScreen> CARTOGRAPHY = ScreenType.of(Identifier.parse("cloudburstmc:screen_cartography"), CartographyScreen.class);
    public static final ScreenType<CrafterScreen> CRAFTER = ScreenType.of(Identifier.parse("cloudburstmc:screen_crafter"), CrafterScreen.class);
    public static final ScreenType<CraftingTableScreen> CRAFTING_TABLE = ScreenType.of(Identifier.parse("cloudburstmc:screen_crafting_table"), CraftingTableScreen.class);
    public static final ScreenType<DispenserScreen> DISPENSER = ScreenType.of(Identifier.parse("cloudburstmc:screen_dispenser"), DispenserScreen.class);
    public static final ScreenType<DropperScreen> DROPPER = ScreenType.of(Identifier.parse("cloudburstmc:screen_dropper"), DropperScreen.class);
    public static final ScreenType<EnchantingScreen> ENCHANTING = ScreenType.of(Identifier.parse("cloudburstmc:screen_enchanting"), EnchantingScreen.class);
    public static final ScreenType<EnderChestScreen> ENDER_CHEST = ScreenType.of(Identifier.parse("cloudburstmc:screen_ender_chest"), EnderChestScreen.class);
    public static final ScreenType<EntityStorageScreen> ENTITY_STORAGE = ScreenType.of(Identifier.parse("cloudburstmc:screen_entity_storage"), EntityStorageScreen.class);
    public static final ScreenType<FurnaceScreen> BLAST_FURNACE = ScreenType.of(Identifier.parse("cloudburstmc:screen_blast_furnace"), FurnaceScreen.class);
    public static final ScreenType<FurnaceScreen> FURNACE = ScreenType.of(Identifier.parse("cloudburstmc:screen_furnace"), FurnaceScreen.class);
    public static final ScreenType<FurnaceScreen> SMOKER = ScreenType.of(Identifier.parse("cloudburstmc:screen_smoker"), FurnaceScreen.class);
    public static final ScreenType<GrindstoneScreen> GRINDSTONE = ScreenType.of(Identifier.parse("cloudburstmc:screen_grindstone"), GrindstoneScreen.class);
    public static final ScreenType<HopperScreen> HOPPER = ScreenType.of(Identifier.parse("cloudburstmc:screen_hopper"), HopperScreen.class);
    public static final ScreenType<HudScreen> HUD = ScreenType.of(Identifier.parse("cloudburstmc:screen_hud"), HudScreen.class);
    public static final ScreenType<LecternScreen> LECTERN = ScreenType.of(Identifier.parse("cloudburstmc:screen_lectern"), LecternScreen.class);
    public static final ScreenType<LoomScreen> LOOM = ScreenType.of(Identifier.parse("cloudburstmc:screen_loom"), LoomScreen.class);
    public static final ScreenType<PlayerInventoryScreen> INVENTORY = ScreenType.of(Identifier.parse("cloudburstmc:screen_inventory"), PlayerInventoryScreen.class);
    public static final ScreenType<SmithingScreen> SMITHING = ScreenType.of(Identifier.parse("cloudburstmc:screen_smithing"), SmithingScreen.class);
    public static final ScreenType<StonecutterScreen> STONECUTTER = ScreenType.of(Identifier.parse("cloudburstmc:screen_stonecutter"), StonecutterScreen.class);
    public static final ScreenType<StorageScreen> BARREL = ScreenType.of(Identifier.parse("cloudburstmc:screen_barrel"), StorageScreen.class);
    public static final ScreenType<ChestScreen> CHEST = ScreenType.of(Identifier.parse("cloudburstmc:screen_chest"), ChestScreen.class);
    public static final ScreenType<ChestScreen> DOUBLE_CHEST = ScreenType.of(Identifier.parse("cloudburstmc:screen_double_chest"), ChestScreen.class);
    public static final ScreenType<StorageScreen> SHULKER_BOX = ScreenType.of(Identifier.parse("cloudburstmc:screen_shulker_box"), StorageScreen.class);
    public static final ScreenType<VirtualInventoryScreen> VIRTUAL_INVENTORY = ScreenType.of(Identifier.parse("cloudburstmc:screen_virtual_inventory"), VirtualInventoryScreen.class);
}
