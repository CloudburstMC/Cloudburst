package org.cloudburstmc.server.entity.projectile;

import org.cloudburstmc.api.entity.EntityType;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.server.entity.data.CloudProjectileData;

public abstract class EntityThrowableProjectile extends EntityProjectile {

    protected EntityThrowableProjectile(EntityType<?> type, Location location) {
        super(type, location);
    }

    protected EntityThrowableProjectile(EntityType<?> type, Location location, CloudProjectileData state) {
        super(type, location, state);
    }

    @Override
    protected void initEntity() {
        super.initEntity();
        this.initializeLaunchPresentation();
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
    protected boolean tickEntity(int currentTick, int elapsedTicks) {
        boolean updated = super.tickEntity(currentTick, elapsedTicks);
        this.tickLaunchPresentation();
        return updated;
    }
}
