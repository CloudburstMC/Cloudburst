package org.cloudburstmc.server.dispenser;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockTraits;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.util.BoundingBox;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.blockentity.ContainerBlockEntity;
import org.cloudburstmc.server.level.CloudLevel;

import java.util.List;
import java.util.function.Function;
import java.util.random.RandomGenerator;

/**
 * The dispenser or dropper that dispenses an item.
 *
 * @param level       the level
 * @param pos         the block position
 * @param state       the block state
 * @param blockEntity the block entity holding the items
 * @param random      the random source of the tick
 * @param behaviors   picks the behaviors the block tries in order for an item
 */
public record DispenseSource(CloudLevel level, Vector3i pos, BlockState state, ContainerBlockEntity blockEntity, RandomGenerator random, Function<ItemStack, List<DispenseBehavior>> behaviors) {

    private static final double DISPENSE_OFFSET = 0.7;

    /**
     * Returns the dispensing block.
     */
    public Block block() {
        return this.level.getBlock(this.pos);
    }

    public Direction facing() {
        return this.state.ensureTrait(BlockTraits.FACING_DIRECTION);
    }

    /**
     * Returns the block in front of the dispensing face.
     */
    public Vector3i target() {
        return this.facing().relative(this.pos);
    }

    /**
     * Returns the box of the block in front of the dispensing face.
     */
    public BoundingBox targetBox() {
        Vector3i target = this.target();
        return new BoundingBox(target.getX(), target.getY(), target.getZ(), target.getX() + 1, target.getY() + 1, target.getZ() + 1);
    }

    public Vector3f center() {
        return this.pos.toFloat().add(0.5f, 0.5f, 0.5f);
    }

    /**
     * Returns the point just in front of the block's face where dispensed things appear.
     */
    public Vector3f dispensePosition() {
        return this.dispensePosition(DISPENSE_OFFSET, Vector3f.ZERO);
    }

    /**
     * Returns a point along the dispensing face.
     *
     * @param scale  how far out from the block's center the point is
     * @param offset the shift added afterwards
     * @return the point
     */
    public Vector3f dispensePosition(double scale, Vector3f offset) {
        Direction facing = this.facing();
        return this.center().add(
                (float) (scale * facing.getStepX()) + offset.getX(),
                (float) (scale * facing.getStepY()) + offset.getY(),
                (float) (scale * facing.getStepZ()) + offset.getZ()
        );
    }
}
