package org.cloudburstmc.server.inventory.view;

import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.inventory.InventoryTypes;
import org.cloudburstmc.api.inventory.slot.StorageSlotGroup;
import org.cloudburstmc.api.inventory.view.EntityStorageView;
import org.cloudburstmc.protocol.bedrock.data.inventory.ContainerSlotType;
import org.cloudburstmc.protocol.bedrock.packet.ContainerOpenPacket;
import org.cloudburstmc.server.entity.component.EntityStorage;
import org.cloudburstmc.server.inventory.mapping.SimpleContainerMapping;
import org.cloudburstmc.server.inventory.slot.CloudEntityStorageSlotGroup;
import org.cloudburstmc.server.player.CloudPlayer;

public class CloudEntityStorageView extends CloudContainerView implements EntityStorageView {

    private final EntityStorage storageOwner;
    private final CloudEntityStorageSlotGroup storage;

    public CloudEntityStorageView(CloudPlayer player, EntityStorage storageOwner) {
        super(InventoryTypes.ENTITY_STORAGE, player);
        this.storageOwner = storageOwner;
        this.storage = storageOwner.getInventory();
    }

    @Override
    public Entity getEntity() {
        return this.storageOwner.getEntity();
    }

    @Override
    public StorageSlotGroup getStorage() {
        return this.storage;
    }

    @Override
    protected void setupMappings() {
        super.setupMappings();
        this.addMapping(new SimpleContainerMapping(ContainerSlotType.LEVEL_ENTITY, this.storage));
    }

    @Override
    public void open() {
        if (this.storageOwner.isUnavailableTo(this.player)) {
            throw new IllegalStateException("Entity inventory is no longer accessible");
        }

        ContainerOpenPacket packet = new ContainerOpenPacket();
        packet.setType(this.storageOwner.getWindowType());
        packet.setBlockPosition(this.getEntity().getPosition().toInt());
        packet.setUniqueEntityId(this.getEntity().getUniqueId());
        this.openWindow(packet, this.storage.getInventoryStorage());
        this.player.getInventoryManager().sendAllInventories();
        this.storageOwner.addViewer(this.player);
    }

    @Override
    protected void onClose() {
        this.storageOwner.removeViewer(this.player);
    }
}
