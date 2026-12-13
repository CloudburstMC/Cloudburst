package org.cloudburstmc.server.entity.misc;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.BlockTypes;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.entity.EntityType;
import org.cloudburstmc.api.entity.damage.DamageSource;
import org.cloudburstmc.api.entity.damage.DamageTypes;
import org.cloudburstmc.api.entity.misc.Cushion;
import org.cloudburstmc.api.entity.projectile.Projectile;
import org.cloudburstmc.api.event.entity.EntityRemoveCause;
import org.cloudburstmc.api.event.entity.EntitySpawnEvent;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.level.gamerule.GameRules;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.api.util.Identifier;
import org.cloudburstmc.api.util.PushReaction;
import org.cloudburstmc.api.util.data.DyeColor;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.protocol.bedrock.data.SoundEvent;
import org.cloudburstmc.protocol.bedrock.data.entity.EntityDataTypes;
import org.cloudburstmc.protocol.bedrock.data.entity.EntityFlag;
import org.cloudburstmc.server.CloudServer;
import org.cloudburstmc.server.entity.CloudDamageResult;
import org.cloudburstmc.server.entity.CloudEntity;
import org.cloudburstmc.server.entity.data.CloudCushionData;
import org.cloudburstmc.server.event.entity.CloudEntityDamageEvent;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.network.LevelEffectPacketFactory;
import org.cloudburstmc.server.network.SoundPacketFactory;
import org.cloudburstmc.server.player.CloudPlayer;

import java.util.Objects;
import java.util.Set;

public class EntityCushion extends CloudEntity implements Cushion {

    private static final float DISMOUNT_CLEARANCE = 0.025f;
    private static final float PLAYER_RIDING_HEIGHT = -0.3375f;
    private static final int SUPPORT_CHECK_INTERVAL = 20;

    private boolean breaking;
    private int supportCheckTicks;

    public EntityCushion(EntityType<Cushion> type, Location location) {
        super(type, location, new CloudCushionData());
        this.setColor(this.data().getColor());
    }

    @Override
    protected CloudCushionData data() {
        return (CloudCushionData) super.data();
    }

    @Override
    protected void initEntity() {
        super.initEntity();
        this.data.setFlag(EntityFlag.HAS_COLLISION, false);
        this.data.setFlag(EntityFlag.HAS_GRAVITY, false);
        this.data.setFlag(EntityFlag.DOES_SERVER_AUTH_ONLY_DISMOUNT, true);
    }

    @Override
    protected void loadCustom(NbtMap tag) {
        super.loadCustom(tag);
        this.setColor(this.data().getColor());
    }

    @Override
    public float getWidth() {
        return 0.999f;
    }

    @Override
    public float getHeight() {
        return 0.249f;
    }

    @Override
    public float getLength() {
        return 0.999f;
    }

    @Override
    public boolean canCollide() {
        return false;
    }

    @Override
    public boolean canCollideWith(Entity entity) {
        return false;
    }

