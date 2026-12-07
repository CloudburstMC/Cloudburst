package org.cloudburstmc.server.dispenser;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.cloudburstmc.api.block.BlockTypes;
import org.cloudburstmc.api.block.LiquidTypes;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.entity.CloudEntity;
import org.cloudburstmc.server.item.SpawnsEntity;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.registry.CloudItemRegistry;

/**
 * Places the item's boat just outside the block, on water in front of it or on water below
 * the air in front of it.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class PlaceBoatDispenseBehavior implements DispenseBehavior {

    public static final PlaceBoatDispenseBehavior INSTANCE = new PlaceBoatDispenseBehavior();

    @Override
    public DispenseResult execute(DispenseSource source, ItemStack dispensed) {
        SpawnsEntity spawns = CloudItemRegistry.get().getComponent(dispensed.getType(), SpawnsEntity.COMPONENT);
        if (spawns == null) {
            return DispenseResult.failure();
        }

        CloudLevel level = source.level();
        Direction direction = source.facing();
        Vector3i front = source.target();
        float yOffset;
        if (isWater(level, front)) {
            yOffset = 1;
        } else if (level.getBlockState(front).getType() == BlockTypes.AIR && isWater(level, Direction.DOWN.relative(front))) {
            yOffset = 0;
        } else {
            return DispenseResult.failure();
        }

        Vector3f center = source.center();
        CloudEntity boat = spawns.create(dispensed, Location.from(center, DispenseBehavior.yaw(direction), 0, level));
        float outside = 0.5625f + boat.getWidth() / 2;
        DispenseEvents.Fired fired = DispenseEvents.fire(source, this, dispensed, Vector3f.from(
                center.getX() + direction.getStepX() * outside,
                center.getY() + direction.getStepY() * 1.125f + yOffset,
                center.getZ() + direction.getStepZ() * outside));
        if (fired.outcome().isHandled()) {
            return DispenseResult.success(dispensed);
        }

        boat.setPosition(fired.event().getVelocity());
        if (!boat.spawn()) {
            return DispenseResult.failure();
        }

        return DispenseResult.success(fired.outcome() == DispenseOutcome.ITEM_CHANGED ? dispensed : dispensed.decreaseCount());
    }

    private static boolean isWater(CloudLevel level, Vector3i position) {
        return level.getBlock(position).getLiquid().getType().isSameFamily(LiquidTypes.WATER);
    }
}
