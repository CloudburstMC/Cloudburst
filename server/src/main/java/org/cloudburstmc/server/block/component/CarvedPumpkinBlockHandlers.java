package org.cloudburstmc.server.block.component;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.BlockStates;
import org.cloudburstmc.api.block.component.ComplexBlockHandler;
import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.event.entity.CreatureSpawnEvent;
import org.cloudburstmc.api.event.entity.CreatureSpawnReason;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.entity.passive.EntitySnowGolem;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.registry.CloudEntityRegistry;

@UtilityClass
public class CarvedPumpkinBlockHandlers {

    public static final ComplexBlockHandler ON_PLACED = block -> {
        CloudLevel level = (CloudLevel) block.getLevel();
        Vector3i position = block.getPosition();
        Vector3i middle = Direction.DOWN.relative(position);
        Vector3i bottom = Direction.DOWN.relative(middle);

        if (level.getBlockState(middle) != BlockStates.SNOW || level.getBlockState(bottom) != BlockStates.SNOW) {
            return;
        }

        Location location = Location.from(bottom.toFloat().add(0.5f, 0, 0.5f), level);
        EntitySnowGolem golem = (EntitySnowGolem) CloudEntityRegistry.get().create(EntityTypes.SNOW_GOLEM, location);
        CreatureSpawnEvent event = new CreatureSpawnEvent(golem, CreatureSpawnReason.BUILD_SNOWMAN);

        if (!golem.spawn(event)) {
            return;
        }

        level.setBlockState(position, BlockStates.AIR, BlockUpdateFlags.DEFAULT | BlockUpdateFlags.IMMEDIATE);
        level.setBlockState(middle, BlockStates.AIR, BlockUpdateFlags.DEFAULT | BlockUpdateFlags.IMMEDIATE);
        level.setBlockState(bottom, BlockStates.AIR, BlockUpdateFlags.DEFAULT | BlockUpdateFlags.IMMEDIATE);
    };
}
