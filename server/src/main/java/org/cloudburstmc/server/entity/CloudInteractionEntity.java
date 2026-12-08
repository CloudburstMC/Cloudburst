package org.cloudburstmc.server.entity;

import lombok.Getter;
import org.cloudburstmc.api.entity.EntityType;
import org.cloudburstmc.api.entity.InteractionEntity;
import org.cloudburstmc.api.entity.InteractionEntityDefinition;
import org.cloudburstmc.api.entity.damage.DamageSource;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.util.MovementType;
import org.cloudburstmc.math.vector.Vector3f;

public class CloudInteractionEntity extends CloudEntity implements InteractionEntity {

    @Getter
    private final InteractionEntityDefinition definition;

    public CloudInteractionEntity(EntityType<InteractionEntity> type, Location location, InteractionEntityDefinition definition) {
        super(type, location);
        this.definition = definition;
    }

    @Override
    public void setCustomNameVisible(boolean visible) {
        super.setCustomNameVisible(visible);
        this.setCustomNameAlwaysVisible(visible);
    }

    @Override
    public float getWidth() {
        return this.definition.width();
    }

    @Override
    public float getLength() {
        return this.getWidth();
    }

    @Override
    public float getHeight() {
        return this.definition.height();
    }

    @Override
    public boolean canCollide() {
        return false;
    }

    @Override
    public void move(MovementType type, float dx, float dy, float dz) {
    }

    @Override
    public boolean setMotion(Vector3f motion) {
        return false;
    }

    @Override
    public CloudDamageResult damageWithResult(float amount, DamageSource source) {
        return CloudDamageResult.REJECTED;
    }

    @Override
    public boolean shouldSave() {
        return this.definition.persistent();
    }

    @Override
    protected boolean tickEntity(int currentTick, int elapsedTicks) {
        return this.isAlive() || super.tickEntity(currentTick, elapsedTicks);
    }
}
