package org.cloudburstmc.server.block;

import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockTags;
import org.cloudburstmc.api.block.BlockType;
import org.cloudburstmc.api.block.BlockTypes;
import org.cloudburstmc.api.registry.BlockRegistry;
import org.cloudburstmc.server.testutil.BlockTestRegistry;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class BlockCatalogStateTest {

    @Test
    void everyExpandedStateHasItsOwnRuntimeDefinition() {
        BlockRegistry registry = BlockTestRegistry.get();
        Map<BlockType, Integer> expectedCounts = Map.of(
                BlockTypes.CHORUS_PLANT, 64,
                BlockTypes.FIRE, 512,
                BlockTypes.REDSTONE_WIRE, 1296,
                BlockTypes.ICE_CRYSTAL, 6,
                BlockTypes.ICICLE, 20);

        expectedCounts.forEach((type, count) -> {
            BlockType registeredType = registry.getBlock(type).getType();
            assertEquals(count.intValue(), registeredType.getStates().size(), type.getId().toString());
            for (BlockState state : registeredType.getStates()) {
                CloudBlockDefinition definition = BlockPalette.INSTANCE.network().getDefinition(state);
                assertSame(state, definition.getCloudState(), state.toString());
                assertSame(state, BlockStateCodec.read(definition.getState()), state.toString());
            }
        });
    }

    @Test
    void updatedVanillaStatesHaveCanonicalRuntimeDefinitions() {
        BlockRegistry registry = BlockTestRegistry.get();
        Map<BlockType, Integer> expectedCounts = Map.ofEntries(
                Map.entry(BlockTypes.BRITTLE_ICE, 4),
                Map.entry(BlockTypes.CALCITE_DOUBLE_SLAB, 2),
                Map.entry(BlockTypes.CALCITE_PILLAR, 3),
                Map.entry(BlockTypes.CALCITE_SLAB, 2),
                Map.entry(BlockTypes.CALCITE_STAIRS, 40),
                Map.entry(BlockTypes.CALCITE_WALL, 162),
                Map.entry(BlockTypes.CHISELED_PACKED_ICE, 1),
                Map.entry(BlockTypes.CHISELED_SOULSHALE, 1),
                Map.entry(BlockTypes.PACKED_ICE_BRICK_DOUBLE_SLAB, 2),
                Map.entry(BlockTypes.PACKED_ICE_BRICK_SLAB, 2),
                Map.entry(BlockTypes.PACKED_ICE_BRICK_STAIRS, 40),
                Map.entry(BlockTypes.PACKED_ICE_BRICK_WALL, 162),
                Map.entry(BlockTypes.PACKED_ICE_BRICKS, 1),
                Map.entry(BlockTypes.POLISHED_CALCITE, 1),
                Map.entry(BlockTypes.POLISHED_CALCITE_BRICK_DOUBLE_SLAB, 2),
                Map.entry(BlockTypes.POLISHED_CALCITE_BRICK_SLAB, 2),
                Map.entry(BlockTypes.POLISHED_CALCITE_BRICK_STAIRS, 40),
                Map.entry(BlockTypes.POLISHED_CALCITE_BRICK_WALL, 162),
                Map.entry(BlockTypes.POLISHED_CALCITE_BRICKS, 1),
                Map.entry(BlockTypes.POLISHED_CALCITE_DOUBLE_SLAB, 2),
                Map.entry(BlockTypes.POLISHED_CALCITE_SLAB, 2),
                Map.entry(BlockTypes.POLISHED_CALCITE_STAIRS, 40),
                Map.entry(BlockTypes.POLISHED_CALCITE_WALL, 162),
                Map.entry(BlockTypes.POWERED_REPEATER, 32),
                Map.entry(BlockTypes.SCAFFOLDING, 32),
                Map.entry(BlockTypes.SNOW_BRICK_DOUBLE_SLAB, 2),
                Map.entry(BlockTypes.SNOW_BRICK_SLAB, 2),
                Map.entry(BlockTypes.SNOW_BRICK_STAIRS, 40),
                Map.entry(BlockTypes.SNOW_BRICK_WALL, 162),
                Map.entry(BlockTypes.SNOW_BRICKS, 1),
                Map.entry(BlockTypes.UNPOWERED_REPEATER, 32));

        expectedCounts.forEach((type, count) -> {
            BlockType registeredType = registry.getBlock(type).getType();
            assertEquals(count.intValue(), registeredType.getStates().size(), type.getId().toString());
            for (BlockState state : registeredType.getStates()) {
                CloudBlockDefinition definition = BlockPalette.INSTANCE.network().getDefinition(state);
                assertSame(state, definition.getCloudState(), state.toString());
                assertSame(state, BlockStateCodec.read(BlockStateCodec.write(state)), state.toString());
            }
        });
    }

    @Test
    void pointedBlocksShareTheirBehaviorAndMiningTags() {
        BlockRegistry registry = BlockTestRegistry.get();
        for (BlockType type : Set.of(BlockTypes.POINTED_DRIPSTONE, BlockTypes.SULFUR_SPIKE, BlockTypes.ICICLE)) {
            BlockState state = registry.getBlock(type);
            assertTrue(state.is(BlockTags.SPELEOTHEMS), type.getId().toString());
            assertTrue(state.is(BlockTags.MINEABLE_WITH_PICKAXE), type.getId().toString());
        }
        assertTrue(registry.getBlock(BlockTypes.ICE_CRYSTAL).is(BlockTags.MINEABLE_WITH_PICKAXE));
    }

    @Test
    void magmaMeltsIciclesAboveItButOrdinaryStoneDoesNot() {
        BlockRegistry registry = BlockTestRegistry.get();

        assertTrue(registry.getBlock(BlockTypes.MAGMA).is(BlockTags.MELTS_ICICLE_ABOVE));
        assertFalse(registry.getBlock(BlockTypes.STONE).is(BlockTags.MELTS_ICICLE_ABOVE));
    }
}
