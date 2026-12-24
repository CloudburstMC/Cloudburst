package org.cloudburstmc.api.block;

import org.cloudburstmc.server.testutil.BlockTestRegistry;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CropGrowthTest {

    @BeforeAll
    static void initializeRegistry() {
        BlockTestRegistry.ensureInitialized();
    }

    @Test
    void readsAndAppliesStagesFromTheirAges() {
        CropGrowth growth = growth(List.of(0, 3, 4, 7), null, 1);
        BlockState crop = BlockTypes.BEETROOT.getDefaultState();

        assertEquals(0, growth.getStage(crop.withTrait(BlockTraits.GROWTH, 2)));
        assertEquals(1, growth.getStage(crop.withTrait(BlockTraits.GROWTH, 3)));
        assertEquals(2, growth.getStage(crop.withTrait(BlockTraits.GROWTH, 6)));
        assertTrue(growth.isMature(crop.withTrait(BlockTraits.GROWTH, 7)));
        assertSame(crop.withTrait(BlockTraits.GROWTH, 4), growth.withStage(crop, 2));
    }

    @Test
    void matureStateIsAnExtraStage() {
        BlockState flower = BlockTypes.TORCHFLOWER.getDefaultState();
        CropGrowth growth = growth(List.of(0, 1), flower, 1);
        BlockState crop = BlockTypes.TORCHFLOWER_CROP.getDefaultState();

        assertEquals(2, growth.getLastStage());
        assertFalse(growth.isMature(crop.withTrait(BlockTraits.GROWTH, 1)));
        assertSame(flower, growth.withStage(crop, 2));
    }

    @Test
    void rejectsInvalidValues() {
        assertThrows(IllegalArgumentException.class, () -> growth(List.of(), null, 1));
        assertThrows(IllegalArgumentException.class, () -> growth(List.of(0, 2, 2), null, 1));
        assertThrows(IllegalArgumentException.class, () -> growth(List.of(0, 1), null, 1.5f));
        assertThrows(IllegalArgumentException.class, () -> new CropGrowth.Fertilizer(1, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> new CropGrowth.Fertilizer(1, 3, 2));
    }

    private static CropGrowth growth(List<Integer> ages, BlockState matureState, float chance) {
        return new CropGrowth(BlockTraits.GROWTH, ages, matureState, chance, true, 9, null);
    }
}
