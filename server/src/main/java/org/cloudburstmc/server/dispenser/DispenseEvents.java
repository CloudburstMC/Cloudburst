package org.cloudburstmc.server.dispenser;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.event.block.BlockDispenseArmorEvent;
import org.cloudburstmc.api.event.block.BlockDispenseEvent;
import org.cloudburstmc.api.item.ItemBehaviors;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.registry.CloudItemRegistry;

import java.util.List;

/**
 * Fires the dispense events of the dispense behaviors and sends a dispense whose item a listener
 * changed to the behaviors of the new item.
 */
@UtilityClass
public class DispenseEvents {

    /**
     * Creates a dispense event for the dispensing block.
     *
     * @param source   the dispensing block
     * @param item     the item about to be dispensed
     * @param velocity the velocity of the dispense
     * @return the event
     */
    public static BlockDispenseEvent event(DispenseSource source, ItemStack item, Vector3f velocity) {
        return new BlockDispenseEvent(source.block(), item, velocity);
    }

    /**
     * Fires a dispense event. A changed item goes to the behaviors of the new item, unless the
     * firing behavior is the first of them.
     *
     * @param source the dispensing block
     * @param self   the firing behavior
     * @param event  the event
     * @return what came of the event
     */
    public static DispenseOutcome fire(DispenseSource source, DispenseBehavior self, BlockDispenseEvent event) {
        ItemStack offered = event.getItem();
        source.level().getServer().getEventManager().fire(event);
        if (event.cancellation().isCancelled()) {
            return DispenseOutcome.CANCELLED;
        }

        if (event.getItem().equals(offered)) {
            return DispenseOutcome.UNCHANGED;
        }

        List<DispenseBehavior> behaviors = source.behaviors().apply(event.getItem());
        if (!behaviors.isEmpty() && behaviors.getFirst() != self) {
            DispenseBehavior.dispense(behaviors, source, event.getItem());
            return DispenseOutcome.REROUTED;
        }
        return DispenseOutcome.ITEM_CHANGED;
    }

    /**
     * Fires a dispense event for one item of the stack.
     *
     * @param source    the dispensing block
     * @param self      the firing behavior
     * @param dispensed the stack in the chosen slot
     * @param velocity  the velocity of the dispense
     * @return the fired event and what came of it
     */
    public static Fired fire(DispenseSource source, DispenseBehavior self, ItemStack dispensed, Vector3f velocity) {
        BlockDispenseEvent event = event(source, dispensed.withCount(1), velocity);
        return new Fired(event, fire(source, self, event));
    }

    /**
     * Fires a dispense event for one item of the stack going on an entity.
     *
     * @param source    the dispensing block
     * @param self      the firing behavior
     * @param dispensed the stack in the chosen slot
     * @param target    the entity the item goes on
     * @return the fired event and what came of it
     */
    public static Fired fireArmor(DispenseSource source, DispenseBehavior self, ItemStack dispensed, Entity target) {
        BlockDispenseEvent event = new BlockDispenseArmorEvent(source.block(), dispensed.withCount(1), target);
        return new Fired(event, fire(source, self, event));
    }

    /**
     * Fires a dispense event for a behavior that acts on a block. A damageable tool is offered
     * whole and anything else as one item, and the velocity holds the block position.
     *
     * @param source    the dispensing block
     * @param self      the firing behavior
     * @param target    the block the behavior acts on
     * @param dispensed the stack in the chosen slot
     * @return whether the behavior must stop and leave the stack as it was
     */
    public static boolean handled(DispenseSource source, DispenseBehavior self, Vector3i target, ItemStack dispensed) {
        boolean damageable = CloudItemRegistry.get().requireComponent(dispensed.getType(), ItemBehaviors.DAMAGEABLE).get();
        ItemStack offered = damageable ? dispensed : dispensed.withCount(1);
        return fire(source, self, event(source, offered, target.toFloat())).isHandled();
    }

    /**
     * A fired dispense event and what came of it.
     *
     * @param event   the event
     * @param outcome what came of it
     */
    public record Fired(BlockDispenseEvent event, DispenseOutcome outcome) {
    }
}
