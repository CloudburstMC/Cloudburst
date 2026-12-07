package org.cloudburstmc.server.level.update;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.block.BlockLayerRules;
import org.cloudburstmc.server.block.BlockLayers;
import org.cloudburstmc.server.block.CloudBlock;
import org.cloudburstmc.server.registry.CloudBlockRegistry;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Applies block changes to a level and runs their side effects in a fixed order: the removal
 * callback of the old block, the placement callback of the new state, neighbor notifications,
 * comparator notifications and shape updates of the neighbors.
 */
public final class LevelBlockUpdates implements NeighborUpdater.UpdateExecutor {

    /**
     * The default depth of recursive shape updates.
     */
    public static final int UPDATE_LIMIT = 512;

    /**
     * The order in which neighbor shapes are updated.
     */
    public static final Direction[] SHAPE_UPDATE_ORDER = {
            Direction.WEST, Direction.EAST, Direction.NORTH, Direction.SOUTH, Direction.DOWN, Direction.UP
    };

    private final Level level;
    private final Storage storage;
    private final NeighborUpdater neighborUpdater;
    private final List<BatchedUpdate> batchedUpdates = new ArrayList<>();
    private int batchDepth;

    /**
     * @param level             the level whose blocks change
     * @param storage           stores states and runs the level specific effects of a change
     * @param maxChainedUpdates the most neighbor updates in one chain, or a negative value for no limit
     */
    public LevelBlockUpdates(Level level, Storage storage, int maxChainedUpdates) {
        this.level = level;
        this.storage = storage;
        this.neighborUpdater = new NeighborUpdater(this, maxChainedUpdates);
    }

    /**
     * Changes the block at a position.
     *
     * @param position the position
     * @param layer    the layer to change
     * @param state    the new state
     * @param flags    the {@link BlockUpdateFlags}
     * @param limit    the remaining depth of recursive shape updates
     * @return whether the stored states changed
     */
    public boolean setBlockState(Vector3i position, BlockLayer layer, BlockState state, int flags, int limit) {
        if (this.level.isOutsideBuildHeight(position.getY())) {
            return false;
        }

        int x = position.getX();
        int y = position.getY();
        int z = position.getZ();

        BlockLayers oldLayers = new BlockLayers(this.level.getBlockState(x, y, z, BlockLayer.PRIMARY), this.level.getBlockState(x, y, z, BlockLayer.SECONDARY));
        BlockLayers newLayers = BlockLayerRules.resolveReplacement(oldLayers, layer, state);

        if (newLayers != null) {
            newLayers = BlockLayerRules.normalizeSnowCover(newLayers, this.level.getBlockState(x, y - 1, z));
        }

        if (newLayers == null || newLayers.equals(oldLayers)) {
            return false;
        }

        this.storage.store(position, oldLayers, newLayers);

        BlockState oldPrimary = oldLayers.primary();
        BlockState newPrimary = newLayers.primary();

        boolean movedByPiston = BlockUpdateFlags.has(flags, BlockUpdateFlags.MOVED_BY_PISTON);
        boolean blockChanged = !CloudBlockRegistry.get().sameBlock(oldPrimary.getType(), newPrimary.getType()) && oldPrimary.getType() != newLayers.secondary().getType();

        if (blockChanged) {
            this.storage.removeBlockEntity(position, !BlockUpdateFlags.has(flags, BlockUpdateFlags.SKIP_BLOCK_ENTITY_SIDE_EFFECTS));
        }

        if ((blockChanged || newPrimary.is(BlockTags.RAIL)) && (BlockUpdateFlags.has(flags, BlockUpdateFlags.NEIGHBORS) || movedByPiston)) {
            Block oldBlock = this.block(position, oldPrimary, oldLayers.secondary());
            oldBlock.requireComponent(BlockComponents.ON_REMOVE).execute(oldBlock, movedByPiston);
        }

        if (!CloudBlockRegistry.get().sameBlock(this.level.getBlockState(position).getType(), newPrimary.getType())) {
            return false;
        }

        if (oldPrimary != newPrimary && !BlockUpdateFlags.has(flags, BlockUpdateFlags.SKIP_ON_PLACE)) {
            Block newBlock = this.block(position, newPrimary, newLayers.secondary());
            newBlock.requireComponent(BlockComponents.ON_ADDED).execute(newBlock, oldPrimary, movedByPiston);
        }

        if (this.level.getBlockState(position) != newPrimary) {
            return true;
        }

        if (oldPrimary != newPrimary) {
            this.storage.createBlockEntity(position);
        }

        this.storage.changed(position, oldLayers, newLayers, flags);

        if (BlockUpdateFlags.has(flags, BlockUpdateFlags.NEIGHBORS)) {
            this.updateNeighborsAt(position, oldPrimary.getType());
            Block newBlock = this.block(position, newPrimary, newLayers.secondary());
            if (newBlock.requireComponent(BlockComponents.HAS_ANALOG_OUTPUT_SIGNAL).execute(newPrimary)) {
                this.updateNeighbourForOutputSignal(position, newPrimary.getType());
            }
        }

        if (!BlockUpdateFlags.has(flags, BlockUpdateFlags.KNOWN_SHAPE) && limit > 0) {
            int neighborFlags = flags & ~(BlockUpdateFlags.NEIGHBORS | BlockUpdateFlags.SUPPRESS_DROPS | BlockUpdateFlags.SKIP_CLIENT_SYNC);
            this.updateIndirectNeighbourShapes(this.block(position, oldPrimary, oldLayers.secondary()), neighborFlags, limit - 1);
            Block changed = this.block(position, newPrimary, newLayers.secondary());
            if (this.storage.allowShapeUpdates(changed)) {
                this.updateNeighbourShapes(position, newPrimary, neighborFlags, limit - 1);
                this.updateIndirectNeighbourShapes(changed, neighborFlags, limit - 1);
            }
        }

        return true;
    }

