package org.cloudburstmc.server.item;

import org.cloudburstmc.api.component.ComponentType;
import org.cloudburstmc.api.entity.EntityType;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.server.entity.CloudEntity;
import org.cloudburstmc.server.registry.CloudEntityRegistry;

import java.util.function.Consumer;

/**
 * The entity an item places, such as a boat, a minecart or the mob of a spawn egg.
 *
 * @param type      the entity type
 * @param configure what is set on a new entity before it spawns
 */
public record SpawnsEntity(EntityType<?> type, Consumer<CloudEntity> configure) {

    /**
     * Binds the placed entity of an item type.
     */
    public static final ComponentType<SpawnsEntity> COMPONENT = ComponentType.of("cloudburst:spawns_entity", SpawnsEntity.class);

    public static SpawnsEntity of(EntityType<?> type) {
        return new SpawnsEntity(type, _ -> {
        });
    }

    /**
     * Creates the entity from the item's stored data, without spawning it.
     *
     * @param item     the placing item
     * @param location where the entity is created
     * @return the entity
     */
    public CloudEntity create(ItemStack item, Location location) {
        CloudEntity entity = CloudEntityRegistry.get().createFromItem(item, this.type, location);
        this.configure.accept(entity);
        return entity;
    }
}
