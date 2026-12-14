package org.cloudburstmc.api.entity.component;

import org.cloudburstmc.api.entity.Mob;
import org.cloudburstmc.api.event.entity.CreatureSpawnReason;
import org.cloudburstmc.api.item.ItemStack;

/**
 * Resolves a mob's initial main-hand item before its spawn event.
 */
@FunctionalInterface
public interface SpawnMainHandHandler {

    /**
     * Returns an initial item for an empty main hand without modifying the mob.
     * This is not called when restoring a saved entity.
     *
     * @param mob    mob about to spawn
     * @param reason reason for the spawn
     * @return initial item, or {@link ItemStack#EMPTY} to leave the hand empty
     */
    ItemStack execute(Mob mob, CreatureSpawnReason reason);
}
