package org.cloudburstmc.server.block.component;

import lombok.experimental.UtilityClass;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.block.component.*;
import org.cloudburstmc.api.event.block.BlockSpreadEvent;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.block.BlockPlacementTargets;
import org.cloudburstmc.server.block.util.BlockSupport;
import org.cloudburstmc.server.block.util.PlacementSupport;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.random.RandomGenerator;

import static org.cloudburstmc.server.block.CloudBlockConnections.*;

@UtilityClass
public class MultifaceBlockHandlers {

    public static final ReplaceBlockHandler CAN_BE_REPLACED = (block, placement, _) ->
            placement.getType() != block.getState().getType() || Integer.bitCount(multifaceMask(block.getState())) < MULTIFACE_BITS.size();

    public static final PlacementTargetHandler RESOLVE_PLACEMENT_TARGET = (state, adjacent, context) -> {
        BlockPlacementTarget target = BlockPlacementTargets.defaultTarget(state, adjacent, context);
        if (target != null && target.block() == context.clickedBlock()) {
            return new BlockPlacementTarget(target.block(), context.clickedFace());
        }

        return target;
    };

    public static final PlacementStateHandler RESOLVE_PLACEMENT_STATE = (state, block, player, face, _) -> {
        for (Direction direction : PlacementSupport.nearestLookingDirections(player, face)) {
            BlockState placed = addFace(state, block, direction);
            if (placed != null) {
                return placed;
            }
        }
        return null;
    };

    public static final SurviveBlockHandler CAN_SURVIVE = block -> {
        int faces = multifaceMask(block.getState());

        for (Direction direction : Direction.values()) {
            if ((faces & MULTIFACE_BITS.get(direction)) != 0 && lacksSupport(block, direction)) {
                return false;
            }
        }

        return true;
    };

    public static final ShapeUpdateHandler UPDATE_SHAPE = (block, direction, neighbor) -> {
        BlockState state = block.getState();
        int faces = multifaceMask(state);
        int bit = MULTIFACE_BITS.get(direction);

        if ((faces & bit) == 0 || BlockSupport.hasFullFace(neighbor, direction.getOpposite())) {
            return state;
        }

        return withMultifaceMask(state, faces & ~bit);
    };

    public static final FertilizeBlockHandler FERTILIZE = (source, _, random) -> {
        BlockCapture growth = findSpread(source, random);
        if (growth == null) {
            return FertilizationResult.none();
        }

        BlockSpreadEvent event = new BlockSpreadEvent(growth.getBlock(), source, growth.getState());
        source.getLevel().getServer().getEventManager().fire(event);
        if (event.cancellation().isCancelled()) {
            return FertilizationResult.unchanged();
        }

        growth.setState(event.getNewState());
        return new FertilizationResult(List.of(growth), List.of());
    };

    private static @Nullable BlockState addFace(BlockState placement, Block block, Direction direction) {
        BlockState current = block.getState();
        int faces = current.getType() == placement.getType() ? multifaceMask(current) : 0;
        int bit = MULTIFACE_BITS.get(direction);
        if ((faces & bit) != 0 || lacksSupport(block, direction)) {
            return null;
        }

        return withMultifaceMask(placement, faces | bit);
    }

    private static boolean lacksSupport(Block block, Direction direction) {
        Block support = block.getLevel().getLoadedBlock(direction.relative(block.getPosition()));
        return support == null || !BlockSupport.hasFullFace(support, direction.getOpposite());
    }

    private static @Nullable BlockCapture findSpread(Block source, RandomGenerator random) {
        int faces = multifaceMask(source.getState());
        List<Direction> sourceFaces = Arrays.asList(Direction.values());
        List<Direction> directions = Arrays.asList(Direction.values());
        Collections.shuffle(sourceFaces, random);

        for (Direction face : sourceFaces) {
            if ((faces & MULTIFACE_BITS.get(face)) == 0) {
                continue;
            }

            Collections.shuffle(directions, random);
            for (Direction direction : directions) {
                if (direction.getAxis() == face.getAxis()) {
                    continue;
                }

                BlockCapture growth = spreadAlongFace(source, face, direction);
                if (growth != null) {
                    return growth;
                }
            }
        }

        return null;
    }

    private static @Nullable BlockCapture spreadAlongFace(Block source, Direction face, Direction direction) {
        BlockState added = addFace(source.getState(), source, direction);
        if (added != null) {
            return new BlockCapture(source, added);
        }

        Vector3i adjacent = direction.relative(source.getPosition());
        BlockCapture samePlane = spreadTo(source, adjacent, face);
        if (samePlane != null) {
            return samePlane;
        }

        return spreadTo(source, face.relative(adjacent), direction.getOpposite());
    }

    private static @Nullable BlockCapture spreadTo(Block source, Vector3i position, Direction face) {
        if (position.getY() < source.getLevel().getMinHeight() || position.getY() >= source.getLevel().getMaxHeight()) {
            return null;
        }

        Block target = source.getLevel().getLoadedBlock(position);
        if (target == null) {
            return null;
        }

        BlockState current = target.getState();
        if (current.getType() != BlockTypes.AIR && current.getType() != source.getState().getType()
                && !(current.getType() == BlockTypes.WATER && current.getLiquidState().isSource())) {
            return null;
        }

        BlockState added = addFace(source.getState(), target, face);
        return added == null ? null : new BlockCapture(target, added);
    }
}
