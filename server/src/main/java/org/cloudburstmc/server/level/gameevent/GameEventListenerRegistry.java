package org.cloudburstmc.server.level.gameevent;

import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.server.level.CloudLevel;

import java.util.*;

/**
 * The game event listeners of one chunk section, in registration order. Listeners registered or
 * unregistered while the section is being visited take effect once the visit ends.
 */
public class GameEventListenerRegistry {

    private final List<GameEventListener> listeners = new ArrayList<>();
    private final Set<GameEventListener> listenersToRemove = new HashSet<>();
    private final List<GameEventListener> listenersToAdd = new ArrayList<>();
    private final Runnable onEmpty;
    private boolean processing;

    /**
     * Creates an empty registry.
     *
     * @param onEmpty run when the last listener is unregistered
     */
    public GameEventListenerRegistry(Runnable onEmpty) {
        this.onEmpty = onEmpty;
    }

    public boolean isEmpty() {
        return this.listeners.isEmpty();
    }

    public void register(GameEventListener listener) {
        if (this.processing) {
            this.listenersToAdd.add(listener);
        } else {
            this.listeners.add(listener);
        }
    }

    public void unregister(GameEventListener listener) {
        if (this.processing) {
            this.listenersToRemove.add(listener);
        } else {
            this.listeners.remove(listener);
        }

        if (this.listeners.isEmpty()) {
            this.onEmpty.run();
        }
    }

    /**
     * Visits the listeners whose radius reaches a game event.
     *
     * @param level          the level of the event
     * @param sourcePosition where the event happened
     * @param visitor        receives each listener in range with its position
     */
    public void visitInRangeListeners(CloudLevel level, Vector3f sourcePosition, ListenerVisitor visitor) {
        this.processing = true;
        try {
            Iterator<GameEventListener> iterator = this.listeners.iterator();
            while (iterator.hasNext()) {
                GameEventListener listener = iterator.next();
                if (this.listenersToRemove.remove(listener)) {
                    iterator.remove();
                    continue;
                }

                postablePosition(level, sourcePosition, listener).ifPresent(position -> visitor.visit(listener, position));
            }
        } finally {
            this.processing = false;
        }

        if (!this.listenersToAdd.isEmpty()) {
            this.listeners.addAll(this.listenersToAdd);
            this.listenersToAdd.clear();
        }

        if (!this.listenersToRemove.isEmpty()) {
            this.listeners.removeAll(this.listenersToRemove);
            this.listenersToRemove.clear();
        }
    }

    private static Optional<Vector3f> postablePosition(CloudLevel level, Vector3f sourcePosition, GameEventListener listener) {
        Optional<Vector3f> position = listener.getListenerSource().getPosition(level);
        if (position.isEmpty()) {
            return Optional.empty();
        }

        Vector3f listenerPosition = position.get();
        double dx = listenerPosition.getFloorX() - sourcePosition.getFloorX();
        double dy = listenerPosition.getFloorY() - sourcePosition.getFloorY();
        double dz = listenerPosition.getFloorZ() - sourcePosition.getFloorZ();
        int radius = listener.getListenerRadius();
        return dx * dx + dy * dy + dz * dz > radius * radius ? Optional.empty() : position;
    }

    /**
     * Receives a listener that a game event reaches.
     */
    @FunctionalInterface
    public interface ListenerVisitor {

        /**
         * @param listener the listener
         * @param position the position of the listener
         */
        void visit(GameEventListener listener, Vector3f position);
    }
}
