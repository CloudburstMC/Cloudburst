package org.cloudburstmc.server.level.light;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.server.level.DimensionHeight;
import org.cloudburstmc.server.level.chunk.LevelChunk;
import org.cloudburstmc.server.level.chunk.system.AreaTaskQueue;
import org.cloudburstmc.server.level.chunk.system.TaskPriority;
import org.cloudburstmc.server.level.light.oracle.OracleLight;
import org.cloudburstmc.server.registry.CloudBlockRegistry;
import org.cloudburstmc.server.testutil.BlockTestRegistry;
import org.cloudburstmc.server.testutil.TestLevels;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.*;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Opt-in generated-terrain benchmark comparing initialization with the reference engine.
 * Enable with {@code -Dcloudburst.lightBenchmark=true}.
 */
class LightSpeedTest {

    private static final String BENCHMARK_PROPERTY = "cloudburst.lightBenchmark";

    private static final CloudBlockRegistry REGISTRY = BlockTestRegistry.get();
    private static final int MIN_HEIGHT = DimensionHeight.OVERWORLD.getMinHeight();
    private static final int MAX_HEIGHT = DimensionHeight.OVERWORLD.getMaxHeight();

    private static final long SPEED_SEED = 5L;
    private static final int SPEED_WIDTH = 5;
    private static final int[] SPEED_ORIGINS = {100, 200, 300};
    private static final int SPEED_INNER_OFFSET = 1;
    private static final int SPEED_INNER_WIDTH = 3;

    private static final int BACKLOG_WIDTH = 7;
    private static final long BACKLOG_BUDGET_NANOS = TimeUnit.SECONDS.toNanos(30);

    /**
     * Each distinct fixture is generated once. Tests copy their own chunks, so
     * no mutable chunk state is shared between tests.
     */
    private static Long2ObjectMap<LevelChunk> speedFixture;
    private static List<Long2ObjectMap<LevelChunk>> speedFixtures;
    private static Long2ObjectMap<LevelChunk> backlogFixture;

    @BeforeAll
    static void generateFixtures() {
        assumeTrue(Boolean.getBoolean(BENCHMARK_PROPERTY), "Opt-in lighting benchmark");
        Level level = TestLevels.level(MIN_HEIGHT, MAX_HEIGHT, Map.of("getSeed", SPEED_SEED));
        speedFixture = LightTestChunks.overworld(SPEED_SEED, 0, 0, SPEED_WIDTH, level);
        speedFixtures = new ArrayList<>(SPEED_ORIGINS.length);

        for (int origin : SPEED_ORIGINS) {
            speedFixtures.add(LightTestChunks.overworld(SPEED_SEED, origin, origin, SPEED_WIDTH, level));
        }

        backlogFixture = LightTestChunks.overworld(SPEED_SEED, 0, 0, BACKLOG_WIDTH, level);
    }

    @Test
    void initializationMatchesTheOracleAndReportsTiming() {
        timePair(speedFixtures.getFirst(), SPEED_ORIGINS[0]);

        double[] ratios = new double[SPEED_ORIGINS.length];

        for (int i = 0; i < SPEED_ORIGINS.length; i++) {
            long[] pair = timePair(speedFixtures.get(i), SPEED_ORIGINS[i]);
            ratios[i] = pair[0] / (double) pair[1];
            System.out.println("origin " + SPEED_ORIGINS[i] + " oracle ms=" + toMillis(pair[0])
                    + " engine ms=" + toMillis(pair[1]) + " ratio=" + String.format("%.2f", ratios[i]));
        }

        Arrays.sort(ratios);
        System.out.println("median speedup ratio=" + String.format("%.2f", ratios[ratios.length / 2]));
    }

