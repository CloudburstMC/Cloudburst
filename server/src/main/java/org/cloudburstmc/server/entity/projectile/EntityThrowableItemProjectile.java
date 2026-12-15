package org.cloudburstmc.server.entity.projectile;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.entity.EntityType;
import org.cloudburstmc.api.event.entity.EntityRemoveCause;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.util.BlockHitResult;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.protocol.bedrock.data.SoundEvent;
import org.cloudburstmc.server.entity.data.CloudProjectileData;

public abstract class EntityThrowableItemProjectile extends EntityThrowableProjectile {

    private boolean resolvingImpact;
    private Vector3f previousFlightPosition = Vector3f.ZERO;

    protected EntityThrowableItemProjectile(EntityType<?> type, Location location) {
        super(type, location);
    }

    protected EntityThrowableItemProjectile(EntityType<?> type, Location location, CloudProjectileData state) {
        super(type, location, state);
    }

    @Override
    protected void initEntity() {
        super.initEntity();
        this.previousFlightPosition = this.getPosition();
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

    protected final Vector3f getPreviousFlightPosition() {
        return this.previousFlightPosition;
    }

    @Override
    protected boolean tickEntity(int currentTick, int elapsedTicks) {
        if (this.isClosed()) {
            return false;
        }

        this.previousFlightPosition = this.getPosition();
        boolean updated = super.tickEntity(currentTick, elapsedTicks);
        if (!this.isClosed() && this.age > 1200) {
            this.remove(EntityRemoveCause.DESPAWN);
            return true;
        }

        return updated;
    }

    @Override
    protected final void onCollideWithEntity(Entity entity) {
        this.resolveImpact(entity, null);
    }

    @Override
    protected final void onBlockCollision(BlockHitResult hit) {
        this.resolveImpact(null, hit);
    }

    protected abstract void onImpact();

    protected void onEntityImpact(Entity entity) {
        this.onImpact();
    }

    protected void onBlockImpact(BlockHitResult hit) {
        this.onImpact();
    }

    protected @Nullable SoundEvent getImpactSound() {
        return null;
    }

    private void resolveImpact(@Nullable Entity target, @Nullable BlockHitResult hit) {
        if (this.isClosed() || this.resolvingImpact) {
            return;
        }

        this.resolvingImpact = true;
        try {
            this.revealLaunch();
            if (target != null) {
                this.damageEntity(target);
            }

            if (!this.isClosed()) {
                if (target != null) {
                    this.onEntityImpact(target);
                } else if (hit != null) {
                    this.onBlockImpact(hit);
                } else {
                    this.onImpact();
                }

                if (!this.isClosed()) {
                    SoundEvent sound = this.getImpactSound();
                    if (sound != null) {
                        this.playProjectileSound(sound);
                    }
                }
            }
        } finally {
            this.remove(EntityRemoveCause.HIT);
            this.resolvingImpact = false;
        }
    }
}
