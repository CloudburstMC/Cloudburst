package org.cloudburstmc.server.block.component;

import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockTraits;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.server.block.BlockStateCodec;
import org.cloudburstmc.server.testutil.BlockTestRegistry;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ChiseledBookshelfBlockHandlersTest {

    @Test
    void directionOneFacesWest() {
        BlockTestRegistry.get();
        BlockState state = BlockStateCodec.read(NbtMap.builder()
                .putString("name", "minecraft:chiseled_bookshelf")
                .putCompound("states", NbtMap.builder().putInt("books_stored", 0).putInt("direction", 1).build())
                .build());

        assertEquals(Direction.WEST, state.ensureTrait(BlockTraits.DIRECTION));
    }

    @Test
    void clicksOnTheFrontPickTheSlotsTheClientSaw() {
        assertEquals(1, slot(0.5820999f, 0.57011414f));
        assertEquals(2, slot(0.704731f, 0.7716217f));
        assertEquals(0, slot(0.7280083f, 0.17362976f));
        assertEquals(3, slot(0.37329102f, 0.24273682f));
        assertEquals(4, slot(0.30680847f, 0.58210754f));
        assertEquals(5, slot(0.31798935f, 0.8547516f));
        assertEquals(2, slot(0.80350494f, 0.82470703f));
        assertEquals(1, slot(0.81064224f, 0.5723419f));
    }

    @Test
    void clicksOffTheFrontPickNoSlot() {
        assertEquals(-1, ChiseledBookshelfBlockHandlers.hitSlot(Direction.UP, Vector3f.from(0.5f, 1f, 0.5f), Direction.WEST));
        assertEquals(-1, ChiseledBookshelfBlockHandlers.hitSlot(Direction.EAST, Vector3f.from(1f, 0.5f, 0.5f), Direction.WEST));
    }

    private static int slot(float y, float z) {
        return ChiseledBookshelfBlockHandlers.hitSlot(Direction.WEST, Vector3f.from(0f, y, z), Direction.WEST);
    }
}
