package org.cloudburstmc.server.level;

import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockTypes;
import org.cloudburstmc.api.blockentity.BlockEntity;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.CloudServerTickManager;
import org.cloudburstmc.server.testutil.HeadlessServer;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class BlockSimulationTest {

    @Test
    void frozenBlockEntitiesRemainQueuedAndExplicitEditsStillWork() {
        CloudLevel level = HeadlessServer.level();
        CloudServerTickManager tickManager = HeadlessServer.get().getServerTickManager();
        AtomicInteger updates = new AtomicInteger();
        BlockEntity entity = countingBlockEntity(level, updates);
        Vector3i position = Vector3i.from(8, 70, 8);
        BlockState original = level.getBlockState(position);
        try {
            level.scheduleBlockEntityUpdate(entity);
            tickManager.setFrozen(true);
            tickManager.tick();
            level.setBlockState(position, BlockTypes.STONE.getDefaultState(), BlockUpdateFlags.CLIENTS | BlockUpdateFlags.SKIP_ALL_SIDE_EFFECTS);
            level.doTick(0);
            assertEquals(0, updates.get());
            assertSame(BlockTypes.STONE.getDefaultState(), level.getBlockState(position));

            tickManager.setFrozen(false);
            tickManager.tick();
            level.doTick(1);
            assertEquals(1, updates.get());
        } finally {
            tickManager.setFrozen(false);
            tickManager.tick();
            level.doTick(2);
            level.setBlockState(position, original, BlockUpdateFlags.CLIENTS | BlockUpdateFlags.SKIP_ALL_SIDE_EFFECTS);
        }
    }

    @Test
    void steppingRunsTheFrozenGameForTheGivenTicks() {
        CloudLevel level = HeadlessServer.level();
        CloudServerTickManager tickManager = HeadlessServer.get().getServerTickManager();
        AtomicInteger updates = new AtomicInteger();
        BlockEntity entity = countingBlockEntity(level, updates);
        try {
            tickManager.setFrozen(true);
            assertTrue(tickManager.stepGameIfFrozen(1));
            level.scheduleBlockEntityUpdate(entity);

            tickManager.tick();
            level.doTick(0);
            assertEquals(1, updates.get());
            assertFalse(tickManager.isStepping());

            level.scheduleBlockEntityUpdate(entity);
            tickManager.tick();
            level.doTick(1);
            assertEquals(1, updates.get());
        } finally {
            tickManager.setFrozen(false);
            tickManager.tick();
            level.doTick(2);
        }
    }

    private static BlockEntity countingBlockEntity(CloudLevel level, AtomicInteger updates) {
        return (BlockEntity) Proxy.newProxyInstance(BlockEntity.class.getClassLoader(),
                new Class<?>[]{BlockEntity.class}, (proxy, method, args) -> switch (method.getName()) {
                    case "getLevel" -> level;
                    case "isClosed" -> false;
                    case "onUpdate" -> {
                        updates.incrementAndGet();
                        yield false;
                    }
                    case "equals" -> proxy == args[0];
                    case "hashCode" -> System.identityHashCode(proxy);
                    default -> throw new AssertionError("Unexpected block entity access: " + method);
                });
    }
}
