package org.cloudburstmc.server.block.util;

import lombok.Getter;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockTypes;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.api.util.PushReaction;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.blockentity.MovingBlockEntity;

import java.util.ArrayList;
import java.util.List;

/**
 * Works out which blocks a piston moves and which it breaks. Blocks to move are listed from
 * the piston outwards, sticky blocks pulling their neighbors in after them.
 */
public class PistonStructureResolver {

    private final Pistons pistons;
    private final Level level;
    private final Vector3i pistonPosition;
    private final Direction pistonDirection;
    private final boolean extending;
    private final Vector3i startPosition;
    @Getter
    private final Direction pushDirection;
    @Getter
    private final List<Vector3i> toPush = new ArrayList<>();
    @Getter
    private final List<Vector3i> toDestroy = new ArrayList<>();

    public PistonStructureResolver(Pistons pistons, Level level, Vector3i pistonPosition, Direction direction, boolean extending) {
        this.pistons = pistons;
        this.level = level;
        this.pistonPosition = pistonPosition;
        this.pistonDirection = direction;
        this.extending = extending;
        if (extending) {
            this.pushDirection = direction;
            this.startPosition = direction.relative(pistonPosition);
        } else {
            this.pushDirection = direction.getOpposite();
            this.startPosition = direction.relative(pistonPosition, 2);
        }
    }

    /**
     * Collects the blocks to move and to break.
     *
     * @return whether the piston can move
     */
    public boolean resolve() {
        this.toPush.clear();
        this.toDestroy.clear();
        BlockState next = this.stateAt(this.startPosition);
        if (!this.pistons.isPushable(next, this.level, this.startPosition, this.pushDirection, false, this.pistonDirection)) {
            if (this.extending && Pistons.pushReaction(next) == PushReaction.POPPED) {
                this.toDestroy.add(this.startPosition);
                return true;
            }
            return false;
        }

        if (this.failsToAddBlockLine(this.startPosition, this.pushDirection)) {
            return false;
        }

        for (int i = 0; i < this.toPush.size(); i++) {
            Vector3i position = this.toPush.get(i);
            if (this.pistons.isSticky(this.stateAt(position)) && this.failsToAddBranchingBlocks(position)) {
                return false;
            }
        }

        return true;
    }

    private boolean failsToAddBlockLine(Vector3i start, Direction direction) {
        BlockState next = this.stateAt(start);
        if (isAir(next)
                || !this.pistons.isPushable(next, this.level, start, this.pushDirection, false, direction)
                || start.equals(this.pistonPosition)
                || this.toPush.contains(start)) {
            return false;
        }

        int blockCount = 1;
        if (blockCount + this.toPush.size() > Pistons.MAX_PUSH_DEPTH) {
            return true;
        }

        Direction pull = this.pushDirection.getOpposite();
        while (this.pistons.isSticky(next)) {
            Vector3i position = pull.relative(start, blockCount);
            BlockState previous = next;
            next = this.stateAt(position);
            if (isAir(next)
                    || !this.pistons.canStickToEachOther(previous, next)
                    || !this.pistons.isPushable(next, this.level, position, this.pushDirection, false, pull)
                    || position.equals(this.pistonPosition)) {
                break;
            }

            if (++blockCount + this.toPush.size() > Pistons.MAX_PUSH_DEPTH) {
                return true;
            }
        }

        int blocksAdded = 0;
        for (int i = blockCount - 1; i >= 0; i--) {
            this.toPush.add(pull.relative(start, i));
            blocksAdded++;
        }

        for (int i = 1; ; i++) {
            Vector3i position = this.pushDirection.relative(start, i);
            int collision = this.toPush.indexOf(position);
            if (collision > -1) {
                this.reorderListAtCollision(blocksAdded, collision);
                for (int j = 0; j <= collision + blocksAdded; j++) {
                    Vector3i moved = this.toPush.get(j);
                    if (this.pistons.isSticky(this.stateAt(moved)) && this.failsToAddBranchingBlocks(moved)) {
                        return true;
                    }
                }
                return false;
            }

            next = this.stateAt(position);
            if (isAir(next)) {
                return false;
            }

            if (!this.pistons.isPushable(next, this.level, position, this.pushDirection, true, this.pushDirection)
                    || position.equals(this.pistonPosition)) {
                return true;
            }

            if (Pistons.pushReaction(next) == PushReaction.POPPED) {
                this.toDestroy.add(position);
                return false;
            }

            if (this.toPush.size() >= Pistons.MAX_PUSH_DEPTH) {
                return true;
            }

            this.toPush.add(position);
            blocksAdded++;
        }
    }

    private void reorderListAtCollision(int blocksAdded, int collision) {
        List<Vector3i> head = new ArrayList<>(this.toPush.subList(0, collision));
        List<Vector3i> lastLineAdded = new ArrayList<>(this.toPush.subList(this.toPush.size() - blocksAdded, this.toPush.size()));
        List<Vector3i> collisionToLine = new ArrayList<>(this.toPush.subList(collision, this.toPush.size() - blocksAdded));
        this.toPush.clear();
        this.toPush.addAll(head);
        this.toPush.addAll(lastLineAdded);
        this.toPush.addAll(collisionToLine);
    }

    private boolean failsToAddBranchingBlocks(Vector3i from) {
        BlockState fromState = this.stateAt(from);
        for (Direction direction : Direction.values()) {
            if (direction.getAxis() != this.pushDirection.getAxis()) {
                Vector3i neighbor = direction.relative(from);
                BlockState neighborState = this.stateAt(neighbor);
                if (this.pistons.canStickToEachOther(neighborState, fromState) && this.failsToAddBlockLine(neighbor, direction)) {
                    return true;
                }
            }
        }
        return false;
    }

    private BlockState stateAt(Vector3i position) {
        BlockState state = this.level.getBlockState(position);
        if (!this.extending && this.pistonDirection.relative(this.pistonPosition).equals(position) && (this.pistons.byHead(state.getType()) != null || this.isExtendingHead(position, state))) {
            return BlockTypes.AIR.getDefaultState();
        }
        return state;
    }

    private boolean isExtendingHead(Vector3i position, BlockState state) {
        return this.pistons.isMovingBlock(state) && this.level.getBlockEntity(position) instanceof MovingBlockEntity moving && moving.isSourcePiston() && moving.isExtending() && moving.getDirection() == this.pistonDirection;
    }

    private static boolean isAir(BlockState state) {
        return state.getType() == BlockTypes.AIR;
    }
}
