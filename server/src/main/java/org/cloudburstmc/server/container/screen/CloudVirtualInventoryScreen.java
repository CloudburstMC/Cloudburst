package org.cloudburstmc.server.container.screen;

import net.kyori.adventure.text.Component;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.inventory.ScreenTypes;
import org.cloudburstmc.api.inventory.VirtualInventoryScreen;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.protocol.bedrock.data.inventory.ContainerSlotType;
import org.cloudburstmc.server.container.CloudVirtualInventory;
import org.cloudburstmc.server.container.mapping.SimpleContainerMapping;
import org.cloudburstmc.server.player.CloudPlayer;

public class CloudVirtualInventoryScreen extends CloudContainerScreen implements VirtualInventoryScreen {

    private final CloudVirtualInventory inventory;
    private boolean openingCancelled;

    public CloudVirtualInventoryScreen(CloudPlayer player, CloudVirtualInventory inventory) {
        super(ScreenTypes.VIRTUAL_INVENTORY, player);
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
        return this.player.getInventoryManager().getOpenContainer() == this;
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
        this.player.getInventoryManager().openVirtualWindow(this, this.inventory.getContainer(), this.getTitle());
        this.inventory.viewerOpened(this);
        this.observeContainer(this.inventory.getContainer());
        this.observeContainer(this.cursor.getContainer());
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
            for (ItemStack remaining : this.player.getContainer().addItem(carried)) {
                this.player.getLevel().dropItem(this.player.getPosition(), remaining);
            }
        }
    }

    public void viewerClosed() {
        this.inventory.viewerClosed(this);
    }
}
