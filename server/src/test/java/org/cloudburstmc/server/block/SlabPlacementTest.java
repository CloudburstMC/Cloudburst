package org.cloudburstmc.server.block;

import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.block.data.Slab;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.api.util.data.SlabSlot;
import org.cloudburstmc.api.util.data.SlabType;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.testutil.BlockTestRegistry;
import org.cloudburstmc.server.testutil.BlockTestWorld;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SlabPlacementTest {

    private static final Vector3i POSITION = Vector3i.from(0, 64, 0);

    @Test
    void theFinalSlabHalfIsResolvedWithoutChangingTheLevel() {
        for (BlockType type : List.of(BlockTypes.STONE_SLAB, BlockTypes.OAK_SLAB, BlockTypes.GRANITE_SLAB,
                BlockTypes.RED_WOOL_SLAB, BlockTypes.RED_CONCRETE_SLAB)) {
            BlockTestWorld world = new BlockTestWorld(BlockTestRegistry.get());
            Block block = world.block(POSITION);
            BlockState state = type.getDefaultState();

            for (Direction face : Direction.values()) {
                BlockState placed = BlockTestRegistry.get()
                        .requireComponent(type, BlockComponents.RESOLVE_PLACEMENT_STATE)
                        .execute(state, block, null, face, Vector3f.from(0.5f, 0.75f, 0.5f));
                assertNotNull(placed);
                assertSame(face == Direction.UP ? SlabSlot.BOTTOM : SlabSlot.TOP,
                        placed.ensureTrait(BlockTraits.SLAB_SLOT));
                assertSame(BlockStates.AIR, world.state(POSITION));
            }
        }
    }

    @Test
    void clickingTheMissingHalfResolvesTheDoubleSlabBeforePlacement() {
        for (SlabSlot half : SlabSlot.values()) {
            BlockTestWorld world = new BlockTestWorld(BlockTestRegistry.get());
            BlockState single = BlockStates.OAK_SLAB.withTrait(BlockTraits.SLAB_SLOT, half);
            world.setState(POSITION, single);
            Block clicked = world.block(POSITION);
            Direction face = half == SlabSlot.BOTTOM ? Direction.UP : Direction.DOWN;
            BlockPlacementContext context = new BlockPlacementContext(clicked, face, Vector3f.ZERO, null);
            BlockPlacementTarget target = BlockPlacementTargets.resolve(BlockStates.OAK_SLAB,
                    world.block(face.relative(POSITION)), context);

            assertNotNull(target);
            assertEquals(POSITION, target.block().getPosition());
            BlockState placed = clicked.requireComponent(BlockComponents.RESOLVE_PLACEMENT_STATE)
                    .execute(BlockStates.OAK_SLAB, target.block(), null, target.placementFace(), context.clickPosition());
            assertNotNull(placed);
            assertSame(SlabType.DOUBLE, placed.getData(Slab.class).orElseThrow().getType());
            assertSame(single, world.state(POSITION));
        }
    }

    @Test
    void stackedBottomSlabsFillTheLowerGapBeforeTheClickedGap() {
        for (BlockType type : List.of(BlockTypes.STONE_SLAB, BlockTypes.OAK_SLAB, BlockTypes.GRANITE_SLAB,
                BlockTypes.RED_WOOL_SLAB, BlockTypes.RED_CONCRETE_SLAB)) {
            BlockTestWorld world = new BlockTestWorld(BlockTestRegistry.get());
            Vector3i below = POSITION.sub(0, 1, 0);
            BlockState single = type.getDefaultState().withTrait(BlockTraits.SLAB_SLOT, SlabSlot.BOTTOM);
            world.setState(POSITION, single);
            world.setState(below, single);
            BlockPlacementContext context = new BlockPlacementContext(world.block(POSITION), Direction.UP,
                    Vector3f.from(0.5f, 0.5f, 0.5f), null);
            Block adjacent = world.block(POSITION.add(0, 1, 0));

            BlockPlacementTarget first = BlockPlacementTargets.resolve(single, adjacent, context);

            assertNotNull(first);
            assertEquals(below, first.block().getPosition());
            assertSame(single, world.state(POSITION));
            assertSame(single, world.state(below));

            BlockState merged = BlockTestRegistry.get().requireComponent(type, BlockComponents.RESOLVE_PLACEMENT_STATE)
                    .execute(single, first.block(), null, first.placementFace(), context.clickPosition());
            assertNotNull(merged);
            assertSame(SlabType.DOUBLE, merged.getData(Slab.class).orElseThrow().getType());
            world.setState(below, merged);

            BlockPlacementTarget second = BlockPlacementTargets.resolve(single, adjacent, context);

            assertNotNull(second);
            assertEquals(POSITION, second.block().getPosition());
            assertSame(single, world.state(POSITION));
            assertSame(merged, world.state(below));
        }
    }

    @Test
    void aLowerBlockOnlyTakesPriorityWhenItIsAMatchingBottomSlab() {
        for (BlockState below : List.of(BlockStates.AIR, BlockStates.STONE,
                BlockTypes.GRANITE_SLAB.getDefaultState(), BlockTypes.OAK_DOUBLE_SLAB.getDefaultState(),
                BlockStates.OAK_SLAB.withTrait(BlockTraits.SLAB_SLOT, SlabSlot.TOP))) {
            BlockTestWorld world = new BlockTestWorld(BlockTestRegistry.get());
            world.setState(POSITION, BlockStates.OAK_SLAB);
            world.setState(POSITION.sub(0, 1, 0), below);
            BlockPlacementContext context = new BlockPlacementContext(world.block(POSITION), Direction.UP,
                    Vector3f.from(0.5f, 0.5f, 0.5f), null);

            BlockPlacementTarget target = BlockPlacementTargets.resolve(BlockStates.OAK_SLAB,
                    world.block(POSITION.add(0, 1, 0)), context);

            assertNotNull(target);
            assertEquals(POSITION, target.block().getPosition());
        }
    }

    @Test
    void targetSelectionDoesNotLoadTheLowerBlock() {
        BlockTestWorld world = new BlockTestWorld(BlockTestRegistry.get());
        Vector3i below = POSITION.sub(0, 1, 0);
        world.setState(POSITION, BlockStates.OAK_SLAB);
        world.setState(below, BlockStates.OAK_SLAB);
        world.unload(below);
        BlockPlacementContext context = new BlockPlacementContext(world.block(POSITION), Direction.UP,
                Vector3f.from(0.5f, 0.5f, 0.5f), null);

        BlockPlacementTarget target = BlockPlacementTargets.resolve(BlockStates.OAK_SLAB,
                world.block(POSITION.add(0, 1, 0)), context);

        assertNotNull(target);
        assertEquals(POSITION, target.block().getPosition());
    }

    @Test
    void clickingTheFilledFacePlacesInTheAdjacentSpaceInsteadOfFillingTheClickedSlab() {
        BlockTestWorld world = new BlockTestWorld(BlockTestRegistry.get());
        BlockState top = BlockStates.OAK_SLAB.withTrait(BlockTraits.SLAB_SLOT, SlabSlot.TOP);
        world.setState(POSITION, top);
        Block clicked = world.block(POSITION);
        Vector3i above = POSITION.add(0, 1, 0);
        BlockPlacementContext context = new BlockPlacementContext(clicked, Direction.UP, Vector3f.from(0.5f, 1, 0.5f), null);
        BlockPlacementTarget target = BlockPlacementTargets.resolve(BlockStates.OAK_SLAB, world.block(above), context);

        assertNotNull(target);
        assertEquals(above, target.block().getPosition());
        BlockState placed = BlockTestRegistry.get().requireComponent(BlockTypes.OAK_SLAB, BlockComponents.RESOLVE_PLACEMENT_STATE)
                .execute(BlockStates.OAK_SLAB, target.block(), null, target.placementFace(), context.clickPosition());
        assertNotNull(placed);
        assertSame(SlabSlot.BOTTOM, placed.ensureTrait(BlockTraits.SLAB_SLOT));
        assertSame(top, world.state(POSITION));
    }

    @Test
    void anAdjacentMatchingSlabCanMergeEvenWhenTheClickedSlabCannot() {
        BlockTestWorld world = new BlockTestWorld(BlockTestRegistry.get());
        BlockState top = BlockStates.OAK_SLAB.withTrait(BlockTraits.SLAB_SLOT, SlabSlot.TOP);
        Vector3i above = POSITION.add(0, 1, 0);
        world.setState(POSITION, top);
        world.setState(above, top);
        Block clicked = world.block(POSITION);
        BlockPlacementContext context = new BlockPlacementContext(clicked, Direction.UP, Vector3f.from(0.5f, 1, 0.5f), null);
        BlockPlacementTarget target = BlockPlacementTargets.resolve(BlockStates.OAK_SLAB, world.block(above), context);

        assertNotNull(target);
        assertEquals(above, target.block().getPosition());
        BlockState placed = target.block().requireComponent(BlockComponents.RESOLVE_PLACEMENT_STATE)
                .execute(BlockStates.OAK_SLAB, target.block(), null, target.placementFace(), context.clickPosition());
        assertNotNull(placed);
        assertSame(SlabType.DOUBLE, placed.getData(Slab.class).orElseThrow().getType());
        assertSame(top, world.state(POSITION));
        assertSame(top, world.state(above));
    }

    @Test
    void sideClicksOnlyFillTheMissingHalf() {
        for (SlabSlot half : SlabSlot.values()) {
            for (float height : List.of(0.25f, 0.5f, 0.75f)) {
                BlockTestWorld world = new BlockTestWorld(BlockTestRegistry.get());
                world.setState(POSITION, BlockStates.OAK_SLAB.withTrait(BlockTraits.SLAB_SLOT, half));
                Block clicked = world.block(POSITION);
                Vector3i adjacent = Direction.NORTH.relative(POSITION);
                BlockPlacementContext context = new BlockPlacementContext(clicked, Direction.NORTH,
                        Vector3f.from(0.5f, height, 0), null);
                BlockPlacementTarget target = BlockPlacementTargets.resolve(BlockStates.OAK_SLAB, world.block(adjacent), context);

                assertNotNull(target);
                boolean fillsMissingHalf = half == SlabSlot.BOTTOM ? height > 0.5f : height <= 0.5f;
                assertEquals(fillsMissingHalf ? POSITION : adjacent, target.block().getPosition());
            }
        }
    }

    @Test
    void differentSlabMaterialsCannotMergeOrReplaceEachOther() {
        BlockTestWorld world = new BlockTestWorld(BlockTestRegistry.get());
        Vector3i above = POSITION.add(0, 1, 0);
        world.setState(POSITION, BlockStates.OAK_SLAB);
        world.setState(above, BlockStates.OAK_SLAB.withTrait(BlockTraits.SLAB_SLOT, SlabSlot.TOP));
        Block clicked = world.block(POSITION);
        BlockPlacementContext context = new BlockPlacementContext(clicked, Direction.UP,
                Vector3f.from(0.5f, 0.5f, 0.5f), null);

        assertNull(BlockPlacementTargets.resolve(BlockTypes.GRANITE_SLAB.getDefaultState(), world.block(above), context));
    }
}
