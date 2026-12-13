package org.cloudburstmc.server.block.component;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.component.FallOnBlockHandler;
import org.cloudburstmc.server.entity.BlockBounce;
import org.cloudburstmc.server.entity.CloudEntity;

@UtilityClass
public class SlimeBlockHandlers {

    public static final FallOnBlockHandler ON_FALL_ON = (block, entity, fallDistance) -> {
        if (BlockBounce.isSuppressed(entity)) {
            ((CloudEntity) entity).applyFallDamage(fallDistance);
        }
    };
}
