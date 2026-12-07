package org.cloudburstmc.server.block.component;

import lombok.NoArgsConstructor;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.server.blockentity.ShulkerBoxBlockEntity;
import org.cloudburstmc.server.level.CloudLevel;

@NoArgsConstructor
public class ShulkerBoxPlaceHandler extends DefaultBlockPlaceHandler {

    @Override
    public boolean execute(BlockState blockState, Block block, @Nullable Player player, Direction face, Vector3f clickPosition) {
        if (!super.execute(blockState, block, player, face, clickPosition)) {
            return false;
        }

        CloudLevel level = (CloudLevel) block.getLevel();
        if (level.getBlockEntity(block.getPosition()) instanceof ShulkerBoxBlockEntity blockEntity) {
            blockEntity.setFacing(face);
            level.queueBlockEntitySync(blockEntity);
        }
        return true;
    }
}
