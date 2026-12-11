package org.cloudburstmc.server.dispenser;

import org.cloudburstmc.api.item.ItemBehaviors;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.protocol.bedrock.data.LevelEvent;
import org.cloudburstmc.server.blockentity.ContainerBlockEntity;
import org.cloudburstmc.server.registry.CloudItemRegistry;

import java.util.List;

public interface DispenseBehavior {

    /**
     * The pitch of the click a successful dispense makes, in thousandths.
     */
    int CLICK_PITCH = 1000;

    /**
     * The pitch of the click a failed dispense makes, in thousandths.
     */
    int FAIL_CLICK_PITCH = 1200;

    /**
     * Dispenses an item with the first behavior that stops, then plays that behavior's effects.
     *
     * @param behaviors the behaviors to try in order
     * @param source    the dispensing block
     * @param dispensed the stack in the chosen slot
     * @return the stack to store back in the slot
     */
    static ItemStack dispense(List<DispenseBehavior> behaviors, DispenseSource source, ItemStack dispensed) {
        Direction direction = source.facing();
        for (DispenseBehavior behavior : behaviors) {
            DispenseResult result = behavior.execute(source, dispensed);
            if (!result.shouldStop()) {
                continue;
            }

            behavior.playAnimation(source, direction);
            if (result instanceof DispenseResult.Success(ItemStack remaining)) {
                behavior.playSuccessSound(source);
                return remaining;
            }

            behavior.playFailureSound(source);
            return dispensed;
        }

        playDefaultFailureSound(source);
        playDefaultAnimation(source, direction);
        return dispensed;
    }

    DispenseResult execute(DispenseSource source, ItemStack dispensed);

    default void playSuccessSound(DispenseSource source) {
        playDefaultSuccessSound(source);
    }

    default void playFailureSound(DispenseSource source) {
        playDefaultFailureSound(source);
    }

    default void playAnimation(DispenseSource source, Direction direction) {
        playDefaultAnimation(source, direction);
    }

    static void playDefaultSuccessSound(DispenseSource source) {
        levelEvent(source, LevelEvent.SOUND_CLICK, CLICK_PITCH);
    }

    static void playDefaultFailureSound(DispenseSource source) {
        levelEvent(source, LevelEvent.SOUND_CLICK_FAIL, FAIL_CLICK_PITCH);
    }

    static void playDefaultAnimation(DispenseSource source, Direction direction) {
        levelEvent(source, LevelEvent.PARTICLE_SHOOT, direction.getStepX() + 1 + (direction.getStepZ() + 1) * 3);
    }

    /**
     * Uses up one dispensed item and keeps what it turns into. The remainder takes the slot when
     * the stack runs out, and otherwise goes into a free slot or out of the front of the block.
     *
     * @param source    the dispensing block
     * @param dispensed the stack in the chosen slot
     * @param remainder what one used item turns into
     * @return the success holding the stack to store back in the slot
     */
    static DispenseResult consumeWithRemainder(DispenseSource source, ItemStack dispensed, ItemStack remainder) {
        ItemStack remaining = dispensed.decreaseCount();
        if (remaining.isEmpty()) {
            return DispenseResult.success(remainder);
        }

        addToInventoryOrDispense(source, remainder);
        return DispenseResult.success(remaining);
    }

    /**
     * Wears down a dispensed tool the way using it does, with nobody holding it.
     *
     * @param dispensed the tool
     * @param amount    the durability damage
     * @return the worn tool, or an empty stack when it broke
     */
    static ItemStack damage(ItemStack dispensed, int amount) {
        return CloudItemRegistry.get().requireComponent(dispensed.getType(), ItemBehaviors.ON_DAMAGE).execute(dispensed, amount, null);
    }

    /**
     * Returns the yaw of something turned the way a direction points, with up and down
     * counted as east.
     *
     * @param direction the direction
     * @return the yaw in degrees
     */
    static float yaw(Direction direction) {
        return switch (direction) {
            case SOUTH -> 0;
            case WEST -> 90;
            case NORTH -> 180;
            default -> 270;
        };
    }

    private static void addToInventoryOrDispense(DispenseSource source, ItemStack item) {
        ItemStack left = insertItem(source.blockEntity(), item);
        if (!left.isEmpty()) {
            DropItemDispenseBehavior.spawnItem(source, left);
            playDefaultSuccessSound(source);
            playDefaultAnimation(source, source.facing());
        }
    }

    private static ItemStack insertItem(ContainerBlockEntity container, ItemStack item) {
        int itemMaxStackSize = CloudItemRegistry.get().requireComponent(item.getType(), ItemBehaviors.GET_MAX_STACK_SIZE).execute(item);
        for (int slot = 0; slot < container.size() && !item.isEmpty(); slot++) {
            ItemStack target = container.getItem(slot);
            if (!target.isEmpty() && !target.isStackableWith(item)) {
                continue;
            }

            int maxStackSize = Math.min(itemMaxStackSize, container.getInventoryStorage().getMaxStackSize(slot));
            int moved = Math.min(item.getCount(), maxStackSize - target.getCount());
            if (moved > 0) {
                container.setItem(slot, target.isEmpty() ? item.withCount(moved) : target.withCount(target.getCount() + moved));
                item = item.decreaseCount(moved);
            }
        }

        return item;
    }

    private static void levelEvent(DispenseSource source, LevelEvent event, int data) {
        source.level().addLevelEvent(source.center(), event, data);
    }
}
