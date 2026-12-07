package org.cloudburstmc.server.dispenser;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockTypes;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.block.util.RailConnector;
import org.cloudburstmc.server.item.SpawnsEntity;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.registry.CloudItemRegistry;

/**
 * Places the item's minecart on the rail in front of the block, or on the rail below the air
 * in front of it.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class PlaceMinecartDispenseBehavior implements DispenseBehavior {

    public static final PlaceMinecartDispenseBehavior INSTANCE = new PlaceMinecartDispenseBehavior();

    @Override
    public DispenseResult execute(DispenseSource source, ItemStack dispensed) {
        SpawnsEntity spawns = CloudItemRegistry.get().getComponent(dispensed.getType(), SpawnsEntity.COMPONENT);
        if (spawns == null) {
            return DispenseResult.failure();
        }

        CloudLevel level = source.level();
        Direction direction = source.facing();
        Vector3f center = source.center();
        Vector3i front = source.target();
        BlockState frontState = level.getBlockState(front);
        double yOffset;
        if (RailConnector.isRail(frontState)) {
            yOffset = RailConnector.getDirection(frontState).isAscending() ? 0.6 : 0.1;
        } else {
            if (frontState.getType() != BlockTypes.AIR) {
                return DispenseResult.failure();
            }

            BlockState below = level.getBlockState(Direction.DOWN.relative(front));
            if (!RailConnector.isRail(below)) {
                return DispenseResult.failure();
            }

            yOffset = direction != Direction.DOWN && RailConnector.getDirection(below).isAscending() ? -0.4 : -0.9;
        }

        Vector3f position = Vector3f.from(
                center.getX() + direction.getStepX() * 1.125,
                Math.floor(center.getY()) + direction.getStepY() + yOffset,
                center.getZ() + direction.getStepZ() * 1.125);
        DispenseEvents.Fired fired = DispenseEvents.fire(source, this, dispensed, position);
        if (fired.outcome().isHandled()) {
            return DispenseResult.success(dispensed);
        }

        ItemStack placed = fired.event().getItem();
        SpawnsEntity placedSpawns = CloudItemRegistry.get().getComponent(placed.getType(), SpawnsEntity.COMPONENT);
        if (placedSpawns == null || !placedSpawns.create(placed, Location.from(fired.event().getVelocity(), level)).spawn()) {
            return DispenseResult.failure();
        }

        return DispenseResult.success(fired.outcome() == DispenseOutcome.ITEM_CHANGED ? dispensed : dispensed.decreaseCount());
    }
}
