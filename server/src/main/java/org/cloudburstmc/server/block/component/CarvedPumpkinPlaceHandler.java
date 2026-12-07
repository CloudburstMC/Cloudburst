package org.cloudburstmc.server.block.component;

import lombok.NoArgsConstructor;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockStates;
import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.event.entity.CreatureSpawnEvent;
import org.cloudburstmc.api.event.entity.CreatureSpawnReason;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.entity.passive.EntitySnowGolem;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.registry.CloudEntityRegistry;

@NoArgsConstructor
public class CarvedPumpkinPlaceHandler extends DefaultBlockPlaceHandler {

    @Override
    public boolean execute(BlockState state, Block block, @Nullable Player player, Direction face, Vector3f clickPosition) {
        if (!super.execute(state, block, player, face, clickPosition)) {
            return false;
        }

        CloudLevel level = (CloudLevel) block.getLevel();
        Vector3i position = block.getPosition();
        Vector3i middle = Direction.DOWN.relative(position);
        Vector3i bottom = Direction.DOWN.relative(middle);
        if (level.getBlockState(middle) != BlockStates.SNOW || level.getBlockState(bottom) != BlockStates.SNOW) {
            return true;
        }

        Location location = Location.from(bottom.toFloat().add(0.5f, 0, 0.5f), level);
        EntitySnowGolem golem = (EntitySnowGolem) CloudEntityRegistry.get().newEntity(EntityTypes.SNOW_GOLEM, location);
        CreatureSpawnEvent event = new CreatureSpawnEvent(golem, CreatureSpawnReason.BUILD_SNOWMAN);

        level.setBlockState(position, BlockStates.AIR, BlockUpdateFlags.DEFAULT | BlockUpdateFlags.IMMEDIATE);
        level.setBlockState(middle, BlockStates.AIR, BlockUpdateFlags.DEFAULT | BlockUpdateFlags.IMMEDIATE);
        level.setBlockState(bottom, BlockStates.AIR, BlockUpdateFlags.DEFAULT | BlockUpdateFlags.IMMEDIATE);

        if (!golem.spawn(event)) {
            level.setBlockState(position, state, BlockUpdateFlags.DEFAULT | BlockUpdateFlags.IMMEDIATE);
            level.setBlockState(middle, BlockStates.SNOW, BlockUpdateFlags.DEFAULT | BlockUpdateFlags.IMMEDIATE);
            level.setBlockState(bottom, BlockStates.SNOW, BlockUpdateFlags.DEFAULT | BlockUpdateFlags.IMMEDIATE);
        }

        return true;
    }
}
