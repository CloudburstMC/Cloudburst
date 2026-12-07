package org.cloudburstmc.server.blockentity;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockComponents;
import org.cloudburstmc.api.blockentity.BlockEntityType;
import org.cloudburstmc.api.blockentity.DaylightDetector;
import org.cloudburstmc.api.level.chunk.Chunk;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.block.component.DaylightDetectorBlockHandlers;

public class DaylightDetectorBlockEntity extends BaseBlockEntity implements DaylightDetector {

    public DaylightDetectorBlockEntity(BlockEntityType<?> type, Chunk chunk, Vector3i position) {
        super(type, chunk, position);
    }

    @Override
    public boolean onUpdate() {
        super.onUpdate();
        if (this.isClosed()) {
            return false;
        }

        if (this.getLevel().getGameTime() % DaylightDetectorBlockHandlers.UPDATE_PERIOD == 0) {
            Block block = this.getBlock();
            block.requireComponent(BlockComponents.ON_TICK).execute(block, this.getLevel().getRandom());
        }

        return true;
    }

    @Override
    public boolean isInverted() {
        return DaylightDetectorBlockHandlers.isInverted(this.getBlockState());
    }

    @Override
    public void setInverted(boolean inverted) {
        if (!this.isClosed()) {
            DaylightDetectorBlockHandlers.setInverted(this.getBlock(), inverted);
        }
    }
}
