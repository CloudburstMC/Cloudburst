package org.cloudburstmc.server.entity;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.entity.EntityComponents;
import org.cloudburstmc.api.entity.EntityType;
import org.cloudburstmc.api.entity.LivingEntity;
import org.cloudburstmc.api.entity.Mob;
import org.cloudburstmc.api.event.entity.*;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.protocol.bedrock.data.entity.EntityFlag;
import org.cloudburstmc.protocol.bedrock.data.inventory.ContainerId;
import org.cloudburstmc.protocol.bedrock.packet.BedrockPacket;
import org.cloudburstmc.server.entity.data.CloudMobData;
import org.cloudburstmc.server.inventory.CloudInventory;
import org.cloudburstmc.server.inventory.InventoryListener;
import org.cloudburstmc.server.inventory.InventoryStorage;
import org.cloudburstmc.server.network.EntityEquipmentPackets;
import org.cloudburstmc.server.player.CloudPlayer;
import org.cloudburstmc.server.registry.CloudEntityRegistry;

import java.util.function.BooleanSupplier;

/**
 * Shared equipment, spawning, and targeting behavior for non-human living creatures.
 */
public abstract class CloudMob extends CloudEquippedLivingEntity implements Mob {

    private final EquipmentChanges equipmentChanges = new EquipmentChanges();

    private @Nullable CloudLivingEntity target;
    private boolean changingTarget;
    private boolean spawnEquipmentPrepared;
    private boolean preparingSpawnEquipment;

    public CloudMob(EntityType<?> type, Location location) {
        this(type, location, new CloudMobData());
    }

    protected CloudMob(EntityType<?> type, Location location, CloudMobData state) {
        super(type, location, state);
        ((CloudInventory) state.getMainHand()).addInventoryListener(this.equipmentChanges);
        this.armor.getInventoryStorage().addInventoryListener(this.equipmentChanges);
        this.offhand.getInventoryStorage().addInventoryListener(this.equipmentChanges);
    }

    @Override
    protected CloudMobData data() {
        return (CloudMobData) super.data();
    }

    @Override
    protected boolean spawn(EntitySpawnEvent event, BooleanSupplier prepareSpawn) {
        if (this.preparingSpawnEquipment || this.isClosed()) {
            return false;
        }

        if (!this.spawnEquipmentPrepared && event instanceof CreatureSpawnEvent creature) {
            this.preparingSpawnEquipment = true;
            try {
                if (this.getMainHandItem().isEmpty()) {
                    this.setMainHandItem(CloudEntityRegistry.get()
                            .requireComponent(this.getType(), EntityComponents.GET_SPAWN_MAIN_HAND_ITEM)
                            .execute(this, creature.getSpawnReason()));
                }
                this.spawnEquipmentPrepared = true;
            } finally {
                this.preparingSpawnEquipment = false;
            }
        }

        return super.spawn(event, prepareSpawn);
    }

    @Override
    public void spawnTo(CloudPlayer player) {
        boolean tracked = this.hasViewer(player);
        super.spawnTo(player);
        if (!tracked && this.hasViewer(player)) {
            player.sendPacket(EntityEquipmentPackets.armor(this));
            player.sendPacket(EntityEquipmentPackets.hand(this, this.getMainHandItem(), ContainerId.INVENTORY, 0, 0));
            player.sendPacket(EntityEquipmentPackets.hand(this, this.offhand.getOffhandItem(), ContainerId.OFFHAND, 0, -1));
        }
    }

    @Override
    public void remove(EntityRemoveCause cause) {
        try {
            super.remove(cause);
        } finally {
            ((CloudInventory) this.data().getMainHand()).removeInventoryListener(this.equipmentChanges);
            this.armor.getInventoryStorage().removeInventoryListener(this.equipmentChanges);
            this.offhand.getInventoryStorage().removeInventoryListener(this.equipmentChanges);
        }
    }

    @Override
    public ItemStack getMainHandItem() {
        return this.data().getMainHand().getItem(0);
    }

    @Override
    public void setMainHandItem(ItemStack item) {
        this.data().getMainHand().setItem(0, item);
    }

    @Override
    public boolean hasAI() {
        return !Boolean.TRUE.equals(this.data().getNoAI());
    }

