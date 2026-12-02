package org.cloudburstmc.server.command.defaults;

import lombok.experimental.UtilityClass;
import net.kyori.adventure.text.Component;
import org.cloudburstmc.api.enchantment.Enchantment;
import org.cloudburstmc.api.enchantment.EnchantmentType;
import org.cloudburstmc.api.item.ItemDataComponents;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.server.registry.CloudEnchantmentRegistry;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Applies one enchantment to the held items of the selected players.
 */
@UtilityClass
public class EnchantmentApplication {

    public interface Target {

        String name();

        ItemStack selectedItem();

        void setSelectedItem(ItemStack item);
    }

    public record Request(EnchantmentType type, int level) {

        public Request(EnchantmentType type) {
            this(type, 1);
        }

        Plan prepare(CloudEnchantmentRegistry registry) {
            if (this.level > this.type.maxLevel()) {
                return new InvalidLevel(this.type, this.level);
            }

            return new Ready(registry.getEnchantment(this.type, this.level), registry);
        }
    }

    public sealed interface Plan {
        void applyTo(List<? extends Target> targets, Consumer<Component> direct, Consumer<Component> broadcast);
    }

    private record InvalidLevel(EnchantmentType type, int level) implements Plan {

        @Override
        public void applyTo(List<? extends Target> targets, Consumer<Component> direct, Consumer<Component> broadcast) {
            direct.accept(Component.translatable("commands.enchant.invalidLevel",
                    Component.text(this.type.identifier().toString()), Component.text(this.level)));
        }
    }

    public sealed interface ItemResult {
    }

    public enum EmptyItem implements ItemResult {
        INSTANCE
    }

    public record Incompatible(EnchantmentType type) implements ItemResult {
    }

    public record Replacement(ItemStack item) implements ItemResult {
    }

    public record Ready(Enchantment enchantment, CloudEnchantmentRegistry registry) implements Plan {

        @Override
        public void applyTo(List<? extends Target> targets, Consumer<Component> direct, Consumer<Component> broadcast) {
            for (Target target : targets) {
                Feedback feedback = switch (evaluateItem(target.selectedItem())) {
                    case EmptyItem _ -> new Feedback(Delivery.DIRECT,
                            Component.translatable("commands.enchant.noItem", Component.text(target.name())));
                    case Incompatible rejected -> new Feedback(Delivery.DIRECT,
                            Component.translatable("commands.enchant.cantEnchant",
                                    Component.text(rejected.type().identifier().toString())));
                    case Replacement replacement -> {
                        target.setSelectedItem(replacement.item());
                        yield new Feedback(Delivery.BROADCAST,
                                Component.translatable("commands.enchant.success", Component.text(target.name())));
                    }
                };

                feedback.deliver(direct, broadcast);
            }
        }

        ItemResult evaluateItem(ItemStack original) {
            if (original.isEmpty()) {
                return EmptyItem.INSTANCE;
            }

            if (!this.registry.canEnchant(this.enchantment, original)) {
                return new Incompatible(this.enchantment.type());
            }

            Map<EnchantmentType, Enchantment> changes =
                    new HashMap<>(original.getOrDefault(ItemDataComponents.ENCHANTMENTS, Map.of()));
            changes.put(this.enchantment.type(), this.enchantment);
            ItemStack updated = original.toBuilder().setData(ItemDataComponents.ENCHANTMENTS, changes).build();
            return new Replacement(updated);
        }
    }

    private enum Delivery {
        DIRECT, BROADCAST
    }

    private record Feedback(Delivery delivery, Component message) {

        private void deliver(Consumer<Component> direct, Consumer<Component> broadcast) {
            switch (this.delivery) {
                case DIRECT -> direct.accept(this.message);
                case BROADCAST -> broadcast.accept(this.message);
            }
        }
    }
}
