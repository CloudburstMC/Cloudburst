package org.cloudburstmc.server.dispenser;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.server.blockentity.ContainerBlockEntity;
import org.cloudburstmc.server.inventory.ItemTransfer;
import org.cloudburstmc.server.inventory.TransferInventory;

import java.util.List;

/**
 * Moves one item into the container in front of the block. It fails when there is no
 * container, and stops without moving anything when the container is full.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class InsertIntoContainerDispenseBehavior implements DispenseBehavior {

    public static final InsertIntoContainerDispenseBehavior INSTANCE = new InsertIntoContainerDispenseBehavior();

    /**
     * Returns whether a list of behaviors starts by putting the item into a container that is in
     * front of the block.
     *
     * @param behaviors the behaviors of the item
     * @param source    the dispensing block
     * @return whether the item goes into a container
     */
    public static boolean willInsert(List<DispenseBehavior> behaviors, DispenseSource source) {
        return !behaviors.isEmpty() && behaviors.getFirst() == INSTANCE && ItemTransfer.containerAt(source.level(), source.target()) != null;
    }

    @Override
    public DispenseResult execute(DispenseSource source, ItemStack dispensed) {
        TransferInventory target = ItemTransfer.containerAt(source.level(), source.target());
        if (target == null) {
            return DispenseResult.failure();
        }

        ContainerBlockEntity from = source.blockEntity();
        ItemStack left = ItemTransfer.moveIn(source.level(), from, target, dispensed.withCount(1), source.facing().getOpposite(), from.transferSlotGroup());
        return left.isEmpty() ? DispenseResult.success(dispensed.decreaseCount()) : DispenseResult.stoppingFailure();
    }

    @Override
    public void playSuccessSound(DispenseSource source) {
    }

    @Override
    public void playFailureSound(DispenseSource source) {
    }

    @Override
    public void playAnimation(DispenseSource source, Direction direction) {
    }
}