    @Override
    public void setAI(boolean ai) {
        this.data().setNoAI(ai ? null : true);
        this.data.setFlag(EntityFlag.NO_AI, !ai);
    }

    @Override
    protected void loadCustom(NbtMap tag) {
        super.loadCustom(tag);
        this.data.setFlag(EntityFlag.NO_AI, !this.hasAI());
    }

    @Override
    protected void copyConversionStateTo(CloudEntity destination) {
        super.copyConversionStateTo(destination);
        if (destination instanceof CloudMob mob) {
            mob.setMainHandItem(this.getMainHandItem());
            mob.setAI(this.hasAI());
        }
    }

    @Override
    public final @Nullable LivingEntity getTarget() {
        return this.isInvalidTarget(this.target) ? null : this.target;
    }

    @Override
    public final void setTarget(@Nullable LivingEntity target) {
        if (target != null && (!(target instanceof CloudLivingEntity living) || this.isInvalidTarget(living))) {
            throw new IllegalArgumentException("Target must be an eligible living entity in the same level");
        }

        this.changeTarget(target, EntityTargetReason.CUSTOM);
    }

    public void changeTarget(@Nullable LivingEntity target, EntityTargetReason reason) {
        if (this.changingTarget || this.target == target) {
            return;
        }

        CloudLivingEntity previous = this.target;
        EntityTargetLivingEntityEvent event = new EntityTargetLivingEntityEvent(this, target, reason);

        this.changingTarget = true;
        try {
            this.getServer().getEventManager().fire(event);
        } finally {
            this.changingTarget = false;
        }

        if (event.cancellation().isCancelled() || this.target != previous || this.isClosed()) {
            return;
        }

        LivingEntity chosen = event.getTarget();
        this.target = chosen instanceof CloudLivingEntity living && !this.isInvalidTarget(living) ? living : null;
    }

    @Override
    public boolean entityBaseTick(int tickDiff) {
        boolean updated = super.entityBaseTick(tickDiff);
        this.clearInvalidTarget();
        return updated;
    }

    private void clearInvalidTarget() {
        CloudLivingEntity current = this.target;
        if (current != null && this.isInvalidTarget(current)) {
            EntityTargetReason reason = !current.isAlive() ? EntityTargetReason.TARGET_DIED : current.getLevel() != this.getLevel() ? EntityTargetReason.TARGET_OTHER_LEVEL : EntityTargetReason.TARGET_INVALID;
            this.changeTarget(null, reason);
        }
    }

    private boolean isInvalidTarget(@Nullable CloudLivingEntity target) {
        return target == null || target == this || this.isClosed() || !this.isAlive()
                || target.isClosed() || !target.isAlive() || target.getLevel() != this.getLevel()
                || (target instanceof Player player && (player.isCreative() || player.isSpectator())
        );
    }

    private class EquipmentChanges implements InventoryListener {

        @Override
        public void onInventorySlotChange(InventoryStorage inventory, int slot) {
            this.changed(inventory);
        }

        @Override
        public void onInventoryContentsChange(InventoryStorage inventory) {
            this.changed(inventory);
        }

        private void changed(InventoryStorage inventory) {
            CloudMob.this.markChunkDirty();
            if (CloudMob.this.isClosed() || CloudMob.this.getViewers().isEmpty()) {
                return;
            }

            BedrockPacket packet;
            if (inventory == CloudMob.this.armor.getInventoryStorage()) {
                packet = EntityEquipmentPackets.armor(CloudMob.this);
            } else if (inventory == CloudMob.this.offhand.getInventoryStorage()) {
                packet = EntityEquipmentPackets.hand(CloudMob.this, CloudMob.this.offhand.getOffhandItem(), ContainerId.OFFHAND, 0, -1);
            } else {
                packet = EntityEquipmentPackets.hand(CloudMob.this, CloudMob.this.getMainHandItem(), ContainerId.INVENTORY, 0, 0);
            }

            CloudMob.this.broadcastToViewers(packet);
        }

        @Override
        public void onInventoryAdded(InventoryStorage inventory) {
        }

        @Override
        public void onInventoryRemoved(InventoryStorage inventory) {
        }

        @Override
        public void onInventoryDataChange(InventoryStorage inventory, int property, int value) {
        }
    }
}
