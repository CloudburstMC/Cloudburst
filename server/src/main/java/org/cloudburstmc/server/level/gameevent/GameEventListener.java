package org.cloudburstmc.server.level.gameevent;

import org.cloudburstmc.api.level.gameevent.GameEvent;
import org.cloudburstmc.api.level.gameevent.GameEventContext;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.server.level.CloudLevel;

/**
 * Receives the game events posted within its radius.
 */
public interface GameEventListener {

    /**
     * Returns where the listener is.
     *
     * @return the position source
     */
    PositionSource getListenerSource();

    /**
     * Returns the radius in blocks within which the listener hears game events.
     *
     * @return the radius
     */
    int getListenerRadius();

    /**
     * Handles a game event posted within the radius of the listener.
     *
     * @param level          the level of the event
     * @param event          the game event
     * @param context        what caused the event
     * @param sourcePosition where the event happened
     */
    void handleGameEvent(CloudLevel level, GameEvent event, GameEventContext context, Vector3f sourcePosition);

    /**
     * Returns when the listener is notified relative to the other listeners of the same event.
     *
     * @return the delivery mode
     */
    default DeliveryMode getDeliveryMode() {
        return DeliveryMode.UNSPECIFIED;
    }
}
