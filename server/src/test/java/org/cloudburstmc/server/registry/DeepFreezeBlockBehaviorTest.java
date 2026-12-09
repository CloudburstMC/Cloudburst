package org.cloudburstmc.server.registry;

import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.item.ItemDataComponents;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.util.PushReaction;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.testutil.BlockTestRegistry;
import org.cloudburstmc.server.testutil.BlockTestWorld;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class DeepFreezeBlockBehaviorTest {

    private static final CloudBlockRegistry REGISTRY = BlockTestRegistry.get();
    private static final Vector3i POSITION = Vector3i.from(0, 64, 0);

    @Test
    void decorativePackedIceUsesNormalFrictionFromThePalette() {
        for (BlockState state : List.of(BlockTypes.CHISELED_PACKED_ICE.getDefaultState(),
                BlockTypes.PACKED_ICE_BRICKS.getDefaultState(), BlockTypes.PACKED_ICE_BRICK_SLAB.getDefaultState(),
                BlockTypes.PACKED_ICE_BRICK_STAIRS.getDefaultState(), BlockTypes.PACKED_ICE_BRICK_WALL.getDefaultState())) {
            assertEquals(0.6f, state.getFriction(), state.toString());
        }
    }

    @Test
    void brittleIceRetainsItsSlipperySurface() {
        assertEquals(0.98f, BlockTypes.BRITTLE_ICE.getDefaultState().getFriction());
    }

    @Test
    void chiseledPackedIceRequiresTheCorrectToolForDrops() {
        assertTrue(BlockTypes.CHISELED_PACKED_ICE.getDefaultState().requiresCorrectToolForDrops());
    }

    @Test
    void chiseledSoulshaleCanDropWithoutATool() {
        BlockState state = BlockTypes.CHISELED_SOULSHALE.getDefaultState();
        BlockTestWorld world = new BlockTestWorld(REGISTRY);
        world.setState(POSITION, state);

        assertFalse(state.requiresCorrectToolForDrops());
        List<ItemStack> drops = world.block(POSITION).requireComponent(BlockComponents.GET_LOOT)
                .execute(world.block(POSITION), BlockLootContext.empty(new Random(0)));
        assertEquals(List.of(ItemStack.from(state)), drops);
    }

    @Test
    void chiseledSoulshaleUsesTheCapturedStrength() {
        BlockState state = BlockTypes.CHISELED_SOULSHALE.getDefaultState();

        assertEquals(2f, state.getHardness());
        assertEquals(6f, state.getExplosionResistance());
    }

    @Test
    void iceCrystalsEmitFourLevelsOfLight() {
        assertEquals(4, BlockTypes.ICE_CRYSTAL.getDefaultState().getLightEmission());
    }

    @Test
    void fragileIceBlocksAreDestroyedByPistons() {
        for (BlockState state : List.of(BlockTypes.BRITTLE_ICE.getDefaultState(),
                BlockTypes.ICE_CRYSTAL.getDefaultState(), BlockTypes.ICICLE.getDefaultState())) {
            assertEquals(PushReaction.POPPED,
                    REGISTRY.requireComponent(state.getType(), BlockComponents.PISTON_PUSH_REACTION), state.toString());
        }
    }

    @Test
    void everyBuildingFamilyDropsTwoSingleSlabsFromItsDoubleForm() {
        BlockTestWorld world = new BlockTestWorld(REGISTRY);
        BlockLootContext context = BlockLootContext.empty(new Random(0));

        for (VanillaSlabAndStairFamily family : VanillaBlockFamilies.BUILDING_BLOCKS) {
            for (BlockState doubled : family.doubleSlab().getStates()) {
                world.setState(POSITION, doubled);
                List<ItemStack> drops = world.block(POSITION).requireComponent(BlockComponents.GET_LOOT)
                        .execute(world.block(POSITION), context);

                assertEquals(1, drops.size(), doubled.toString());
                ItemStack drop = drops.getFirst();
                assertEquals(2, drop.getCount(), doubled.toString());
                assertSame(family.slab().asItem().orElseThrow(), drop.getType(), doubled.toString());
                assertSame(family.slab().getDefaultState(), drop.get(ItemDataComponents.BLOCK_STATE), doubled.toString());
            }
        }
    }

    @Test
    void buildingVariantsInheritTheBaseNoteBlockInstrument() {
        for (VanillaSlabAndStairFamily family : VanillaBlockFamilies.BUILDING_BLOCKS) {
            NoteBlockInstrument instrument = REGISTRY.requireComponent(family.base(), BlockComponents.NOTE_BLOCK_INSTRUMENT);

            assertSame(instrument, REGISTRY.requireComponent(family.slab(), BlockComponents.NOTE_BLOCK_INSTRUMENT));
            assertSame(instrument, REGISTRY.requireComponent(family.doubleSlab(), BlockComponents.NOTE_BLOCK_INSTRUMENT));
            assertSame(instrument, REGISTRY.requireComponent(family.stairs(), BlockComponents.NOTE_BLOCK_INSTRUMENT));
        }
    }

    @Test
    void decorativeIceAndCalciteUseTheirRespectiveInstruments() {
        assertSame(NoteBlockInstrument.CHIME,
                REGISTRY.requireComponent(BlockTypes.CHISELED_PACKED_ICE, BlockComponents.NOTE_BLOCK_INSTRUMENT));
        assertSame(NoteBlockInstrument.CHIME,
                REGISTRY.requireComponent(BlockTypes.PACKED_ICE_BRICKS, BlockComponents.NOTE_BLOCK_INSTRUMENT));
        assertSame(NoteBlockInstrument.BASEDRUM,
                REGISTRY.requireComponent(BlockTypes.POLISHED_CALCITE_BRICKS, BlockComponents.NOTE_BLOCK_INSTRUMENT));
    }
}
