package org.cloudburstmc.server.dispenser;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.cloudburstmc.api.entity.LivingEntity;
import org.cloudburstmc.api.event.entity.CreatureSpawnEvent;
import org.cloudburstmc.api.event.entity.CreatureSpawnReason;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.level.gameevent.GameEventContext;
import org.cloudburstmc.api.level.gameevent.GameEvents;
import org.cloudburstmc.api.util.BoundingBox;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.entity.CloudEntity;
import org.cloudburstmc.server.item.SpawnsEntity;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.level.collision.CloudVoxelShapes;
import org.cloudburstmc.server.registry.CloudItemRegistry;

import java.util.random.RandomGenerator;

/**
 * Spawns the mob of a spawn egg in front of the block, standing on whatever fills the bottom of
 * that space and turned a random way.
 */
@Log4j2
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class SpawnMobDispenseBehavior implements DispenseBehavior {

    public static final SpawnMobDispenseBehavior INSTANCE = new SpawnMobDispenseBehavior();

    @Override
    public DispenseResult execute(DispenseSource source, ItemStack dispensed) {
        SpawnsEntity spawns = CloudItemRegistry.get().getComponent(dispensed.getType(), SpawnsEntity.COMPONENT);
        if (spawns == null) {
            return DispenseResult.failure();
        }

        DispenseEvents.Fired fired = DispenseEvents.fire(source, this, dispensed, Vector3f.ZERO);
        if (fired.outcome().isHandled()) {
            return DispenseResult.success(dispensed);
        }

        ItemStack egg = dispensed;
        if (fired.outcome() == DispenseOutcome.ITEM_CHANGED) {
            SpawnsEntity changed = CloudItemRegistry.get().getComponent(fired.event().getItem().getType(), SpawnsEntity.COMPONENT);
            if (changed != null) {
                egg = fired.event().getItem();
                spawns = changed;
            }
        }

        CloudLevel level = source.level();
        Vector3i target = source.target();
        try {
            Vector3f bottom = target.toFloat().add(0.5f, 0, 0.5f);
            CloudEntity spawned = spawns.create(egg, Location.from(bottom, level));
            float floor = source.facing() == Direction.UP ? 0 : floor(level, target, spawned);
            spawned.setPositionAndRotation(bottom.add(0, floor, 0), randomYaw(level.getRandom()), 0);
            boolean success = spawned instanceof LivingEntity living
                    ? spawned.spawn(new CreatureSpawnEvent(living, CreatureSpawnReason.DISPENSE_EGG))
                    : spawned.spawn();
            if (!success) {
                return DispenseResult.failure();
            }
        } catch (Exception exception) {
            log.error("Error while dispensing spawn egg from dispenser at {}", source.pos(), exception);
            return DispenseResult.failure();
        }

        level.sendGameEvent(GameEvents.ENTITY_PLACE, source.pos(), GameEventContext.EMPTY);
        return DispenseResult.success(fired.outcome() == DispenseOutcome.ITEM_CHANGED ? dispensed : dispensed.decreaseCount());
    }

    private static float floor(CloudLevel level, Vector3i position, CloudEntity entity) {
        float halfWidth = entity.getWidth() / 2;
        float x = position.getX() + 0.5f;
        float y = position.getY() + 1;
        float z = position.getZ() + 0.5f;
        BoundingBox raised = new BoundingBox(x - halfWidth, y, z - halfWidth, x + halfWidth, y + entity.getHeight(), z + halfWidth);
        BoundingBox space = new BoundingBox(position.getX(), position.getY(), position.getZ(),
                position.getX() + 1, position.getY() + 1, position.getZ() + 1);
        return 1 + CloudVoxelShapes.collide(Direction.Axis.Y, raised, level.getBlockCollisions(null, space), -1);
    }

    private static float randomYaw(RandomGenerator random) {
        float yaw = random.nextFloat() * 360;
        return yaw >= 180 ? yaw - 360 : yaw;
    }
}
