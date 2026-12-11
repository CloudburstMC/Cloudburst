package org.cloudburstmc.server.item;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.component.ComponentType;
import org.cloudburstmc.api.entity.EntityType;

/**
 * What a filled bucket holds: the block it places, which is a liquid, a solid block or air, and
 * the mob it releases.
 *
 * @param block  the placed block, or air when the bucket only holds a mob
 * @param entity the released mob, if any
 */
public record BucketContents(BlockState block, @Nullable EntityType<?> entity) {

    /**
     * Binds the contents of a filled bucket item type.
     */
    public static final ComponentType<BucketContents> COMPONENT = ComponentType.of("cloudburst:bucket_contents", BucketContents.class);
}
