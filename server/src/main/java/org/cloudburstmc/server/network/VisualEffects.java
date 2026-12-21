package org.cloudburstmc.server.network;

import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.server.diagnostics.ServerExceptionHandler;

import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/**
 * Notifies observers after animation and explosion effects are emitted.
 * Effects must be published on the server thread. Observers run synchronously and must not block.
 */
public final class VisualEffects {

    private final CopyOnWriteArrayList<Observer> observers = new CopyOnWriteArrayList<>();

    /**
     * Subscribes until the returned registration is closed. Closing it more than once is safe.
     *
     * @param observer the callbacks to receive emitted effects
     * @return the registration to close when the observer is no longer needed
     */
    public AutoCloseable subscribe(Observer observer) {
        Objects.requireNonNull(observer, "observer");
        this.observers.add(observer);
        AtomicBoolean subscribed = new AtomicBoolean(true);
        return () -> {
            if (subscribed.getAndSet(false)) {
                this.observers.remove(observer);
            }
        };
    }

    public void animation(Entity entity, String animation) {
        this.notifyObservers(observer -> observer.animation(entity, animation));
    }

    public void criticalHit(Entity entity) {
        this.notifyObservers(observer -> observer.criticalHit(entity));
    }

    public void explosion(Level level, Vector3f position) {
        this.notifyObservers(observer -> observer.explosion(level, position));
    }

    private void notifyObservers(Consumer<Observer> action) {
        for (Observer observer : this.observers) {
            try {
                action.accept(observer);
            } catch (RuntimeException failure) {
                ServerExceptionHandler.dispatch(Thread.currentThread(), failure);
            }
        }
    }

    public interface Observer {

        default void animation(Entity entity, String animation) {
        }

        default void criticalHit(Entity entity) {
        }

        default void explosion(Level level, Vector3f position) {
        }
    }
}
