package org.cloudburstmc.server.block.util;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.api.util.PushReaction;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.blockentity.PistonBlockEntity;
import org.cloudburstmc.server.registry.CloudBlockRegistry;

import java.util.List;
import java.util.Set;

import static com.google.common.base.Preconditions.checkNotNull;

/**
 * The pistons of a level and the blocks that change how they move other blocks.
 *
 * @param types              each piston with its head
 * @param movingBlock        the block that stands in for a block while a piston moves it
 * @param stickyBlocks       blocks that drag the blocks beside them along, unless the neighbor is
 *                           a different sticky block
 * @param bouncyBlocks       blocks that launch the entities they hit while moving
 * @param entityStickyBlocks blocks that carry the entities standing on them while moving sideways
 */
public record Pistons(List<PistonType> types, BlockType movingBlock, Set<BlockType> stickyBlocks, Set<BlockType> bouncyBlocks, Set<BlockType> entityStickyBlocks) {

    /**
     * The most blocks one piston moves at once.
     */
    public static final int MAX_PUSH_DEPTH = 12;

    public Pistons {
        types = List.copyOf(types);
        checkNotNull(movingBlock, "movingBlock");
        stickyBlocks = Set.copyOf(stickyBlocks);
        bouncyBlocks = Set.copyOf(bouncyBlocks);
        entityStickyBlocks = Set.copyOf(entityStickyBlocks);
    }

    /**
     * Returns the piston whose base is the given block.
     *
     * @param type a block type
     * @return the piston, or {@code null} when the block is not a piston base
     */
    public @Nullable PistonType byBase(BlockType type) {
        for (PistonType piston : this.types) {
            if (piston.base() == type) {
                return piston;
            }
        }
        return null;
    }

    /**
     * Returns the piston whose head is the given block.
     *
     * @param type a block type
     * @return the piston, or {@code null} when the block is not a piston head
     */
    public @Nullable PistonType byHead(BlockType type) {
        for (PistonType piston : this.types) {
            if (piston.head() == type) {
                return piston;
            }
        }
        return null;
    }

    public boolean isMovingBlock(BlockState state) {
        return state.getType() == this.movingBlock;
    }

    public boolean isSticky(BlockState state) {
        return this.stickyBlocks.contains(state.getType());
    }

    /**
     * Checks whether two neighboring blocks move together. A sticky block drags any block except
     * a different sticky block.
     *
     * @param first  one block
     * @param second the other block
     * @return whether they move together
     */
    public boolean canStickToEachOther(BlockState first, BlockState second) {
        boolean firstSticky = this.isSticky(first);
        boolean secondSticky = this.isSticky(second);
        if (firstSticky && secondSticky && first.getType() != second.getType()) {
            return false;
        }
        return firstSticky || secondSticky;
    }

    /**
     * Checks whether a piston can move a block.
     *
     * @param state               the block
     * @param level               the level
     * @param position            the position of the block
     * @param direction           the direction the block would move
     * @param allowDestroyable    whether a block that pistons break counts as movable
     * @param connectionDirection the direction from the block that pulls this one along
     * @return whether the block can move
     */
    public boolean isPushable(BlockState state, Level level, Vector3i position, Direction direction, boolean allowDestroyable, Direction connectionDirection) {
        int y = position.getY();
        if (level.isOutsideBuildHeight(y)) {
            return false;
        }

        if (state.getType() == BlockTypes.AIR) {
            return true;
        }

        if (direction == Direction.DOWN && y == level.getMinHeight()) {
            return false;
        }

        if (direction == Direction.UP && y == level.getMaxHeight() - 1) {
            return false;
        }

        if (this.byBase(state.getType()) != null) {
            return !isExtended(level, position);
        }

        return switch (pushReaction(state)) {
            case IMMOVABLE -> false;
            case POPPED -> allowDestroyable;
            case PUSH -> direction == connectionDirection;
            case PUSH_PULL, IGNORE_ENTITY -> true;
        };
    }

    public static PushReaction pushReaction(BlockState state) {
        return CloudBlockRegistry.get().requireComponent(state.getType(), BlockComponents.PISTON_PUSH_REACTION);
    }

    /**
     * Checks whether the piston base at a position has its arm out.
     *
     * @param level    the level
     * @param position the position of the base
     * @return whether the arm is out
     */
    public static boolean isExtended(Level level, Vector3i position) {
        return level.getBlockEntity(position) instanceof PistonBlockEntity piston && piston.isExtended();
    }

    /**
     * Returns the direction a piston part pushes. A horizontal piston stores the side it is
     * placed against, which is opposite to the side it pushes.
     *
     * @param state a piston base or head
     * @return the direction it pushes
     */
    public static Direction pushDirection(BlockState state) {
        Direction stored = state.ensureTrait(BlockTraits.FACING_DIRECTION);
        return stored.getAxis().isHorizontal() ? stored.getOpposite() : stored;
    }

    /**
     * Returns a piston part turned to push in a direction.
     *
     * @param state     a piston base or head
     * @param direction the direction it should push
     * @return the turned state
     */
    public static BlockState withPushDirection(BlockState state, Direction direction) {
        Direction stored = direction.getAxis().isHorizontal() ? direction.getOpposite() : direction;
        return state.withTrait(BlockTraits.FACING_DIRECTION, stored);
    }

    /**
     * A piston base and the head it extends.
     *
     * @param base   the base block
     * @param head   the head block
     * @param sticky whether the piston pulls blocks back when it retracts
     */
    public record PistonType(BlockType base, BlockType head, boolean sticky) {

        public PistonType {
            checkNotNull(base, "base");
            checkNotNull(head, "head");
        }
    }
}
