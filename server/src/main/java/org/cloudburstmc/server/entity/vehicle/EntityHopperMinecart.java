package org.cloudburstmc.server.entity.vehicle;

import org.cloudburstmc.api.block.BlockTypes;
import org.cloudburstmc.api.entity.EntityType;
import org.cloudburstmc.api.entity.vehicle.HopperMinecart;
import org.cloudburstmc.api.item.ItemType;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.util.data.MinecartType;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.protocol.bedrock.data.inventory.ContainerType;
import org.cloudburstmc.server.container.ItemTransfer;
import org.cloudburstmc.server.container.TransferContainer;
import org.cloudburstmc.server.entity.data.CloudHopperMinecartData;
import org.cloudburstmc.server.level.CloudLevel;

public class EntityHopperMinecart extends EntityContainerMinecart implements HopperMinecart {

    public EntityHopperMinecart(EntityType<HopperMinecart> type, Location location) {
        super(type, location, 5, ContainerType.MINECART_HOPPER, ContainerType.HOPPER, new CloudHopperMinecartData());
    }

    @Override
    protected CloudHopperMinecartData data() {
        return (CloudHopperMinecartData) super.data();
    }

    @Override
    protected void loadCustom(NbtMap tag) {
        super.loadCustom(tag);
        if (!tag.containsKey("Enabled")) {
            this.data().setEnabled(null);
        }
    }

    @Override
    protected void initEntity() {
        super.initEntity();
        this.setDisplayBlock(BlockTypes.HOPPER.getDefaultState());
        this.setDisplay(true);
    }

    @Override
    public MinecartType getMinecartType() {
        return MinecartType.MINECART_HOPPER;
    }

    @Override
    protected ItemType getDropItemType() {
        return ItemTypes.HOPPER_MINECART;
    }

    @Override
    public boolean isEnabled() {
        return !Boolean.FALSE.equals(this.data().getEnabled());
    }

    @Override
    public void setEnabled(boolean enabled) {
        if (this.isEnabled() != enabled) {
            this.data().setEnabled(enabled ? null : Boolean.FALSE);
            this.markChunkDirty();
        }
    }

    @Override
    protected void activate(int x, int y, int z, boolean powered) {
        this.setEnabled(!powered);
    }

    @Override
    protected boolean tickEntity(int currentTick, int elapsedTicks) {
        boolean active = super.tickEntity(currentTick, elapsedTicks);
        if (active && this.isEnabled() && !this.isClosed() && this.isAlive()) {
            this.suckInItems();
        }

        return active;
    }

    private void suckInItems() {
        CloudLevel level = this.getLevel();
        TransferContainer container = ItemTransfer.entityContainer(this.getInventory());
        if (!ItemTransfer.suckInItems(level, container, this.getPosition().add(0, 0.5f, 0), false)) {
            ItemTransfer.pickUpAny(level, container, this.getBoundingBox().inflate(0.25f, 0, 0.25f));
        }
    }
}
