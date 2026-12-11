package org.cloudburstmc.server.inventory.slot;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.blockentity.Beacon;
import org.cloudburstmc.api.inventory.slot.BlockBeaconSlotGroup;
import org.cloudburstmc.api.inventory.slot.SlotGroupTypes;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemTags;
import org.cloudburstmc.server.blockentity.BeaconBlockEntity;
import org.cloudburstmc.server.inventory.CloudInventory;
import org.cloudburstmc.server.registry.CloudItemRegistry;

public class CloudBeaconSlotGroup extends CloudSlotGroup implements BlockBeaconSlotGroup {

    private final BeaconBlockEntity beacon;

    public CloudBeaconSlotGroup(BeaconBlockEntity beacon) {
        super(SlotGroupTypes.BEACON, new CloudInventory(1, 1));
        this.beacon = beacon;
    }

    @Override
    public Block getBlock() {
        return this.beacon.getBlock();
    }

    @Override
    public Beacon getBlockEntity() {
        return this.beacon;
    }

    @Override
    public ItemStack getPayment() {
        return this.getItem(0);
    }

    @Override
    public void setPayment(ItemStack item) {
        if (!item.isEmpty() && isInvalidPayment(item)) {
            throw new IllegalArgumentException("Invalid beacon payment");
        }

        this.setItem(0, item);
    }

    public static boolean isInvalidPayment(ItemStack item) {
        return item.getCount() != 1
                || !CloudItemRegistry.get().getTag(ItemTags.BEACON_PAYMENT_ITEMS).isTagged(item.getType());
    }
}