    /**
     * Removes the block at a position after it lost its support, leaving any liquid it held.
     *
     * @param position the position
     * @param drops    whether the block drops its loot
     * @param limit    the remaining depth of recursive shape updates
     * @return whether the block was removed
     */
    public boolean destroyBlock(Vector3i position, boolean drops, int limit) {
        BlockState state = this.level.getBlockState(position);
        if (state.getType() == BlockTypes.AIR) {
            return false;
        }

        this.storage.destroyed(this.level.getBlock(position), drops);
        return this.setBlockState(position, BlockLayer.PRIMARY, BlockStates.AIR, BlockUpdateFlags.NEIGHBORS, limit);
    }

    /**
     * Runs an action with neighbor notifications deferred until the outermost batch ends.
     *
     * @param action the action
     * @return the result of the action
     */
    public <T> T batch(Supplier<T> action) {
        Objects.requireNonNull(action, "action");
        this.batchDepth++;
        try {
            return action.get();
        } finally {
            if (--this.batchDepth == 0) {
                List<BatchedUpdate> updates = List.copyOf(this.batchedUpdates);
                this.batchedUpdates.clear();
                for (BatchedUpdate update : updates) {
                    this.neighborUpdater.updateNeighborsAtExceptFromFacing(update.position(), update.source(), null);
                }
            }
        }
    }

    /**
     * Notifies the six neighbors of a position.
     */
    public void updateNeighborsAt(Vector3i position, BlockType source) {
        if (this.batchDepth > 0) {
            this.batchedUpdates.add(new BatchedUpdate(position, source));
            return;
        }

        this.neighborUpdater.updateNeighborsAtExceptFromFacing(position, source, null);
    }

    /**
     * Notifies the neighbors of a position except the one on the skipped side.
     */
    public void updateNeighborsAtExceptFromFacing(Vector3i position, BlockType source, @Nullable Direction skip) {
        this.neighborUpdater.updateNeighborsAtExceptFromFacing(position, source, skip);
    }

    /**
     * Notifies the block at a position.
     */
    public void neighborChanged(Vector3i position, BlockType source) {
        this.neighborUpdater.neighborChanged(position, source);
    }

