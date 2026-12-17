package org.cloudburstmc.server.block.component;

import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.block.component.UseResult;
import org.cloudburstmc.api.blockentity.FlowerPot;
import org.cloudburstmc.api.event.player.PlayerFlowerPotManipulateEvent;
import org.cloudburstmc.api.inventory.slot.PlayerInventorySlotGroup;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.api.util.data.SlabSlot;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.testutil.BlockTestRegistry;
import org.cloudburstmc.server.testutil.BlockTestWorld;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class FlowerPotBlockHandlersTest {

    private static final Vector3i POSITION = Vector3i.from(0, 64, 0);

    @Test
    void onlyClosedUpperTrapdoorsSupportPots() {
        BlockTestWorld world = world();
        List<BlockState> trapdoors = BlockTestRegistry.get().getBlockStates().stream()
                .filter(state -> state.is(BlockTags.TRAPDOOR))
                .toList();
        assertFalse(trapdoors.isEmpty());

        for (BlockState trapdoor : trapdoors) {
            world.setState(POSITION.sub(0, 1, 0), trapdoor);
            Block pot = world.block(POSITION);
            boolean supported = trapdoor.ensureTrait(BlockTraits.IS_UPSIDE_DOWN)
                    && !trapdoor.ensureTrait(BlockTraits.IS_OPEN);
            assertEquals(supported, pot.requireComponent(BlockComponents.CAN_SURVIVE).execute(pot), trapdoor.toString());
        }
    }

    @Test
    void requiresSupportAtTheTopCenterOfTheBlockBelow() {
        BlockTestWorld world = world();
        for (BlockState support : List.of(BlockStates.STONE, BlockTypes.OAK_FENCE.getDefaultState(),
                BlockTypes.HOPPER.getDefaultState(), BlockStates.OAK_SLAB.withTrait(BlockTraits.SLAB_SLOT,
                        SlabSlot.TOP))) {
            world.setState(POSITION.sub(0, 1, 0), support);
            Block pot = world.block(POSITION);
            assertTrue(pot.requireComponent(BlockComponents.CAN_SURVIVE).execute(pot), support.toString());
        }
        for (BlockState unsupported : List.of(BlockStates.AIR, BlockStates.OAK_SLAB.withTrait(BlockTraits.SLAB_SLOT,
                SlabSlot.BOTTOM))) {
            world.setState(POSITION.sub(0, 1, 0), unsupported);
            Block pot = world.block(POSITION);
            assertFalse(pot.requireComponent(BlockComponents.CAN_SURVIVE).execute(pot), unsupported.toString());
        }
    }

    @Test
    void openingOrRemovingSupportRemovesEmptyAndPlantedPots() {
        for (BlockState contents : List.of(BlockStates.AIR, BlockTypes.DEADBUSH.getDefaultState())) {
            BlockTestWorld world = world();
            BlockState[] plant = attachEmptyPot(world);
            plant[0] = contents;
            BlockState trapdoor = BlockTypes.IRON_TRAPDOOR.getDefaultState()
                    .withTrait(BlockTraits.IS_UPSIDE_DOWN, true)
                    .withTrait(BlockTraits.IS_OPEN, false);
            Vector3i below = POSITION.sub(0, 1, 0);
            world.setState(below, trapdoor);
            Block pot = world.block(POSITION);
            var shapeUpdate = pot.requireComponent(BlockComponents.UPDATE_SHAPE);
            assertSame(BlockStates.FLOWER_POT, shapeUpdate.execute(pot, Direction.DOWN, world.block(below)));

            for (BlockState next : List.of(trapdoor.withTrait(BlockTraits.IS_OPEN, true), BlockStates.AIR)) {
                world.setState(below, next);

                // Manual and redstone trapdoor toggles send shape updates without ordinary neighbor notifications.
                assertSame(BlockStates.AIR, shapeUpdate.execute(pot, Direction.DOWN, world.block(below)));
                List<ItemStack> expected = contents == BlockStates.AIR
                        ? List.of(ItemStack.from(ItemTypes.FLOWER_POT))
                        : List.of(ItemStack.from(ItemTypes.FLOWER_POT), ItemStack.from(contents));
                assertEquals(expected, pot.requireComponent(BlockComponents.GET_LOOT)
                        .execute(pot, BlockLootContext.empty(new Random(0))));
            }
        }
    }

    @Test
    void cancellationPreservesThePlantAndTheHeldStack() {
        BlockTestWorld world = world();
        BlockState[] plant = attachEmptyPot(world);
        ItemStack bush = ItemStack.from(BlockTypes.DEADBUSH.getDefaultState());
        ItemStack[] held = {bush};
        Player player = player(world, held, new ArrayList<>());
        world.onEvent(PlayerFlowerPotManipulateEvent.class, event -> event.cancellation().cancel());

        assertTrue(use(world, player, held[0]));
        assertSame(BlockStates.AIR, plant[0]);
        assertSame(bush, held[0]);

        PlayerFlowerPotManipulateEvent event = world.getEvents(PlayerFlowerPotManipulateEvent.class).getFirst();
        assertTrue(event.isPlacing());
        assertEquals(POSITION, event.getFlowerpot().getPosition());
        assertEquals(bush, event.getItem());
    }

    @Test
    void plantedDeadBushCanBePickedRemovedOrDropped() {
        BlockTestWorld world = world();
        BlockState bushState = BlockTypes.DEADBUSH.getDefaultState();
        BlockState[] plant = attachEmptyPot(world);
        ItemStack bush = ItemStack.from(bushState);
        ItemStack[] held = {bush.withCount(2)};
        List<ItemStack> received = new ArrayList<>();
        Player player = player(world, held, received);

        assertTrue(use(world, player, held[0]));
        assertSame(bushState, plant[0]);
        assertEquals(bush, held[0]);
        assertFalse(use(world, player, held[0]));

        Block pot = world.block(POSITION);
        assertEquals(bush, pot.getComponents().require(BlockComponents.GET_PICK_BLOCK).execute(pot));
        assertEquals(List.of(ItemStack.from(ItemTypes.FLOWER_POT), bush),
                pot.getComponents().require(BlockComponents.GET_LOOT)
                        .execute(pot, BlockLootContext.empty(new Random(0))));

        held[0] = ItemStack.EMPTY;
        assertTrue(use(world, player, held[0]));
        assertSame(BlockStates.AIR, plant[0]);
        assertEquals(List.of(bush), received);
        assertFalse(world.getEvents(PlayerFlowerPotManipulateEvent.class).getLast().isPlacing());
    }

    private static BlockTestWorld world() {
        BlockTestWorld world = new BlockTestWorld(BlockTestRegistry.get());
        world.setState(POSITION, BlockStates.FLOWER_POT);
        return world;
    }

    private static BlockState[] attachEmptyPot(BlockTestWorld world) {
        BlockState[] plant = {BlockStates.AIR};
        FlowerPot pot = InterfaceProxy.create(FlowerPot.class, (_, method, arguments) -> switch (method.getName()) {
            case "getPlant" -> plant[0];
            case "setPlant" -> {
                plant[0] = (BlockState) arguments[0];
                yield null;
            }
            case "isClosed" -> false;
            default -> throw new AssertionError("Unexpected flower pot access: " + method);
        });
        world.setBlockEntity(POSITION, pot);
        return plant;
    }

    private static boolean use(BlockTestWorld world, Player player, ItemStack held) {
        Block pot = world.block(POSITION);
        return pot.getComponents().require(BlockComponents.USE).execute(pot, player, Direction.UP, Vector3f.from(0.5f, 0.5f, 0.5f), held) == UseResult.CONSUME;
    }

    private static Player player(BlockTestWorld world, ItemStack[] held, List<ItemStack> received) {
        PlayerInventorySlotGroup inventory = InterfaceProxy.create(PlayerInventorySlotGroup.class,
                (_, method, arguments) -> switch (method.getName()) {
                    case "getSelectedItem" -> held[0];
                    case "setSelectedItem" -> {
                        held[0] = (ItemStack) arguments[0];
                        yield null;
                    }
                    case "addItem" -> {
                        received.addAll(List.of((ItemStack[]) arguments[0]));
                        yield new ItemStack[0];
                    }
                    default -> throw new AssertionError("Unexpected inventory access: " + method);
                });
        return InterfaceProxy.create(Player.class, Map.of("getInventory", inventory, "isCreative", false,
                "getServer", world.block(POSITION).getLevel().getServer()));
    }
}
