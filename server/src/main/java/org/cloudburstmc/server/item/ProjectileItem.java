package org.cloudburstmc.server.item;

import org.cloudburstmc.api.component.ComponentType;
import org.cloudburstmc.api.entity.EntityType;
import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.entity.projectile.*;
import org.cloudburstmc.api.item.ItemDataComponents;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.potion.PotionTypes;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.server.entity.projectile.EntityFireworkRocket;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.registry.CloudEntityRegistry;

@FunctionalInterface
public interface ProjectileItem {

    /**
     * Binds the projectile of an item type.
     */
    ComponentType<ProjectileItem> COMPONENT = ComponentType.of("cloudburst:projectile_item", ProjectileItem.class);

    /**
     * Shoots an arrow that carries the item and can be picked up.
     */
    ProjectileItem ARROW = (level, position, item) -> {
        Arrow arrow = create(EntityTypes.ARROW, level, position);
        arrow.setItemStack(item.withCount(1));
        arrow.setPickupStatus(ArrowPickupStatus.ALLOWED);
        return arrow;
    };

    /**
     * Shoots an egg carrying the dispensed item's climate variant.
     */
    ProjectileItem EGG = (level, position, item) -> {
        Egg egg = create(EntityTypes.EGG, level, position);
        egg.setItemStack(item);
        return egg;
    };

    /**
     * Shoots a rocket that flies along its motion.
     */
    ProjectileItem FIREWORK_ROCKET = (level, position, item) -> {
        FireworkRocket rocket = create(EntityTypes.FIREWORK_ROCKET, level, position);
        rocket.setFireworkData(item.get(ItemDataComponents.FIREWORK_DATA));
        ((EntityFireworkRocket) rocket).setShotAtAngle(true);
        return rocket;
    };

    /**
     * Creates the projectile at a point.
     *
     * @param level    the level
     * @param position where the projectile starts
     * @param item     the shot item
     * @return the projectile, not yet spawned
     */
    Projectile create(CloudLevel level, Vector3f position, ItemStack item);

    /**
     * Shoots a plain projectile of a type.
     *
     * @param type the projectile type
     * @return the projectile item
     */
    static ProjectileItem of(EntityType<? extends Projectile> type) {
        return (level, position, item) -> create(type, level, position);
    }

    /**
     * Shoots a thrown potion with the item's potion.
     *
     * @param type the thrown potion type
     * @return the projectile item
     */
    static ProjectileItem potion(EntityType<? extends ThrownPotion> type) {
        return (level, position, item) -> {
            ThrownPotion potion = create(type, level, position);
            potion.setPotionType(item.getOrDefault(ItemDataComponents.POTION_TYPE, PotionTypes.WATER));
            return potion;
        };
    }

    private static <T extends Projectile> T create(EntityType<T> type, CloudLevel level, Vector3f position) {
        return CloudEntityRegistry.get().create(type, Location.from(position, level));
    }
}
