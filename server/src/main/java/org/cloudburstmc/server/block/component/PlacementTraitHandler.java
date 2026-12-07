package org.cloudburstmc.server.block.component;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.PlacementTraits;
import org.cloudburstmc.api.block.component.PlacementStateHandler;
import org.cloudburstmc.api.block.trait.BlockTrait;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.api.util.data.SlabSlot;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;

import java.util.Map;

/**
 * Resolves the placement traits of custom blocks exactly as the client predicts them, so a placed block
 * does not change once the server's state arrives.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class PlacementTraitHandler implements PlacementStateHandler {

    public static final PlacementTraitHandler INSTANCE = new PlacementTraitHandler();

    private static final float NEARBY = 2;
    private static final float EYES_ABOVE = 2;

    @Override
    public BlockState execute(BlockState state, Block block, Player player, Direction face, Vector3f clickPosition) {
        Map<BlockTrait<?>, Comparable<?>> traits = state.getTraits();
        if (traits.containsKey(PlacementTraits.BLOCK_FACE)) {
            state = state.withTrait(PlacementTraits.BLOCK_FACE, face);
        }

        if (traits.containsKey(PlacementTraits.VERTICAL_HALF)) {
            boolean top = face == Direction.DOWN || face != Direction.UP && clickPosition.getY() > 0.5f;
            state = state.withTrait(PlacementTraits.VERTICAL_HALF, top ? SlabSlot.TOP : SlabSlot.BOTTOM);
        }

        if (player == null) {
            return state;
        }

        Direction towardPlayer = player.getHorizontalDirection().getOpposite();
        if (traits.containsKey(PlacementTraits.CARDINAL_DIRECTION)) {
            state = state.withTrait(PlacementTraits.CARDINAL_DIRECTION, towardPlayer.getCardinalDirection());
        }

        if (traits.containsKey(PlacementTraits.FACING_DIRECTION)) {
            state = state.withTrait(PlacementTraits.FACING_DIRECTION, facingDirection(block, player, towardPlayer));
        }

        return state;
    }

    private static Direction facingDirection(Block block, Player player, Direction horizontal) {
        Vector3i position = block.getPosition();
        Vector3f feet = player.getPosition();
        if (Math.abs(feet.getX() - position.getX()) >= NEARBY || Math.abs(feet.getZ() - position.getZ()) >= NEARBY) {
            return horizontal;
        }

        float eyes = feet.getY() + player.getEyeHeight();
        if (eyes - position.getY() > EYES_ABOVE) {
            return Direction.DOWN;
        }

        if (position.getY() > eyes) {
            return Direction.UP;
        }

        return horizontal;
    }
}
