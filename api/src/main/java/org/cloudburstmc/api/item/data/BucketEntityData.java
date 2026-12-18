package org.cloudburstmc.api.item.data;

/**
 * Entity state retained by a bucket.
 *
 * @param health       captured entity health
 * @param invulnerable whether the captured entity is invulnerable
 * @param hasAI        whether the captured entity has AI
 * @param baby         whether the captured entity is a baby
 */
public record BucketEntityData(float health, boolean invulnerable, boolean hasAI, boolean baby) {
}
