package org.cloudburstmc.server.entity.projectile;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.entity.EntityType;
import org.cloudburstmc.api.event.entity.EntityRemoveCause;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.util.BlockHitResult;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.protocol.bedrock.data.SoundEvent;
import org.cloudburstmc.protocol.bedrock.data.entity.EntityFlag;
import org.cloudburstmc.server.entity.data.CloudProjectileData;
import org.cloudburstmc.server.network.SoundPacketFactory;
import org.cloudburstmc.server.player.CloudPlayer;

public abstract class EntityAbstractThrownItem extends EntityProjectile {

    private static final float THROW_SOUND_FORWARD_OFFSET = 0.15f;
    private static final float THROW_SOUND_VERTICAL_OFFSET = -0.2f;

    private boolean resolvingImpact;
    private boolean launchHidden;
    private Vector3f previousFlightPosition = Vector3f.ZERO;

    protected EntityAbstractThrownItem(EntityType<?> type, Location location) {
        super(type, location);
    }

    protected EntityAbstractThrownItem(EntityType<?> type, Location location, CloudProjectileData state) {
        super(type, location, state);
    }

    protected abstract void onImpact();

    protected SoundEvent getImpactSound() {
        return SoundEvent.UNDEFINED;
    }

    @Override
    protected void initEntity() {
        super.initEntity();
        this.launchHidden = true;
        this.previousFlightPosition = this.getPosition();
        this.data.setFlag(EntityFlag.INVISIBLE, true);
        this.data.setFlag(EntityFlag.HAS_GRAVITY, true);
    }

    @Override
    public void spawnTo(CloudPlayer player) {
        boolean tracked = this.hasViewer(player);
        super.spawnTo(player);
        if (!tracked && this.hasViewer(player) && this.launchHidden) {
            Vector3f center = this.getPosition().add(0, this.getHeight() / 2, 0);
            player.sendPacket(SoundPacketFactory.entityEvent(this, center, SoundEvent.DISAPPEARED));
            player.sendPacket(SoundPacketFactory.entityEvent(this, this.throwSoundPosition(), SoundEvent.THROW));
        }
    }

    @Override
    public float getWidth() {
        return 0.25f;
    }

    @Override
    public float getLength() {
        return 0.25f;
    }

    @Override
    public float getHeight() {
        return 0.25f;
    }

    @Override
    public float getGravity() {
        return 0.03f;
    }

    @Override
    public float getDrag() {
        return 0.01f;
    }

    @Override
    protected final void onCollideWithEntity(Entity entity) {
        this.resolveImpact(entity);
    }

    @Override
    protected final void onBlockCollision(BlockHitResult hit) {
        this.resolveImpact(null);
    }

    @Override
    protected boolean tickEntity(int currentTick, int elapsedTicks) {
        if (this.isClosed()) {
            return false;
        }

        this.previousFlightPosition = this.getPosition();
        boolean updated = super.tickEntity(currentTick, elapsedTicks);
        if (!this.isClosed()) {
            this.reveal();
        }

        if (!this.isClosed() && this.age > 1200) {
            this.remove(EntityRemoveCause.DESPAWN);
            return true;
        }

        return updated;
    }

    private void resolveImpact(@Nullable Entity target) {
        if (this.isClosed() || this.resolvingImpact) {
            return;
        }

        this.resolvingImpact = true;
        try {
            this.reveal();
            if (target != null) {
                this.damageEntity(target);
            }

            if (!this.isClosed()) {
                this.onImpact();
                this.playEntitySound(this.getImpactSound());
            }
        } finally {
            this.remove(EntityRemoveCause.HIT);
            this.resolvingImpact = false;
        }
    }

    protected final Vector3f getPreviousFlightPosition() {
        return this.previousFlightPosition;
    }

    private void reveal() {
        if (this.launchHidden) {
            this.launchHidden = false;
            this.data.setFlag(EntityFlag.INVISIBLE, false);
            this.data.setFlag(EntityFlag.MOVING, true);
            this.flushEntityData();
            this.playEntitySound(SoundEvent.REAPPEARED);
        }
    }

    private void playEntitySound(SoundEvent sound) {
        this.getLevel().addChunkPacket(this.getPosition(), SoundPacketFactory.entityEvent(this, this.getPosition(), sound));
    }

    private Vector3f throwSoundPosition() {
        Vector3f motion = this.getMotion();
        double horizontalSpeed = Math.hypot(motion.getX(), motion.getZ());
        if (horizontalSpeed == 0) {
            return this.getPosition().add(0, THROW_SOUND_VERTICAL_OFFSET, 0);
        }

        return this.getPosition().add(
                motion.getX() / horizontalSpeed * THROW_SOUND_FORWARD_OFFSET,
                THROW_SOUND_VERTICAL_OFFSET,
                motion.getZ() / horizontalSpeed * THROW_SOUND_FORWARD_OFFSET
        );
    }
}
