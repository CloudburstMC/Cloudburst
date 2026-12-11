package org.cloudburstmc.server.inventory.view;

import net.kyori.adventure.text.Component;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.inventory.InventoryTypes;
import org.cloudburstmc.api.inventory.view.VirtualInventoryView;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.protocol.bedrock.data.inventory.ContainerSlotType;
import org.cloudburstmc.server.inventory.CloudVirtualInventory;
import org.cloudburstmc.server.inventory.mapping.SimpleContainerMapping;
import org.cloudburstmc.server.player.CloudPlayer;

public class CloudVirtualInventoryView extends CloudContainerView implements VirtualInventoryView {

    private final CloudVirtualInventory inventory;
    private boolean openingCancelled;

    public CloudVirtualInventoryView(CloudPlayer player, CloudVirtualInventory inventory) {
        super(InventoryTypes.VIRTUAL_INVENTORY, player);
        this.inventory = inventory;
    }

    @Override
    public CloudVirtualInventory getInventory() {
        return this.inventory;
    }

    @Override
    public Component getTitle() {
        Component override = super.getTitle();
        return override == null ? this.inventory.getTitle() : override;
    }

    @Override
    public void setTitleOverride(@Nullable Component title) {
        if (title != null) {
            CloudVirtualInventory.validateTitle(title);
        }

        super.setTitleOverride(title);
    }

    @Override
    public boolean isOpen() {
        return this.player.getInventoryManager().getOpenView() == this;
    }

    @Override
    public boolean canOpen() {
        return !this.openingCancelled && this.player.isSpawned() && this.player.isAlive() && !this.player.isSpectator();
    }

    @Override
    public boolean canKeepOpen() {
        return this.canOpen();
    }

    @Override
    protected void setupMappings() {
        super.setupMappings();
        this.addMapping(new SimpleContainerMapping(ContainerSlotType.VIRTUAL_CONTAINER, this.inventory.getStorage()));
    }

    @Override
    public void open() {
        this.player.getInventoryManager().openVirtualWindow(this, this.inventory.getInventoryStorage(), this.getTitle());
        this.inventory.viewerOpened(this);
        this.observeInventory(this.inventory.getInventoryStorage());
        this.observeInventory(this.cursor.getInventoryStorage());
    }

    public void cancelOpening() {
        this.openingCancelled = true;
        this.inventory.openingCancelled(this);
    }

    @Override
    public void close() {
        ItemStack carried = this.cursor.getCursor();
        if (!carried.isEmpty()) {
            this.cursor.setCursor(ItemStack.EMPTY);
            for (ItemStack remaining : this.player.getInventoryStorage().addItem(carried)) {
                this.player.getLevel().dropItem(this.player.getPosition(), remaining);
            }
        }
    }

    public void viewerClosed() {
        this.inventory.viewerClosed(this);
    }
}
