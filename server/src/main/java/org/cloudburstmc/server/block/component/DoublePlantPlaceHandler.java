package org.cloudburstmc.server.block.component;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.component.PlaceBlockHandler;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;

public final class DoublePlantPlaceHandler implements PlaceBlockHandler {

    @Override
    public boolean execute(BlockState state, Block block, @Nullable Player player, Direction face, Vector3f clickPosition) {
        Level level = block.getLevel();
        Vector3i position = block.getPosition();
        Vector3i upperPosition = position.add(0, 1, 0);
        if (!level.getBlockState(upperPosition).isReplaceable()) {
            return false;
        }

        BlockState previous = level.getBlockState(position);
        if (!level.setBlockState(position, VegetationBlockHandlers.lowerHalf(state), BlockUpdateFlags.CLIENTS | BlockUpdateFlags.KNOWN_SHAPE)) {
            return false;
        }

        if (!level.setBlockState(upperPosition, VegetationBlockHandlers.upperHalf(state))) {
            level.setBlockState(position, previous);
            return false;
        }

        return true;
    }
}
