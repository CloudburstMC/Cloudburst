package org.cloudburstmc.server.entity.projectile;

import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.entity.EntityType;
import org.cloudburstmc.api.entity.projectile.AbstractArrow;
import org.cloudburstmc.api.entity.projectile.ArrowPickupStatus;
import org.cloudburstmc.api.event.entity.EntityRemoveCause;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.util.BlockHitResult;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtMapBuilder;
import org.cloudburstmc.protocol.bedrock.data.entity.EntityEventType;
import org.cloudburstmc.protocol.bedrock.packet.EntityEventPacket;
import org.cloudburstmc.server.CloudServer;
import org.cloudburstmc.server.entity.data.CloudAbstractArrowData;

import java.util.HashSet;
import java.util.Set;

import static java.util.Objects.requireNonNull;
import static org.cloudburstmc.protocol.bedrock.data.entity.EntityFlag.CRITICAL;

public abstract class EntityAbstractArrow extends EntityProjectile implements AbstractArrow {

    private final Set<Entity> piercedEntities = new HashSet<>();
    private Entity deflectedFrom;
    private BlockState embeddedState;

    private final CloudAbstractArrowData persistenceState;

    public EntityAbstractArrow(EntityType<? extends AbstractArrow> type, Location location) {
        this(type, location, new CloudAbstractArrowData());
    }

    protected EntityAbstractArrow(EntityType<? extends AbstractArrow> type, Location location, CloudAbstractArrowData state) {
        super(type, location, state);
        this.persistenceState = state;
    }

    @Override
    public boolean isCritical() {
        return this.data.getFlag(CRITICAL);
    }

    @Override
    public void setCritical(boolean critical) {
        this.data.setFlag(CRITICAL, critical);
    }

    @Override
    public ArrowPickupStatus getPickupStatus() {
        return this.data().getPickup();
    }

    @Override
    public void setPickupStatus(ArrowPickupStatus status) {
        this.data().setPickup(requireNonNull(status, "status"));
    }

    @Override
    public int getPierceLevel() {
        return this.data().getPierceLevel();
    }

    @Override
    public void setPierceLevel(int level) {
        if (level < 0 || level > 127) {
            throw new IllegalArgumentException("level must be between zero and 127");
        }

        this.data().setPierceLevel(level);
    }

    @Override
    protected CloudAbstractArrowData data() {
        return this.persistenceState;
    }

    @Override
    protected void loadCustom(NbtMap tag) {
        this.setCritical(getBoolean(tag, "crit", false));
        if (tag.containsKey("PierceLevel")) {
            this.setPierceLevel(this.data().getPierceLevel());
        }

        if (tag.containsKey("pickup")) {
            this.setPickupStatus(this.getPickupStatus());
        } else {
            this.setPickupStatus(ArrowPickupStatus.ALLOWED);
        }

        if (tag.containsKey("inBlockX") && tag.containsKey("inBlockY") && tag.containsKey("inBlockZ")) {
            Vector3i embedded = this.data().getEmbeddedPosition();
            int x = embedded == null ? 0 : embedded.getX();
            int y = embedded == null ? 0 : embedded.getY();
            int z = embedded == null ? 0 : embedded.getZ();
            this.data().setEmbeddedPosition(Vector3i.from(getInt(tag, "inBlockX", x), getInt(tag, "inBlockY", y), getInt(tag, "inBlockZ", z)));
        }

        super.loadCustom(tag);
    }

    @Override
    protected void saveCustom(NbtMapBuilder tag) {
        super.saveCustom(tag);
        if (this.isCritical()) {
            tag.putBoolean("crit", true);
        }

        Vector3i embeddedPosition = this.data().getEmbeddedPosition();
        if (this.data().isInGround() && embeddedPosition != null) {
            tag.putInt("inBlockX", embeddedPosition.getX());
            tag.putInt("inBlockY", embeddedPosition.getY());
            tag.putInt("inBlockZ", embeddedPosition.getZ());
        }
    }

    @Override
    protected Set<String> customKeys() {
        Set<String> keys = new HashSet<>(super.customKeys());
        keys.add("inBlockX");
        keys.add("inBlockY");
        keys.add("inBlockZ");
        keys.add("crit");
        return Set.copyOf(keys);
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        return entity != this.deflectedFrom && !this.piercedEntities.contains(entity) && super.canHitEntity(entity);
    }

    @Override
    protected void onCollideWithEntity(Entity entity) {
        if (this.damageEntity(entity)) {
            this.piercedEntities.add(entity);
            if (this.piercedEntities.size() > this.getPierceLevel()) {
                this.remove(EntityRemoveCause.HIT);
            } else {
                this.updateMovement();
            }

            return;
        }

        this.deflectedFrom = entity;
        this.setCritical(false);
        this.motion = this.motion.mul(-0.2f);
        this.yaw = (this.yaw + 180) % 360;
        this.pitch = -this.pitch;
        this.updateMovement();
    }

    @Override
    protected void onBlockCollision(BlockHitResult hit) {
        this.data().setEmbeddedPosition(hit.block().getPosition());
        this.embeddedState = hit.block().getState();
        this.setPosition(this.getPosition().sub(
                Math.signum(this.motion.getX()) * 0.05f,
                Math.signum(this.motion.getY()) * 0.05f,
                Math.signum(this.motion.getZ()) * 0.05f));
        this.embed();

        EntityEventPacket shake = new EntityEventPacket();
        shake.setRuntimeEntityId(this.getRuntimeId());
        shake.setType(EntityEventType.ARROW_SHAKE);
        shake.setData(7);
        CloudServer.broadcastPacket(this.getViewers(), shake);
        this.sendAuthoritativeDisplacement();
    }

    protected final void embed() {
        this.data().setInGround(true);
        this.setOnGround(true);
        this.setCritical(false);
        this.motion = Vector3f.ZERO;
    }

    protected final boolean isEmbedded() {
        return this.data().isInGround();
    }

    @Override
    protected float getWaterInertia() {
        return 0.6f;
    }

    @Override
    protected Vector3f movementThisTick() {
        return this.motion;
    }

    @Override
    protected Vector3f motionAfterMove(Vector3f movement) {
        return movement.mul(this.isInsideOfWater() ? this.getWaterInertia() : 1 - this.getDrag()).sub(0, this.getGravity(), 0);
    }

    @Override
    protected boolean tickEntity(int currentTick, int elapsedTicks) {
        Vector3i embeddedPosition = this.data().getEmbeddedPosition();
        if (this.data().isInGround() && embeddedPosition != null) {
            BlockState currentState = this.level.getBlock(embeddedPosition).getState();
            if (currentState != this.embeddedState) {
                if (currentState.getCollisionShape().isEmpty()) {
                    this.data().setInGround(false);
                    this.data().setEmbeddedPosition(null);
                    this.embeddedState = null;
                    this.clearBlockImpact();
                    this.setOnGround(false);
                } else {
                    this.embeddedState = currentState;
                }
            }
        }

        if (!this.data().isInGround()) {
            return super.tickEntity(currentTick, elapsedTicks);
        }

        boolean hasUpdate = this.entityBaseTick(elapsedTicks);
        this.motion = Vector3f.ZERO;
        this.flushEntityData();
        return hasUpdate;
    }

    @Override
    protected boolean emitsMovementEvents() {
        return false;
    }
}
