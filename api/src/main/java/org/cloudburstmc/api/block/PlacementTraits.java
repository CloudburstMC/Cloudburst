package org.cloudburstmc.api.block;

import com.google.common.collect.ImmutableSet;
import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.trait.EnumBlockTrait;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.api.util.data.CardinalDirection;
import org.cloudburstmc.api.util.data.SlabSlot;

/**
 * Traits of custom blocks that are set as the block is placed. Players see the placed state straight away,
 * and it does not change once the server confirms it.
 */
@UtilityClass
public class PlacementTraits {

    /**
     * Horizontally toward the placing player.
     */
    public static final EnumBlockTrait<CardinalDirection> CARDINAL_DIRECTION = EnumBlockTrait.of("cardinal_direction", CardinalDirection.class, ImmutableSet.of(CardinalDirection.SOUTH, CardinalDirection.WEST, CardinalDirection.NORTH, CardinalDirection.EAST), CardinalDirection.SOUTH);

    /**
     * Horizontally toward the placing player, unless they stand within two blocks of it horizontally. Then it is
     * down if their eyes are more than two blocks above it, and up if it is above their eyes.
     */
    public static final EnumBlockTrait<Direction> FACING_DIRECTION = EnumBlockTrait.of("facing_direction", Direction.class, Direction.DOWN, Direction.EAST, Direction.WEST, Direction.SOUTH, Direction.NORTH, Direction.UP);

    /**
     * The face that was clicked to place the block.
     */
    public static final EnumBlockTrait<Direction> BLOCK_FACE = EnumBlockTrait.of("block_face", Direction.class);

    /**
     * The top half when placed against the underside of a block or above the middle of its side, otherwise the
     * bottom half.
     */
    public static final EnumBlockTrait<SlabSlot> VERTICAL_HALF = EnumBlockTrait.of("vertical_half", SlabSlot.class);
}
