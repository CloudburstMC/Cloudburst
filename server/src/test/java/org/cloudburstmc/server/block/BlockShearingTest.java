package org.cloudburstmc.server.block;

import org.cloudburstmc.api.block.BlockStates;
import org.cloudburstmc.api.event.player.PlayerShearBlockEvent;
import org.cloudburstmc.api.inventory.slot.PlayerInventorySlotGroup;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.testutil.BlockTestRegistry;
import org.cloudburstmc.server.testutil.BlockTestWorld;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class BlockShearingTest {

    private static final Vector3i POSITION = Vector3i.from(0, 64, 0);
    private static final ItemStack TOOL = ItemStack.from(ItemTypes.SHEARS);

    @Test
    void cancellationPreventsTheShearingAction() {
        BlockTestWorld world = world();
        world.onEvent(PlayerShearBlockEvent.class, event -> event.cancellation().cancel());
        assertNull(BlockShearing.prepare(world.block(POSITION), player(world), TOOL, List.of()));
        assertSame(BlockStates.PUMPKIN, world.state(POSITION));
    }

    @Test
    void listenersCanReplaceDrops() {
        BlockTestWorld world = world();
        world.onEvent(PlayerShearBlockEvent.class, event -> {
            event.getDrops().clear();
            event.getDrops().add(ItemStack.from(ItemTypes.DIAMOND));
        });
        List<ItemStack> drops = BlockShearing.prepare(world.block(POSITION), player(world), TOOL, List.of());
        assertNotNull(drops);
        assertSame(ItemTypes.DIAMOND, drops.getFirst().getType());
    }

    @Test
    void callbacksCannotCauseTheOriginalBlockToBeOverwritten() {
        BlockTestWorld world = world();
        world.onEvent(PlayerShearBlockEvent.class, event -> world.setState(POSITION, BlockStates.STONE));
        assertNull(BlockShearing.prepare(world.block(POSITION), player(world), TOOL, List.of()));
        assertSame(BlockStates.STONE, world.state(POSITION));
    }

    private static Player player(BlockTestWorld world) {
        PlayerInventorySlotGroup inventory = InterfaceProxy.create(PlayerInventorySlotGroup.class,
                Map.of("getSelectedSlot", 0, "getItem", TOOL));
        return InterfaceProxy.create(Player.class,
                Map.of("getLevel", world.block(POSITION).getLevel(), "isAlive", true, "getInventory", inventory));
    }

    private static BlockTestWorld world() {
        BlockTestWorld world = new BlockTestWorld(BlockTestRegistry.get());
        world.setState(POSITION, BlockStates.PUMPKIN);
        return world;
    }
}
