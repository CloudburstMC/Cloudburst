package org.cloudburstmc.server.block.component;

import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.level.sound.SoundTypes;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.level.CloudLevel;

import java.util.Map;

/**
 * Simulation rules shared by the source and flowing block types of a liquid.
 */
public enum LiquidFamily {
    WATER(BlockTypes.WATER, BlockTypes.FLOWING_WATER, 1, 4, 5, true, true),
    LAVA(BlockTypes.LAVA, BlockTypes.FLOWING_LAVA, 2, 2, 30, false, false);

    private static final Map<BlockType, BlockState> WATER_CONTACT_PRODUCTS = Map.of(BlockTypes.BLUE_ICE, BlockStates.BRITTLE_ICE);

    private final BlockType sourceType;
    private final BlockType flowingType;
    private final int defaultDropOff;
    private final int defaultSlopeDistance;
    private final int defaultTickDelay;
    private final boolean formsSources;
    private final boolean canBeContained;

    LiquidFamily(BlockType sourceType, BlockType flowingType, int defaultDropOff, int defaultSlopeDistance,
                 int defaultTickDelay, boolean formsSources, boolean canBeContained) {
        this.sourceType = sourceType;
        this.flowingType = flowingType;
        this.defaultDropOff = defaultDropOff;
        this.defaultSlopeDistance = defaultSlopeDistance;
        this.defaultTickDelay = defaultTickDelay;
        this.formsSources = formsSources;
        this.canBeContained = canBeContained;
    }

    static LiquidFamily of(LiquidState state) {
        if (state.getType().isSameFamily(LiquidTypes.WATER)) {
            return WATER;
        }

        if (state.getType().isSameFamily(LiquidTypes.LAVA)) {
            return LAVA;
        }

        throw new IllegalArgumentException("Unsupported liquid type: " + state.getType());
    }

    boolean matches(LiquidState state) {
        return !state.isEmpty() && of(state) == this;
    }

    boolean formsSources() {
        return this.formsSources;
    }

    boolean canBeContained() {
        return this.canBeContained;
    }

    LiquidState source() {
        return this.sourceType.getDefaultState().withTrait(BlockTraits.LIQUID_DEPTH, 0).getLiquidState();
    }

    LiquidState falling() {
        return this.flowingType.getDefaultState().withTrait(BlockTraits.LIQUID_DEPTH, 8).getLiquidState();
    }

    LiquidState flowing(int amount) {
        return this.flowingType.getDefaultState().withTrait(BlockTraits.LIQUID_DEPTH, 8 - amount).getLiquidState();
    }

    LiquidState nextState(CloudLevel level, Vector3i position, LiquidState current) {
        return current.isSource()
                ? current : LiquidBlockHandlers.nextLiquid(level, position, this);
    }

    int dropOff(CloudLevel level) {
        return this == LAVA && isNether(level) ? 1 : this.defaultDropOff;
    }

    int slopeDistance(CloudLevel level) {
        return this == LAVA && isNether(level) ? 4 : this.defaultSlopeDistance;
    }

    int tickDelay(CloudLevel level, Vector3i position) {
        if (this == WATER && hasHorizontalLava(level, position)) {
            return level.getWaterOverLavaFlowSpeed();
        }

        return this == LAVA && isNether(level) ? 10 : this.defaultTickDelay;
    }

    int spreadDelay(CloudLevel level, Vector3i position, LiquidState oldState, LiquidState newState) {
        int delay = tickDelay(level, position);
        if (this == LAVA && !oldState.isFalling() && !newState.isFalling()
                && newState.getAmount() > oldState.getAmount()
                && level.getRandom().nextInt(4) != 0) {
            delay *= 4;
        }

        return delay;
    }

    public boolean harden(Block block) {
        Level level = block.getLevel();
        Vector3i position = block.getPosition();
        if (this == WATER) {
            if (block.getState().getType() != this.sourceType && block.getState().getType() != this.flowingType) {
                return false;
            }

            for (Direction direction : Direction.Plane.HORIZONTAL) {
                Block adjacent = LiquidBlockHandlers.loadedBlock(level, direction.relative(position));
                BlockState product = adjacent == null ? null : WATER_CONTACT_PRODUCTS.get(adjacent.getState().getType());
                if (product != null) {
                    return LiquidBlockHandlers.form(level, position, product);
                }
            }

            return false;
        }

        Block below = LiquidBlockHandlers.loadedBlock(level, Direction.DOWN.relative(position));
        if (below != null && below.getState().getType() == BlockTypes.SOUL_SOIL) {
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                Block adjacent = LiquidBlockHandlers.loadedBlock(level, direction.relative(position));
                if (adjacent != null && adjacent.getState().getType() == BlockTypes.BLUE_ICE) {
                    return formWithSound(level, position, BlockStates.BASALT);
                }
            }
        }

        for (Direction direction : Direction.values()) {
            if (direction == Direction.DOWN) {
                continue;
            }

            Block adjacent = LiquidBlockHandlers.loadedBlock(level, direction.relative(position));
            if (adjacent != null && WATER.matches(adjacent.getLiquid())) {
                BlockState result = level.getBlock(position).getLiquid().isSource()
                        ? BlockStates.OBSIDIAN : BlockStates.COBBLESTONE;
                return formWithSound(level, position, result);
            }
        }

        return false;
    }

    private static boolean isNether(CloudLevel level) {
        return level.getDimension() == CloudLevel.DIMENSION_NETHER;
    }

    private static boolean hasHorizontalLava(CloudLevel level, Vector3i position) {
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            Block adjacent = LiquidBlockHandlers.loadedBlock(level, direction.relative(position));
            if (adjacent != null && LAVA.matches(adjacent.getLiquid())) {
                return true;
            }
        }

        return false;
    }

    private static boolean formWithSound(Level level, Vector3i position, BlockState state) {
        if (!LiquidBlockHandlers.form(level, position, state)) {
            return false;
        }

        level.playSound(position, SoundTypes.RANDOM_FIZZ, 0.5f, 2.6f);
        return true;
    }
}
