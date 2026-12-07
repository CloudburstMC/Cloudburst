package org.cloudburstmc.server.dispenser;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.cloudburstmc.api.block.BlockTypes;
import org.cloudburstmc.api.event.block.BlockDispenseEvent;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.server.level.CloudLevel;

import java.util.List;
import java.util.random.RandomGenerator;

/**
 * Throws one item out of the front of the block.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class DropItemDispenseBehavior implements DispenseBehavior {

    public static final DropItemDispenseBehavior INSTANCE = new DropItemDispenseBehavior();

    private static final int DEFAULT_ACCURACY = 6;
    private static final double SPREAD_PER_ACCURACY = 0.0172275;
    private static final float VERTICAL_DROP = 0.125f;
    private static final float HORIZONTAL_DROP = 0.15625f;

    @Override
    public DispenseResult execute(DispenseSource source, ItemStack dispensed) {
        ItemStack item = dispensed.withCount(1);
        Direction direction = source.facing();
        Vector3f position = dropPosition(direction, source.dispensePosition());
        BlockDispenseEvent event = DispenseEvents.event(source, item, motion(direction, source.random()));
        source.level().getServer().getEventManager().fire(event);
        if (event.cancellation().isCancelled()) {
            return DispenseResult.success(dispensed);
        }

        if (source.state().getType() == BlockTypes.DISPENSER && event.getItem().getType() != item.getType()) {
            List<DispenseBehavior> behaviors = source.behaviors().apply(event.getItem());
            if (!behaviors.isEmpty() && behaviors.getFirst() != INSTANCE) {
                DispenseBehavior.dispense(behaviors, source, event.getItem());
            } else {
                source.level().dropItem(position, event.getItem(), event.getVelocity(), false, 0);
            }
            return DispenseResult.success(dispensed);
        }

        source.level().dropItem(position, event.getItem(), event.getVelocity(), false, 0);
        return DispenseResult.success(dispensed.decreaseCount());
    }

    /**
     * Throws a stack out of the front of a dispensing block.
     *
     * @param source the dispensing block
     * @param item   the stack to throw
     */
    public static void spawnItem(DispenseSource source, ItemStack item) {
        spawnItem(source.level(), item, source.facing(), source.dispensePosition(), source.random());
    }

    /**
     * Throws a stack from a point along a direction, with the spread of a dispenser.
     *
     * @param level     the level
     * @param item      the stack to throw
     * @param direction the direction it is thrown in
     * @param position  the point in front of the throwing face
     * @param random    the random source
     */
    public static void spawnItem(CloudLevel level, ItemStack item, Direction direction, Vector3f position, RandomGenerator random) {
        level.dropItem(dropPosition(direction, position), item, motion(direction, random), false, 0);
    }

    private static Vector3f dropPosition(Direction direction, Vector3f position) {
        return position.sub(0, direction.getAxis() == Direction.Axis.Y ? VERTICAL_DROP : HORIZONTAL_DROP, 0);
    }

    private static Vector3f motion(Direction direction, RandomGenerator random) {
        double spread = SPREAD_PER_ACCURACY * DEFAULT_ACCURACY;
        double power = random.nextDouble() * 0.1 + 0.2;
        return Vector3f.from(
                triangle(random, direction.getStepX() * power, spread),
                triangle(random, 0.2, spread),
                triangle(random, direction.getStepZ() * power, spread)
        );
    }

    private static double triangle(RandomGenerator random, double mean, double spread) {
        return mean + spread * (random.nextDouble() - random.nextDouble());
    }
}
