package org.cloudburstmc.server.command.defaults;

import net.kyori.adventure.text.Component;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.event.entity.PotionEffectCause;
import org.cloudburstmc.api.potion.EffectType;
import org.cloudburstmc.api.potion.PotionEffect;

import java.util.function.Consumer;

/**
 * What the effect command does to its targets, and the feedback it sends.
 */
public sealed interface EffectCommandAction {

    Feedback execute(Target target);

    static EffectCommandAction forEffect(PotionEffect effect, @Nullable Entity source) {
        return effect.getDuration() == 0 ? new Remove(effect.getType()) : new Apply(effect, source);
    }

    interface Target {

        String name();

        boolean has(EffectType type);

        boolean hasAny();

        boolean clear(PotionEffectCause cause);

        boolean remove(EffectType type, PotionEffectCause cause);

        boolean apply(PotionEffect effect, @Nullable Entity source, PotionEffectCause cause);
    }

    enum Delivery {
        DIRECT, BROADCAST
    }

    record Feedback(Delivery delivery, Component message) {

        void deliver(Consumer<Component> direct, Consumer<Component> broadcast) {
            switch (this.delivery) {
                case DIRECT -> direct.accept(this.message);
                case BROADCAST -> broadcast.accept(this.message);
            }
        }
    }

    record Clear() implements EffectCommandAction {

        @Override
        public Feedback execute(Target target) {
            target.clear(PotionEffectCause.COMMAND);
            return new Feedback(Delivery.DIRECT, Component.translatable("commands.effect.success.removed.all",
                    Component.text(target.name())));
        }
    }

    record Remove(EffectType type) implements EffectCommandAction {

        @Override
        public Feedback execute(Target target) {
            if (target.has(this.type)) {
                target.remove(this.type, PotionEffectCause.COMMAND);
                return new Feedback(Delivery.DIRECT, Component.translatable("commands.effect.success.removed",
                        Component.text(this.type.getId().toString()), Component.text(target.name())));
            }

            if (target.hasAny()) {
                return new Feedback(Delivery.DIRECT, Component.translatable("commands.effect.failure.notActive",
                        Component.text(this.type.getId().toString()), Component.text(target.name())));
            }

            return new Feedback(Delivery.DIRECT, Component.translatable("commands.effect.failure.notActive.all",
                    Component.text(target.name())));
        }
    }

    record Apply(PotionEffect effect, @Nullable Entity source) implements EffectCommandAction {

        @Override
        public Feedback execute(Target target) {
            target.apply(this.effect, this.source, PotionEffectCause.COMMAND);
            return new Feedback(Delivery.BROADCAST, Component.translatable("commands.effect.success",
                    Component.text(this.effect.getType().getId().getName()), Component.text(this.effect.getAmplifier()),
                    Component.text(target.name()), Component.text(this.effect.getDuration() / 20))
            );
        }
    }
}
