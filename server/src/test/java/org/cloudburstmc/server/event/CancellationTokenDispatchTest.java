package org.cloudburstmc.server.event;

import org.cloudburstmc.api.entity.LivingEntity;
import org.cloudburstmc.api.entity.vehicle.Vehicle;
import org.cloudburstmc.api.event.Cancellable;
import org.cloudburstmc.api.event.Event;
import org.cloudburstmc.api.event.EventPriority;
import org.cloudburstmc.api.event.Listener;
import org.cloudburstmc.api.event.server.CancellableServerEvent;
import org.cloudburstmc.api.event.server.ServerEvent;
import org.cloudburstmc.api.event.vehicle.VehicleExitEvent;
import org.cloudburstmc.api.plugin.PluginContainer;
import org.cloudburstmc.api.plugin.PluginManager;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class CancellationTokenDispatchTest {

    @Test
    void genericEventsExposeNoCancellationOperations() {
        assertFalse(Cancellable.class.isAssignableFrom(Event.class));
        assertTrue(Arrays.stream(Event.class.getMethods())
                .noneMatch(method -> method.getName().equals("isCancelled") || method.getName().equals("setCancelled")));
        ServerEvent notice = new ServerEvent() { };
        assertFalse(notice instanceof Cancellable);
        assertFalse(notice.isAsynchronous());
    }

    @Test
    void decisionTokensCanBeReversedWithoutLeakingBetweenEvents() {
        Notification first = new Notification();
        Notification second = new Notification();
        assertTrue(first.isAsynchronous());
        assertSame(first.cancellation(), first.cancellation());
        assertNotSame(first.cancellation(), second.cancellation());
        first.cancellation().cancel();
        assertTrue(first.cancellation().isCancelled());
        assertFalse(second.cancellation().isCancelled());
        first.cancellation().allow();
        assertFalse(first.cancellation().isCancelled());
    }

    @Test
    void mandatoryVehicleExitCannotBeCancelled() {
        Vehicle vehicle = InterfaceProxy.create(Vehicle.class);
        LivingEntity rider = InterfaceProxy.create(LivingEntity.class);
        VehicleExitEvent forced = new VehicleExitEvent(vehicle, rider, false);
        forced.cancellation().cancel();
        assertFalse(forced.isCancellable());
        assertFalse(forced.cancellation().canCancel());
        assertFalse(forced.cancellation().isCancelled());
        forced.cancellation().allow();
        assertFalse(forced.cancellation().isCancelled());
        assertSame(vehicle, forced.getVehicle());
        assertSame(rider, forced.getExited());
        VehicleExitEvent voluntary = new VehicleExitEvent(vehicle, rider);
        voluntary.cancellation().cancel();
        assertTrue(voluntary.cancellation().isCancelled());
        voluntary.cancellation().allow();
        assertFalse(voluntary.cancellation().isCancelled());
        assertThrows(NullPointerException.class, () -> new VehicleExitEvent(null, rider));
        assertThrows(NullPointerException.class, () -> new VehicleExitEvent(vehicle, null));
    }

    @Test
    void inheritancePriorityAndIgnoreCancelledObserveTheCurrentDecision() {
        PluginContainer plugin = InterfaceProxy.create(PluginContainer.class);
        PluginManager plugins = InterfaceProxy.create(PluginManager.class, Map.of("fromInstance", Optional.of(plugin)));
        CloudEventManager manager = new CloudEventManager(plugins);
        DecisionListeners listener = new DecisionListeners();
        manager.registerListeners(new Object(), listener);
        Notification event = new SpecializedNotification();
        manager.fire(event);
        assertEquals(List.of("cancel-base", "allow-subclass", "after-allow", "monitor-base"), listener.calls);
        assertFalse(event.cancellation().isCancelled());
    }

    @Test
    void ignoreCancelledDoesNotSkipGenericNoncancellableEvents() {
        PluginContainer plugin = InterfaceProxy.create(PluginContainer.class);
        PluginManager plugins = InterfaceProxy.create(PluginManager.class, Map.of("fromInstance", Optional.of(plugin)));
        CloudEventManager manager = new CloudEventManager(plugins);
        GenericListener listener = new GenericListener();
        manager.registerListeners(new Object(), listener);
        manager.fire(new ServerEvent() { });
        assertEquals(1, listener.calls);
    }

    private static class Notification extends CancellableServerEvent {

        Notification() {
            super(true);
        }
    }

    private static final class SpecializedNotification extends Notification { }

    private static final class DecisionListeners {

        private final List<String> calls = new ArrayList<>();

        @Listener(priority = EventPriority.LOWEST)
        private void cancel(ServerEvent event) {
            calls.add("cancel-base");
            ((Cancellable) event).cancellation().cancel();
        }

        @Listener(ignoreCancelled = true)
        private void skipped(Notification event) {
            calls.add("unexpected");
        }

        @Listener(priority = EventPriority.HIGH)
        private void allow(Notification event) {
            calls.add("allow-subclass");
            event.cancellation().allow();
        }

        @Listener(priority = EventPriority.HIGHEST, ignoreCancelled = true)
        private void afterAllow(Notification event) {
            calls.add("after-allow");
        }

        @Listener(priority = EventPriority.MONITOR)
        private void monitor(ServerEvent event) {
            calls.add("monitor-base");
        }
    }

    private static final class GenericListener {

        private int calls;

        @Listener(ignoreCancelled = true)
        private void notification(ServerEvent event) {
            calls++;
        }
    }
}