    @Test
    void backlogDrainsInParallelAreaTasks() throws InterruptedException {
        // Warms the block registry lookups before the timed drain.
        lightAll(LightTestChunks.copy(speedFixture));

        Long2ObjectMap<LevelChunk> expected = LightTestChunks.copy(backlogFixture);
        Long2ObjectMap<LevelChunk> actual = LightTestChunks.copy(backlogFixture);

        long[] keys = sortedKeys(actual);

        for (long key : keys) {
            OracleLight.initialize(REGISTRY, MIN_HEIGHT, MAX_HEIGHT, expected::get, expected.get(key));
        }

        int threads = Math.max(2, Runtime.getRuntime().availableProcessors() / 2);
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            AreaTaskQueue queue = new AreaTaskQueue(pool, threads);
            LevelLightEngine engine = engine(actual, new LightTestTasks());
            CountDownLatch lit = new CountDownLatch(keys.length);
            Queue<Throwable> failures = new ConcurrentLinkedQueue<>();
            long start = System.nanoTime();

            for (long key : keys) {
                int chunkX = LevelChunk.fromKeyX(key);
                int chunkZ = LevelChunk.fromKeyZ(key);
                queue.submit(chunkX, chunkZ, LevelLightEngine.LIGHT_RADIUS, TaskPriority.NORMAL, () -> {
                    engine.lightChunk(chunkX, chunkZ);
                    lit.countDown();
                }, failure -> {
                    failures.add(failure);
                    lit.countDown();
                });
            }

            boolean drained = lit.await(BACKLOG_BUDGET_NANOS, TimeUnit.NANOSECONDS);
            long elapsed = System.nanoTime() - start;
            System.out.println("backlog drain ms=" + toMillis(elapsed) + " on " + threads + " threads");
            assertTrue(drained, () -> "backlog did not drain after " + toMillis(elapsed)
                    + " ms (budget " + toMillis(BACKLOG_BUDGET_NANOS) + " ms)");
            assertTrue(failures.isEmpty(), () -> "lighting failed: " + failures);
            LightTestChunks.assertSameLight(expected, actual);
        } finally {
            pool.shutdownNow();
        }
    }

    private static long[] timePair(Long2ObjectMap<LevelChunk> fixture, int origin) {
        Long2ObjectMap<LevelChunk> expected = LightTestChunks.copy(fixture);
        Long2ObjectMap<LevelChunk> actual = LightTestChunks.copy(fixture);
        long[] inner = innerKeys(expected, origin, origin);

        long start = System.nanoTime();

        for (long key : inner) {
            OracleLight.initialize(REGISTRY, MIN_HEIGHT, MAX_HEIGHT, expected::get, expected.get(key));
        }

        long oracleNanos = System.nanoTime() - start;

        LevelLightEngine engine = engine(actual, new LightTestTasks());
        start = System.nanoTime();

        for (long key : inner) {
            engine.lightChunk(LevelChunk.fromKeyX(key), LevelChunk.fromKeyZ(key));
        }

        long engineNanos = System.nanoTime() - start;

        // The timed window lights only the inner square, whose border arrivals
        // depend on seed order on each side. Seeding the ring afterward, off
        // the clock, completes both fixtures, so the comparison below covers
        // the timed work in a fully seeded fixture where both sides agree.
        long[] ring = ringKeys(expected, inner);

        for (long key : ring) {
            OracleLight.initialize(REGISTRY, MIN_HEIGHT, MAX_HEIGHT, expected::get, expected.get(key));
        }

        for (long key : ring) {
            engine.lightChunk(LevelChunk.fromKeyX(key), LevelChunk.fromKeyZ(key));
        }

        LightTestChunks.assertSameLight(expected, actual);
        return new long[]{oracleNanos, engineNanos};
    }

    private static long[] innerKeys(Long2ObjectMap<LevelChunk> chunks, int originX, int originZ) {
        long[] keys = new long[SPEED_INNER_WIDTH * SPEED_INNER_WIDTH];
        int index = 0;

        for (int chunkX = originX + SPEED_INNER_OFFSET;
             chunkX < originX + SPEED_INNER_OFFSET + SPEED_INNER_WIDTH; chunkX++) {
            for (int chunkZ = originZ + SPEED_INNER_OFFSET;
                 chunkZ < originZ + SPEED_INNER_OFFSET + SPEED_INNER_WIDTH; chunkZ++) {
                long key = LevelChunk.key(chunkX, chunkZ);

                if (chunks.containsKey(key)) {
                    keys[index++] = key;
                }
            }
        }

        Arrays.sort(keys, 0, index);
        return Arrays.copyOf(keys, index);
    }

    private static long[] ringKeys(Long2ObjectMap<LevelChunk> chunks, long[] inner) {
        long[] all = sortedKeys(chunks);
        long[] ring = new long[all.length - inner.length];
        int index = 0;

        for (long key : all) {
            if (Arrays.binarySearch(inner, key) < 0) {
                ring[index++] = key;
            }
        }

        return Arrays.copyOf(ring, index);
    }

    private static void lightAll(Long2ObjectMap<LevelChunk> chunks) {
        LevelLightEngine engine = engine(chunks, new LightTestTasks());
        for (long key : sortedKeys(chunks)) {
            engine.lightChunk(LevelChunk.fromKeyX(key), LevelChunk.fromKeyZ(key));
        }
    }

    private static LevelLightEngine engine(Long2ObjectMap<LevelChunk> chunks, LightTestTasks tasks) {
        return new LevelLightEngine(REGISTRY, MIN_HEIGHT, MAX_HEIGHT, true, chunks::get, tasks);
    }

    private static long[] sortedKeys(Long2ObjectMap<LevelChunk> chunks) {
        long[] keys = chunks.keySet().toLongArray();
        Arrays.sort(keys);
        return keys;
    }

    private static String toMillis(long nanos) {
        return String.format("%.1f", nanos / 1_000_000.0);
    }
}
