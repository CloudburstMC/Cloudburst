package org.cloudburstmc.server.level;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockLayer;
import org.cloudburstmc.api.blockentity.BlockEntity;
import org.cloudburstmc.api.blockentity.BlockEntitySnapshot;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.block.BlockLayers;
import org.cloudburstmc.server.level.update.LevelBlockUpdates;

import java.util.*;

/**
 * Captures block states and block entity contents for placement rollback.
 */
public class BlockPlacementCapture {

    private final Map<Vector3i, Change> changes = new LinkedHashMap<>();

    public void capture(CloudLevel level, Vector3i position, int flags) {
        Change change = this.changes.get(position);

        if (change == null) {
            Block block = level.getBlock(position);
            var entity = level.getBlockEntity(position);
            BlockEntitySnapshot contents = entity == null ? null : entity.createSnapshot().orElseThrow(
                    () -> new IllegalStateException("Cannot capture the replaced block entity for placement rollback"));
            change = new Change(block, contents);
            this.changes.put(position, change);
        }

        change.flags = flags;
    }

    public List<Block> replacedBlocks(CloudLevel level, Vector3i primary) {
        List<Block> result = new ArrayList<>();

        for (Change change : this.changes.values()) {
            if (changed(level, change.block)) {
                if (change.block.getPosition().equals(primary)) {
                    result.addFirst(change.block);
                } else {
                    result.add(change.block);
                }
            }
        }

        return List.copyOf(result);
    }

    public void rollback(CloudLevel level) {
        List<Change> reverse = new ArrayList<>(this.changes.values());
        Collections.reverse(reverse);

        for (Change change : reverse) {
            Vector3i position = change.block.getPosition();
            level.setBlockState(position, change.block, BlockUpdateFlags.CLIENTS | BlockUpdateFlags.SKIP_ALL_SIDE_EFFECTS);

            BlockEntity entity = level.getBlockEntity(position);

            if (change.contents != null && entity != null && entity.getType() == change.contents.getType()) {
                change.contents.applyTo(entity);
            } else if (change.contents == null && entity != null) {
                entity.close();
            }
        }
    }

    public void commit(CloudLevel level, LevelBlockUpdates updates) {
        for (Change change : this.changes.values()) {
            if (changed(level, change.block)) {
                Block current = level.getBlock(change.block.getPosition());
                updates.completeBlockChange(change.block.getPosition(),
                        new BlockLayers(change.block.getState(), change.block.getSecondaryState()),
                        new BlockLayers(current.getState(), current.getSecondaryState()),
                        change.flags, LevelBlockUpdates.UPDATE_LIMIT
                );
            }
        }
    }

    private static boolean changed(CloudLevel level, Block block) {
        return level.getBlockState(block.getPosition()) != block.getState()
                || level.getBlockState(block.getPosition(), BlockLayer.SECONDARY) != block.getSecondaryState();
    }

    private static final class Change {

        private final Block block;
        private final BlockEntitySnapshot contents;
        private int flags;

        private Change(Block block, BlockEntitySnapshot contents) {
            this.block = block;
            this.contents = contents;
        }
    }
}
