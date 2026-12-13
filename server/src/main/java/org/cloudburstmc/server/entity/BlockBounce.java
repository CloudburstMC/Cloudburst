package org.cloudburstmc.server.entity;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockComponents;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.entity.HumanEntity;
import org.cloudburstmc.api.entity.LivingEntity;

@UtilityClass
public class BlockBounce {

    public static boolean isSuppressed(Entity entity) {
        return entity instanceof HumanEntity human && human.isSneaking();
    }

    public static float restitution(Block block, Entity entity) {
        if (isSuppressed(entity)) {
            return 0;
        }

        float restitution = block.requireComponent(BlockComponents.BOUNCE_RESTITUTION);
        if (!Float.isFinite(restitution) || restitution < 0 || restitution > 1) {
            throw new IllegalStateException("Bounce restitution must be between 0 and 1 for " + block.getState().getType());
        }

        return entity instanceof LivingEntity ? restitution : restitution * 0.8f;
    }

    public static float rebound(float incoming, float travelled, float gravity, float airDrag, float restitution) {
        if (incoming >= -gravity || restitution <= 0) {
            return 0;
        }

        float fraction = Math.clamp(travelled / incoming, 0f, 1f);
        float effectiveDrag = 1 + fraction * (airDrag - 1);
        return (fraction * gravity - incoming) * effectiveDrag * restitution;
    }
}