    @Override
    public boolean canBeCollidedWith(@Nullable Entity entity) {
        return !this.isClosed() && entity instanceof Projectile;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public PushReaction getPushReaction() {
        return PushReaction.IGNORE_ENTITY;
    }

    @Override
    public boolean canBeMovedByCurrents() {
        return false;
    }

    @Override
    public DyeColor getColor() {
        return this.data().getColor();
    }

    @Override
    public void setColor(DyeColor color) {
        this.data().setColor(Objects.requireNonNull(color, "color"));
        this.data.set(EntityDataTypes.VARIANT, color.getDyeId());
        this.markChunkDirty();
    }

    public boolean canPlace() {
        return CushionSupport.canPlace(this.level, this.getBoundingBox())
                && this.level.getNearbyEntities(this.getBoundingBox(),
                        entity -> entity != this && entity instanceof Cushion && !entity.isClosed()).isEmpty();
    }

    public boolean spawnOnSurface() {
        return this.spawn(new EntitySpawnEvent(this), this::canPlace);
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return this.getPassengers().isEmpty() && super.canAddPassenger(passenger);
    }

    @Override
    public Vector3f getMountedOffset(Entity passenger) {
        // Seat metadata uses the rider's network origin rather than its feet position.
        float originOffset = passenger instanceof CloudEntity rider ? rider.getBaseOffset() : 0;
        return this.getPassengerAttachmentPoint(passenger).add(0, originOffset + 0.00001f, 0);
    }

    @Override
    protected Vector3f getPassengerAttachmentPoint(Entity passenger) {
        float height = passenger instanceof Player ? PLAYER_RIDING_HEIGHT : 0.125f + passengerHeightOffset(passenger);
        return Vector3f.from(0, height, 0);
    }

    @Override
    protected boolean interactDefault(Player player, ItemStack item, Vector3f clickedPos) {
        if (player.isSneaking() || player.isSpectator() || !this.getPassengers().isEmpty()) {
            return false;
        }

        ((CloudEntity) player).tryMount(this);
        return true;
    }

    @Override
    protected void onMount(Entity passenger) {
        super.onMount(passenger);
        CloudServer.broadcastPacket(this.getViewers(), SoundPacketFactory.entityEvent(this, this.getPosition(), SoundEvent.MOUNT));
    }

    @Override
    protected float getPassengerRotationOffset() {
        return -90f;
    }

    @Override
    protected Vector3f getDismountPosition(Entity passenger, @Nullable Vector3f preferredPosition) {
        return this.getPosition().add(0, this.getHeight() + DISMOUNT_CLEARANCE, 0);
    }

    @Override
    public boolean entityBaseTick(int tickDiff) {
        boolean updated = super.entityBaseTick(tickDiff);
        if (!this.isClosed() && this.isInsideOfFire()) {
            this.damageWithResult(1, DamageSource.of(DamageTypes.IN_FIRE));
        }

        this.supportCheckTicks += tickDiff;
        if (!this.isClosed() && this.supportCheckTicks >= SUPPORT_CHECK_INTERVAL) {
            this.supportCheckTicks %= SUPPORT_CHECK_INTERVAL;
            if (CushionSupport.cannotSurvive(this.level, this.getBoundingBox())) {
                this.breakCushion(null);
            }
        }

        return updated || !this.isClosed();
    }

    @Override
    public void kill() {
        this.breakCushion(null);
    }

    @Override
    public CloudDamageResult damageWithResult(float amount, DamageSource source) {
        if (amount <= 0 || this.isDamageImmune(source)) {
            return CloudDamageResult.REJECTED;
        }

        Entity remover = source.getCausingEntity() == null ? source.getDirectEntity() : source.getCausingEntity();
        if (remover instanceof Player player && (player.isAdventure() || player.isSpectator()
                || this.level.isUnderSpawnProtection(this.getPosition().toInt(), player))) {
            return CloudDamageResult.REJECTED;
        }

        CloudEntityDamageEvent event = this.createDamageEvent(source, amount);
        this.server.getEventManager().fire(event);
        if (event.cancellation().isCancelled()) {
            return CloudDamageResult.CANCELLED;
        }

        if (event.getDamage() <= 0 || this.isClosed()) {
            return CloudDamageResult.REJECTED;
        }

        return this.breakCushion(remover) ? CloudDamageResult.HANDLED : CloudDamageResult.REJECTED;
    }

    private boolean breakCushion(@Nullable Entity remover) {
        if (this.breaking || this.isClosed()) {
            return false;
        }

        this.breaking = true;
        this.ejectPassengers();
        if (this.isClosed()) {
            return false;
        }

        CloudLevel level = this.level;
        Vector3f position = this.getPosition();
        Vector3f center = position.add(0, this.getHeight() / 2, 0);
        Set<CloudPlayer> viewers = Set.copyOf(this.getViewers());
        CloudServer.broadcastPacket(viewers, LevelEffectPacketFactory.blockDestruction(
                center,
                BlockTypes.get(Identifier.parse("minecraft:" + this.getColor().getName() + "_wool"))
                        .orElseThrow().getDefaultState(),
                false
        ));
        ItemStack drop = this.getPickItem(true);
        boolean drops = level.getGameRules().get(GameRules.DO_ENTITY_DROPS)
                && !(remover instanceof Player player && player.isCreative());
        this.remove(EntityRemoveCause.DROP);
        if (drops) {
            level.dropItem(position, drop);
        }

        CloudServer.broadcastPacket(viewers, SoundPacketFactory.entityEvent(this, center, SoundEvent.DEATH));
        return true;
    }
}
