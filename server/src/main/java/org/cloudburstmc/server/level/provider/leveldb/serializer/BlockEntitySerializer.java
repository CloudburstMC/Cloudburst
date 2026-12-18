package org.cloudburstmc.server.level.provider.leveldb.serializer;

import lombok.extern.log4j.Log4j2;
import org.cloudburstmc.api.blockentity.BlockEntityType;
import org.cloudburstmc.api.registry.RegistryException;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.nbt.NBTInputStream;
import org.cloudburstmc.nbt.NBTOutputStream;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtUtils;
import org.cloudburstmc.server.blockentity.BaseBlockEntity;
import org.cloudburstmc.server.level.chunk.LevelChunk;
import org.cloudburstmc.server.level.chunk.LevelChunkBuilder;
import org.cloudburstmc.server.level.chunk.LevelChunkLoadTask;
import org.cloudburstmc.server.level.provider.leveldb.LevelDBKey;
import org.cloudburstmc.server.level.provider.leveldb.LevelDBStoredChunk;
import org.cloudburstmc.server.registry.CloudBlockEntityRegistry;
import org.iq80.leveldb.WriteBatch;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Reads and writes the {@code BLOCK_ENTITIES} record of a chunk.
 */
@Log4j2
public class BlockEntitySerializer {

    /**
     * Reads the chunk's block entity tags and creates the block entities once the chunk is built.
     */
    public static void loadBlockEntities(LevelDBStoredChunk stored, LevelChunkBuilder builder) {
        byte[] value = stored.get(LevelDBKey.BLOCK_ENTITIES);
        if (value == null) {
            return;
        }

        List<NbtMap> blockEntityTags = new ArrayList<>();
        try (ByteArrayInputStream stream = new ByteArrayInputStream(value); NBTInputStream nbtInputStream = NbtUtils.createReaderLE(stream)) {
            while (stream.available() > 0) {
                blockEntityTags.add((NbtMap) nbtInputStream.readTag());
            }
        } catch (IOException e) {
            throw new RuntimeException(e);
        }

        builder.addLoadTask(new BlockEntityLoadTask(blockEntityTags));
    }

    /**
     * Returns the tags of the chunk's block entities for {@link #saveBlockEntities}.
     */
    public static List<NbtMap> captureBlockEntities(LevelChunk chunk) {
        Set<BaseBlockEntity> entities = chunk.getBlockEntities();
        List<NbtMap> tags = new ArrayList<>(entities.size());
        for (BaseBlockEntity entity : entities) {
            tags.add(entity.getServerTag());
        }
        return tags;
    }

    /**
     * Writes tags from {@link #captureBlockEntities} into the chunk's write batch, deleting the record when there are
     * none.
     */
    public static void saveBlockEntities(WriteBatch db, int chunkX, int chunkZ, List<NbtMap> tags) {
        byte[] key = LevelDBKey.BLOCK_ENTITIES.getKey(chunkX, chunkZ);
        if (tags.isEmpty()) {
            db.delete(key);
            return;
        }

        byte[] value;
        try (ByteArrayOutputStream stream = new ByteArrayOutputStream(); NBTOutputStream nbtOutputStream = NbtUtils.createWriterLE(stream)) {
            for (NbtMap tag : tags) {
                nbtOutputStream.writeTag(tag);
            }
            value = stream.toByteArray();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        db.put(key, value);
    }

    private record BlockEntityLoadTask(List<NbtMap> blockEntityTags) implements LevelChunkLoadTask {
        private static final CloudBlockEntityRegistry REGISTRY = CloudBlockEntityRegistry.get();

        @Override
        public boolean load(LevelChunk chunk) {
            boolean dirty = false;
            for (NbtMap tag : blockEntityTags) {
                if (tag != null) {
                    if (!tag.containsKey("id")) {
                        dirty = true;
                        continue;
                    }

                    Vector3i position = Vector3i.from(tag.getInt("x"), tag.getInt("y"), tag.getInt("z"));
                    if ((position.getX() >> 4) != chunk.getX() || ((position.getZ() >> 4) != chunk.getZ())) {
                        log.warn("Skipping block entity {} stored in chunk {},{} but positioned at {}", tag.getString("id"), chunk.getX(), chunk.getZ(), position);
                        dirty = true;
                        continue;
                    }

                    try {
                        BlockEntityType<?> type = REGISTRY.getBlockEntityType(tag.getString("id"));
                        BaseBlockEntity blockEntity = (BaseBlockEntity) REGISTRY.newEntity(type, chunk, position);
                        if (blockEntity == null) {
                            dirty = true;
                            continue;
                        }
                        blockEntity.loadAdditionalData(tag);
                    } catch (RegistryException e) {
                        log.warn("Skipping unknown block entity {} in chunk {},{}", tag.getString("id"), chunk.getX(), chunk.getZ());
                        dirty = true;
                    }
                }
            }

            return dirty;
        }
    }
}
