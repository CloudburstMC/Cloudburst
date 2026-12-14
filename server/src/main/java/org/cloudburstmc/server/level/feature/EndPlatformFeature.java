package org.cloudburstmc.server.level.feature;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.event.level.PortalCreateEvent;
import org.cloudburstmc.api.event.level.PortalCreateReason;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.block.BlockCaptures;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.level.generator.BlockStateRegion;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

@UtilityClass
public class EndPlatformFeature {

    public static final Vector3i SPAWN = Vector3i.from(100, 49, 0);
    public static final int RADIUS = 2;
    private static final int CLEARANCE = 3;

    public static void generate(BlockStateRegion region) {
        forEachPlatformBlock((position, state) -> {
            if (region.getBlockState(position).getType() != state.getType()) {
                region.setBlockState(position, state);
            }
        });
    }

    public static void rebuild(CloudLevel level, Entity traveler) {
        Block source = level.getBlock(SPAWN);
        List<BlockCapture> affected = new ArrayList<>();
        forEachPlatformBlock((position, state) -> {
            Block current = level.getBlock(position);
            if (current.getState().getType() != state.getType()) {
                affected.add(new BlockCapture(current, state));
            }
        });

        PortalCreateEvent event = new PortalCreateEvent(level, affected, traveler, PortalCreateReason.END_PLATFORM);
        level.getServer().getEventManager().fire(event);
        if (event.cancellation().isCancelled()) {
            return;
        }

        BlockCaptures.apply(source, event.getBlocks(), (block, state) -> replace(level, block.getPosition(), state));
    }

    private static void forEachPlatformBlock(BiConsumer<Vector3i, BlockState> consumer) {
        for (int x = SPAWN.getX() - RADIUS; x <= SPAWN.getX() + RADIUS; x++) {
            for (int z = SPAWN.getZ() - RADIUS; z <= SPAWN.getZ() + RADIUS; z++) {
                consumer.accept(Vector3i.from(x, SPAWN.getY() - 1, z), BlockStates.OBSIDIAN);
                for (int y = SPAWN.getY(); y < SPAWN.getY() + CLEARANCE; y++) {
                    consumer.accept(Vector3i.from(x, y, z), BlockStates.AIR);
                }
            }
        }
    }

    private static void replace(CloudLevel level, Vector3i position, BlockState state) {
        BlockState currentState = level.getBlockState(position);
        if (currentState.getType() == state.getType()) {
            return;
        }

        if (currentState.getType() != BlockTypes.AIR) {
            level.breakBlock(position, ItemStack.EMPTY, null, true);
        }

        level.setBlockState(position, state);
    }
}
