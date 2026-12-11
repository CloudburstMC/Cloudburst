package org.cloudburstmc.server.inventory.slot;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.crafting.StonecuttingRecipe;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.protocol.bedrock.data.inventory.ContainerSlotType;
import org.cloudburstmc.server.inventory.mapping.UIContainerMapping;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CloudStonecutterSlotGroupTest {

    @Test
    void resultAliasesShareTheBedrockOutputSlot() {
        CloudStonecutterSlotGroup slotGroup = new CloudStonecutterSlotGroup(InterfaceProxy.create(Block.class));
        UIContainerMapping input = new UIContainerMapping(ContainerSlotType.STONECUTTER_INPUT, slotGroup, 0);
        UIContainerMapping result = new UIContainerMapping(ContainerSlotType.STONECUTTER_RESULT, slotGroup, 1);
        UIContainerMapping created = new UIContainerMapping(ContainerSlotType.CREATED_OUTPUT, slotGroup, 1);

        assertEquals(0, input.getInventorySlot(3));
        assertEquals(1, result.getInventorySlot(50));
        assertEquals(1, created.getInventorySlot(50));
        assertThrows(IllegalArgumentException.class, () -> slotGroup.setItem(1, ItemStack.EMPTY));
    }

    @Test
    void removingInputClearsTheSelectionAndResult() {
        CloudStonecutterSlotGroup slotGroup = new CloudStonecutterSlotGroup(InterfaceProxy.create(Block.class));
        StonecuttingRecipe recipe = InterfaceProxy.create(StonecuttingRecipe.class);
        ItemStack input = ItemStack.from(ItemTypes.STONE);
        ItemStack output = ItemStack.from(ItemTypes.COBBLESTONE);
        slotGroup.finishCut(input, recipe, output);

        assertSame(recipe, slotGroup.getSelectedRecipe());
        assertEquals(output, slotGroup.getResult());

        slotGroup.setInput(ItemStack.EMPTY);

        assertNull(slotGroup.getSelectedRecipe());
        assertTrue(slotGroup.getResult().isEmpty());
    }
}
