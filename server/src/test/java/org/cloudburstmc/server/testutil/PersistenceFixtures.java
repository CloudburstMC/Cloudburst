package org.cloudburstmc.server.testutil;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.blockentity.BlockEntity;
import org.cloudburstmc.api.blockentity.BlockEntityType;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.entity.EntityType;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.level.chunk.CloudChunk;
import org.cloudburstmc.server.registry.CloudBlockEntityRegistry;
import org.cloudburstmc.server.registry.CloudEntityRegistry;

/**
 * Creates unspawned entities and detached block entities for persistence tests.
 */
@UtilityClass
public class PersistenceFixtures {

    private static boolean initialized;

    /**
     * Creates a block entity of the given type through the registry factory,
     * backed by a real chunk on a stub level.
     *
     * @param type     the block-entity type
     * @param position the position of the entity
     * @param <T>      the entity class
     * @return a real instance, constructed through the registered factory
     */
    public static <T extends BlockEntity> T blockEntity(BlockEntityType<T> type, Vector3i position) {
        ensureInitialized();
        CloudChunk chunk = new CloudChunk(position.getX() >> 4, position.getZ() >> 4, TestLevels.overworld());
        return CloudBlockEntityRegistry.get().newEntity(type, chunk, position);
    }

    /**
     * Creates an initialized entity in the shared test level without spawning it.
     *
     * @param type the entity type
     * @param <T>  the entity API type
     * @return the initialized, unspawned entity
     */
    public static <T extends Entity> T entity(EntityType<T> type) {
        CloudLevel level = HeadlessServer.level();
        level.getChunk(0, 0);

        return CloudEntityRegistry.get().create(type, Location.from(Vector3f.ZERO, level));
    }

    /**
     * Registers the test-only types and closes the shared registries exactly once,
     * so every test class can use this fixture alone, in any execution order.
     */
    public static synchronized void ensureInitialized() {
        if (initialized) {
            return;
        }

        BlockTestRegistry.ensureInitialized();

        CloudBlockEntityRegistry blockEntities = CloudBlockEntityRegistry.get();
        TestBlockEntities.registerAll(blockEntities);
        blockEntities.close();

        CloudEntityRegistry entities = CloudEntityRegistry.get();
        TestEntities.registerAll(entities);
        entities.close();

        initialized = true;
    }
}