    /**
     * Notifies the blocks that read the analog output of a position, directly or through a
     * conductor.
     */
    public void updateNeighbourForOutputSignal(Vector3i position, BlockType source) {
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            Vector3i relative = direction.relative(position);
            Block block = this.level.getLoadedBlock(relative);
            if (block == null) {
                continue;
            }

            if (readsAnalogOutput(block)) {
                this.neighborUpdater.neighborChanged(block.getState(), relative, source, false);
            } else if (this.level.isRedstoneConductor(block)) {
                Vector3i behind = direction.relative(relative);
                Block through = this.level.getLoadedBlock(behind);
                if (through != null && readsAnalogOutput(through)) {
                    this.neighborUpdater.neighborChanged(through.getState(), behind, source, false);
                }
            }
        }
    }

    /**
     * Updates the shapes of the six neighbors of a position after its state changed.
     */
    public void updateNeighbourShapes(Vector3i position, BlockState state, int flags, int limit) {
        for (Direction direction : SHAPE_UPDATE_ORDER) {
            this.neighborUpdater.shapeUpdate(direction.getOpposite(), state, direction.relative(position), position, flags, limit);
        }
    }

    /**
     * Returns the state a block would take at a position once every neighbor has updated its
     * shape. Nothing is stored.
     *
     * @param position the position
     * @param state    the state to update
     * @return the updated state, or air when the block cannot stay
     */
    public BlockState updateFromNeighbourShapes(Vector3i position, BlockState state) {
        BlockState secondary = this.level.getBlockState(position, BlockLayer.SECONDARY);
        BlockState updated = state;
        for (Direction direction : SHAPE_UPDATE_ORDER) {
            Vector3i neighborPosition = direction.relative(position);
            Block neighbor = this.block(neighborPosition, this.level.getBlockState(neighborPosition),
                    this.level.getBlockState(neighborPosition, BlockLayer.SECONDARY));
            Block block = this.block(position, updated, secondary);
            updated = block.requireComponent(BlockComponents.UPDATE_SHAPE).execute(block, direction, neighbor);
        }
        return updated;
    }

    /**
     * Updates the shapes of the blocks that depend on a block without touching it, such as the
     * wire diagonal to it.
     *
     * @param position the position of the block
     * @param state    the state of the block
     * @param flags    the {@link BlockUpdateFlags} for any resulting changes
     * @param limit    the remaining depth of recursive shape updates
     */
    public void updateIndirectNeighbourShapes(Vector3i position, BlockState state, int flags, int limit) {
        this.updateIndirectNeighbourShapes(this.block(position, state, this.level.getBlockState(position, BlockLayer.SECONDARY)), flags, limit);
    }

    /**
     * Queues a shape update of the block at a position for a changed neighbor.
     */
    public void neighborShapeChanged(Direction direction, Vector3i position, Vector3i neighborPosition, BlockState neighborState, int flags, int limit) {
        this.neighborUpdater.shapeUpdate(direction, neighborState, position, neighborPosition, flags, limit);
    }

    private void updateIndirectNeighbourShapes(Block block, int flags, int limit) {
        block.requireComponent(BlockComponents.UPDATE_INDIRECT_NEIGHBOUR_SHAPES).execute(block, flags, limit);
    }

    @Override
    public void neighborChanged(Vector3i position, @Nullable BlockState state, BlockType source, Vector3i sourcePosition, boolean movedByPiston) {
        Block stored = this.level.getLoadedBlock(position);
        if (stored == null) {
            return;
        }

        Block block = state == null ? stored : this.block(position, state, stored.getSecondaryState());
        if (block.getState().getType() == BlockTypes.AIR || !this.storage.allowNeighborUpdate(block, sourcePosition)) {
            return;
        }

        block.requireComponent(BlockComponents.ON_NEIGHBOUR_CHANGED).execute(block, source, movedByPiston);
    }

    @Override
    public void shapeUpdate(Direction direction, BlockState neighborState, Vector3i position, Vector3i neighborPosition, int flags, int limit) {
        Block block = this.level.getLoadedBlock(position);
        if (block == null) {
            return;
        }

        BlockState current = block.getState();
        Block neighbor = this.block(neighborPosition, neighborState, this.level.getBlockState(neighborPosition, BlockLayer.SECONDARY));
        BlockState updated = block.requireComponent(BlockComponents.UPDATE_SHAPE).execute(block, direction, neighbor);
        this.updateOrDestroy(position, current, updated, flags, limit);
    }

    /**
     * Stores the state a shape update returned, or destroys the block when it returned air.
     *
     * @param position the position
     * @param current  the state before the shape update
     * @param updated  the state the shape update returned
     * @param flags    the {@link BlockUpdateFlags}
     * @param limit    the remaining depth of recursive shape updates
     */
    public void updateOrDestroy(Vector3i position, BlockState current, BlockState updated, int flags, int limit) {
        if (updated == current) {
            return;
        }

        if (updated.getType() == BlockTypes.AIR) {
            this.destroyBlock(position, !BlockUpdateFlags.has(flags, BlockUpdateFlags.SUPPRESS_DROPS), limit);
        } else {
            this.setBlockState(position, BlockLayer.PRIMARY, updated, flags & ~BlockUpdateFlags.SUPPRESS_DROPS, limit);
        }
    }

    private Block block(Vector3i position, BlockState primary, BlockState secondary) {
        return new CloudBlock(this.level, position, new BlockState[]{primary, secondary});
    }

    private static boolean readsAnalogOutput(Block block) {
        return block.requireComponent(BlockComponents.READS_ANALOG_OUTPUT_SIGNAL);
    }

    private record BatchedUpdate(Vector3i position, BlockType source) {
    }

    /**
     * Stores block states for a {@link LevelBlockUpdates} and runs the effects of a change that
     * depend on the level implementation.
     */
    public interface Storage {

        /**
         * Stores new layers at a position. Called before any callback of the change.
         */
        void store(Vector3i position, BlockLayers oldLayers, BlockLayers newLayers);

        /**
         * Removes the block entity at a position after its block changed.
         *
         * @param sideEffects whether removal side effects such as dropping contents run
         */
        void removeBlockEntity(Vector3i position, boolean sideEffects);

        /**
         * Gives the block at a position the block entity it has when the block entity is missing.
         * Called after the block was added.
         */
        void createBlockEntity(Vector3i position);

        /**
         * Runs the effects of a stored change before neighbors are notified, such as sending it
         * to viewers.
         */
        void changed(Vector3i position, BlockLayers oldLayers, BlockLayers newLayers, int flags);

        /**
         * Runs the effects of destroying a block, such as dropping its loot, before it is removed.
         */
        void destroyed(Block block, boolean drops);

        /**
         * Checks whether a block may react to a neighbor update.
         *
         * @param block          the block that would react
         * @param sourcePosition the position of the block that caused the update
         */
        boolean allowNeighborUpdate(Block block, Vector3i sourcePosition);

        /**
         * Checks whether a changed block may update the shapes of its neighbors.
         *
         * @param block the changed block
         */
        boolean allowShapeUpdates(Block block);
    }
}
