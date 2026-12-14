package org.cloudburstmc.server.level.tree;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.blockentity.BlockEntitySnapshot;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3i;

import java.util.*;
import java.util.function.Function;
import java.util.random.RandomGenerator;

/**
 * Buffers tree writes and exposes them to later placement steps without changing the level.
 */
public class TreePlacementContext {

    private final Level level;
    private final RandomGenerator random;
    private final BlockState log;
    private final Function<RandomGenerator, BlockState> leaves;
    private final Map<Vector3i, Block> originals = new LinkedHashMap<>();
    private final Map<Vector3i, BlockState> changes = new LinkedHashMap<>();
    private final Map<Vector3i, BlockEntitySnapshot> blockEntities = new LinkedHashMap<>();
    private final Set<Vector3i> logs = new LinkedHashSet<>();
    private final Set<Vector3i> foliage = new LinkedHashSet<>();
    private boolean unavailable;
    private @Nullable BlockTagKey trunkGrowThrough;
    private @Nullable BlockState soil;

    public TreePlacementContext(Level level, RandomGenerator random, BlockState log, Function<RandomGenerator, BlockState> leaves) {
        this.level = level;
        this.random = random;
        this.log = log;
        this.leaves = leaves;
    }

    public RandomGenerator random() {
        return this.random;
    }

    public Set<Vector3i> logs() {
        return Collections.unmodifiableSet(new LinkedHashSet<>(this.logs));
    }

    public Set<Vector3i> foliage() {
        return Collections.unmodifiableSet(new LinkedHashSet<>(this.foliage));
    }

    public boolean hasFoliage(Vector3i position) {
        return this.foliage.contains(position);
    }

    public void trunkGrowThrough(@Nullable BlockTagKey tag) {
        this.trunkGrowThrough = tag;
    }

    public void soilProvider(@Nullable BlockState state) {
        this.soil = state;
    }

    public @Nullable BlockState read(Vector3i position) {
        if (position.getY() < this.level.getMinHeight() || position.getY() >= this.level.getMaxHeight()) {
            this.unavailable = true;
            return null;
        }

        Block original = this.originals.computeIfAbsent(position, this.level::getLoadedBlock);
        if (original == null) {
            this.unavailable = true;
            return null;
        }

        return this.changes.getOrDefault(position, original.getState());
    }

    public boolean put(Vector3i position, BlockState state) {
        if (this.read(position) == null) {
            return false;
        }

        this.changes.put(position, state);
        this.blockEntities.remove(position);
        return true;
    }

    public boolean put(Vector3i position, BlockState state, BlockEntitySnapshot contents) {
        if (!this.put(position, state)) {
            return false;
        }

        this.blockEntities.put(position, contents);
        return true;
    }

    public boolean replaceable(Vector3i position) {
        BlockState state = this.read(position);
        return state != null && (state == BlockStates.AIR || state.is(BlockTags.REPLACEABLE_BY_TREES));
    }

    public boolean free(Vector3i position) {
        BlockState state = this.read(position);
        return state != null && (state == BlockStates.AIR || state.is(BlockTags.REPLACEABLE_BY_TREES) || state.is(BlockTags.LOG) || this.trunkGrowThrough != null && state.is(this.trunkGrowThrough));
    }

    public boolean placeLog(Vector3i position) {
        return this.placeLog(position, Direction.Axis.Y);
    }

    public boolean placeLog(Vector3i position, Direction.Axis axis) {
        BlockState state = this.read(position);
        if (state == null || !this.replaceable(position) && (this.trunkGrowThrough == null || !state.is(this.trunkGrowThrough))) {
            return false;
        }

        this.put(position, this.log.withTrait(BlockTraits.AXIS, axis));
        this.logs.add(position);
        return true;
    }

    public boolean placeLeaf(Vector3i position) {
        BlockState state = this.read(position);
        if (state == null || state.getType().getTraits().contains(BlockTraits.IS_PERSISTENT) && state.ensureTrait(BlockTraits.IS_PERSISTENT) || !this.replaceable(position)) {
            return false;
        }

        this.put(position, this.leaves.apply(this.random).withTrait(BlockTraits.IS_PERSISTENT, false));
        this.foliage.add(position);
        return true;
    }

    public void replaceLeafWithLog(Vector3i position, Direction.Axis axis) {
        BlockState state = this.read(position);
        if (state != null && state.is(BlockTags.LEAVES) && this.hasFoliage(position)) {
            this.put(position, this.log.withTrait(BlockTraits.AXIS, axis));
        }
    }

    public void soil(Vector3i position) {
        BlockState state = this.read(position);
        if (state != null && (this.soil != null || !state.is(BlockTags.CANNOT_REPLACE_BELOW_TREE_TRUNK))) {
            this.put(position, this.soil == null ? BlockStates.DIRT : this.soil);
            this.logs.add(position);
        }
    }

    public @Nullable List<BlockCapture> changes() {
        if (this.unavailable || this.logs.isEmpty() && this.foliage.isEmpty()) {
            return null;
        }

        List<BlockCapture> result = new ArrayList<>(this.changes.size());
        this.changes.forEach((position, state) -> {
            Block original = this.originals.get(position);
            if (original.getState() != state) {
                BlockEntitySnapshot contents = this.blockEntities.get(position);
                result.add(contents == null ? new BlockCapture(original, state) : new BlockCapture(original, state, contents));
            }
        });

        return List.copyOf(result);
    }
}
