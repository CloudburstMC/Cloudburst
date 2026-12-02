package org.cloudburstmc.server.block.util;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.event.EventManager;
import org.cloudburstmc.api.event.entity.EntityInteractEvent;
import org.cloudburstmc.api.event.player.PlayerInteractAction;
import org.cloudburstmc.api.event.player.PlayerInteractEvent;
import org.cloudburstmc.api.player.Player;

/**
 * Fires the event for an entity physically touching a block, such as stepping or landing on it.
 */
@UtilityClass
public class PhysicalInteractions {

    /**
     * Returns true when no listener cancelled the interaction.
     */
    public static boolean allowed(Block block, Entity entity) {
        EventManager events = block.getLevel().getServer().getEventManager();
        if (entity instanceof Player player) {
            PlayerInteractEvent event = new PlayerInteractEvent(player, null, block, null, PlayerInteractAction.PHYSICAL);
            events.fire(event);
            return !event.cancellation().isCancelled();
        }

        EntityInteractEvent event = new EntityInteractEvent(entity, block);
        events.fire(event);
        return !event.cancellation().isCancelled();
    }
}
