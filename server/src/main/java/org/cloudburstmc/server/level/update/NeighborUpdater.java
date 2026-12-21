package org.cloudburstmc.server.level.update;

import lombok.extern.log4j.Log4j2;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockType;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.level.TickThread;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * Runs nested neighbor and shape updates before resuming the enclosing update, preserving
 * request order within each group. Each chain has a configurable update limit.
 */
@Log4j2
public final class NeighborUpdater {

    /**
     * The order in which the neighbors of a position are notified.
     */
    public static final Direction[] UPDATE_ORDER = {
            Direction.WEST, Direction.EAST, Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH
    };

    private final UpdateExecutor executor;
    private final int maxChainedUpdates;
    private final Deque<Updates> stack = new ArrayDeque<>();
    private final List<Updates> addedThisLayer = new ArrayList<>();
    private int count;

    /**
     * @param executor          runs single updates
     * @param maxChainedUpdates the most updates in one chain, or a negative value for no limit
     */
    public NeighborUpdater(UpdateExecutor executor, int maxChainedUpdates) {
        this.executor = executor;
        this.maxChainedUpdates = maxChainedUpdates;
    }

    /**
     * Updates the shape of the block at a position after its neighbor changed.
     */
    public void shapeUpdate(Direction direction, BlockState neighborState, Vector3i position, Vector3i neighborPosition, int flags, int limit) {
        this.addAndRun(position, new ShapeUpdate(direction, neighborState, position, neighborPosition, flags, limit));
    }

    /**
     * Notifies the block at a position, read when the update runs.
     */
    public void neighborChanged(Vector3i position, BlockType source) {
        this.addAndRun(position, new SimpleUpdate(position, source));
    }

    /**
     * Notifies a position as if it held the given state.
     */
    public void neighborChanged(BlockState state, Vector3i position, BlockType source, boolean movedByPiston) {
        this.addAndRun(position, new FullUpdate(state, position, source, movedByPiston));
    }

    /**
     * Notifies the neighbors of a position in {@link #UPDATE_ORDER}, skipping one side.
     */
    public void updateNeighborsAtExceptFromFacing(Vector3i position, BlockType source, @Nullable Direction skip) {
        this.addAndRun(position, new MultiUpdate(position, source, skip));
    }

    private void addAndRun(Vector3i position, Updates update) {
        TickThread.ensureTickThread("Queuing block neighbor updates");
        boolean runningAlready = this.count > 0;
        boolean tooManyUpdates = this.maxChainedUpdates >= 0 && this.count >= this.maxChainedUpdates;
        this.count++;
        if (!tooManyUpdates) {
            if (runningAlready) {
                this.addedThisLayer.add(update);
            } else {
                this.stack.push(update);
            }
        } else if (this.count - 1 == this.maxChainedUpdates) {
            log.error("Too many chained neighbor updates. Skipping the rest. First skipped position: {}", position);
        }

        if (!runningAlready) {
            this.runUpdates();
        }
    }

    private void runUpdates() {
        try {
            while (!this.stack.isEmpty() || !this.addedThisLayer.isEmpty()) {
                for (int i = this.addedThisLayer.size() - 1; i >= 0; i--) {
                    this.stack.push(this.addedThisLayer.get(i));
                }
                this.addedThisLayer.clear();

                Updates next = this.stack.getFirst();
                while (this.addedThisLayer.isEmpty()) {
                    if (!next.runNext(this.executor)) {
                        this.stack.pop();
                        break;
                    }
                }
            }
        } finally {
            this.stack.clear();
            this.addedThisLayer.clear();
            this.count = 0;
        }
    }

    /**
     * Runs single neighbor and shape updates for a {@link NeighborUpdater}.
     */
    public interface UpdateExecutor {

        /**
         * Notifies the block at a position.
         *
         * @param position      the position to notify
         * @param state         the state to notify, or {@code null} to read the stored state
         * @param source        the type of the block that caused the update
         * @param sourcePosition the position of the block that caused the update, or the notified
         *                       position when the update names no other block
         * @param movedByPiston whether a moving piston caused the update
         */
        void neighborChanged(Vector3i position, @Nullable BlockState state, BlockType source, Vector3i sourcePosition, boolean movedByPiston);

        /**
         * Updates the shape of the block at a position.
         *
         * @param direction        the direction from the updated block toward the neighbor
         * @param neighborState    the new state of the neighbor
         * @param position         the position to update
         * @param neighborPosition the position of the neighbor
         * @param flags            the block update flags
         * @param limit            the remaining depth of recursive shape updates
         */
        void shapeUpdate(Direction direction, BlockState neighborState, Vector3i position, Vector3i neighborPosition, int flags, int limit);
    }

    private interface Updates {

        boolean runNext(UpdateExecutor executor);
    }

    private record ShapeUpdate(Direction direction, BlockState neighborState, Vector3i position, Vector3i neighborPosition,
                               int flags, int limit) implements Updates {

        @Override
        public boolean runNext(UpdateExecutor executor) {
            executor.shapeUpdate(this.direction, this.neighborState, this.position, this.neighborPosition, this.flags, this.limit);
            return false;
        }
    }

    private record SimpleUpdate(Vector3i position, BlockType source) implements Updates {

        @Override
        public boolean runNext(UpdateExecutor executor) {
            executor.neighborChanged(this.position, null, this.source, this.position, false);
            return false;
        }
    }

    private record FullUpdate(BlockState state, Vector3i position, BlockType source, boolean movedByPiston) implements Updates {

        @Override
        public boolean runNext(UpdateExecutor executor) {
            executor.neighborChanged(this.position, this.state, this.source, this.position, this.movedByPiston);
            return false;
        }
    }

    private static final class MultiUpdate implements Updates {

        private final Vector3i source;
        private final BlockType sourceType;
        private final @Nullable Direction skip;
        private int index;

        private MultiUpdate(Vector3i source, BlockType sourceType, @Nullable Direction skip) {
            this.source = source;
            this.sourceType = sourceType;
            this.skip = skip;
            if (UPDATE_ORDER[this.index] == skip) {
                this.index++;
            }
        }

        @Override
        public boolean runNext(UpdateExecutor executor) {
            Direction direction = UPDATE_ORDER[this.index++];
            executor.neighborChanged(direction.relative(this.source), null, this.sourceType, this.source, false);
            if (this.index < UPDATE_ORDER.length && UPDATE_ORDER[this.index] == this.skip) {
                this.index++;
            }

            return this.index < UPDATE_ORDER.length;
        }
    }
}
