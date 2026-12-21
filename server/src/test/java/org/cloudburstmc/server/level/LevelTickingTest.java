package org.cloudburstmc.server.level;

import org.cloudburstmc.api.blockentity.BlockEntity;
import org.cloudburstmc.server.configuration.LevelConfiguration;
import org.cloudburstmc.server.configuration.ServerConfigurationMappers;
import org.cloudburstmc.server.testutil.HeadlessServer;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class LevelTickingTest {

    @Test
    void tickingConfigurationDefaultsToEnabledAndAcceptsIndependentOverrides() {
        LevelConfiguration.Ticking defaults = new LevelConfiguration().getUnsupportedSettings().ticking();
        assertTrue(defaults.isChunks());
        assertTrue(defaults.isBlockEntities());
        assertTrue(defaults.isDragonFight());

        LevelConfiguration.Ticking configured = ServerConfigurationMappers.SETTINGS.convertValue(
                Map.of("unsupported-settings", Map.of("ticking", Map.of("block-entities", false))),
                LevelConfiguration.class).getUnsupportedSettings().ticking();
        assertTrue(configured.isChunks());
        assertFalse(configured.isBlockEntities());
    }

    @Test
    void blockEntityTickingCanPauseAndResumeWithoutFreezingWorldTime() {
        CloudLevel level = HeadlessServer.get().getDefaultLevel();
        LevelConfiguration.Ticking ticking = level.getConfiguration().getUnsupportedSettings().ticking();
        boolean oldChunks = ticking.isChunks();
        boolean oldBlockEntities = ticking.isBlockEntities();
        AtomicInteger updates = new AtomicInteger();
        AtomicBoolean closed = new AtomicBoolean();
        BlockEntity entity = (BlockEntity) Proxy.newProxyInstance(BlockEntity.class.getClassLoader(),
                new Class<?>[]{BlockEntity.class}, (proxy, method, args) -> switch (method.getName()) {
                    case "getLevel" -> level;
                    case "isClosed" -> closed.get();
                    case "onUpdate" -> {
                        updates.incrementAndGet();
                        yield true;
                    }
                    case "equals" -> proxy == args[0];
                    case "hashCode" -> System.identityHashCode(proxy);
                    default -> throw new AssertionError("Unexpected block entity call: " + method);
                });

        try {
            ticking.setChunks(false);
            ticking.setBlockEntities(false);
            level.scheduleBlockEntityUpdate(entity);
            long time = level.getGameTime();
            level.doTick(1);
            assertEquals(0, updates.get());
            assertTrue(level.getGameTime() > time);

            ticking.setBlockEntities(true);
            level.doTick(2);
            assertEquals(1, updates.get());
        } finally {
            closed.set(true);
            ticking.setBlockEntities(true);
            level.doTick(3);
            ticking.setChunks(oldChunks);
            ticking.setBlockEntities(oldBlockEntities);
        }
    }
}
