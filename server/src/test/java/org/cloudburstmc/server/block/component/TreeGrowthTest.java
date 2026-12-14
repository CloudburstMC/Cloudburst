package org.cloudburstmc.server.block.component;

import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.event.block.BlockFertilizeEvent;
import org.cloudburstmc.api.event.level.StructureGrowEvent;
import org.cloudburstmc.api.level.TreeType;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.block.BlockGrowth;
import org.cloudburstmc.server.item.component.BoneMealItemHandlers;
import org.cloudburstmc.server.testutil.BlockTestRegistry;
import org.cloudburstmc.server.testutil.BlockTestWorld;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class TreeGrowthTest {

    private static final Vector3i ORIGIN = Vector3i.from(0, 64, 0);

    @ParameterizedTest
    @MethodSource("treeForms")
    void plansAllConfiguredFormsWithoutWritingToTheLevel(BlockType sapling, boolean square, Set<TreeType> forms) {
        BlockTestWorld world = world(sapling, square);
        Set<TreeType> observed = new HashSet<>();
        Block source = world.block(ORIGIN);
        Random seeds = new Random(0);
        for (int seed = 0; seed < 256 && !observed.containsAll(forms); seed++) {
            Random random = new Random(seeds.nextLong());
            TreeGrowthResult result = source.requireComponent(BlockComponents.TREE_GROWER).grow(source, random);
            if (result == null) {
                continue;
            }

            observed.add(result.type());
            assertTrue(forms.contains(result.type()), result.type().name());
            assertTrue(result.changes().stream().anyMatch(change -> change.getState().is(BlockTags.LOG)));
            assertTrue(result.changes().stream().anyMatch(change -> change.getState().is(BlockTags.LEAVES)));
            if (sapling == BlockTypes.MANGROVE_PROPAGULE) {
                assertTrue(result.changes().stream().anyMatch(change -> change.getState().getType() == BlockTypes.MANGROVE_ROOTS));
            }

            assertSame(sapling, world.state(ORIGIN).getType());
            for (BlockCapture change : result.changes()) {
                assertSame(change.getBlock().getState(), world.state(change.getBlock().getPosition()));
            }
        }

        assertEquals(forms, observed);
    }

    @Test
    void aRequiredSquareCanBeGrownFromEachOfItsFourCorners() {
        for (Vector3i corner : List.of(ORIGIN, ORIGIN.add(1, 0, 0), ORIGIN.add(0, 0, 1), ORIGIN.add(1, 0, 1))) {
            BlockTestWorld world = world(BlockTypes.DARK_OAK_SAPLING, true);
            TreeGrowthResult result = plan(world, corner);

            assertEquals(TreeType.DARK_OAK, result.type());
            assertTrue(BlockGrowth.growTree(world.block(corner), result));
            for (Vector3i position : List.of(ORIGIN, ORIGIN.add(1, 0, 0), ORIGIN.add(0, 0, 1), ORIGIN.add(1, 0, 1))) {
                assertSame(BlockTypes.DARK_OAK_LOG, world.state(position).getType());
            }
        }
    }

    @Test
    void loneLargeTreeSaplingsRejectBoneMealWithoutConsumingIt() {
        for (BlockType type : List.of(BlockTypes.DARK_OAK_SAPLING, BlockTypes.PALE_OAK_SAPLING)) {
            BlockTestWorld world = world(type, false);
            Block source = world.block(ORIGIN);

            assertFalse(source.requireComponent(BlockComponents.TREE_GROWER).canGrow(source));
            assertFalse(SaplingBlockHandlers.FERTILIZE.execute(source, null, new Random(0)).succeeded());
            assertSame(type, world.state(ORIGIN).getType());
        }
    }

    @ParameterizedTest
    @MethodSource("growthInputs")
    void obstructionAndUnloadedSpacePreserveAllSaplings(BlockType sapling, boolean square) {
        for (boolean unloaded : List.of(false, true)) {
            BlockTestWorld world = world(sapling, square);
            Vector3i obstruction = ORIGIN.add(0, 1, 0);
            if (unloaded) {
                world.unload(obstruction);
            } else {
                world.setState(obstruction, BlockStates.STONE);
            }

            Block source = world.block(ORIGIN);
            for (int seed = 0; seed < 32; seed++) {
                assertNull(source.requireComponent(BlockComponents.TREE_GROWER).grow(source, new Random(seed)));
            }

            List<Vector3i> positions = square
                    ? List.of(ORIGIN, ORIGIN.add(1, 0, 0), ORIGIN.add(0, 0, 1), ORIGIN.add(1, 0, 1))
                    : List.of(ORIGIN);
            for (Vector3i position : positions) {
                assertSame(sapling, world.state(position).getType());
            }
            assertTrue(world.getEvents(StructureGrowEvent.class).isEmpty());
        }
    }

    @Test
    void maturationDoesNotFireAStructureEvent() {
        BlockTestWorld world = world(BlockTypes.OAK_SAPLING, false);
        world.setState(ORIGIN, BlockStates.OAK_SAPLING.withTrait(BlockTraits.HAS_AGE, false));

        SaplingBlockHandlers.advance(world.block(ORIGIN), new Random(0));

        assertTrue(world.state(ORIGIN).ensureTrait(BlockTraits.HAS_AGE));
        assertTrue(world.getEvents(StructureGrowEvent.class).isEmpty());
        assertTrue(world.getEvents(BlockFertilizeEvent.class).isEmpty());
    }

    @ParameterizedTest
    @MethodSource("naturallyGrowingPlants")
    void naturalGrowthHandlersHonorStructureCancellation(BlockType plant) {
        BlockTestWorld world = world(plant, false);
        world.setBlockLight(9);
        world.onEvent(StructureGrowEvent.class, event -> event.cancellation().cancel());

        for (int seed = 0; seed < 256 && world.getEvents(StructureGrowEvent.class).isEmpty(); seed++) {
            world.block(ORIGIN).requireComponent(BlockComponents.ON_RANDOM_TICK)
                    .execute(world.block(ORIGIN), new Random(seed));
        }

        assertEquals(1, world.getEvents(StructureGrowEvent.class).size());
        assertTrue(world.getEvents(BlockFertilizeEvent.class).isEmpty());
        assertSame(plant, world.state(ORIGIN).getType());
    }

    @Test
    void boneMealMaturationFiresOnlyFertilization() {
        BlockTestWorld world = world(BlockTypes.OAK_SAPLING, false);
        world.setState(ORIGIN, BlockStates.OAK_SAPLING.withTrait(BlockTraits.HAS_AGE, false));
        Block block = world.block(ORIGIN);
        FertilizationResult result = SaplingBlockHandlers.FERTILIZE.execute(block, null, successfulBoneMeal());

        assertTrue(BoneMealItemHandlers.applyFertilization(block, null, result));
        assertTrue(world.state(ORIGIN).ensureTrait(BlockTraits.HAS_AGE));
        assertTrue(world.getEvents(StructureGrowEvent.class).isEmpty());
        assertEquals(1, world.getEvents(BlockFertilizeEvent.class).size());
    }

    @Test
    void naturalMaturationRequiresEnoughLight() {
        BlockTestWorld world = world(BlockTypes.OAK_SAPLING, false);
        world.setState(ORIGIN, BlockStates.OAK_SAPLING.withTrait(BlockTraits.HAS_AGE, false));
        world.setBlockLight(8);
        for (int seed = 0; seed < 64; seed++) {
            SaplingBlockHandlers.ON_RANDOM_TICK.execute(world.block(ORIGIN), new Random(seed));
        }
        assertFalse(world.state(ORIGIN).ensureTrait(BlockTraits.HAS_AGE));

        world.setBlockLight(9);
        for (int seed = 0; seed < 64 && !world.state(ORIGIN).ensureTrait(BlockTraits.HAS_AGE); seed++) {
            SaplingBlockHandlers.ON_RANDOM_TICK.execute(world.block(ORIGIN), new Random(seed));
        }
        assertTrue(world.state(ORIGIN).ensureTrait(BlockTraits.HAS_AGE));
    }

    @Test
    void cancellationLeavesTheWholeSquareUntouched() {
        BlockTestWorld world = world(BlockTypes.DARK_OAK_SAPLING, true);
        world.onEvent(StructureGrowEvent.class, event -> event.cancellation().cancel());

        assertFalse(BlockGrowth.growTree(world.block(ORIGIN), plan(world, ORIGIN)));
        assertEquals(1, world.getEvents(StructureGrowEvent.class).size());
        assertTrue(world.getEvents(BlockFertilizeEvent.class).isEmpty());
        for (Vector3i position : List.of(ORIGIN, ORIGIN.add(1, 0, 0), ORIGIN.add(0, 0, 1), ORIGIN.add(1, 0, 1))) {
            assertSame(BlockTypes.DARK_OAK_SAPLING, world.state(position).getType());
        }
    }

    @Test
    void azaleasSurviveOnClayAndReplaceItWithRootedDirtWhenTheyGrow() {
        BlockTestWorld world = world(BlockTypes.AZALEA, false);
        world.setState(ORIGIN.sub(0, 1, 0), BlockStates.CLAY);
        Block source = world.block(ORIGIN);

        assertTrue(source.requireComponent(BlockComponents.CAN_SURVIVE).execute(source));
        assertTrue(BlockGrowth.growTree(source, plan(world, ORIGIN)));
        assertSame(BlockTypes.DIRT_WITH_ROOTS.getDefaultState(), world.state(ORIGIN.sub(0, 1, 0)));
    }

    @Test
    void azaleaBoneMealRejectsWaterAboveAndInsufficientBuildHeight() {
        BlockTestWorld world = world(BlockTypes.AZALEA, false);
        world.setLiquid(ORIGIN.add(0, 1, 0), BlockStates.WATER.getLiquidState());
        Block source = world.block(ORIGIN);

        assertFalse(source.requireComponent(BlockComponents.TREE_GROWER).canGrow(source));
        assertFalse(SaplingBlockHandlers.FERTILIZE.execute(source, null, successfulBoneMeal()).succeeded());

        Vector3i high = Vector3i.from(0, 314, 0);
        world.setState(high, BlockTypes.AZALEA.getDefaultState());
        Block highSapling = world.block(high);
        assertFalse(highSapling.requireComponent(BlockComponents.TREE_GROWER).canGrow(highSapling));
    }

    @Test
    void soilConversionPreservesProtectedGround() {
        for (BlockState soil : List.of(BlockStates.DIRT, BlockTypes.COARSE_DIRT.getDefaultState(), BlockStates.PODZOL,
                BlockStates.MUD, BlockTypes.MOSS_BLOCK.getDefaultState())) {
            BlockTestWorld world = world(BlockTypes.OAK_SAPLING, false);
            Vector3i below = ORIGIN.sub(0, 1, 0);
            world.setState(below, soil);

            assertTrue(BlockGrowth.growTree(world.block(ORIGIN), plan(world, ORIGIN)));
            assertSame(soil, world.state(below));
        }

        BlockTestWorld world = world(BlockTypes.OAK_SAPLING, false);
        world.setState(ORIGIN.sub(0, 1, 0), BlockStates.GRASS_BLOCK);
        assertTrue(BlockGrowth.growTree(world.block(ORIGIN), plan(world, ORIGIN)));
        assertSame(BlockStates.DIRT, world.state(ORIGIN.sub(0, 1, 0)));
    }

    @Test
    void existingWoodAllowsClearanceWithoutBeingOverwritten() {
        BlockTestWorld world = world(BlockTypes.BIRCH_SAPLING, false);
        Vector3i existing = ORIGIN.add(0, 2, 0);
        BlockState wood = BlockTypes.STRIPPED_OAK_WOOD.getDefaultState();
        world.setState(existing, wood);

        assertTrue(BlockGrowth.growTree(world.block(ORIGIN), plan(world, ORIGIN)));
        assertSame(wood, world.state(existing));
    }

    @Test
    void rootPlacementConvertsMudWithoutExcavatingDeeperSoil() {
        BlockTestWorld world = world(BlockTypes.MANGROVE_PROPAGULE, false);
        for (int x = -24; x <= 24; x++) {
            for (int z = -24; z <= 24; z++) {
                world.setState(Vector3i.from(x, 63, z), BlockStates.MUD);
                world.setState(Vector3i.from(x, 62, z), BlockStates.DIRT);
            }
        }

        TreeGrowthResult plan = plan(world, ORIGIN);
        assertTrue(plan.changes().stream().anyMatch(change -> change.getState().getType() == BlockTypes.MUDDY_MANGROVE_ROOTS));
        assertTrue(plan.changes().stream().noneMatch(change -> change.getBlock().getPosition().getY() <= 62));
    }

    @Test
    void growthPreservesWaterAroundWaterloggableRoots() {
        BlockTestWorld world = world(BlockTypes.MANGROVE_PROPAGULE, false);
        world.setLiquid(ORIGIN, BlockStates.WATER.getLiquidState());
        TreeGrowthResult tree = plan(world, ORIGIN);
        FertilizationResult result = new FertilizationResult(tree.changes(), List.of(), true, tree.type());

        assertTrue(BoneMealItemHandlers.applyFertilization(world.block(ORIGIN), null, result));
        assertNotSame(BlockTypes.MANGROVE_PROPAGULE, world.state(ORIGIN).getType());
        assertTrue(world.block(ORIGIN).getLiquid().getType().isSameFamily(LiquidTypes.WATER));
    }

    @ParameterizedTest
    @MethodSource("growthInputs")
    void unsuccessfulGrowthChanceAcceptsBoneMealWithoutEvents(BlockType sapling, boolean square) {
        BlockTestWorld world = world(sapling, square);
        Block source = world.block(ORIGIN);
        Random random = new Random(0) {
            @Override
            public float nextFloat() {
                return 0.9f;
            }
        };
        FertilizationResult result = source.requireComponent(BlockComponents.FERTILIZE).execute(source, null, random);

        assertTrue(result.succeeded());
        assertTrue(result.changes().isEmpty());
        assertTrue(BoneMealItemHandlers.applyFertilization(source, null, result));
        assertSame(sapling, world.state(ORIGIN).getType());
        assertTrue(world.getEvents(BlockFertilizeEvent.class).isEmpty());
        assertTrue(world.getEvents(StructureGrowEvent.class).isEmpty());
    }

    private static TreeGrowthResult plan(BlockTestWorld world, Vector3i position) {
        Block block = world.block(position);
        for (int seed = 0; seed < 64; seed++) {
            TreeGrowthResult result = block.requireComponent(BlockComponents.TREE_GROWER).grow(block, new Random(seed));
            if (result != null) {
                return result;
            }
        }

        throw new AssertionError("No tree could grow from " + block.getState());
    }

    private static Random successfulBoneMeal() {
        return new Random(0) {
            @Override
            public float nextFloat() {
                return 0;
            }
        };
    }

    private static Stream<Arguments> growthInputs() {
        return treeForms().map(arguments -> Arguments.of(arguments.get()[0], arguments.get()[1]));
    }

    private static Stream<BlockType> naturallyGrowingPlants() {
        return Stream.of(BlockTypes.OAK_SAPLING, BlockTypes.MANGROVE_PROPAGULE);
    }

    private static Stream<Arguments> treeForms() {
        return Stream.of(
                Arguments.of(BlockTypes.ACACIA_SAPLING, false, Set.of(TreeType.ACACIA)),
                Arguments.of(BlockTypes.AZALEA, false, Set.of(TreeType.AZALEA)),
                Arguments.of(BlockTypes.BIRCH_SAPLING, false, Set.of(TreeType.BIRCH)),
                Arguments.of(BlockTypes.CHERRY_SAPLING, false, Set.of(TreeType.CHERRY)),
                Arguments.of(BlockTypes.DARK_OAK_SAPLING, true, Set.of(TreeType.DARK_OAK)),
                Arguments.of(BlockTypes.FLOWERING_AZALEA, false, Set.of(TreeType.AZALEA)),
                Arguments.of(BlockTypes.JUNGLE_SAPLING, false, Set.of(TreeType.SMALL_JUNGLE)),
                Arguments.of(BlockTypes.JUNGLE_SAPLING, true, Set.of(TreeType.JUNGLE)),
                Arguments.of(BlockTypes.MANGROVE_PROPAGULE, false, Set.of(TreeType.MANGROVE, TreeType.TALL_MANGROVE)),
                Arguments.of(BlockTypes.OAK_SAPLING, false, Set.of(TreeType.TREE, TreeType.BIG_TREE)),
                Arguments.of(BlockTypes.PALE_OAK_SAPLING, true, Set.of(TreeType.PALE_OAK)),
                Arguments.of(BlockTypes.POPLAR_SAPLING, false, Set.of(TreeType.RED_POPLAR, TreeType.ORANGE_POPLAR, TreeType.YELLOW_POPLAR)),
                Arguments.of(BlockTypes.SPRUCE_SAPLING, false, Set.of(TreeType.REDWOOD)),
                Arguments.of(BlockTypes.SPRUCE_SAPLING, true, Set.of(TreeType.MEGA_PINE, TreeType.MEGA_REDWOOD))
        );
    }

    private static BlockTestWorld world(BlockType sapling, boolean square) {
        BlockTestWorld world = new BlockTestWorld(BlockTestRegistry.get());
        for (int x = -24; x <= 24; x++) {
            for (int z = -24; z <= 24; z++) {
                world.setState(Vector3i.from(x, 63, z), BlockStates.DIRT);
            }
        }

        BlockState state = sapling.getDefaultState();
        if (sapling.getTraits().contains(BlockTraits.HAS_AGE)) {
            state = state.withTrait(BlockTraits.HAS_AGE, true);
        }
        if (sapling == BlockTypes.MANGROVE_PROPAGULE) {
            state = state.withTrait(BlockTraits.PROPAGULE_STAGE, 4);
        }
        world.setState(ORIGIN, state);
        if (square) {
            world.setState(ORIGIN.add(1, 0, 0), state);
            world.setState(ORIGIN.add(0, 0, 1), state);
            world.setState(ORIGIN.add(1, 0, 1), state);
        }
        return world;
    }
}
