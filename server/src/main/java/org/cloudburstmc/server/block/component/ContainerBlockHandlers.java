package org.cloudburstmc.server.block.component;

import lombok.experimental.UtilityClass;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.component.UseBlockHandler;
import org.cloudburstmc.api.block.component.UseResult;
import org.cloudburstmc.server.inventory.view.*;
import org.cloudburstmc.server.player.CloudPlayer;

@UtilityClass
public class ContainerBlockHandlers {

    public static final UseBlockHandler ANVIL = open(CloudAnvilView::new);
    public static final UseBlockHandler BARREL = open(CloudBlockStorageView::barrel);
    public static final UseBlockHandler BEACON = open(CloudBeaconView::new);
    public static final UseBlockHandler BLAST_FURNACE = open(CloudFurnaceView::blastFurnace);
    public static final UseBlockHandler BREWING_STAND = open(CloudBrewingView::new);
    public static final UseBlockHandler CARTOGRAPHY_TABLE = open(CloudCartographyView::new);
    public static final UseBlockHandler CHEST = openChest(CloudChestView::create);
    public static final UseBlockHandler CRAFTER = open(CloudCrafterView::new);
    public static final UseBlockHandler CRAFTING_TABLE = open(CloudCraftingTableView::new);
    public static final UseBlockHandler DISPENSER = open(CloudDispenserView::new);
    public static final UseBlockHandler DROPPER = open(CloudDropperView::new);
    public static final UseBlockHandler ENCHANTING_TABLE = open(CloudEnchantingView::new);
    public static final UseBlockHandler ENDER_CHEST = openChest(CloudEnderChestView::create);
    public static final UseBlockHandler FURNACE = open(CloudFurnaceView::furnace);
    public static final UseBlockHandler GRINDSTONE = open(CloudGrindstoneView::new);
    public static final UseBlockHandler HOPPER = open(CloudHopperView::new);
    public static final UseBlockHandler LOOM = open(CloudLoomView::new);
    public static final UseBlockHandler SHULKER_BOX = open(CloudShulkerBoxView::create);
    public static final UseBlockHandler SMITHING_TABLE = open(CloudSmithingView::new);
    public static final UseBlockHandler SMOKER = open(CloudFurnaceView::smoker);
    public static final UseBlockHandler STONECUTTER = open(CloudStonecutterView::new);

    private static UseBlockHandler open(InventoryViewFactory factory) {
        return (block, player, direction, _, item) -> {
            if (!(player instanceof CloudPlayer cloudPlayer)) {
                return UseResult.PASS;
            }
            return openView(cloudPlayer, block, factory) ? UseResult.CONSUME : UseResult.PASS;
        };
    }

    private static UseBlockHandler openChest(InventoryViewFactory factory) {
        return (block, player, _, _, _) -> {
            if (!(player instanceof CloudPlayer cloudPlayer)) {
                return UseResult.PASS;
            }
            openView(cloudPlayer, block, factory);
            return UseResult.CONSUME;
        };
    }

    private static boolean openView(CloudPlayer player, Block block, InventoryViewFactory factory) {
        if (player.hasOpenContainer()) {
            return false;
        }

        CloudInventoryView view = factory.create(player, block);
        if (view == null) {
            return false;
        }

        player.getInventoryManager().openView(view);
        return true;
    }

    @FunctionalInterface
    private interface InventoryViewFactory {

        @Nullable
        CloudInventoryView create(CloudPlayer player, Block block);
    }
}
