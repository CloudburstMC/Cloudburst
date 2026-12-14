package org.cloudburstmc.server.block;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockCapture;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.blockentity.BlockEntity;
import org.cloudburstmc.api.blockentity.BlockEntitySnapshot;
import org.cloudburstmc.api.level.Level;

import java.util.List;
import java.util.function.BiConsumer;

/**
 * Freezes accepted captures and validates them before changing the level.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class BlockCaptures {

    public static boolean apply(Block source, List<BlockCapture> proposed) {
        return apply(source, proposed, Block::set);
    }

    public static boolean apply(Block source, List<BlockCapture> proposed, BiConsumer<Block, BlockState> writer) {
        Level level = source.getLevel();
        List<Change> changes = proposed.stream()
                .map(change -> new Change(
                        change.getBlock(),
                        change.getState(),
                        change.getBlockEntityState() == null ? null : change.getBlockEntityState().createSnapshot()))
                .toList();

        Block currentSource = level.getLoadedBlock(source.getPosition());
        if (currentSource == null || currentSource.getState() != source.getState() || currentSource.getSecondaryState() != source.getSecondaryState()) {
            return false;
        }

        for (Change change : changes) {
            int y = change.block().getPosition().getY();
            if (change.block().getLevel() != level || y < level.getMinHeight() || y >= level.getMaxHeight()) {
                return false;
            }

            Block current = level.getLoadedBlock(change.block().getPosition());
            if (current == null || current.getState() != change.block().getState() || current.getSecondaryState() != change.block().getSecondaryState()) {
                return false;
            }

            if (change.contents() != null && level.getServer().getBlockEntityRegistry().forBlock(change.state().getType()).orElse(null) != change.contents().getType()) {
                return false;
            }
        }

        level.batchBlockUpdates(() -> {
            for (Change change : changes) {
                writer.accept(change.block(), change.state());

                if (change.contents() != null) {
                    BlockEntity entity = level.getBlockEntity(change.block().getPosition());
                    if (entity == null || entity.getType() != change.contents().getType()) {
                        throw new IllegalStateException("Block change did not create the expected block entity at " + change.block().getPosition());
                    }
                    change.contents().applyTo(entity);
                }
            }
        });

        return true;
    }

    private record Change(Block block, BlockState state, @Nullable BlockEntitySnapshot contents) {
    }
}
