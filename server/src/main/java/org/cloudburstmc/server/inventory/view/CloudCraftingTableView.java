package org.cloudburstmc.server.inventory.view;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.inventory.InventoryTypes;
import org.cloudburstmc.api.inventory.slot.CraftingTableSlotGroup;
import org.cloudburstmc.api.inventory.view.CraftingTableView;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.protocol.bedrock.data.inventory.ContainerSlotType;
import org.cloudburstmc.server.inventory.CloudInventory;
import org.cloudburstmc.server.inventory.InventoryStorage;
import org.cloudburstmc.server.inventory.mapping.UIContainerMapping;
import org.cloudburstmc.server.inventory.slot.CloudCraftingTableSlotGroup;
import org.cloudburstmc.server.player.CloudPlayer;

public class CloudCraftingTableView extends CloudBlockInventoryView implements CraftingTableView {

    private final CloudCraftingTableSlotGroup craftingTableSection = new CloudCraftingTableSlotGroup(new CloudInventory(9));

    public CloudCraftingTableView(CloudPlayer player, Block block) {
        super(InventoryTypes.CRAFTING_TABLE, player, block);
    }

    @Override
    public CraftingTableSlotGroup getCraftingTable() {
        return this.craftingTableSection;
    }

    @Override
    protected InventoryStorage getInventoryStorage() {
        return this.craftingTableSection.getInventoryStorage();
    }

    @Override
    protected void onClose() {
        for (int slot = 0; slot < this.craftingTableSection.size(); slot++) {
            ItemStack item = this.craftingTableSection.getItem(slot);
            if (item.isEmpty()) {
                continue;
            }

            this.craftingTableSection.setItem(slot, ItemStack.EMPTY);
            for (ItemStack remaining : this.player.getInventoryStorage().addItem(item)) {
                this.player.dropItem(remaining);
            }
        }
    }

    @Override
    protected void setupMappings() {
        super.setupMappings();
        this.addMapping(new UIContainerMapping(ContainerSlotType.CRAFTING_INPUT, this.craftingTableSection));
    }
}
