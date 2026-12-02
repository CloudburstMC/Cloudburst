package org.cloudburstmc.server.player;

import org.cloudburstmc.api.entity.RegainReason;
import org.cloudburstmc.api.level.Difficulty;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.level.gamerule.GameRules;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.server.level.gamerule.CloudGameRules;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PeacefulRecoveryTest {

    @Test
    void restoresFoodTwiceAndOtherResourcesOncePerSecond() {
        State state = new State();
        for (int age = 1; age <= 40; age++) {
            PeacefulRecovery.tick(state.player, age, state.difficulty);
        }

        assertEquals(12.0f, state.health);
        assertEquals(7.0f, state.saturation);
        assertEquals(14, state.food);
        assertEquals(List.of("food", "heal", "saturation", "food", "food", "heal", "saturation", "food"), state.events);
    }

    @Test
    void respectsDifficultyAndNaturalRegenerationRule() {
        for (Difficulty difficulty : Difficulty.values()) {
            State state = new State();
            state.difficulty = difficulty;
            PeacefulRecovery.tick(state.player, 20, state.difficulty);
            assertEquals(difficulty == Difficulty.PEACEFUL ? 3 : 0, state.events.size());
        }

        State disabled = new State();
        disabled.rules.set(GameRules.NATURAL_REGENERATION, false);
        PeacefulRecovery.tick(disabled.player, 20, disabled.difficulty);
        assertTrue(disabled.events.isEmpty());
    }

    @Test
    void fullResourcesDoNotFireEventsAndCancelledHealingDoesNotPreventFoodRecovery() {
        State full = new State();
        full.health = full.saturation = full.food = 20;
        PeacefulRecovery.tick(full.player, 20, full.difficulty);
        assertTrue(full.events.isEmpty());

        State cancelled = new State();
        cancelled.cancelHealing = true;
        PeacefulRecovery.tick(cancelled.player, 20, cancelled.difficulty);
        assertEquals(10.0f, cancelled.health);
        assertEquals(6.0f, cancelled.saturation);
        assertEquals(11, cancelled.food);
        assertEquals(List.of("heal", "saturation", "food"), cancelled.events);
    }

    @Test
    void eventCallbacksAreObservedByLaterResourceUpdates() {
        State state = new State();
        state.afterHeal = () -> { state.saturation = 20; state.food = 20; };
        PeacefulRecovery.tick(state.player, 20, state.difficulty);
        assertEquals(List.of("heal"), state.events);
    }

    private static final class State {

        float health = 10;
        float saturation = 5;
        int food = 10;
        boolean cancelHealing;
        Difficulty difficulty = Difficulty.PEACEFUL;
        Runnable afterHeal = () -> { };
        final List<String> events = new ArrayList<>();
        final CloudGameRules rules = new CloudGameRules();
        final Player player;

        State() {
            rules.set(GameRules.NATURAL_REGENERATION, true);
            Level level = InterfaceProxy.create(Level.class, Map.of("getGameRules", rules));
            player = InterfaceProxy.create(Player.class, (proxy, method, arguments) -> switch (method.getName()) {
                case "getLevel" -> level;
                case "getHealth" -> health;
                case "getMaxHealth" -> 20;
                case "getFoodLevel" -> food;
                case "getSaturation" -> saturation;
                case "heal" -> {
                    assertEquals(RegainReason.REGEN, arguments[1]);
                    events.add("heal");
                    if (!cancelHealing) {
                        health += (float) arguments[0];
                    }

                    afterHeal.run();
                    yield null;
                }
                case "setSaturation" -> { events.add("saturation"); saturation = (float) arguments[0]; yield null; }
                case "setFoodLevel" -> { events.add("food"); food = (int) arguments[0]; yield null; }
                default -> throw new AssertionError("Unexpected player API call: " + method);
            });
        }
    }
}
