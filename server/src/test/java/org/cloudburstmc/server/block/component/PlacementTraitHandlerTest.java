package org.cloudburstmc.server.block.component;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.PlacementTraits;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.api.util.Identifier;
import org.cloudburstmc.api.util.data.CardinalDirection;
import org.cloudburstmc.api.util.data.SlabSlot;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.block.CloudBlockType;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PlacementTraitHandlerTest {

    private static final BlockState STATE = new CloudBlockType(Identifier.parse("example:placed"),
            PlacementTraits.CARDINAL_DIRECTION, PlacementTraits.FACING_DIRECTION, PlacementTraits.BLOCK_FACE,
            PlacementTraits.VERTICAL_HALF).getDefaultState();
    private static final Vector3i FLOOR = Vector3i.from(0, 80, 0);

    @Test
    void horizontalDirectionsFaceThePlayer() {
        BlockState placed = place(FLOOR, player(Vector3f.from(0.5f, 80, 3.5f)), Direction.EAST, Vector3f.from(1, 0.25f, 0.5f));

        assertEquals(CardinalDirection.SOUTH, placed.ensureTrait(PlacementTraits.CARDINAL_DIRECTION));
        assertEquals(Direction.SOUTH, placed.ensureTrait(PlacementTraits.FACING_DIRECTION));
        assertEquals(Direction.EAST, placed.ensureTrait(PlacementTraits.BLOCK_FACE));
        assertEquals(SlabSlot.BOTTOM, placed.ensureTrait(PlacementTraits.VERTICAL_HALF));
    }

    @Test
    void facingStaysHorizontalForANearbyBlockAtFootLevel() {
        assertEquals(Direction.SOUTH, facing(FLOOR, Vector3f.from(0.5f, 80, 1.5f)));
    }

    @Test
    void facingPointsDownFromMoreThanTwoBlocksAboveNearby() {
        assertEquals(Direction.DOWN, facing(FLOOR, Vector3f.from(0.5f, 81, 1.5f)));
    }

    @Test
    void facingPointsUpAtANearbyBlockAboveTheEyes() {
        assertEquals(Direction.UP, facing(Vector3i.from(0, 82, 0), Vector3f.from(0.5f, 80, 1.5f)));
    }

    @Test
    void facingStaysHorizontalBeyondTwoBlocks() {
        assertEquals(Direction.SOUTH, facing(Vector3i.from(0, 82, 0), Vector3f.from(0.5f, 80, 3.5f)));
        assertEquals(Direction.SOUTH, facing(FLOOR, Vector3f.from(0.5f, 83, 2)));
    }

    @Test
    void placesInTheTopHalfAgainstUndersidesAndUpperSides() {
        Player player = player(Vector3f.from(0.5f, 80, 3.5f));

        assertEquals(SlabSlot.TOP,
                place(FLOOR, player, Direction.DOWN, Vector3f.from(0.5f, 0, 0.5f)).ensureTrait(PlacementTraits.VERTICAL_HALF));
        assertEquals(SlabSlot.TOP,
                place(FLOOR, player, Direction.WEST, Vector3f.from(0, 0.75f, 0.5f)).ensureTrait(PlacementTraits.VERTICAL_HALF));
        assertEquals(SlabSlot.BOTTOM,
                place(FLOOR, player, Direction.UP, Vector3f.from(0.5f, 1, 0.5f)).ensureTrait(PlacementTraits.VERTICAL_HALF));
    }

    private static Direction facing(Vector3i position, Vector3f feet) {
        return place(position, player(feet), Direction.UP, Vector3f.ZERO).ensureTrait(PlacementTraits.FACING_DIRECTION);
    }

    private static BlockState place(Vector3i position, Player player, Direction face, Vector3f click) {
        Block block = InterfaceProxy.create(Block.class, Map.of("getPosition", position));
        return PlacementTraitHandler.INSTANCE.execute(STATE, block, player, face, click);
    }

    private static Player player(Vector3f feet) {
        return InterfaceProxy.create(Player.class, Map.of(
                "getHorizontalDirection", Direction.NORTH,
                "getPosition", feet,
                "getEyeHeight", 1.62f));
    }
}
