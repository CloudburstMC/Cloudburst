package org.cloudburstmc.server.block.component;

import lombok.NoArgsConstructor;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.component.PlaceBlockHandler;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3f;

@NoArgsConstructor
public class DefaultBlockPlaceHandler implements PlaceBlockHandler {

    @Override
    public boolean execute(BlockState blockState, Block block, @Nullable Player player, Direction face, Vector3f clickPosition) {
        return block.getLevel().setBlockState(block.getPosition(), blockState, BlockUpdateFlags.DEFAULT | BlockUpdateFlags.IMMEDIATE);
    }
}
