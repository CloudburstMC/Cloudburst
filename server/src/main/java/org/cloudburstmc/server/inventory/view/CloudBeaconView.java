package org.cloudburstmc.server.inventory.view;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.event.player.PlayerChangeBeaconEffectEvent;
import org.cloudburstmc.api.inventory.InventoryTypes;
import org.cloudburstmc.api.inventory.slot.BlockBeaconSlotGroup;
import org.cloudburstmc.api.inventory.view.BeaconView;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.potion.EffectType;
import org.cloudburstmc.protocol.bedrock.data.inventory.ContainerSlotType;
import org.cloudburstmc.server.blockentity.BeaconBlockEntity;
import org.cloudburstmc.server.inventory.InventoryStorage;
import org.cloudburstmc.server.inventory.mapping.ContainerMapping;
import org.cloudburstmc.server.inventory.slot.CloudBeaconSlotGroup;
import org.cloudburstmc.server.network.NetworkUtils;
import org.cloudburstmc.server.player.CloudPlayer;

/**
 * Holds a player's payment until it is confirmed or returned.
 */
public class CloudBeaconView extends CloudBlockInventoryView implements BeaconView {

    public static final int PAYMENT_SLOT = 27;

    private final BeaconBlockEntity beacon;
    private final CloudBeaconSlotGroup beaconSection;
    private boolean closed;

    public CloudBeaconView(CloudPlayer player, Block block) {
        super(InventoryTypes.BEACON, player, block);

        if (!(block.getLevel().getBlockEntity(block.getPosition()) instanceof BeaconBlockEntity beaconEntity)) {
            throw new IllegalStateException("Expected a beacon at " + block.getPosition());
        }

        this.beacon = beaconEntity;
        this.beaconSection = new CloudBeaconSlotGroup(this.beacon);
    }

    @Override
    public void open() {
        this.player.getLevel().sendBlockEntityUpdate(this.beacon, this.player);
        super.open();
    }

    @Override
    protected void onClose() {
        if (this.closed) {
            return;
        }

        this.closed = true;
        ItemStack payment = this.beaconSection.getPayment();
        this.beaconSection.setPayment(ItemStack.EMPTY);
        super.onClose();

        if (!payment.isEmpty()) {
            for (ItemStack remainder : this.player.getInventoryStorage().addItem(payment)) {
                this.player.dropItem(remainder);
            }
        }
    }

    @Override
    public BlockBeaconSlotGroup getBeacon() {
        return this.beaconSection;
    }

    @Override
    protected InventoryStorage getInventoryStorage() {
        return this.beaconSection.getInventoryStorage();
    }

    @Override
    protected void setupMappings() {
        super.setupMappings();
        this.addMapping(new ContainerMapping(ContainerSlotType.BEACON_PAYMENT, this.beaconSection, 1, -PAYMENT_SLOT));
    }

    public @Nullable PaymentConfirmation preparePayment(int primaryId, int secondaryId, ItemStack payment) {
        if (this.cannotConfirmPayment(payment) || primaryId <= 0 || primaryId > 255 || secondaryId < 0 || secondaryId > 255) {
            return null;
        }

        EffectType primary;
        EffectType secondary;
        try {
            primary = NetworkUtils.effectFromNetwork((byte) primaryId);
            secondary = secondaryId == 0 ? null : NetworkUtils.effectFromNetwork((byte) secondaryId);
        } catch (IllegalArgumentException ignored) {
            return null;
        }

        this.beacon.refreshStructure();
        if (this.cannotConfirmPayment(payment) || !this.beacon.isActive() || !BeaconBlockEntity.supportsSelection(this.beacon.getTier(), primary, secondary)) {
            return null;
        }

        PlayerChangeBeaconEffectEvent event = new PlayerChangeBeaconEffectEvent(this.player, primary, secondary, this.beacon.getBlock());
        this.player.getServer().getEventManager().fire(event);
        if (event.cancellation().isCancelled() || this.cannotConfirmPayment(payment)) {
            return null;
        }

        EffectType selectedPrimary = event.getPrimary();
        EffectType selectedSecondary = event.getSecondary();
        try {
            if (selectedPrimary != null) {
                NetworkUtils.effectToNetwork(selectedPrimary);
            }

            if (selectedSecondary != null) {
                NetworkUtils.effectToNetwork(selectedSecondary);
            }
        } catch (IllegalArgumentException ignored) {
            return null;
        }

        return new PaymentConfirmation(event.willConsumeItem(), () -> this.beacon.confirmEffects(selectedPrimary, selectedSecondary));
    }

    private boolean cannotConfirmPayment(ItemStack payment) {
        return this.closed
                || this.player.getInventoryManager().getView() != this
                || this.player.getLevel() != this.beacon.getLevel()
                || !this.player.isAlive()
                || this.player.isSpectator()
                || this.beacon.isClosed()
                || !this.beacon.isValid()
                || !this.player.canInteractWithBlock(this.beacon.getPosition())
                || CloudBeaconSlotGroup.isInvalidPayment(payment)
                || !payment.equals(this.beaconSection.getPayment());
    }

    public record PaymentConfirmation(boolean consumeItem, Runnable commit) {
    }
}
