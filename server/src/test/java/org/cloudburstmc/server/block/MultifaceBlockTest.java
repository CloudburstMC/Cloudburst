package org.cloudburstmc.server.block;

import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.block.component.PlacementStateHandler;
import org.cloudburstmc.api.block.data.MultipleFacing;
import org.cloudburstmc.api.event.block.BlockSpreadEvent;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.testutil.BlockTestRegistry;
import org.cloudburstmc.server.testutil.BlockTestWorld;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class MultifaceBlockTest {

    private static final Vector3i POSITION = Vector3i.from(3, 70, -5);
    private static final Vector3i FLOOR = Direction.DOWN.relative(POSITION);

    private final BlockTestWorld world = new BlockTestWorld(BlockTestRegistry.get());

    @Test
    void placesEachFaceAgainstItsSupport() {
        for (BlockType type : List.of(BlockTypes.GLOW_LICHEN, BlockTypes.RESIN_CLUMP, BlockTypes.SCULK_VEIN)) {
            for (Direction face : Direction.values()) {
                Vector3i support = face.relative(POSITION);
                this.world.setState(support, BlockStates.STONE);

                BlockState placed = this.placeAgainst(type, face);

                assertEquals(Set.of(face), faces(placed));
                assertTrue(placed.isSupported(this.world.block(POSITION)));

                this.world.setState(support, BlockStates.AIR);
                assertFalse(placed.isSupported(this.world.block(POSITION)));
            }
        }
    }

    @Test
    void zeroMaskRequiresAllSupportsAndLosesOnlyTheMissingFace() {
        BlockState zero = BlockTypes.GLOW_LICHEN.getDefaultState();
        this.world.setState(POSITION, zero);

        for (Direction face : Direction.values()) {
            this.world.setState(face.relative(POSITION), BlockStates.STONE);
        }

        Block block = this.world.block(POSITION);
        BlockPlacementContext context = new BlockPlacementContext(block, Direction.UP, Vector3f.ZERO, null);

        assertTrue(zero.isSupported(block));
        assertFalse(block.requireComponent(BlockComponents.CAN_BE_REPLACED).execute(block, zero, context));
        assertSame(zero, this.updateFace(Direction.DOWN));

        this.world.setState(FLOOR, BlockStates.AIR);
        BlockState remaining = this.updateFace(Direction.DOWN);

        assertFalse(zero.isSupported(block));
        assertEquals(62, remaining.ensureTrait(BlockTraits.MULTI_FACE_DIRECTION));
        assertTrue(remaining.isSupported(block));
    }

    @Test
    void mergesFacesAndRemovesOnlyTheUnsupportedFace() {
        this.world.setState(FLOOR, BlockStates.STONE);
        this.world.setState(Direction.NORTH.relative(POSITION), BlockStates.STONE);

        BlockState floor = this.placeAgainst(BlockTypes.GLOW_LICHEN, Direction.DOWN);
        this.world.setState(POSITION, floor);
        BlockState corner = this.placeAgainst(BlockTypes.GLOW_LICHEN, Direction.NORTH);

        assertEquals(Set.of(Direction.DOWN, Direction.NORTH), faces(corner));

        this.world.setState(POSITION, corner);
        this.world.setState(Direction.NORTH.relative(POSITION), BlockStates.AIR);
        assertSame(floor, this.updateFace(Direction.NORTH));

        this.world.setState(POSITION, floor);
        this.world.setState(FLOOR, BlockStates.AIR);
        assertSame(BlockStates.AIR, this.updateFace(Direction.DOWN));
    }

    @Test
    void rejectsUnsupportedPlacementAndDuplicateFaces() {
        Block block = this.world.block(POSITION);
        BlockState lichen = BlockTypes.GLOW_LICHEN.getDefaultState();
        PlacementStateHandler placement = BlockTestRegistry.get()
                .requireComponent(BlockTypes.GLOW_LICHEN, BlockComponents.RESOLVE_PLACEMENT_STATE);

        assertFalse(lichen.isSupported(block));
        assertNull(placement.execute(lichen, block, null, Direction.UP, Vector3f.ZERO));

        this.world.setState(FLOOR, BlockStates.STONE);
        this.world.setState(POSITION, this.placeAgainst(BlockTypes.GLOW_LICHEN, Direction.DOWN));
        assertNull(this.placeAgainst(BlockTypes.GLOW_LICHEN, Direction.DOWN));
    }

    @Test
    void preservesWaterAndLightWhenPlacedInASource() {
        this.world.setState(POSITION, BlockStates.WATER);
        this.world.setState(FLOOR, BlockStates.STONE);

        BlockState lichen = this.placeAgainst(BlockTypes.GLOW_LICHEN, Direction.DOWN);
        BlockLayers water = new BlockLayers(BlockStates.WATER, BlockStates.AIR);
        BlockLayers wet = BlockLayerRules.resolveReplacement(water, BlockLayer.PRIMARY, lichen);

        assertNotNull(wet);
        assertSame(BlockStates.WATER, wet.secondary());
        assertEquals(7, lichen.getLightEmission());
    }

    @Test
    void dropsOneLichenPerFaceOnlyWithShears() {
        this.world.setState(FLOOR, BlockStates.STONE);
        this.world.setState(Direction.EAST.relative(POSITION), BlockStates.STONE);
        this.world.setState(POSITION, this.placeAgainst(BlockTypes.GLOW_LICHEN, Direction.DOWN));
        this.world.setState(POSITION, this.placeAgainst(BlockTypes.GLOW_LICHEN, Direction.EAST));

        Block block = this.world.block(POSITION);
        Random random = new Random(1);
        assertTrue(block.requireComponent(BlockComponents.GET_LOOT)
                .execute(block, BlockLootContext.empty(random)).isEmpty());

        BlockLootContext shears = new BlockLootContext(ItemStack.from(ItemTypes.SHEARS), null, random);
        List<ItemStack> drops = block.requireComponent(BlockComponents.GET_LOOT).execute(block, shears);

        assertEquals(1, drops.size());
        assertSame(ItemTypes.GLOW_LICHEN, drops.getFirst().getType());
        assertEquals(2, drops.getFirst().getCount());
    }

    @Test
    void zeroMaskDropsSixLichensWithShears() {
        this.world.setState(POSITION, BlockTypes.GLOW_LICHEN.getDefaultState());
        Block block = this.world.block(POSITION);
        BlockLootContext shears = new BlockLootContext(ItemStack.from(ItemTypes.SHEARS), null, new Random(1));

        List<ItemStack> drops = block.requireComponent(BlockComponents.GET_LOOT).execute(block, shears);

        assertEquals(1, drops.size());
        assertSame(ItemTypes.GLOW_LICHEN, drops.getFirst().getType());
        assertEquals(6, drops.getFirst().getCount());
    }

    @Test
    void boneMealSpreadsToOneSupportedFaceAndRespectsCancellation() {
        this.world.setState(FLOOR, BlockStates.STONE);
        this.world.setState(POSITION, this.placeAgainst(BlockTypes.GLOW_LICHEN, Direction.DOWN));

        for (Direction direction : Direction.Plane.HORIZONTAL) {
            this.world.setState(direction.relative(FLOOR), BlockStates.STONE);
        }

        Block source = this.world.block(POSITION);
        FertilizationResult result = source.requireComponent(BlockComponents.FERTILIZE)
                .execute(source, null, new Random(1));

        assertTrue(result.succeeded());
        assertEquals(1, result.changes().size());

        BlockCapture growth = result.changes().getFirst();
        Vector3i target = growth.getBlock().getPosition();
        assertEquals(POSITION.getY(), target.getY());
        assertEquals(1, Math.abs(target.getX() - POSITION.getX()) + Math.abs(target.getZ() - POSITION.getZ()));
        assertEquals(Set.of(Direction.DOWN), faces(growth.getState()));
        assertEquals(POSITION, this.world.getEvents(BlockSpreadEvent.class).getFirst().getSource().getPosition());

        this.world.onEvent(BlockSpreadEvent.class, event -> event.cancellation().cancel());
        FertilizationResult cancelled = source.requireComponent(BlockComponents.FERTILIZE)
                .execute(source, null, new Random(1));

        assertTrue(cancelled.changes().isEmpty());
        assertSame(BlockStates.AIR, this.world.state(target));
    }

    @Test
    void boneMealCanWrapAroundTheSupport() {
        this.world.setState(FLOOR, BlockStates.STONE);
        this.world.setState(POSITION, this.placeAgainst(BlockTypes.GLOW_LICHEN, Direction.DOWN));
        Block source = this.world.block(POSITION);

        FertilizationResult result = source.requireComponent(BlockComponents.FERTILIZE)
                .execute(source, null, new Random(1));

        assertEquals(1, result.changes().size());
        BlockCapture growth = result.changes().getFirst();
        Direction attached = faces(growth.getState()).iterator().next();
        assertTrue(attached.getAxis().isHorizontal());
        assertEquals(FLOOR, attached.relative(growth.getBlock().getPosition()));
    }

    private BlockState placeAgainst(BlockType type, Direction support) {
        Block clicked = this.world.block(support.relative(POSITION));
        BlockPlacementContext context = new BlockPlacementContext(clicked, support.getOpposite(), Vector3f.ZERO, null);
        BlockState state = type.getDefaultState();
        BlockPlacementTarget target = BlockPlacementTargets.resolve(state, this.world.block(POSITION), context);
        assertNotNull(target);

        return BlockTestRegistry.get().requireComponent(type, BlockComponents.RESOLVE_PLACEMENT_STATE)
                .execute(state, target.block(), null, target.placementFace(), context.clickPosition());
    }

    private BlockState updateFace(Direction direction) {
        Block block = this.world.block(POSITION);
        return block.requireComponent(BlockComponents.UPDATE_SHAPE)
                .execute(block, direction, this.world.block(direction.relative(POSITION)));
    }

    private static Set<Direction> faces(BlockState state) {
        return state.getData(MultipleFacing.class).orElseThrow().getFaces();
    }
}
