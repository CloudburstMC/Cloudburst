package org.cloudburstmc.server.level.provider.leveldb.serializer;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.level.TickPriority;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.nbt.*;
import org.cloudburstmc.server.block.BlockPalette;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.level.chunk.LevelChunk;
import org.cloudburstmc.server.level.chunk.LevelChunkBuilder;
import org.cloudburstmc.server.level.chunk.LevelChunkLoadTask;
import org.cloudburstmc.server.level.provider.leveldb.LevelDBKey;
import org.cloudburstmc.server.level.provider.leveldb.LevelDBStoredChunk;
import org.cloudburstmc.server.registry.CloudBlockRegistry;
import org.cloudburstmc.server.scheduler.BlockUpdateScheduler;
import org.cloudburstmc.server.utils.BlockUpdateEntry;
import org.iq80.leveldb.WriteBatch;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Reads and writes the {@code PENDING_TICKS} LevelDB record for a single chunk.
 */
@Log4j2
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class PendingTickSerializer {

    private static final String FIELD_CURRENT_TICK = "currentTick";
    private static final String FIELD_TICK_LIST = "tickList";
    private static final String FIELD_X = "x";
    private static final String FIELD_Y = "y";
    private static final String FIELD_Z = "z";
    private static final String FIELD_TIME = "time";
    private static final String FIELD_PRIORITY = "p";
    private static final int PRIORITY_OFFSET = TickPriority.NORMAL.ordinal();
    private static final String FIELD_BLOCK_STATE = "blockState";

    /**
     * Reads the chunk's scheduled ticks and schedules them again once the chunk is built.
     */
    public static void loadPendingTicks(LevelDBStoredChunk stored, LevelChunkBuilder builder) {
        byte[] value = stored.get(LevelDBKey.PENDING_TICKS);
        if (value == null) {
            return;
        }

        List<NbtMap> tickEntries = new ArrayList<>();
        int savedTick;
        try (ByteArrayInputStream bais = new ByteArrayInputStream(value);
             NBTInputStream in = NbtUtils.createReaderLE(bais)) {
            NbtMap root = (NbtMap) in.readTag();
            savedTick = root.getInt(FIELD_CURRENT_TICK);
            List<NbtMap> list = root.getList(FIELD_TICK_LIST, NbtType.COMPOUND);
            tickEntries.addAll(list);
        } catch (Exception e) {
            log.warn("Failed to load pending ticks for chunk ({}, {}): {}", builder.getX(), builder.getZ(), e.getMessage());
            return;
        }

        if (!tickEntries.isEmpty()) {
            builder.addLoadTask(new PendingTickLoadTask(tickEntries, savedTick));
        }
    }

    /**
     * Returns the chunk's scheduled ticks for {@link #savePendingTicks}, read while the chunk is captured so the ticks
     * always match the saved blocks. Returns null when the chunk's ticks were not restored into the scheduler yet, so
     * its stored record is kept.
     */
    public static @Nullable NbtMap capturePendingTicks(LevelChunk chunk) {
        CloudLevel level = (CloudLevel) chunk.getLevel();
        BlockUpdateScheduler blockScheduler = level.getBlockUpdateQueue();
        BlockUpdateScheduler liquidScheduler = level.getLiquidUpdateQueue();
        long chunkKey = LevelChunk.key(chunk.getX(), chunk.getZ());

        List<BlockUpdateEntry> blockEntries = blockScheduler.packAll(chunkKey);
        List<BlockUpdateEntry> liquidEntries = liquidScheduler.packAll(chunkKey);
        if (blockEntries == null && liquidEntries == null) {
            return null;
        }

        List<BlockUpdateEntry> entries = new ArrayList<>((blockEntries == null ? 0 : blockEntries.size()) + (liquidEntries == null ? 0 : liquidEntries.size()));
        if (blockEntries != null) {
            entries.addAll(blockEntries);
        }

        if (liquidEntries != null) {
            entries.addAll(liquidEntries);
        }

        entries.sort(BlockUpdateEntry.DRAIN_ORDER);
        long gameTime = level.getGameTime();
        List<NbtMap> tickList = new ArrayList<>(entries.size());
        for (BlockUpdateEntry entry : entries) {
            NbtMap blockState = BlockPalette.INSTANCE.getSerialized(entry.type.getDefaultState());
            NbtMap compound = NbtMap.builder()
                    .putInt(FIELD_X, entry.pos.getX())
                    .putInt(FIELD_Y, entry.pos.getY())
                    .putInt(FIELD_Z, entry.pos.getZ())
                    .putLong(FIELD_TIME, Math.max(0, entry.delay - gameTime))
                    .putInt(FIELD_PRIORITY, entry.priority.ordinal() - PRIORITY_OFFSET)
                    .putCompound(FIELD_BLOCK_STATE, blockState)
                    .build();
            tickList.add(compound);
        }

        return NbtMap.builder()
                .putInt(FIELD_CURRENT_TICK, 0)
                .putList(FIELD_TICK_LIST, NbtType.COMPOUND, tickList)
                .build();
    }

    /**
     * Writes ticks from {@link #capturePendingTicks} into the chunk's write batch, deleting the record when there are
     * none.
     *
     * @param ticks the captured ticks, or null to keep the stored record
     */
    public static void savePendingTicks(WriteBatch batch, int chunkX, int chunkZ, @Nullable NbtMap ticks) {
        if (ticks == null) {
            return;
        }

        byte[] dbKey = LevelDBKey.PENDING_TICKS.getKey(chunkX, chunkZ);
        if (ticks.getList(FIELD_TICK_LIST, NbtType.COMPOUND).isEmpty()) {
            batch.delete(dbKey);
            return;
        }

        byte[] value;
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream(); NBTOutputStream out = NbtUtils.createWriterLE(baos)) {
            out.writeTag(ticks);
            value = baos.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to serialize pending ticks for chunk (" + chunkX + ", " + chunkZ + ')', e);
        }

        batch.put(dbKey, value);
    }

    /**
     * Reads the ticks of a loading chunk. Each tick keeps the delay it had left when the chunk
     * was saved, and the chunk schedules it from the game time at which it finishes loading.
     *
     * @param tickEntries the saved ticks, in the order they run
     * @param savedTick   the tick their times count from
     */
    private record PendingTickLoadTask(List<NbtMap> tickEntries, int savedTick) implements LevelChunkLoadTask {
        @Override
        public boolean load(LevelChunk chunk) {
            CloudLevel level = (CloudLevel) chunk.getLevel();

            // Accept only ticks within the chunk's own column and within
            // the level's vertical build range. Entries outside this range
            // are corrupt or stale upgrade data and are discarded with a warning.
            int minX = chunk.getX() << 4;
            int maxX = minX + 15;
            int minZ = chunk.getZ() << 4;
            int maxZ = minZ + 15;
            int minY = level.getMinHeight();
            int maxY = level.getMaxHeight();

            List<BlockUpdateEntry> restored = new ArrayList<>(tickEntries.size());
            for (NbtMap entry : tickEntries) {
                try {
                    int x = entry.getInt(FIELD_X);
                    int y = entry.getInt(FIELD_Y);
                    int z = entry.getInt(FIELD_Z);
                    long delay = Math.max(0, entry.getLong(FIELD_TIME) - this.savedTick);
                    TickPriority priority = TickPriority.values()[Math.clamp(entry.getInt(FIELD_PRIORITY) + PRIORITY_OFFSET, 0,
                            TickPriority.values().length - 1)];

                    if (x < minX || x > maxX || z < minZ || z > maxZ || y < minY || y > maxY) {
                        log.warn("Discarding out-of-bounds pending tick at ({}, {}, {}) for chunk ({}, {})", x, y, z, chunk.getX(), chunk.getZ());
                        continue;
                    }

                    Vector3i pos = Vector3i.from(x, y, z);
                    NbtMap serializedState = entry.getCompound(FIELD_BLOCK_STATE);
                    BlockState state = BlockPalette.INSTANCE.getBlockState(serializedState);
                    if (state == null) {
                        log.warn("Discarding pending tick for unknown serialized block state {} at ({}, {}, {}) in world '{}' chunk ({}, {})",
                                serializedState, x, y, z, level.getName(), chunk.getX(), chunk.getZ());
                        continue;
                    }
                    restored.add(BlockUpdateEntry.ofRestored(pos, CloudBlockRegistry.get().baseType(state.getType()), delay, priority));
                } catch (Exception e) {
                    log.warn("Skipping malformed pending tick entry: {}", e.getMessage());
                }
            }

            if (!restored.isEmpty()) {
                chunk.setRestoredTicks(restored);
            }

            return false;
        }
    }
}
