package org.cloudburstmc.api.entity.hostile;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.entity.LivingEntity;
import org.cloudburstmc.api.entity.projectile.IceBall;

/**
 * A cold-adapted zombie whose melee attacks apply freezing.
 */
public interface Frostbite extends Zombie {

    /**
     * Throws an ice ball toward a visible target within sixteen blocks.
     *
     * @param target the intended living target in the same level
     * @return the launched projectile, or {@code null} when the throw cannot occur
     */
    @Nullable
    IceBall throwIceBall(LivingEntity target);
}
