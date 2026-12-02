package org.cloudburstmc.server.player.handler;

import org.cloudburstmc.api.Server;
import org.cloudburstmc.api.event.EventManager;
import org.cloudburstmc.api.event.player.FlightRequestSource;
import org.cloudburstmc.api.event.player.PlayerFlightRequestEvent;
import org.cloudburstmc.api.player.Ability;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.api.player.PlayerAbilities;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;

class FlightRequestsTest {

    @Test
    void acceptedRequestsDispatchBeforeMutationAndSynchronizeOnceForBothSources() {
        for (FlightRequestSource source : FlightRequestSource.values()) {
            State state = new State();
            FlightRequests.apply(state.player, true, source);
            assertTrue(state.flying);
            assertEquals(List.of("event", "set:true", "update"), state.calls);
            assertSame(state.player, state.event.getPlayer());
            assertFalse(state.event.isFlying());
            assertTrue(state.event.isFlightRequested());
            assertEquals(source, state.event.getSource());
            assertFalse(state.event.isAsynchronous());
            state.calls.clear();
            FlightRequests.apply(state.player, false, source);
            assertFalse(state.flying);
            assertEquals(List.of("event", "set:false", "update"), state.calls);
            assertTrue(state.event.isFlying());
        }
    }

    @Test
    void cancellationResendsCurrentAbilitiesWithoutApplyingRequestedChange() {
        State state = new State();
        state.listener = event -> event.cancellation().cancel();
        FlightRequests.apply(state.player, true, FlightRequestSource.ABILITY_REQUEST);
        assertFalse(state.flying);
        assertEquals(List.of("event", "update"), state.calls);
    }

    @Test
    void cancelledCallbacksKeepTheirOwnAbilityChangesAndOriginalSnapshot() {
        State state = new State();
        state.listener = event -> {
            state.flying = true;
            event.cancellation().cancel();
        };
        FlightRequests.apply(state.player, false, FlightRequestSource.MOVEMENT_INPUT);
        assertTrue(state.flying);
        assertFalse(state.event.isFlying());
        assertEquals(List.of("event", "update"), state.calls);
    }

    @Test
    void duplicateRequestsStillReachListenersAndDoNotDisappearAsNoOps() {
        State state = new State();
        FlightRequests.apply(state.player, false, FlightRequestSource.MOVEMENT_INPUT);
        assertEquals(List.of("event", "set:false", "update"), state.calls);
    }

    private static final class State {

        boolean flying;
        final List<String> calls = new ArrayList<>();
        Consumer<PlayerFlightRequestEvent> listener = event -> { };
        PlayerFlightRequestEvent event;
        final Player player;

        State() {
            PlayerAbilities abilities = InterfaceProxy.create(PlayerAbilities.class, (proxy, method, args) -> {
                return switch (method.getName()) {
                    case "get" -> {
                        assertSame(Ability.FLYING, args[0]);
                        yield flying;
                    }
                    case "set" -> {
                        assertSame(Ability.FLYING, args[0]);
                        flying = (boolean) args[1];
                        calls.add("set:" + flying);
                        yield proxy;
                    }
                    case "update" -> { calls.add("update"); yield null; }
                    default -> throw new AssertionError(method);
                };
            });
            EventManager events = InterfaceProxy.create(EventManager.class, (proxy, method, args) -> {
                assertEquals("fire", method.getName());
                event = (PlayerFlightRequestEvent) args[0];
                calls.add("event");
                listener.accept(event);
                return null;
            });
            Server server = InterfaceProxy.create(Server.class, Map.of("getEventManager", events));
            player = InterfaceProxy.create(Player.class, Map.of("getServer", server, "getAbilities", abilities));
        }
    }
}
