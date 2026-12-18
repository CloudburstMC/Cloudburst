package org.cloudburstmc.server.level.provider.leveldb.serializer;

import lombok.extern.log4j.Log4j2;
import org.cloudburstmc.api.entity.EntityType;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.registry.RegistryException;
import org.cloudburstmc.api.util.Identifier;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.nbt.*;
import org.cloudburstmc.server.entity.CloudEntity;
import org.cloudburstmc.server.level.chunk.LevelChunk;
import org.cloudburstmc.server.level.chunk.LevelChunkBuilder;
import org.cloudburstmc.server.level.chunk.LevelChunkLoadTask;
import org.cloudburstmc.server.level.provider.leveldb.LevelDBKey;
import org.cloudburstmc.server.level.provider.leveldb.LevelDBStoredChunk;
import org.cloudburstmc.server.registry.CloudEntityRegistry;
import org.iq80.leveldb.WriteBatch;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Reads and writes the {@code ENTITIES} record of a chunk.
 */
@Log4j2
public class EntitySerializer {

    /**
     * Reads the chunk's entity tags and spawns the entities once the chunk is built.
     */
    public static void loadEntities(LevelDBStoredChunk stored, LevelChunkBuilder builder) {
        byte[] value = stored.get(LevelDBKey.ENTITIES);
        if (value == null) {
            return;
        }

        List<NbtMap> entityTags = new ArrayList<>();
        try (ByteArrayInputStream stream = new ByteArrayInputStream(value); NBTInputStream nbtInputStream = NbtUtils.createReaderLE(stream)) {
            while (stream.available() > 0) {
                entityTags.add((NbtMap) nbtInputStream.readTag());
            }
        } catch (IOException e) {
            throw new RuntimeException(e);
        }

        builder.addLoadTask(new EntityLoadTask(entityTags));
    }

    /**
     * Returns where a stored entity is, or null when its position or rotation is invalid or outside the chunk.
     */
    private static Location getLocation(NbtMap tag, LevelChunk chunk) {
        List<Float> pos = tag.getList("Pos", NbtType.FLOAT);
        if (pos == null || pos.size() < 3) {
            log.warn("Skipping entity with invalid position in chunk {},{}", chunk.getX(), chunk.getZ());
            return null;
        }

        Vector3f position = Vector3f.from(pos.get(0), pos.get(1), pos.get(2));
        List<Float> rotation = tag.getList("Rotation", NbtType.FLOAT);

        if (rotation == null || rotation.size() < 2) {
            log.warn("Skipping entity with invalid rotation in chunk {},{} at {}", chunk.getX(), chunk.getZ(), position);
            return null;
        }

        float yaw = rotation.get(0);
        float pitch = rotation.get(1);

        int entityChunkX = position.getFloorX() >> 4;
        int entityChunkZ = position.getFloorZ() >> 4;
        if (entityChunkX != chunk.getX() || entityChunkZ != chunk.getZ()) {
            String identifier = tag.containsKey("identifier") ? tag.getString("identifier") : "unknown";
            log.warn("Skipping entity {} stored in chunk {},{} but positioned in chunk {},{} at {}",
                    identifier, chunk.getX(), chunk.getZ(), entityChunkX, entityChunkZ, position);
            return null;
        }

        return Location.from(position, yaw, pitch, chunk.getLevel());
    }

    /**
     * Returns the tags of the chunk's saved entities for {@link #saveEntities}.
     */
    public static List<NbtMap> captureEntities(LevelChunk chunk) {
        Set<CloudEntity> entities = chunk.getEntities();
        List<NbtMap> tags = new ArrayList<>(entities.size());
        for (CloudEntity entity : entities) {
            if (entity.shouldSave()) {
                NbtMapBuilder tag = NbtMap.builder();
                entity.saveAdditionalData(tag);
                tags.add(tag.build());
            }
        }
        return tags;
    }

    /**
     * Writes tags from {@link #captureEntities} into the chunk's write batch, deleting the record when there are none.
     */
    public static void saveEntities(WriteBatch db, int chunkX, int chunkZ, List<NbtMap> tags) {
        byte[] key = LevelDBKey.ENTITIES.getKey(chunkX, chunkZ);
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

    private record EntityLoadTask(List<NbtMap> entityTags) implements LevelChunkLoadTask {
        @Override
        public boolean load(LevelChunk chunk) {
            boolean dirty = false;
            for (NbtMap entityTag : entityTags) {
                try {
                    if (!entityTag.containsKey("identifier")) {
                        dirty = true;
                        continue;
                    }

                    Location location = getLocation(entityTag, chunk);
                    if (location == null) {
                        dirty = true;
                        continue;
                    }

                    Identifier identifier = Identifier.parse(entityTag.getString("identifier"));
                    CloudEntityRegistry registry = CloudEntityRegistry.get();
                    EntityType<?> type = registry.resolveSavedType(identifier);

                    try {
                        CloudEntity entity = (CloudEntity) registry.create(type, location);
                        if (entity != null && entity.shouldSave()) {
                            entity.loadAdditionalData(entityTag);
                            entity.restoreFromStorage();
                        } else {
                            dirty = true;
                        }
                    } catch (RegistryException e) {
                        dirty = true;
                    }
                } catch (UnsupportedOperationException failure) {
                    throw failure;
                } catch (Exception e) {
                    log.warn("Skipping invalid entity data in chunk {},{}: {}", chunk.getX(), chunk.getZ(), e.toString());
                    log.debug("Invalid entity data", e);
                    dirty = true;
                }
            }
            return dirty;
        }
    }
}
