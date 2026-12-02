package org.cloudburstmc.server.player.handler;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.event.player.FlightRequestSource;
import org.cloudburstmc.api.event.player.PlayerFlightRequestEvent;
import org.cloudburstmc.api.player.Ability;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.api.player.PlayerAbilities;

/**
 * Applies an authorized flight request after listeners have accepted it.
 */
@UtilityClass
public class FlightRequests {

    public static void apply(Player player, boolean requested, FlightRequestSource source) {
        PlayerAbilities abilities = player.getAbilities();
        PlayerFlightRequestEvent event = new PlayerFlightRequestEvent(player, abilities.get(Ability.FLYING), requested, source);
        player.getServer().getEventManager().fire(event);
        if (!event.cancellation().isCancelled()) {
            abilities.set(Ability.FLYING, requested);
        }

        abilities.update();
    }
}
