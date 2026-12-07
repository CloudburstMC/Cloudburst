package org.cloudburstmc.server.level.gameevent;

import org.cloudburstmc.api.event.level.GenericGameEvent;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.level.gameevent.GameEvent;
import org.cloudburstmc.api.level.gameevent.GameEventContext;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.level.chunk.CloudChunk;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Posts game events to the listeners of the loaded chunk sections around them.
 */
public class GameEventDispatcher {

    private final CloudLevel level;

    public GameEventDispatcher(CloudLevel level) {
        this.level = level;
    }

    /**
     * Notifies every listener whose radius reaches a game event. Listeners that ask for it are
     * notified after the others, nearest first.
     *
     * @param event    the game event
     * @param position where the event happened
     * @param context  what caused the event
     */
    public void post(GameEvent event, Vector3f position, GameEventContext context) {
        GenericGameEvent apiEvent = new GenericGameEvent(event, Location.from(position.floor().toInt(), this.level), context.sourceEntity(), event.getRange());
        this.level.getServer().getEventManager().fire(apiEvent);
        if (apiEvent.cancellation().isCancelled()) {
            return;
        }

        int radius = apiEvent.getRadius();
        int centerX = position.getFloorX();
        int centerY = position.getFloorY();
        int centerZ = position.getFloorZ();
        int minSectionX = (centerX - radius) >> 4;
        int minSectionY = (centerY - radius) >> 4;
        int minSectionZ = (centerZ - radius) >> 4;
        int maxSectionX = (centerX + radius) >> 4;
        int maxSectionY = (centerY + radius) >> 4;
        int maxSectionZ = (centerZ + radius) >> 4;

        List<ListenerInfo> byDistance = new ArrayList<>();
        GameEventListenerRegistry.ListenerVisitor visitor = (listener, listenerPosition) -> {
            if (listener.getDeliveryMode() == DeliveryMode.BY_DISTANCE) {
                byDistance.add(new ListenerInfo(listener, position.distanceSquared(listenerPosition)));
            } else {
                listener.handleGameEvent(this.level, event, context, position);
            }
        };

        for (int chunkX = minSectionX; chunkX <= maxSectionX; chunkX++) {
            for (int chunkZ = minSectionZ; chunkZ <= maxSectionZ; chunkZ++) {
                CloudChunk chunk = this.level.getLoadedChunk(chunkX, chunkZ);
                if (chunk == null) {
                    continue;
                }

                for (int sectionY = minSectionY; sectionY <= maxSectionY; sectionY++) {
                    GameEventListenerRegistry registry = chunk.getGameEventListeners(sectionY);
                    if (registry != null) {
                        registry.visitInRangeListeners(this.level, position, visitor);
                    }
                }
            }
        }

        if (!byDistance.isEmpty()) {
            Collections.sort(byDistance);
            for (ListenerInfo info : byDistance) {
                info.listener().handleGameEvent(this.level, event, context, position);
            }
        }
    }

    private record ListenerInfo(GameEventListener listener, double distanceSquared) implements Comparable<ListenerInfo> {

        @Override
        public int compareTo(ListenerInfo other) {
            return Double.compare(this.distanceSquared, other.distanceSquared);
        }
    }
}
