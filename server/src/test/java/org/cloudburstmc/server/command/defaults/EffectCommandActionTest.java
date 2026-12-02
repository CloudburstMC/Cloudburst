package org.cloudburstmc.server.command.defaults;

import net.kyori.adventure.text.Component;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.event.entity.PotionEffectCause;
import org.cloudburstmc.api.potion.EffectType;
import org.cloudburstmc.api.potion.EffectTypes;
import org.cloudburstmc.api.potion.PotionEffect;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class EffectCommandActionTest {

    @Test
    void clearUsesCommandCauseAndKeepsSuccessFeedbackWhenTheMutationIsCancelled() {
        RecordingTarget target = new RecordingTarget();
        target.effects.add(EffectTypes.SPEED);
        target.cancelled = true;

        EffectCommandAction.Feedback feedback = new EffectCommandAction.Clear().execute(target);
        assertEquals(PotionEffectCause.COMMAND, target.cause);
        assertTrue(target.effects.contains(EffectTypes.SPEED));
        assertEquals(EffectCommandAction.Delivery.DIRECT, feedback.delivery());
        assertEquals(Component.translatable("commands.effect.success.removed.all", Component.text("Target")), feedback.message());
        assertEquals(List.of("clear", "name"), target.calls);
    }

    @Test
    void missingRequestedEffectDistinguishesNoEffectsFromOtherEffectsWithoutMutation() {
        RecordingTarget empty = new RecordingTarget();
        RecordingTarget other = new RecordingTarget();
        other.effects.add(EffectTypes.SLOWNESS);
        EffectCommandAction action = new EffectCommandAction.Remove(EffectTypes.SPEED);

        assertEquals(Component.translatable("commands.effect.failure.notActive.all", Component.text("Target")),
                action.execute(empty).message());
        assertEquals(Component.translatable("commands.effect.failure.notActive",
                        Component.text("minecraft:speed"), Component.text("Target")),
                action.execute(other).message());
        assertEquals(List.of("has", "hasAny", "name"), empty.calls);
        assertEquals(List.of("has", "hasAny", "name"), other.calls);
        assertNull(empty.cause);
        assertNull(other.cause);
    }

    @Test
    void zeroDurationSelectsRemovalAndCancelledRemovalStillReportsTheOriginalSuccess() {
        RecordingTarget target = new RecordingTarget();
        target.effects.add(EffectTypes.SPEED);
        target.cancelled = true;
        EffectCommandAction action = EffectCommandAction.forEffect(new PotionEffect(EffectTypes.SPEED, 0, 3), null);

        assertInstanceOf(EffectCommandAction.Remove.class, action);
        EffectCommandAction.Feedback feedback = action.execute(target);
        assertEquals(EffectTypes.SPEED, target.removed);
        assertEquals(PotionEffectCause.COMMAND, target.cause);
        assertEquals(Set.of(EffectTypes.SPEED), target.effects);
        assertEquals(EffectCommandAction.Delivery.DIRECT, feedback.delivery());
        assertEquals(Component.translatable("commands.effect.success.removed",
                        Component.text("minecraft:speed"), Component.text("Target")),
                feedback.message());
        assertEquals(List.of("has", "remove", "name"), target.calls);
    }

    @Test
    void applicationPassesExactSourceAndSettingsAndBroadcastsEvenWhenCancelled() {
        RecordingTarget target = new RecordingTarget();
        target.cancelled = true;
        Entity source = InterfaceProxy.create(Entity.class);
        PotionEffect effect = new PotionEffect(EffectTypes.SPEED, 41, 255, false, false);
        EffectCommandAction.Feedback feedback = EffectCommandAction.forEffect(effect, source).execute(target);

        assertSame(effect, target.applied);
        assertSame(source, target.source);
        assertEquals(PotionEffectCause.COMMAND, target.cause);
        assertTrue(target.effects.isEmpty());
        assertEquals(EffectCommandAction.Delivery.BROADCAST, feedback.delivery());
        assertEquals(Component.translatable("commands.effect.success", Component.text("speed"), Component.text(255),
                Component.text("Target"), Component.text(2)), feedback.message());
        assertEquals(List.of("apply", "name"), target.calls);
    }

    @Test
    void instantEffectsKeepTheirExistingTickBasedFeedbackAndConsoleSourceIsNull() {
        RecordingTarget target = new RecordingTarget();
        PotionEffect effect = EffectCommand.commandEffect(EffectTypes.INSTANT_HEALTH, 7, null, true);
        EffectCommandAction.Feedback feedback = EffectCommandAction.forEffect(effect, null).execute(target);

        assertNull(target.source);
        assertSame(effect, target.applied);
        assertEquals(7, target.applied.getDuration());
        assertEquals(Component.translatable("commands.effect.success", Component.text("instant_health"), Component.text(0),
                Component.text("Target"), Component.text(0)), feedback.message());
    }

    @Test
    void deliveryPreservesTargetOrderAndUsesExactlyOneChannelAfterEachMutation() {
        List<String> order = new ArrayList<>();
        RecordingTarget first = new RecordingTarget(order, "First");
        RecordingTarget second = new RecordingTarget(order, "Second");
        for (RecordingTarget target : List.of(first, second)) {
            new EffectCommandAction.Clear().execute(target).deliver(
                    _ -> order.add("direct"), _ -> fail("Clear must not broadcast"));
        }

        assertEquals(List.of("clear", "name", "direct", "clear", "name", "direct"), order);

        order.clear();
        new EffectCommandAction.Apply(new PotionEffect(EffectTypes.SPEED, 20, 0), null).execute(first).deliver(
                _ -> fail("Apply must use the command broadcaster"), _ -> order.add("broadcast"));
        assertEquals(List.of("apply", "name", "broadcast"), order);
    }

    @Test
    void feedbackReadsTheTargetNameAfterMutationCallbacks() {
        RecordingTarget target = new RecordingTarget();
        target.renameOnMutation = true;

        assertEquals(Component.translatable("commands.effect.success.removed.all", Component.text("Renamed")),
                new EffectCommandAction.Clear().execute(target).message());
    }

    private static final class RecordingTarget implements EffectCommandAction.Target {

        private final List<String> calls;
        private final Set<EffectType> effects = new HashSet<>();
        private String name;
        private boolean cancelled;
        private boolean renameOnMutation;
        private PotionEffectCause cause;
        private EffectType removed;
        private PotionEffect applied;
        private Entity source;

        private RecordingTarget() {
            this(new ArrayList<>(), "Target");
        }

        private RecordingTarget(List<String> calls, String name) {
            this.calls = calls;
            this.name = name;
        }

        @Override
        public String name() {
            this.calls.add("name");
            return this.name;
        }

        @Override
        public boolean has(EffectType type) {
            this.calls.add("has");
            return this.effects.contains(type);
        }

        @Override
        public boolean hasAny() {
            this.calls.add("hasAny");
            return !this.effects.isEmpty();
        }

        @Override
        public boolean clear(PotionEffectCause cause) {
            this.calls.add("clear");
            this.cause = cause;
            if (this.renameOnMutation) {
                this.name = "Renamed";
            }

            if (this.cancelled) {
                return false;
            }

            this.effects.clear();
            return true;
        }

        @Override
        public boolean remove(EffectType type, PotionEffectCause cause) {
            this.calls.add("remove");
            this.cause = cause;
            this.removed = type;
            return !this.cancelled && this.effects.remove(type);
        }

        @Override
        public boolean apply(PotionEffect effect, Entity source, PotionEffectCause cause) {
            this.calls.add("apply");
            this.cause = cause;
            this.source = source;
            this.applied = effect;
            return !this.cancelled && this.effects.add(effect.getType());
        }
    }
}
